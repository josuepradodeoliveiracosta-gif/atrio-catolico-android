"""Read-only preflight for the dormant, single-entry QA signing candidate."""
import base64
import binascii
import hashlib
import http.client
import json
import os
import re
import time
from pathlib import Path

from scripts.qa_d1_reservation_receipt import check_receipt, check_trust
from scripts.qa_presign_guard import Deny, OP_PREFIX, REPO, require_proof

from scripts.qa_rules_snapshot import CREATION_RULESET, IMMUTABLE_RULESET, snapshot_digest

ENTRY = f"{REPO}/.github/workflows/qa-emissao-qa-autorizada.yml@refs/heads/main"
OWNER = REPO.split("/")[0]


def reject(reason):
    raise Deny(reason)


def sha(value):
    if not isinstance(value, str) or not re.fullmatch(r"[0-9a-f]{40}", value):
        reject("BAD_SHA")
    return value


def number(value):
    if not isinstance(value, str) or not re.fullmatch(r"[1-9][0-9]{0,19}", value):
        reject("BAD_ID")
    return int(value)


def decode(value):
    if not isinstance(value, str) or not 0 < len(value) <= 6000:
        reject("MISSING_SIGNED_INPUT")
    return base64.b64decode(value, validate=True)


def load_public_evidence(path, token):
    """One direct authenticated GET. No retry, redirect, write or alternate host."""
    conn = http.client.HTTPSConnection("api.github.com", timeout=8)
    try:
        conn.request("GET", "/repos/" + REPO + path, headers={
            "Authorization": "Bearer " + token, "Accept": "application/vnd.github+json",
            "User-Agent": "atrio-qa-presign-readonly", "Cache-Control": "no-cache",
        })
        response = conn.getresponse()
        if response.status != 200:
            reject("EVIDENCE_HTTP_" + str(response.status))
        raw = response.read(1048577)
        if len(raw) > 1048576:
            reject("EVIDENCE_SIZE")
        data = json.loads(raw)
        if not isinstance(data, dict):
            reject("EVIDENCE_FORMAT")
        return data
    finally:
        conn.close()


