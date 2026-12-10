"""One isolated bridge check using the actual Worker handler, not mock receipts."""
import base64
import hashlib
import json
import subprocess
import time
import unittest
from unittest.mock import patch

from scripts.qa_actions_oidc import reservation_identity
from scripts.qa_presign_guard import Deny
from scripts.qa_v2_reservation_gate import diagnostic_code, post_reservation, reserve_once
from scripts.qa_v2_signing_gate import HOST

FIXTURE = "cloudflare/qa-emission-ledger-operacional/reservation-bridge-fixture.mjs"
TOKEN = "isolated.fixture.identity"


class ReservationBridgeTest(unittest.TestCase):
    def test_real_handler_receipt_crosses_the_python_gate(self):
        def run(*command, input=None):
            return subprocess.run(list(command), input=input, capture_output=True, check=True,
                                  timeout=20).stdout

        private = run("openssl", "genpkey", "-algorithm", "ED25519", "-outform", "DER")
        public = run("openssl", "pkey", "-inform", "DER", "-pubout", input=private)
        supervisor = run("openssl", "pkey", "-pubout",
                         input=run("openssl", "genpkey", "-algorithm", "ED25519"))
        encoded = base64.b64encode(private).decode("ascii")
        now = int(time.time())
        reservation = dict(round=2012120306, run_id="591", workflow_sha="a"*40, source_sha="b"*40,
                           source_tree="c"*40, marker_sha="d"*40, authorization_sha256="e"*64)
        context = dict(reservation=reservation, ledger_key=public, supervisor_key=supervisor,
                       ledger_pin=hashlib.sha256(public).hexdigest(),
                       ledger_id="12345678-1234-1234-1234-123456789abc", expires=now+90)
        worker_policy = dict(reservation, ledger_id=context["ledger_id"], valid_from=now-5,
                             expires_at=now+90, scope="qa-one-approved-run")
        env = {"QA_RESERVATION_MODE":"qa-v2-approved", "QA_RESERVE_OIDC":TOKEN}
        db_rows = []

        def exercise(mode, bad_wire=False):
            with patch("scripts.qa_v2_reservation_gate.verified_authorization", return_value=context), \
                 patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
                conn = api.return_value
                def request(method, path, *, body, headers):
                    self.assertEqual((method,path), ("POST", "/v2/reserve"))
                    self.assertEqual(headers["Authorization"], "Bearer "+TOKEN)
                    self.assertEqual(json.loads(body), {"authorization_sha256":"e"*64})
                    wire = {"authorization_sha256":"0"*64} if bad_wire else json.loads(body)
                    raw = json.dumps(dict(policy=worker_policy, body=wire, fixtureKey=encoded)).encode()
                    result = json.loads(run("node", "--experimental-sqlite", FIXTURE, input=raw))
                    db_rows.append(result["rows"])
                    response = conn.getresponse.return_value
                    response.status = result["status"]
                    body_received = result["body"]
                    if mode == "bad_signature":
                        body_received["signature"] = base64.b64encode(bytes(64)).decode()
                    response.read.return_value = json.dumps(body_received).encode()
                conn.request.side_effect = request
                try:
                    return reserve_once(env, identity=lambda _: TOKEN)
                finally:
                    api.assert_called_once_with(HOST, timeout=10)
                    self.assertEqual(conn.request.call_count, 1)
                    conn.close.assert_called_once()

        accepted = exercise("valid")
        self.assertEqual(json.loads(base64.b64decode(accepted["payload"]))["run_id"], "591")
        with self.assertRaisesRegex(Deny, "^RESERVATION_REMOTE_BAD_REQUEST$"):
            exercise("valid", bad_wire=True)
        with self.assertRaisesRegex(Deny, "^BAD_SIGNATURE$"):
            exercise("bad_signature")
        self.assertEqual(db_rows, [1, 0, 1])
        with patch("scripts.qa_v2_reservation_gate.verified_authorization", side_effect=Deny("UNTRUSTED_ENTRY")), \
             patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
            with self.assertRaisesRegex(Deny, "^UNTRUSTED_ENTRY$"):
                reserve_once(env, identity=lambda _: TOKEN)
            api.assert_not_called()

    def test_qa63_never_posts_with_stale_preparation_or_short_window(self):
        now = 1735689620
        for ready, end, error in (("", now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now), now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now + 20), now + 12, "RESERVATION_WINDOW_TOO_SHORT")):
            env = dict(QA_RESERVATION_MODE="qa-v2-approved", QA_ROUND="63", QA_READY_UNTIL=ready)
            with self.subTest(error=error), patch(
                "scripts.qa_v2_reservation_gate.verified_authorization", return_value={"expires": end}
            ), patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
                with self.assertRaisesRegex(Deny, error):
                    reserve_once(env, identity=lambda _: TOKEN, clock=lambda: now)
                api.assert_not_called()

    def test_qa64_never_posts_with_stale_preparation_or_short_window(self):
        now = 1735689620
        for ready, end, error in (("", now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now), now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now + 20), now + 12, "RESERVATION_WINDOW_TOO_SHORT")):
            env = dict(QA_RESERVATION_MODE="qa-v2-approved", QA_ROUND="64", QA_READY_UNTIL=ready)
            with self.subTest(error=error), patch(
                "scripts.qa_v2_reservation_gate.verified_authorization", return_value={"expires": end}
            ), patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
                with self.assertRaisesRegex(Deny, error):
                    reserve_once(env, identity=lambda _: TOKEN, clock=lambda: now)
                api.assert_not_called()

    def test_qa65_and_qa66_never_posts_with_stale_preparation_or_short_window(self):
        now = 1735689620
        for ready, end, error in (("", now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now), now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now + 20), now + 12, "RESERVATION_WINDOW_TOO_SHORT")):
            env = dict(QA_RESERVATION_MODE="qa-v2-approved", QA_ROUND="65", QA_READY_UNTIL=ready)
            with self.subTest(error=error), patch(
                "scripts.qa_v2_reservation_gate.verified_authorization", return_value={"expires": end}
            ), patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
                with self.assertRaisesRegex(Deny, error):
                    reserve_once(env, identity=lambda _: TOKEN, clock=lambda: now)
                api.assert_not_called()

    def test_qa66_to_qa77_never_post_with_stale_preparation_or_short_window(self):
        now = 1735689620
        for ready, end, error in (("", now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now), now + 100, "SIGNER_READINESS_EXPIRED"),
                                  (str(now + 20), now + 12, "RESERVATION_WINDOW_TOO_SHORT")):
            for round_number in ("66", "67", "68", "69", "70", "71", "72", "73", "74", "75", "76", "77"):
                env = dict(QA_RESERVATION_MODE="qa-v2-approved", QA_ROUND=round_number, QA_READY_UNTIL=ready)
                with self.subTest(round_number=round_number, error=error), patch(
                    "scripts.qa_v2_reservation_gate.verified_authorization", return_value={"expires": end}
                ), patch("scripts.qa_v2_reservation_gate.http.client.HTTPSConnection") as api:
                    with self.assertRaisesRegex(Deny, error):
                        reserve_once(env, identity=lambda _: TOKEN, clock=lambda: now)
                    api.assert_not_called()

    def test_remote_diagnostics_never_decode_an_error_body_or_retry(self):
        for status, code in ((403, "RESERVATION_REMOTE_FORBIDDEN"),
                             (503, "RESERVATION_REMOTE_UNAVAILABLE"),
                             (302, "RESERVATION_NOT_CREATED")):
            with self.subTest(status=status), patch(
                "scripts.qa_v2_reservation_gate.http.client.HTTPSConnection"
            ) as api:
                http = api.return_value
                response = http.getresponse.return_value
                response.status = status
                with self.assertRaisesRegex(Deny, "^" + code + "$") as cm:
                    post_reservation(TOKEN, "e" * 64)
                self.assertEqual(diagnostic_code(cm.exception), code)
                response.read.assert_not_called()
                self.assertEqual(http.request.call_count, 1)
                http.close.assert_called_once()

    def test_untrusted_exception_text_is_not_a_diagnostic(self):
        for exc in (Deny("fake-secret\nRESERVATION_REMOTE_FORBIDDEN"),
                    ValueError("RESERVATION_REMOTE_FORBIDDEN")):
            self.assertEqual(diagnostic_code(exc), "UNCLASSIFIED")

    def test_identity_is_minted_in_memory_for_the_reservation_audience(self):
        env = {"ACTIONS_ID_TOKEN_REQUEST_URL":"https://pipelines.actions.githubusercontent.com/token?api-version=2.0",
               "ACTIONS_ID_TOKEN_REQUEST_TOKEN":"synthetic-private-runner-input"}
        with patch("scripts.qa_actions_oidc.http.client.HTTPSConnection") as api:
            for untrusted in ("https://example.invalid/token", "https://pipelines.actions.githubusercontent.com.evil.invalid/token"):
                with self.assertRaisesRegex(Deny, "^OIDC_REQUEST_ORIGIN$"):
                    reservation_identity(dict(env, ACTIONS_ID_TOKEN_REQUEST_URL=untrusted))
            api.assert_not_called()
            http = api.return_value
            reply = http.getresponse.return_value
            reply.status = 302
            with self.assertRaisesRegex(Deny, "^OIDC_REQUEST_DENIED$"):
                reservation_identity(env)
            self.assertEqual(http.request.call_count, 1)
            reply.status = 200
            reply.read.return_value = json.dumps({"value":TOKEN}).encode()
            self.assertEqual(reservation_identity(env), TOKEN)
            http.request.assert_called_with(
                "GET", "/token?api-version=2.0&audience=atrio-qa-operational-reserve-v2",
                headers={"Authorization":"Bearer synthetic-private-runner-input",
                         "Accept":"application/json", "Cache-Control":"no-store"})
