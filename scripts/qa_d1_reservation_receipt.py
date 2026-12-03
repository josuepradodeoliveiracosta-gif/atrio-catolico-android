"""Verify a signed D1 reservation; this is not a signing grant."""
import hashlib
import json
import re

from scripts.qa_presign_guard import Deny, require, unique_object, verify_signature

FIELDS = {"round", "run_id", "workflow_sha", "source_sha", "source_tree",
          "marker_sha", "authorization_sha256"}


def check_trust(key, pin, supervisor_key, ledger_id):
    require(type(ledger_id) is str and re.fullmatch(
        r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", ledger_id), "LEDGER_CONFIG")
    # Normalize PEM line breaks for the equality check; each pin separately
    # authenticates the deployment-configured key.
    def material(pem):
        return b"".join(line.strip() for line in pem.splitlines() if b"-----" not in line)

    require(type(key) is bytes and type(supervisor_key) is bytes
            and material(key) != material(supervisor_key), "LEDGER_KEY_NOT_SEPARATE")
    require(type(pin) is str and hashlib.sha256(key).hexdigest() == pin, "UNTRUSTED_KEY")


def check_receipt(payload, signature, key, *, pin, supervisor_key, ledger_id,
                  reservation, now):
    check_trust(key, pin, supervisor_key, ledger_id)
    require(type(reservation) is dict and set(reservation) == FIELDS, "LEDGER_CONTEXT")
    verify_signature(payload, signature, key, pin)
    try:
        receipt = json.loads(payload, object_pairs_hook=unique_object)
    except (UnicodeError, json.JSONDecodeError):
        raise Deny("LEDGER_FORMAT") from None
    expected = dict(reservation, ledger_id=ledger_id, kind="qa-d1-reserved-v1")
    require(type(receipt) is dict and set(receipt) == set(expected) | {"reserved_at", "expires_at"},
            "LEDGER_FORMAT")
    require(all(type(receipt[k]) is type(v) and receipt[k] == v for k, v in expected.items()),
            "LEDGER_MISMATCH")
    start, end = receipt["reserved_at"], receipt["expires_at"]
    require(all(type(value) is int for value in (now, start, end)) and
            start <= now < end and end-start <= 1800, "LEDGER_EXPIRED")

    return receipt
