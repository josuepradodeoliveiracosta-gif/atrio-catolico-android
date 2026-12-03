"""Single use HTTPS check, only for the disposable QA fixture workflow."""
import http.client
import os
import time
from unittest.mock import patch

from scripts.qa_actions_oidc import reservation_identity
from scripts.qa_presign_guard import require
from scripts.qa_v2_reservation_gate import reserve_once

HOST = "atrio-qa-receipt-bridge-fixture.atrio-catolico.workers.dev"
AUDIENCE = "atrio-qa-receipt-bridge-fixture-v1"
KEY = "-----BEGIN PUBLIC KEY-----\nMCowBQYDK2VwAyEAFJq75+udctSLFSrNLxx6Rn74IRYRfcyqmaAzqMy4WXo=\n-----END PUBLIC KEY-----\n".encode("ascii")
PIN = "3ca0738a6449222a4a9ffcee510f70f877f412b9c51672a72ef13135cabb7c90"
LEDGER = "3d5eeb77-914c-4c40-9606-2a517873efcb"


def wait_ready():
    # Readiness checks never reserve a round. The subsequent POST is not retried.
    deadline = time.monotonic()+300
    while time.monotonic()<deadline:
        conn = http.client.HTTPSConnection(HOST, timeout=5)
        try:
            conn.request("GET", "/ready", headers={"Cache-Control":"no-cache"})
            status = conn.getresponse().status
            if status == 204:
                return
            require(status in (404, 503), "UNEXPECTED_STAGE_STATUS")
        except OSError:
            pass
        finally:
            conn.close()
        time.sleep(4)
    raise RuntimeError("STAGE_NOT_ARMED")


def main():
    env = os.environ
    require(env.get("GITHUB_ACTIONS")=="true" and env.get("GITHUB_EVENT_NAME")=="pull_request"
            and env.get("GITHUB_RUN_ATTEMPT")=="1"
            and env.get("GITHUB_HEAD_REF")=="test/qa-v2-https-receipt-once"
            and env.get("GITHUB_BASE_REF")=="main", "FIXTURE_CONTEXT")
    wait_ready()
    context = {"reservation":dict(round=2012120307,run_id=env["GITHUB_RUN_ID"],
                    workflow_sha=env["GITHUB_SHA"],source_sha="b"*40,source_tree="c"*40,
                    marker_sha="d"*40,authorization_sha256="e"*64),
               "ledger_key":KEY,"ledger_pin":PIN,"supervisor_key":b"fixture-only distinct marker",
               "ledger_id":LEDGER,"expires":int(time.time())+120}
    # Only this fixture substitutes endpoint and audience. The live functions
    # keep their immutable production defaults and do not accept host inputs.
    with patch("scripts.qa_actions_oidc.RESERVE_AUDIENCE", AUDIENCE), \
         patch("scripts.qa_v2_reservation_gate.HOST", HOST), \
         patch("scripts.qa_v2_reservation_gate.verified_authorization", return_value=context):
        reserve_once(dict(env,QA_RESERVATION_MODE="qa-v2-approved"),identity=reservation_identity)
    print("QA_HTTPS_RECEIPT_VERIFIED: one signed reservation, no APK or production D1")


if __name__=="__main__":
    main()