def verified_authorization(env, getter=load_public_evidence, clock=time.time):
    required = {
        "GITHUB_REPOSITORY": REPO, "GITHUB_REF": "refs/heads/main",
        "REF_PROTECTED": "true", "GITHUB_EVENT_NAME": "workflow_dispatch",
        "GITHUB_RUN_ATTEMPT": "1", "GITHUB_ACTOR": OWNER,
        "GITHUB_WORKFLOW_REF": ENTRY,
    }
    if any(env.get(key) != value for key, value in required.items()):
        reject("UNTRUSTED_ENTRY")
    route_sha, source_sha = sha(env.get("GITHUB_SHA")), sha(env.get("SOURCE_SHA"))
    rid = number(env.get("GITHUB_RUN_ID"))
    wid = number(env.get("OP_WORKFLOW_ID"))
    rulesid = number(env.get("OP_RULESET_ID"))
    if rulesid != IMMUTABLE_RULESET:
        reject("WRONG_IMMUTABLE_RULESET")
    round_id = number(env.get("QA_ROUND"))
    if not 60 <= round_id <= 2147483647:
        reject("BLOCKED_ROUND")
    token = env.get("GH_TOKEN")
    if not token:
        reject("MISSING_READ_IDENTITY")
    fingerprint = env.get("SUPERVISOR_KEY_PIN", "")
    if not re.fullmatch(r"[0-9a-f]{64}", fingerprint):
        reject("MISSING_TRUST_ANCHOR")
    payload = decode(env.get("PERMIT"))
    signature = decode(env.get("PERMIT_SIG"))
    key = decode(env.get("SUPERVISOR_KEY"))

    run = getter(f"/actions/runs/{rid}", token)
    if run.get("path") != ".github/workflows/qa-emissao-qa-autorizada.yml" or \
       run.get("actor", {}).get("login") != OWNER or \
       run.get("head_repository", {}).get("full_name") != REPO:
        reject("RUN_ENTRY_MISMATCH")
    candidate = getter(f"/git/commits/{source_sha}", token)
    if candidate.get("sha") != source_sha:
        reject("CANDIDATE_MISMATCH")
    tree = sha(candidate.get("tree", {}).get("sha"))
    creation = getter(f"/rulesets/{CREATION_RULESET}", token)
    ruleset = getter(f"/rulesets/{rulesid}", token)
    rules_digest = snapshot_digest(creation, ruleset, owner_read=False, now=int(clock()))
    tag_name = OP_PREFIX + str(round_id)
    marker = getter(f"/git/ref/tags/{tag_name}", token)
    tag_sha = sha(marker.get("object", {}).get("sha"))
    tag = getter(f"/git/tags/{tag_sha}", token)
    if tag.get("sha") != tag_sha or tag.get("tag") != tag_name or \
       tag.get("object") != {"sha": route_sha, "type": "commit",
                             "url": f"https://api.github.com/repos/{REPO}/git/commits/{route_sha}"}:
        reject("TAG_TARGET_MISMATCH")
    checkpoint = {"round": round_id, "run_id": rid, "workflow_id": wid,
                  "route_sha": route_sha, "source_sha": source_sha, "source_tree": tree}
    canonical = json.dumps(checkpoint, sort_keys=True, separators=(",", ":"))
    if tag.get("message") != canonical:
        reject("TAG_RUN_MISMATCH")
    expected = dict(checkpoint, repo=REPO, attempt=1, ruleset_id=rulesid, marker_sha=tag_sha,
                    scope="qa-sign", environment="qa-emissao-assinatura-v2")
    require_proof(payload, signature, key, pinned_sha256=fingerprint, expected=expected,
                  ruleset=ruleset, marker=marker, run=run, now=int(clock()),
                  attested_rules_digest=rules_digest)
    digest = hashlib.sha256(payload).hexdigest()
    reservation = {"round": round_id, "run_id": str(rid), "workflow_sha": route_sha,
                   "source_sha": source_sha, "source_tree": tree, "marker_sha": tag_sha,
                   "authorization_sha256": digest}
    ledger_key = decode(env.get("D1_RECEIPT_KEY"))
    ledger_pin = env.get("D1_RECEIPT_KEY_PIN", "")
    ledger_id = env.get("D1_LEDGER_ID")
    check_trust(ledger_key, ledger_pin, key, ledger_id)
    return {"reservation": reservation, "ledger_key": ledger_key, "ledger_pin": ledger_pin,
            "supervisor_key": key, "ledger_id": ledger_id, "expires": json.loads(payload)["expires"]}


def verified_context(env, getter=load_public_evidence, clock=time.time):
    context = verified_authorization(env, getter, clock)
    receipt = check_receipt(decode(env.get("D1_RECEIPT")), decode(env.get("D1_RECEIPT_SIG")),
                            context["ledger_key"], pin=context["ledger_pin"],
                            supervisor_key=context.pop("supervisor_key"),
                            ledger_id=context["ledger_id"], reservation=context["reservation"],
                            now=int(clock()))
    context["expires"] = min(context["expires"], receipt["expires_at"])
    return context


def preflight(env, getter=load_public_evidence, clock=time.time):
    # Diagnostic hash for historical callers. This is never a signing grant.
    return verified_context(env, getter, clock)["reservation"]["authorization_sha256"]


def main():
    try:
        digest = preflight(os.environ)
        with Path(os.environ["GITHUB_OUTPUT"]).open("a", encoding="ascii") as output:
            output.write("checkpoint=" + digest + "\n")
    except (Deny, KeyError, OSError, ValueError, binascii.Error, http.client.HTTPException,
            AttributeError, TypeError) as error:
        print("PRE_SIGN_BLOCKED:", str(error) if isinstance(error, Deny) else "EVIDENCE_UNAVAILABLE")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
