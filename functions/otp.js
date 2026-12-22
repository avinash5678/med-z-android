import { createHmac, randomInt, randomUUID, timingSafeEqual } from "node:crypto";

export const day = 86400000;
const minute = 60000;

export function validEmail(email) {
  return typeof email === "string" && email.length <= 254 &&
    /^[^\s@,;<>\x00-\x1f]+@[^\s@,;<>\x00-\x1f]+\.[^\s@,;<>\x00-\x1f]+$/.test(email);
}

export function issue(history, address, ip, uid, key, now) {
  const digest = (...values) => createHmac("sha256", key).update(JSON.stringify(values)).digest("hex");
  const recipient = digest("email", address);
  const source = digest("ip", ip);
  const recent = history.filter(entry => entry.time > now - 60 * minute);
  const same = recent.filter(entry => entry.recipient === recipient);
  if (history.length >= 95 || same.length >= 5 || same.at(-1)?.time > now - minute ||
      recent.filter(entry => entry.source === source).length >= 30) return null;
  for (const old of same) old.attempts = 0;
  const challenge = randomUUID();
  const code = String(randomInt(1000000)).padStart(6, "0");
  const proof = digest(address, uid, challenge, code);
  history.push({ time: now, recipient, source, challenge, attempts: 5, proof });
  return { challenge, code };
}

export function consume(history, address, uid, challenge, code, key, now) {
  const record = history.find(entry => entry.challenge === challenge);
  if (!record || record.time + 5 * minute <= now || record.attempts <= 0) return false;
  const proof = createHmac("sha256", key).update(JSON.stringify([address, uid, challenge, code])).digest();
  const valid = timingSafeEqual(Buffer.from(record.proof, "hex"), proof);
  record.attempts = valid ? 0 : record.attempts - 1;
  return valid;
}
