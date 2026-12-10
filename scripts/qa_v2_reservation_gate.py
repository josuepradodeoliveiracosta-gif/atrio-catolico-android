"""Dormant GitHub Actions client for the one-use QA reservation receipt."""
import http.client
import json
import os
import re
import time
from pathlib import Path

from scripts.qa_actions_oidc import reservation_identity
from scripts.qa_d1_reservation_receipt import check_receipt
from scripts.qa_presign_guard import Deny, require, unique_object
from scripts.qa_single_sign_preflight import decode, verified_authorization
from scripts.qa_v2_signing_gate import HOST, JWT, HEX64

ROUTE = "/v2/reserve"

# Fixed classifications only. Do not emit request URLs, bodies, tokens or
# arbitrary exception text into Actions logs.
_REMOTE_DENIALS = {
    400: "RESERVATION_REMOTE_BAD_REQUEST",
    401: "RESERVATION_REMOTE_UNAUTHORIZED",
    403: "RESERVATION_REMOTE_FORBIDDEN",
    404: "RESERVATION_REMOTE_NOT_FOUND",
    429: "RESERVATION_REMOTE_RATE_LIMITED",
    503: "RESERVATION_REMOTE_UNAVAILABLE",
}
_SAFE_DIAGNOSTICS = frozenset(_REMOTE_DENIALS.values()) | frozenset({
    "OIDC_REQUEST_IDENTITY", "OIDC_REQUEST_ORIGIN", "OIDC_REQUEST_AUDIENCE",
    "OIDC_REQUEST_DENIED", "OIDC_REQUEST_SIZE", "OIDC_REPLY_INVALID",
    "OIDC_REQUEST_UNAVAILABLE", "RESERVATION_IDENTITY_MISSING",
    "RESERVATION_APPROVAL_MISSING", "RESERVATION_NOT_CREATED",
    "RESERVATION_RESPONSE_SIZE", "RESERVATION_RESPONSE_UNCERTAIN",
    "RESERVATION_RESPONSE_FORMAT", "RESERVATION_CLOSED", "RESERVATION_EXPIRED",
    "RESERVATION_WINDOW_TOO_SHORT", "SIGNER_READINESS_EXPIRED",
    "RESERVATION_OUTPUT", "BAD_SIGNATURE", "UNTRUSTED_ENTRY",
    "RUN_ENTRY_MISMATCH", "CANDIDATE_MISMATCH", "TAG_TARGET_MISMATCH",
    "TAG_RUN_MISMATCH", "UNVERIFIED_CREATION_RULESET", "UNVERIFIED_RULESET",
})

def diagnostic_code(exc):
    if isinstance(exc, Deny) and len(exc.args) == 1:
        code = exc.args[0]
        if type(code) is str and code in _SAFE_DIAGNOSTICS:
            return code
    return "UNCLASSIFIED"


def post_reservation(token, approval_digest):
    require(type(token) is str and len(token) <= 12000 and JWT.fullmatch(token),
            "RESERVATION_IDENTITY_MISSING")
    require(type(approval_digest) is str and HEX64.fullmatch(approval_digest),
            "RESERVATION_APPROVAL_MISSING")
    client = http.client.HTTPSConnection(HOST, timeout=10)
    try:
        client.request("POST", ROUTE, body=json.dumps({"authorization_sha256": approval_digest},
                                                      separators=(",", ":")), headers={
            "Authorization": "Bearer " + token, "Content-Type": "application/json",
            "Accept": "application/json", "Cache-Control": "no-store",
        })
        response = client.getresponse()
        require(response.status == 201, _REMOTE_DENIALS.get(response.status, "RESERVATION_NOT_CREATED"))
        raw = response.read(8193)
        require(len(raw) <= 8192, "RESERVATION_RESPONSE_SIZE")
        return json.loads(raw, object_pairs_hook=unique_object)
    except Deny:
        raise
    except (OSError, http.client.HTTPException, ValueError):
        raise Deny("RESERVATION_RESPONSE_UNCERTAIN") from None
    finally:
        client.close()


def reserve_once(env, *, getter=None, post=post_reservation, clock=time.time, identity=reservation_identity):
    require(env.get("QA_RESERVATION_MODE") == "qa-v2-approved", "RESERVATION_CLOSED")
    kwargs = {"getter": getter} if getter is not None else {}
    context = verified_authorization(env, clock=clock, **kwargs)
    token = identity(env)
    require(type(token) is str and len(token) <= 12000 and JWT.fullmatch(token),
            "RESERVATION_IDENTITY_MISSING")
    started = int(clock())
    require(started < context["expires"], "RESERVATION_EXPIRED")
    if env.get("QA_ROUND") in ("61", "62", "63", "64", "65", "66", "67", "68", "69", "70", "71", "72", "73", "74", "75", "76", "77"):
        ready_until = env.get("QA_READY_UNTIL", "")
        require(re.fullmatch(r"[1-9][0-9]{8,11}", ready_until) and started < int(ready_until),
                "SIGNER_READINESS_EXPIRED")
        require(started + 20 < context["expires"], "RESERVATION_WINDOW_TOO_SHORT")
    envelope = post(token, context["reservation"]["authorization_sha256"])
    require(type(envelope) is dict and set(envelope) == {"payload", "signature"},
            "RESERVATION_RESPONSE_FORMAT")
    now = int(clock())
    require(started <= now < context["expires"], "RESERVATION_EXPIRED")
    receipt = check_receipt(decode(envelope["payload"]), decode(envelope["signature"]),
                            context["ledger_key"], pin=context["ledger_pin"],
                            supervisor_key=context["supervisor_key"],
                            ledger_id=context["ledger_id"], reservation=context["reservation"], now=now)
    require(started-5 <= receipt["reserved_at"] and int(clock()) < min(
        context["expires"], receipt["expires_at"]), "RESERVATION_EXPIRED")
    return envelope


def main():
    try:
        output = Path(os.environ["GITHUB_OUTPUT"])
        require(output.is_absolute() and output.is_file(), "RESERVATION_OUTPUT")
        envelope = reserve_once(os.environ)
        with output.open("a", encoding="ascii") as stream:
            stream.write(f'receipt={envelope["payload"]}\nreceipt_sig={envelope["signature"]}\n')
        return 0
    except (Deny, KeyError, OSError, TypeError, ValueError, http.client.HTTPException) as exc:
        print(f"QA_RESERVATION_BLOCKED: {diagnostic_code(exc)}; no retry permitted")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
