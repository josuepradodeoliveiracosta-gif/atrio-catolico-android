// Isolated test driver: SQLite in memory, no network, no APK, no real credentials.
import assert from "node:assert/strict";
import {createHash, generateKeyPairSync, sign, verify} from "node:crypto";
import {appendFileSync, readFileSync} from "node:fs";
import {DatabaseSync} from "node:sqlite";
import {claimSigning, LedgerBlocked, reserve} from "./ledger.mjs";

const artifact = Buffer.from("Atrio QA: arquivo ficticio para ensaio de uso unico\n", "utf8");
const hash = bytes => createHash("sha256").update(bytes).digest("hex");
const expectedHash = hash(artifact);
const schema = readFileSync(new URL("./schema.sql", import.meta.url), "utf8");
const runId = process.env.GITHUB_RUN_ID ?? "171";
const now = Math.floor(Date.now()/1000);
const base = {
  ledger_id:"12345678-1234-1234-1234-123456789abc", round:2012120302, run_id:runId,
  workflow_sha:"a".repeat(40), source_sha:"b".repeat(40), source_tree:"c".repeat(40),
  marker_sha:"d".repeat(40), authorization_sha256:"e".repeat(64), valid_from:now-5,
  expires_at:now+300,
};

function local() {
  const sql = new DatabaseSync(":memory:");
  sql.exec("PRAGMA foreign_keys = ON");
  sql.exec(schema);
  let writes = 0;
  let lose = false;
  const d1 = {
    prepare(query) { return {bind(...params) { return {run() {
      writes++;
      const result=sql.prepare(query).run(...params);
      if (lose) throw new Error("response lost after commit");
      return {success:true,meta:{changes:Number(result.changes)}};
    }}; }}; },
  };
  return {d1,sql,writes:()=>writes,lose:()=>{lose=true;}};
}
const remaining = sql => sql.prepare("SELECT COUNT(*) AS total FROM qa_signing_claims").get().total;

// The signing key for this fixture is new for each invocation. This signed
// acknowledgment models the ledger's pinned signer, not the app's signing key.
const keys=generateKeyPairSync("ed25519");
const issuerPin=hash(keys.publicKey.export({type:"spki",format:"der"}));
function confirm(envelope, signature, proposed, payload) {
  if (hash(keys.publicKey.export({type:"spki",format:"der"}))!==issuerPin ||
      !verify(null,envelope,keys.publicKey,signature)) throw new Error("BAD_CLAIM_SIGNATURE");
  const data=JSON.parse(envelope.toString("utf8"));
  const expected={kind:"qa-d1-signing-claimed-v1",ledger_id:proposed.ledger_id,round:proposed.round,
    run_id:proposed.run_id,workflow_sha:proposed.workflow_sha,source_sha:proposed.source_sha,
    source_tree:proposed.source_tree,marker_sha:proposed.marker_sha,authorization_sha256:proposed.authorization_sha256,
    unsigned_apk_sha256:hash(payload)};
  assert.deepEqual(Object.keys(data).sort(), Object.keys({...expected,claimed_at:0}).sort());
  for(const [name,value] of Object.entries(expected)) assert.equal(data[name],value);
  assert.ok(Number.isInteger(data.claimed_at)&&data.claimed_at>=proposed.valid_from&&data.claimed_at<proposed.expires_at);
}

if (process.argv[2]!=="fixture-only") throw new Error("INACTIVE_OUTSIDE_FIXTURE");
const choices={...base,mode:"claim",unsigned_apk_sha256:expectedHash};
const missing=local();
try {
  await assert.rejects(()=>claimSigning(missing.d1,choices),LedgerBlocked);
  assert.equal(remaining(missing.sql),0);
} finally { missing.sql.close(); }

const uncertain=local();
try {
  await reserve(uncertain.d1,{...base,mode:"reserve"});
  uncertain.lose();
  const before=uncertain.writes();
  await assert.rejects(()=>claimSigning(uncertain.d1,choices),LedgerBlocked);
  assert.equal(uncertain.writes(),before+1);
  assert.equal(remaining(uncertain.sql),1); // Stored is not authorization.
  await assert.rejects(()=>claimSigning(uncertain.d1,choices),LedgerBlocked);
} finally { uncertain.sql.close(); }

const valid=local();
try {
  const reserved=await reserve(valid.d1,{...base,mode:"reserve"});
  assert.equal(reserved.marker_sha,choices.marker_sha);
  const grant=await claimSigning(valid.d1,choices);
  const envelope=Buffer.from(JSON.stringify(grant),"utf8");
  const signed=sign(null,envelope,keys.privateKey);
  confirm(envelope,signed,choices,artifact);
  assert.throws(()=>confirm(envelope,signed,choices,Buffer.from("alterado")));
  const forged=Buffer.from(signed);forged[0]^=1;
  assert.throws(()=>confirm(envelope,forged,choices,artifact));
  await assert.rejects(()=>claimSigning(valid.d1,choices),LedgerBlocked);
  assert.equal(remaining(valid.sql),1);
  const output=process.env.GITHUB_OUTPUT;
  if (!output) throw new Error("FIXTURE_OUTPUT_UNAVAILABLE");
  appendFileSync(output,"approved=true\nwithout_reservation=false\nartifact_sha="+expectedHash+"\n");
  console.log("FIXTURE_CLAIM_CONFIRMED: exact hash; missing, replay and lost response denied");
} finally { valid.sql.close(); }
