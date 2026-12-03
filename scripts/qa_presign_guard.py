"""Inactive pre-sign gate for QA. No imports from an active signing route.

Callers must independently pin the supervisor public-key digest, protected route,
and operational ruleset. GitHub evidence must come from direct API reads, not
from workflow inputs or an artifact. This module performs no network or writes.
"""
import hashlib
import json
import os
import re
import subprocess
import tempfile
from pathlib import Path

REPO = "josuepradodeoliveiracosta-gif/atrio-catolico-android"
WORKFLOW_FIELDS = (
    "run_id", "workflow_id", "route_sha", "source_sha", "source_tree", "round"
)
HEX40 = re.compile(r"[0-9a-f]{40}\Z")
OP_PREFIX = "atrio-qa-consumed-"
FIX_PREFIX = "qa-ledger-fixture-"


class Deny(ValueError):
    """No approval is issued if any required proof is unavailable."""


def require(ok, code):
    if not ok:
        raise Deny(code)


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "DUPLICATE_KEY")
        result[key] = value
    return result


def verify_signature(payload, signature, public_key, pinned_sha256):
    require(type(payload) is bytes and 0 < len(payload) <= 4096
            and type(signature) is bytes and len(signature) == 64
            and type(public_key) is bytes and 0 < len(public_key) <= 512,
            "SIGNATURE_INPUT")
    require(hashlib.sha256(public_key).hexdigest() == pinned_sha256, "UNTRUSTED_KEY")
    try:
        with tempfile.TemporaryDirectory() as area:
            paths = [Path(area, name) for name in ("permit.json", "permit.sig", "public.pem")]
            for path, data in zip(paths, (payload, signature, public_key)):
                path.write_bytes(data)
            message, signed, key = map(str, paths)
            result = subprocess.run(
                ["openssl", "pkeyutl", "-verify", "-rawin", "-pubin", "-inkey", key,
                 "-in", message, "-sigfile", signed],
                stdin=subprocess.DEVNULL, capture_output=True, timeout=5, check=False,
                env={"PATH": os.defpath, "LC_ALL": "C"},
            )
    except (OSError, subprocess.TimeoutExpired):
        raise Deny("SIGNATURE_UNAVAILABLE") from None
    require(result.returncode == 0, "BAD_SIGNATURE")


def require_proof(payload, signature, public_key, *, pinned_sha256, expected,
                  ruleset, marker, run, now, fixture=False, attested_rules_digest=None):
    """Require signed same-run approval + matching protected GitHub marker.

    No caller may turn an exception into approval. A future production caller
    must execute this check before obtaining *any* signing credentials and must
    supply its own trusted-job context. The fixture flag has no live caller.
    """
    verify_signature(payload, signature, public_key, pinned_sha256)
    try:
        permit = json.loads(payload, object_pairs_hook=unique_object)
    except (UnicodeError, json.JSONDecodeError):
        raise Deny("BAD_PERMIT") from None
    require(type(permit) is dict and type(expected) is dict, "BAD_PERMIT")
    fields = set(WORKFLOW_FIELDS) | {"repo", "attempt", "ruleset_id", "marker_sha",
                                      "scope", "environment", "expires", "issued"}
    if attested_rules_digest is not None:
        require(not fixture and re.fullmatch(r"[0-9a-f]{64}", attested_rules_digest),
                "INVALID_RULESET_ATTESTATION")
        fields.add("rules_snapshot_sha256")
        expected = dict(expected, rules_snapshot_sha256=attested_rules_digest)
        require(type(permit.get("issued")) is int and type(permit.get("expires")) is int
                and 0 < permit["expires"] - permit["issued"] <= 300, "RULESET_ATTESTATION_WINDOW")
    require(set(permit) == fields and set(expected) == fields - {"expires", "issued"},
            "BAD_FIELDS")
    require(all(type(permit[k]) is type(v) and permit[k] == v
                for k, v in expected.items()), "WRONG_AUTHORIZATION")
    require(permit["repo"] == REPO and type(permit["attempt"]) is int
            and permit["attempt"] == 1, "WRONG_CONTEXT")
    require(all(type(permit[k]) is int and permit[k] > 0
                for k in ("run_id", "workflow_id", "ruleset_id", "round")), "BAD_ID")
    require(all(type(permit[k]) is str and HEX40.fullmatch(permit[k])
                for k in ("route_sha", "source_sha", "source_tree", "marker_sha")),
            "BAD_HASH")
    require(all(type(v) is int for v in (now, permit["issued"], permit["expires"]))
            and permit["issued"] <= now < permit["expires"]
            and 0 < permit["expires"] - permit["issued"] <= 1800, "EXPIRED")

    prefix = FIX_PREFIX if fixture else OP_PREFIX
    tag = "qa-ledger-fixture-once-01" if fixture else prefix + str(permit["round"])
    require((permit["scope"], permit["environment"]) == (
        ("fixture", "no-key") if fixture else ("qa-sign", "qa-emissao-assinatura-v2")
    ) and (fixture or permit["round"] >= 60), "WRONG_SCOPE")

    require(type(ruleset) is dict and ruleset.get("id") == permit["ruleset_id"]
            and ruleset.get("source") == REPO and ruleset.get("source_type") == "Repository"
            and ruleset.get("target") == "tag" and ruleset.get("enforcement") == "active"
            and (ruleset.get("bypass_actors") == [] or
                 (attested_rules_digest is not None and "bypass_actors" not in ruleset))
            and ruleset.get("conditions") == {
                "ref_name": {"include": ["refs/tags/" + prefix + "*"], "exclude": []}
            } and type(ruleset.get("rules")) is list
            and all(type(r) is dict for r in ruleset["rules"])
            and {"update", "deletion"} <= {r.get("type") for r in ruleset["rules"]},
            "UNVERIFIED_RULESET")
    require(type(run) is dict and all(type(run.get(k)) is type(v) and run[k] == v
            for k, v in {"id": permit["run_id"], "workflow_id": permit["workflow_id"],
                         "head_sha": permit["route_sha"], "run_attempt": 1,
                         "head_branch": "test/qa-presign-fail-closed" if fixture else "main",
                         "event": "pull_request" if fixture else "workflow_dispatch"}.items()),
            "WRONG_RUN")
    # Operational proposal uses an annotated marker whose exact object ID was
    # signed by the supervisor. The existing lab marker is a lightweight tag.
    require(type(marker) is dict and marker.get("ref") == "refs/tags/" + tag
            and type(marker.get("object")) is dict
            and marker["object"].get("type") == ("commit" if fixture else "tag")
            and marker["object"].get("sha") == permit["marker_sha"], "WRONG_MARKER")
    return True
