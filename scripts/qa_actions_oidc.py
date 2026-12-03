"""Obtain the protected authorization job's own GitHub OIDC identity in memory."""
import http.client
import json
import re
from urllib.parse import parse_qsl, urlencode, urlsplit

from scripts.qa_presign_guard import Deny, require, unique_object

RESERVE_AUDIENCE = "atrio-qa-operational-reserve-v2"
CLAIM_AUDIENCE = "atrio-qa-operational-claim-v2"
RUNNER_HOST = re.compile(r"[a-z0-9-]+(?:\.[a-z0-9-]+)*\.actions\.githubusercontent\.com\Z")
JWT = re.compile(r"[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\Z")


def _identity(env, audience):
    credential = env.get("ACTIONS_ID_TOKEN_REQUEST_TOKEN", "")
    require(type(credential) is str and 0 < len(credential) <= 16000
            and all(33 <= ord(c) <= 126 for c in credential), "OIDC_REQUEST_IDENTITY")
    try:
        origin = urlsplit(env.get("ACTIONS_ID_TOKEN_REQUEST_URL", ""))
        host = origin.hostname or ""
        require(origin.scheme == "https" and bool(RUNNER_HOST.fullmatch(host)) and
                origin.netloc == host and not origin.fragment and origin.path.startswith("/")
                and not origin.path.startswith("//"), "OIDC_REQUEST_ORIGIN")
        pairs = parse_qsl(origin.query, keep_blank_values=True, max_num_fields=32)
        require(not any(k == "audience" for k, _ in pairs), "OIDC_REQUEST_AUDIENCE")
        url = origin.path + "?" + urlencode(pairs + [("audience", audience)])
    except Deny:
        raise
    except (ValueError, TypeError):
        raise Deny("OIDC_REQUEST_ORIGIN") from None
    client = http.client.HTTPSConnection(host, timeout=8)
    try:
        client.request("GET", url, headers={"Authorization": "Bearer "+credential,
                                         "Accept":"application/json", "Cache-Control":"no-store"})
        response = client.getresponse()
        require(response.status == 200, "OIDC_REQUEST_DENIED")
        payload = response.read(16385)
        require(len(payload) <= 16384, "OIDC_REQUEST_SIZE")
        body = json.loads(payload, object_pairs_hook=unique_object)
        token = body.get("value") if isinstance(body, dict) else None
        require(type(token) is str and len(token) <= 12000 and JWT.fullmatch(token), "OIDC_REPLY_INVALID")
        return token
    except Deny:
        raise
    except (OSError, ValueError, http.client.HTTPException):
        raise Deny("OIDC_REQUEST_UNAVAILABLE") from None
    finally:
        client.close()


def reservation_identity(env):
    return _identity(env, RESERVE_AUDIENCE)


def claim_identity(env):
    return _identity(env, CLAIM_AUDIENCE)
