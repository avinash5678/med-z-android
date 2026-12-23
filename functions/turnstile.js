const host = "auth.med-z.store";
const actions = new Map([["/sendEmailOtp", "otp_send"], ["/verifyEmailOtp", "otp_verify"]]);

function configured(env) {
  return /^[A-Za-z0-9_-]{10,100}$/.test(env.TURNSTILE_SITE_KEY ?? "") &&
    !!env.TURNSTILE_SECRET_KEY;
}

export function challengePage(url, env) {
  const action = url.searchParams.get("action");
  if (url.origin !== "https://" + host || ![...actions.values()].includes(action)) {
    return new Response(null, { status: 404 });
  }
  if (!configured(env)) return new Response(null, { status: 503 });
  return new Response(`<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Med Z verification</title>
<script src="https://challenges.cloudflare.com/turnstile/v0/api.js" async defer></script>
</head><body><div class="cf-turnstile" data-sitekey="${env.TURNSTILE_SITE_KEY}"
 data-size="compact" data-action="${action}"></div></body></html>`, {
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Content-Security-Policy": "default-src 'none'; script-src https://challenges.cloudflare.com; frame-src https://challenges.cloudflare.com; connect-src https://challenges.cloudflare.com; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
    }
  });
}

export async function checkProof(path, data, headers, env, verifyAppCheck, siteFetch = fetch) {
  const action = actions.get(path);
  const ip = headers.get("CF-Connecting-IP");
  if (!ip || !action) return 401;
  const limit = await env.OTP_REQUESTS.limit({ key: ip });
  if (limit.success !== true) return 429;
  // Only older clients omit this field. Never retry a failed widget with another proof.
  if (!Object.hasOwn(data, "turnstile")) {
    const token = headers.get("X-Firebase-AppCheck");
    if (!token) return 401;
    try {
      await verifyAppCheck(token);
      return 200;
    } catch {
      return 401;
    }
  }
  if (!configured(env)) return 503;
  const token = data.turnstile;
  if (typeof token !== "string" || !token.trim() || token.length > 2048) return 401;
  const response = await siteFetch("https://challenges.cloudflare.com/turnstile/v0/siteverify", {
    method: "POST", redirect: "error", signal: AbortSignal.timeout(8000),
    body: new URLSearchParams({ secret: env.TURNSTILE_SECRET_KEY, response: token, remoteip: ip })
  });
  if (!response.ok) return 503;
  const proof = await response.json();
  const age = Date.now() - Date.parse(proof.challenge_ts);
  return proof.success === true && proof.hostname === host && proof.action === action &&
    age >= -5000 && age < 300000 ? 200 : 401;
}
