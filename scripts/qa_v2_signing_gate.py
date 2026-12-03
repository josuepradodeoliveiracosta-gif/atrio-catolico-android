"""Final fail-closed gate before a future Android signing callback.

The approved worker must commit exactly one claim before signing its reply.
The deployed probe has no /v2/claim route; this module is not wired to a live job.
"""
import hashlib
import http.client
import json
import re
import secrets
import time

from scripts.qa_presign_guard import Deny, require, unique_object, verify_signature
from scripts.qa_single_sign_preflight import decode, verified_context

HOST = "atrio-qa-emission-ledger-operacional.atrio-catolico.workers.dev"
ROUTE = "/v2/claim"
HEX64 = re.compile(r"[a-f0-9]{64}\Z")
JWT = re.compile(r"[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\Z")


def post_claim(token, request):
    """Make exactly one HTTPS POST to the fixed service; never follow redirects."""
    require(type(token) is str and len(token) <= 12000 and JWT.fullmatch(token),
            "CLAIM_IDENTITY_MISSING")
    conn = http.client.HTTPSConnection(HOST, timeout=10)
    try:
        conn.request("POST", ROUTE, body=json.dumps(request, separators=(",", ":")),
                     headers={"Authorization": "Bearer " + token, "Content-Type": "application/json",
                              "Accept": "application/json", "Cache-Control": "no-store"})
        response = conn.getresponse()
        if response.status != 201:
            raise Deny("CLAIM_NOT_CREATED")
        raw = response.read(8193)
        require(len(raw) <= 8192, "CLAIM_RESPONSE_SIZE")
        return json.loads(raw, object_pairs_hook=unique_object)
    except Deny:
        raise
    except (OSError, http.client.HTTPException, ValueError, UnicodeError):
        raise Deny("CLAIM_RESPONSE_UNCERTAIN") from None
    finally:
        conn.close()


def _verified_artifact(artifact, trusted_sha256):
    require(type(artifact) is bytes and 0 < len(artifact) <= 157286400, "ARTIFACT_SIZE")
    actual = hashlib.sha256(artifact).hexdigest()
    require(type(trusted_sha256) is str and HEX64.fullmatch(trusted_sha256)
            and actual == trusted_sha256, "ARTIFACT_MISMATCH")
    return actual


def _check_claim(proof, context, actual, clock):
    require(type(proof) is dict and set(proof) == {"nonce", "started", "envelope"}, "CLAIM_RESPONSE_FORMAT")
    nonce, started, reply = proof["nonce"], proof["started"], proof["envelope"]
    require(type(nonce) is str and re.fullmatch(r"[a-f0-9]{32}", nonce)
            and type(started) is int, "CLAIM_RESPONSE_FORMAT")
    require(type(reply) is dict and set(reply) == {"payload", "signature"}, "CLAIM_RESPONSE_FORMAT")
    payload = decode(reply["payload"])
    signature = decode(reply["signature"])
    verify_signature(payload, signature, context["ledger_key"], context["ledger_pin"])
    try:
        claim = json.loads(payload, object_pairs_hook=unique_object)
    except (UnicodeError, json.JSONDecodeError):
        raise Deny("CLAIM_FORMAT") from None
    expected = dict(context["reservation"], ledger_id=context["ledger_id"],
                    kind="qa-d1-signing-claimed-v1", unsigned_apk_sha256=actual, request_nonce=nonce)
    require(type(claim) is dict and set(claim) == set(expected) | {"claimed_at"}, "CLAIM_FORMAT")
    require(all(type(claim[k]) is type(v) and claim[k] == v for k, v in expected.items()),
            "CLAIM_MISMATCH")
    now = int(clock())
    claimed = claim["claimed_at"]
    require(type(claimed) is int and started-5 <= claimed <= now+5 and
            started <= now < context["expires"] and claimed < context["expires"],
            "CLAIM_EXPIRED")
    return claim


def request_claim(env, artifact, *, trusted_sha256, getter=None, post=post_claim,
                  identity=None, clock=time.time):
    """One mutating request, only after local proofs. No app-key access."""
    actual = _verified_artifact(artifact, trusted_sha256)
    kwargs = {"getter": getter} if getter is not None else {}
    context = verified_context(env, clock=clock, **kwargs)
    token = identity(env) if identity is not None else env.get("QA_CLAIM_OIDC")
    require(type(token) is str and len(token) <= 12000 and JWT.fullmatch(token),
            "CLAIM_IDENTITY_MISSING")
    nonce = secrets.token_hex(16)
    started = int(clock())
    reply = post(token, {"unsigned_apk_sha256": actual, "request_nonce": nonce})
    proof = {"nonce": nonce, "started": started, "envelope": reply}
    _check_claim(proof, context, actual, clock)
    return proof


def verify_staged_claim(env, artifact, proof, *, trusted_sha256, getter=None, clock=time.time):
    """The signing step independently verifies the same receipt; no second POST."""
    actual = _verified_artifact(artifact, trusted_sha256)
    kwargs = {"getter": getter} if getter is not None else {}
    context = verified_context(env, clock=clock, **kwargs)
    return _check_claim(proof, context, actual, clock)


def authorize_once(env, artifact, *, trusted_sha256, signer, getter=None,
                   post=post_claim, clock=time.time):
    request_claim(env, artifact, trusted_sha256=trusted_sha256, getter=getter, post=post, clock=clock)
    return signer(artifact)
