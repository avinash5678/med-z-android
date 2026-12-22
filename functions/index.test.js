import test from "node:test";
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { issue, consume, validEmail } from "./otp.js";

const email = "user@example.org";
const key = randomUUID();
const now = Date.now();
const send = (rows, at = now) => issue(rows, email, "127.0.0.1", null, key, at);
const verify = (rows, otp, at = now) => consume(rows, email, null, otp.challenge, otp.code, key, at);

test("validates email and keeps codes and contact details out of storage", () => {
  assert.ok(validEmail(email));
  for (const bad of [null, "bad", "a@b", "a@b.c,foo@b.c", "a\nb@x.com"]) assert.ok(!validEmail(bad));
  const rows = [];
  const otp = send(rows);
  assert.match(otp.code, /^\d{6}$/);
  assert.equal(rows[0].code, undefined);
  assert.ok(!JSON.stringify(rows).includes(email));
});

test("resend invalidates prior code, live code can only be used once", () => {
  const rows = [];
  const first = send(rows);
  assert.equal(send(rows, now + 59999), null);
  const second = send(rows, now + 60000);
  assert.ok(!verify(rows, first, now + 60001));
  assert.ok(verify(rows, second, now + 60001));
  assert.ok(!verify(rows, second, now + 60002));
});

test("codes are bound to email and session, expire and lock after five failures", () => {
  const rows = [];
  const otp = send(rows);
  assert.ok(!consume(rows, "other@example.org", null, otp.challenge, otp.code, key, now));
  assert.ok(!consume(rows, email, "different", otp.challenge, otp.code, key, now));
  for (let i = 0; i < 3; i++) assert.ok(!verify(rows, { ...otp, code: "wrong" }));
  assert.ok(!verify(rows, otp));
  const fresh = [];
  assert.ok(!verify(fresh, send(fresh), now + 300000));
});

test("limits per recipient, IP and global daily volume", () => {
  const rows = [];
  for (let i = 0; i < 5; i++) assert.ok(send(rows, now + i * 60000));
  assert.equal(send(rows, now + 300000), null);
  for (let i = 5; i < 30; i++) assert.ok(issue(rows, i + email, "127.0.0.1", null, key, now));
  assert.equal(issue(rows, "other" + email, "127.0.0.1", null, key, now), null);
  for (let i = 30; i < 95; i++) assert.ok(issue(rows, i + email, String(i), null, key, now));
  assert.equal(issue(rows, "last" + email, "another", null, key, now), null);
});
