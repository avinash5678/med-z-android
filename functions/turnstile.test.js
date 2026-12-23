import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { checkProof } from "./turnstile.js";

// Only replace the Cloudflare base class. Run the real fetch handler and Codes methods.
const hooks = registerHooks({
  resolve(specifier, context, next) {
    if (specifier === "cloudflare:workers") return {
      shortCircuit: true,
      url: "data:text/javascript,export class DurableObject { constructor(ctx,env){this.ctx=ctx;this.env=env} }"
    };
    return next(specifier, context);
  }
});
const { default: worker, Codes } = await import("./index.js");
hooks.deregister();

const origin = "https://auth.med-z.store";
const ip = "192.0.2.6";
const email = "test@example.org";
const headers = { "CF-Connecting-IP": ip };
const fresh = () => ({ success: true, action: "otp_send", hostname: "auth.med-z.store", challenge_ts: new Date().toISOString() });
function fixture() {
  const env = {
    TURNSTILE_SITE_KEY: "public-widget", TURNSTILE_SECRET_KEY: "private-fixture",
    RESEND_API_KEY: "mock", EMAIL_OTP_SECRET: "mock", FIREBASE_SERVICE_ACCOUNT: "mock",
    OTP_REQUESTS: { limit: async ({ key }) => ({ success: key === ip }) }
  };
  const storage = new Map();
  storage.put = storage.set;
  storage.setAlarm = () => {};
  const codes = new Codes({ storage, blockConcurrencyWhile: f => f() }, env);
  env.CODES = { getByName: () => codes };
  const post = (data, path = "/sendEmailOtp", extra = {}) => {
    const body = JSON.stringify({ data: { email, ...data } });
    return worker.fetch(new Request(origin + path, { method: "POST", body,
      headers: { ...headers, "Content-Length": String(Buffer.byteLength(body)), ...extra } }), env);
  };
  return { env, storage, post };
}

test("hosted page accepts only fixed actions and never embeds a secret", async () => {
  const { env } = fixture();
  const page = (action, base = origin) => worker.fetch(new Request(base + "/challenge?action=" + action), env);
  for (const action of ["otp_send", "otp_verify"]) {
    const res = await page(action);
    assert.equal(res.status, 200);
    assert.match(res.headers.get("Content-Security-Policy"), /frame-ancestors 'none'/);
    const html = await res.text();
    assert.ok(html.includes('data-action="' + action + '"'));
    assert.ok(html.includes(env.TURNSTILE_SITE_KEY));
    assert.ok(!html.includes(env.TURNSTILE_SECRET_KEY));
  }
  assert.equal((await page("unknown")).status, 404);
  assert.equal((await page("otp_send", "https://other.example")).status, 404);
  env.TURNSTILE_SITE_KEY = 'invalid"key';
  assert.equal((await page("otp_send")).status, 503);
});

test("only absent proof can use verified legacy App Check", async () => {
  const { env } = fixture();
  const h = new Headers({ ...headers, "X-Firebase-AppCheck": "fixture" });
  const check = (data, verify) => checkProof("/sendEmailOtp", data, h, env, verify, async () => Response.json({ success: false }));
  assert.equal(await check({}, () => { throw Error(); }), 401);
  assert.equal(await check({}, token => assert.equal(token, "fixture")), 200);
  for (const token of [null, "", 123, "x".repeat(2049), "invalid"]) {
    assert.equal(await check({ turnstile: token }, () => {}), 401);
  }
});

test("fail closed on missing proof, bad hostname, wrong action, stale timestamp, timeouts or invalid credentials", async t => {
  const { env, storage, post } = fixture();
  let result;
  const outbound = t.mock.method(globalThis, "fetch", async () => result());
  assert.equal((await post({})).status, 401);
  assert.equal((await post({ turnstile: "x".repeat(5000) })).status, 400);
  assert.equal(outbound.mock.callCount(), 0);
  for (const patch of [{ success: false }, { success: "true" }, { action: "otp_verify" },
    { hostname: "auth.med-z.store.example" }, { challenge_ts: null },
    { challenge_ts: new Date(Date.now() - 300001).toISOString() },
    { challenge_ts: new Date(Date.now() + 60000).toISOString() }]) {
    result = () => Response.json({ ...fresh(), ...patch });
    assert.equal((await post({ turnstile: "proof" })).status, 401);
  }
  for (result of [() => { throw Error(); }, () => new Response("bad"), () => new Response(null, { status: 503 })]) {
    assert.equal((await post({ turnstile: "proof" })).status, 503);
  }
  result = () => Response.json(fresh());
  assert.equal((await post({ turnstile: "proof" }, "/sendEmailOtp", { Authorization: "Bearer invalid" })).status, 401);
  delete env.TURNSTILE_SECRET_KEY;
  assert.equal((await post({ turnstile: "proof" })).status, 503);
  assert.equal(storage.size, 0);
});

test("edge throttle applies before Siteverify and fails closed when unavailable", async t => {
  const { env, post } = fixture();
  const outbound = t.mock.method(globalThis, "fetch", async () => { throw Error(); });
  env.OTP_REQUESTS.limit = async () => ({ success: false });
  for (const path of ["/sendEmailOtp", "/verifyEmailOtp"]) {
    assert.equal((await post({ turnstile: "test" }, path)).status, 429);
  }
  delete env.OTP_REQUESTS;
  assert.equal((await post({ turnstile: "test" })).status, 503);
  assert.equal(outbound.mock.callCount(), 0);
});

test("send uses Siteverify first, replay and rapid resend fail, verify needs a separate proof", async t => {
  const { post, storage, env } = fixture();
  const used = new Set();
  let deliveries = 0;
  let incorrect;
  t.mock.method(globalThis, "fetch", async (url, init) => {
    if (url === "https://api.resend.com/emails") {
      deliveries++;
      const sent = JSON.parse(init.body).text.match(/\b\d{6}\b/)[0];
      incorrect = sent === "123456" ? "654321" : "123456";
      return Response.json({ id: "mock" });
    }
    assert.equal(url, "https://challenges.cloudflare.com/turnstile/v0/siteverify");
    assert.equal(init.body.get("secret"), env.TURNSTILE_SECRET_KEY);
    assert.equal(init.body.get("remoteip"), ip);
    const token = init.body.get("response");
    if (used.has(token)) return Response.json({ success: false });
    used.add(token);
    return Response.json({ ...fresh(), action: token.startsWith("verify") ? "otp_verify" : "otp_send" });
  });
  const res = await post({ turnstile: "send" });
  assert.equal(res.status, 200);
  const { result: challenge } = await res.json();
  assert.equal((await post({ turnstile: "send" })).status, 401);
  assert.equal((await post({ turnstile: "resend" })).status, 429);
  assert.equal(deliveries, 1);
  const verify = turnstile => post({ challenge, code: incorrect, turnstile }, "/verifyEmailOtp");
  assert.equal((await verify("wrong-action")).status, 401);
  assert.equal(storage.get("history")[0].attempts, 5);
  assert.equal((await verify("verify-one")).status, 403);
  assert.equal((await verify("verify-one")).status, 401);
  assert.equal(storage.get("history")[0].attempts, 4);
});
