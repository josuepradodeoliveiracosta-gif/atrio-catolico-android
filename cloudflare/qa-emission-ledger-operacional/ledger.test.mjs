import test from "node:test";
import assert from "node:assert/strict";
import {reserve, claimSigning, LedgerBlocked} from "./ledger.mjs";

function policy(mode) {
  const t = Math.floor(Date.now()/1000);
  return {mode,round:60,run_id:"123",workflow_sha:"a".repeat(40),source_sha:"b".repeat(40),
    source_tree:"c".repeat(40),marker_sha:"d".repeat(40),authorization_sha256:"e".repeat(64),
    unsigned_apk_sha256:"f".repeat(64),ledger_id:"12345678-1234-1234-1234-123456789abc",
    valid_from:t-10,expires_at:t+60};
}

function adapter(response) {
  const seen = [];
  return {seen, db:{prepare(sql) { seen.push(sql); return {bind(...args) {
    seen.push(args); return {run() { return response(); }};
  }}; }}};
}

test("valid reserve returns proof of a committed single row", async () => {
  const {db,seen} = adapter(() => ({success:true,meta:{changes:1}}));
  const p = policy("reserve");
  const r = await reserve(db,p);
  assert.equal(r.kind,"qa-d1-reserved-v1");
  assert.equal(r.marker_sha,p.marker_sha);
  assert.equal(r.authorization_sha256,p.authorization_sha256);
  assert.ok(r.reserved_at >= p.valid_from && r.reserved_at < r.expires_at);
  assert.equal(seen.length,2);
});

test("sign claim binds hash to the original ledger reservation", async () => {
  const {db,seen} = adapter(() => ({success:true,meta:{changes:1}}));
  const p = policy("claim");
  const r = await claimSigning(db,p);
  assert.equal(r.kind,"qa-d1-signing-claimed-v1");
  assert.ok(seen[0].includes("FROM qa_reservations") && seen[0].includes("authorization_sha256=?"));
  assert.equal(seen[1][0],p.unsigned_apk_sha256);
  assert.ok(seen[1].includes(p.marker_sha));
});

test("closed, wrong-mode or expired policy never touches storage", async () => {
  const {db,seen} = adapter(() => { throw new Error("unexpected"); });
  await assert.rejects(() => reserve(db,{}), LedgerBlocked);
  await assert.rejects(() => reserve(db,policy("claim")), LedgerBlocked);
  await assert.rejects(() => claimSigning(db,{...policy("claim"),expires_at:1}), LedgerBlocked);
  await assert.rejects(() => claimSigning(db,{...policy("claim"),unsigned_apk_sha256:""}), LedgerBlocked);
  assert.equal(seen.length,0);
});

test("zero changes or ambiguous storage response never grants access or retries", async () => {
  for (const f of [() => ({success:true,meta:{changes:0}}),
                   () => ({success:false,meta:{changes:1}}),
                   () => { throw Error("response lost after submission"); }]) {
    const {db,seen} = adapter(f);
    await assert.rejects(() => claimSigning(db,policy("claim")), LedgerBlocked);
    assert.equal(seen.length,2);
  }
});
