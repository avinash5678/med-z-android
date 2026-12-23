import { DurableObject } from "cloudflare:workers";
import { createRemoteJWKSet, importPKCS8, jwtVerify, SignJWT } from "jose";
import { issue, consume, day, validEmail } from "./otp.js";
import { challengePage, checkProof } from "./turnstile.js";

const project = "gen-lang-client-0332921346";
const projectNumber = "844310003022";
const androidApp = "1:844310003022:android:baac282bf0d01808b3b21f";
const appKeys = createRemoteJWKSet(new URL("https://firebaseappcheck.googleapis.com/v1/jwks"));
const authKeys = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));

async function verifyAppCheck(token) {
  await jwtVerify(token, appKeys, {
    algorithms: ["RS256"], issuer: "https://firebaseappcheck.googleapis.com/" + projectNumber,
    audience: "projects/" + projectNumber, subject: androidApp, requiredClaims: ["exp"]
  });
}

async function authenticate(headers, email) {
  if (!headers.has("Authorization")) return null;
  const { payload } = await jwtVerify(headers.get("Authorization").replace(/^Bearer /, ""), authKeys, {
    algorithms: ["RS256"], issuer: "https://securetoken.google.com/" + project,
    audience: project, requiredClaims: ["exp", "sub"]
  });
  if (payload.email_verified !== true || payload.email?.toLowerCase() !== email) throw new Error();
  return payload.sub;
}

async function post(url, body, headers = {}) {
  const result = await fetch(url, {
    method: "POST", headers: { "Content-Type": "application/json", ...headers },
    body: JSON.stringify(body), signal: AbortSignal.timeout(10000)
  });
  if (!result.ok) throw new Error();
  return result.json();
}

async function emailLink(email, credentials) {
  const account = JSON.parse(credentials);
  const tokenUrl = "https://oauth2.googleapis.com/token";
  const assertion = await new SignJWT({ scope: "https://www.googleapis.com/auth/cloud-platform" })
    .setProtectedHeader({ alg: "RS256" }).setIssuer(account.client_email)
    .setAudience(tokenUrl).setIssuedAt().setExpirationTime("5m")
    .sign(await importPKCS8(account.private_key, "RS256"));
  const response = await fetch(tokenUrl, {
    method: "POST", signal: AbortSignal.timeout(10000),
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion })
  });
  if (!response.ok) throw new Error();
  const { access_token } = await response.json();
  const { oobLink } = await post(
    "https://identitytoolkit.googleapis.com/v1/projects/" + project + "/accounts:sendOobCode",
    { email, requestType: "EMAIL_SIGNIN", returnOobLink: true, canHandleCodeInApp: true,
      continueUrl: "https://" + project + ".firebaseapp.com/" },
    { Authorization: "Bearer " + access_token }
  );
  if (!oobLink) throw new Error();
  return oobLink;
}

// One SQLite-backed object serializes all attempts within the free email quota.
export class Codes extends DurableObject {
  update({ email, ip, uid, challenge, code }) {
    return this.ctx.blockConcurrencyWhile(async () => {
      const storage = this.ctx.storage;
      const now = Date.now();
      const history = ((await storage.get("history")) ?? []).filter(row => row.time > now - day);
      const result = challenge
        ? consume(history, email, uid, challenge, code, this.env.EMAIL_OTP_SECRET, now)
        : issue(history, email, ip, uid, this.env.EMAIL_OTP_SECRET, now);
      await storage.put("history", history);
      if (!challenge && result) await storage.setAlarm(now + day);
      return result;
    });
  }

  async alarm() {
    await this.ctx.storage.deleteAll();
  }
}

const reply = (body, status = 200) => Response.json(body, { status, headers: { "Cache-Control": "no-store" } });
const error = (http, status) => reply({ error: { status, message: status } }, http);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;
    if (request.method === "GET" && path === "/challenge") return challengePage(url, env);
    if (request.method !== "POST" || !["/sendEmailOtp", "/verifyEmailOtp"].includes(path)) {
      return error(404, "NOT_FOUND");
    }
    if (!env.RESEND_API_KEY || !env.EMAIL_OTP_SECRET || !env.FIREBASE_SERVICE_ACCOUNT) {
      return error(503, "UNAVAILABLE");
    }
    const size = Number(request.headers.get("Content-Length"));
    if (!Number.isInteger(size) || size < 1 || size > 4096) return error(400, "INVALID_ARGUMENT");
    const body = await request.json().catch(() => null);
    if (!validEmail(body?.data?.email)) return error(400, "INVALID_ARGUMENT");
    const email = body.data.email.toLowerCase();
    try {
      const status = await checkProof(path, body.data, request.headers, env, verifyAppCheck);
      if (status === 429) return error(429, "RESOURCE_EXHAUSTED");
      if (status === 401) return error(401, "UNAUTHENTICATED");
      if (status !== 200) return error(503, "UNAVAILABLE");
    } catch {
      return error(503, "UNAVAILABLE");
    }
    let uid;
    try {
      uid = await authenticate(request.headers, email);
    } catch {
      return error(401, "UNAUTHENTICATED");
    }
    const codes = env.CODES.getByName("resend");
    try {
      if (path === "/sendEmailOtp") {
        const ip = request.headers.get("CF-Connecting-IP");
        const issued = await codes.update({ email, ip, uid });
        if (!issued) return error(429, "RESOURCE_EXHAUSTED");
        await post("https://api.resend.com/emails", {
          from: env.RESEND_FROM, to: [email], subject: "Your Med Z verification code",
          text: "Your Med Z code is " + issued.code + ". It expires in 5 minutes. Never share this code. If you didn't request it, ignore this email."
        }, { Authorization: "Bearer " + env.RESEND_API_KEY, "Idempotency-Key": issued.challenge });
        return reply({ result: issued.challenge });
      }
      const { challenge, code } = body.data;
      if (typeof challenge !== "string" || challenge.length !== 36 ||
          typeof code !== "string" || !/^[0-9]{6}$/.test(code)) return error(400, "INVALID_ARGUMENT");
      const accepted = await codes.update({ email, uid, challenge, code });
      if (!accepted) return error(403, "PERMISSION_DENIED");
      return reply({ result: await emailLink(email, env.FIREBASE_SERVICE_ACCOUNT) });
    } catch {
      return error(503, "UNAVAILABLE");
    }
  }
};
