// Storage adapter for a future authenticated Worker. No fetch handler or deployment.
const HEX40 = /^[0-9a-f]{40}$/;
const HEX64 = /^[0-9a-f]{64}$/;
const RUN = /^[1-9][0-9]{0,19}$/;
const UUID = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;

export class LedgerBlocked extends Error {}

function deny(code) { throw new LedgerBlocked(code); }
function safeInteger(n) { return typeof n === "number" && Number.isSafeInteger(n); }

function requirePolicy(p, now, mode) {
  if (!p || p.mode !== mode || !UUID.test(p.ledger_id ?? "") ||
      !safeInteger(p.round) || p.round < 60 || p.round > 2147483647 ||
      typeof p.run_id !== "string" || !RUN.test(p.run_id) ||
      ![p.workflow_sha, p.source_sha, p.source_tree, p.marker_sha].every(
        v => typeof v === "string" && HEX40.test(v)) ||
      typeof p.authorization_sha256 !== "string" || !HEX64.test(p.authorization_sha256) ||
      !safeInteger(p.valid_from) || !safeInteger(p.expires_at) ||
      p.valid_from > now || now >= p.expires_at || p.expires_at - p.valid_from > 1800)
    deny("POLICY_CLOSED");
}

const RESERVE = "INSERT INTO qa_reservations " +
  "(round,run_id,workflow_sha,source_sha,source_tree,marker_sha,authorization_sha256,reserved_at,expires_at) " +
  "VALUES (?,?,?,?,?,?,?,?,?)";

const CLAIM = "INSERT INTO qa_signing_claims (round,run_id,marker_sha,unsigned_apk_sha256,claimed_at) " +
  "SELECT round,run_id,marker_sha,?,? FROM qa_reservations " +
  "WHERE round=? AND run_id=? AND workflow_sha=? AND source_sha=? AND source_tree=? AND marker_sha=? " +
  "AND authorization_sha256=? AND reserved_at<=? AND expires_at>?";

async function exactlyOne(db, sql, bindings) {
  let result;
  try {
    // Neither retry a write nor reconstruct approval from a later SELECT.
    result = await db.prepare(sql).bind(...bindings).run();
  } catch {
    deny("WRITE_DENIED_OR_UNCERTAIN");
  }
  if (result?.success !== true || result?.meta?.changes !== 1)
    deny("NO_SINGLE_COMMITTED_ROW");
}

function project(p) {
  return {round:p.round,run_id:p.run_id,workflow_sha:p.workflow_sha,source_sha:p.source_sha,
          source_tree:p.source_tree,marker_sha:p.marker_sha,authorization_sha256:p.authorization_sha256};
}

// The trusted wrapper must authenticate the OIDC run, verified tag and approval.
// Policy and database binding must never be selected from HTTP request parameters.
export async function reserve(db, policy) {
  const now = Math.floor(Date.now()/1000);
  requirePolicy(policy, now, "reserve");
  const p = project(policy);
  await exactlyOne(db, RESERVE, [p.round,p.run_id,p.workflow_sha,p.source_sha,p.source_tree,
    p.marker_sha,p.authorization_sha256,now,policy.expires_at]);
  return {...p,ledger_id:policy.ledger_id,kind:"qa-d1-reserved-v1",reserved_at:now,
          expires_at:policy.expires_at};
}

// Caller must match the trusted artifact digest to the signing input before this call.
// Any rejected/uncertain call must leave the signing credential inaccessible.
export async function claimSigning(db, policy) {
  const now = Math.floor(Date.now()/1000);
  requirePolicy(policy, now, "claim");
  if (typeof policy.unsigned_apk_sha256 !== "string" ||
      !HEX64.test(policy.unsigned_apk_sha256)) deny("ARTIFACT_NOT_PINNED");
  const p = project(policy);
  await exactlyOne(db, CLAIM, [policy.unsigned_apk_sha256,now,p.round,p.run_id,p.workflow_sha,
    p.source_sha,p.source_tree,p.marker_sha,p.authorization_sha256,now,now]);
  return {...p,ledger_id:policy.ledger_id,kind:"qa-d1-signing-claimed-v1",
          unsigned_apk_sha256:policy.unsigned_apk_sha256,claimed_at:now};
}
