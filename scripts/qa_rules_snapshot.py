"""Bind the owner's read of protected tag rules to the current QA permit."""
import hashlib
import json
import re
from datetime import datetime, timezone

from scripts.qa_presign_guard import Deny, OP_PREFIX, REPO

OWNER_ID = 347622360
CREATION_RULESET = 28674462
IMMUTABLE_RULESET = 28674516
ATTESTATION_FIELD = "rules_snapshot_sha256"
PERMIT_SECONDS = 300
# Limit precision to what datetime preserves exactly. Unsupported revisions fail closed.
_REVISION = re.compile(
    r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}"
    r"(?:\.[0-9]{1,6})?(?:Z|[+-](?:[01][0-9]|2[0-3]):[0-5][0-9])\Z"
)
_OWNER_ONLY = [{"actor_id": OWNER_ID, "actor_type": "User", "bypass_mode": "always"}]


def rule_view(rule, rule_id, *, owner_read, now):
    """Validate public facts. Never treat a missing bypass list as a live empty list."""
    if rule_id not in (CREATION_RULESET, IMMUTABLE_RULESET):
        raise Deny("UNKNOWN_RULESET")
    code = "UNVERIFIED_CREATION_RULESET" if rule_id == CREATION_RULESET else "UNVERIFIED_RULESET"
    expected_types = ["creation"] if rule_id == CREATION_RULESET else ["deletion", "update"]
    expected_actors = _OWNER_ONLY if rule_id == CREATION_RULESET else []
    if not isinstance(rule, dict):
        raise Deny(code)
    expected = {"id": rule_id, "source_type": "Repository", "source": REPO,
                "target": "tag", "enforcement": "active",
                "conditions": {"ref_name": {"include": ["refs/tags/" + OP_PREFIX + "*"],
                                            "exclude": []}}}
    if any(rule.get(k) != v for k, v in expected.items()):
        raise Deny(code)
    rules = rule.get("rules")
    if (not isinstance(rules, list) or len(rules) != len(expected_types)
            or not all(isinstance(r, dict) and set(r) == {"type"} and
                       isinstance(r["type"], str) for r in rules)
            or sorted(r["type"] for r in rules) != expected_types):
        raise Deny(code)
    if (owner_read or "bypass_actors" in rule) and rule.get("bypass_actors") != expected_actors:
        raise Deny(code)
    timestamp = rule.get("updated_at")
    try:
        if type(timestamp) is not str or not _REVISION.fullmatch(timestamp):
            raise ValueError
        update = datetime.fromisoformat(timestamp.replace("Z", "+00:00")).astimezone(timezone.utc)
        if update.utcoffset() is None or not 0 < update.timestamp() <= now:
            raise ValueError
        # Do not attest while the last revision's clock tick may still be in progress.
        if owner_read and now - update.timestamp() < 3:
            raise Deny("RULESET_NOT_SETTLED")
    except (AttributeError, TypeError, ValueError, OverflowError, OSError) as exc:
        if isinstance(exc, Deny):
            raise
        raise Deny("INVALID_RULESET_REVISION") from None
    # Expected actors are a policy constant, not an assertion from the runner.
    # The same digest is useful only when signed by the pinned owner key after
    # an owner_read validated the actual actors. Visible conflicts always fail.
    return dict(expected, rules=expected_types, bypass_actors=expected_actors,
                updated_at=update.isoformat(timespec="microseconds"))


def snapshot_digest(creation, immutable, *, owner_read, now):
    policy = {str(i): rule_view(r, i, owner_read=owner_read, now=now)
              for i, r in ((CREATION_RULESET, creation), (IMMUTABLE_RULESET, immutable))}
    payload = json.dumps(policy, sort_keys=True, separators=(",", ":")).encode("ascii")
    return hashlib.sha256(b"atrio-qa-rules-v2\x00" + payload).hexdigest()
