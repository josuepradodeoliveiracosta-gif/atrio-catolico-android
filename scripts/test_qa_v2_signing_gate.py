import base64
import hashlib
import json
import subprocess
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from scripts.qa_presign_guard import Deny
from scripts.qa_v2_signing_gate import authorize_once, post_claim, request_claim, verify_staged_claim

FIXTURE = b"Atrio QA - not an APK\n"
NOW = 1_790_000_000
TOKEN = "modeled.token.signature"
DIGEST = hashlib.sha256(FIXTURE).hexdigest()


class ClaimTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.key = self.root / "fixture.key"
        pub = self.root / "fixture.pub"
        subprocess.run(["openssl", "genpkey", "-algorithm", "ED25519", "-out", self.key], check=True)
        subprocess.run(["openssl", "pkey", "-in", self.key, "-pubout", "-out", pub], check=True)
        raw = pub.read_bytes()
        self.reservation = dict(round=2012120303, run_id="12", workflow_sha="a"*40, source_sha="b"*40,
                                source_tree="c"*40, marker_sha="d"*40, authorization_sha256="e"*64)
        self.ctx = dict(reservation=self.reservation, ledger_key=raw,
                        ledger_pin=hashlib.sha256(raw).hexdigest(), expires=NOW+20,
                        ledger_id="12345678-1234-1234-1234-123456789abc")
        self.signs = []

    def response(self, token, req, **override):
        self.assertEqual(token,TOKEN)
        self.assertEqual(set(req),{"unsigned_apk_sha256","request_nonce"})
        self.assertEqual(req["unsigned_apk_sha256"],DIGEST)
        claim = dict(self.reservation, ledger_id=self.ctx["ledger_id"], kind="qa-d1-signing-claimed-v1",
                     claimed_at=NOW, **req)
        claim.update(override)
        payload = json.dumps(claim).encode("utf8")
        f, sig = self.root / "message", self.root / "signature"
        f.write_bytes(payload)
        subprocess.run(["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", self.key, "-in", f,
                        "-out", sig], check=True)
        return {"payload":base64.b64encode(payload).decode(), "signature":base64.b64encode(sig.read_bytes()).decode()}

    def run_gate(self, post=None, data=FIXTURE):
        with patch("scripts.qa_v2_signing_gate.verified_context", return_value=self.ctx):
            return authorize_once({"QA_CLAIM_OIDC":TOKEN}, data, trusted_sha256=DIGEST,
                                  signer=self.signs.append, post=post or self.response, clock=lambda: NOW)

    def test_positive_then_replay_denied(self):
        replies = []
        def first(token, req):
            replies.append(self.response(token, req))
            return replies[0]
        self.run_gate(first)
        with self.assertRaisesRegex(Deny,"^CLAIM_MISMATCH$"):
            self.run_gate(lambda *_: replies[0])
        self.assertEqual(self.signs,[FIXTURE])

    def test_artifact_and_claim_scope_cannot_drift(self):
        with self.assertRaisesRegex(Deny,"^ARTIFACT_MISMATCH$"):
            self.run_gate(data=b"not the approved artifact")
        for what in ({"unsigned_apk_sha256":"f"*64}, {"run_id":"13"}, {"marker_sha":"f"*40}):
            with self.subTest(what=what), self.assertRaisesRegex(Deny,"^CLAIM_MISMATCH$"):
                self.run_gate(lambda t,r: self.response(t,r,**what))
        with self.assertRaisesRegex(Deny,"^CLAIM_EXPIRED$"):
            self.run_gate(lambda t,r: self.response(t,r,claimed_at=NOW-500))
        self.assertEqual(self.signs,[])

    def test_ambiguous_reply_never_retries(self):
        attempts = []
        def lost(*_):
            attempts.append("sent")
            raise Deny("CLAIM_RESPONSE_UNCERTAIN")
        with self.assertRaisesRegex(Deny,"^CLAIM_RESPONSE_UNCERTAIN$"):
            self.run_gate(lost)
        self.assertEqual(attempts,["sent"])
        self.assertEqual(self.signs,[])

    def test_human_approval_can_expire_during_post(self):
        self.ctx["expires"] = NOW + 1
        ticks = iter([NOW, NOW + 1])
        with patch("scripts.qa_v2_signing_gate.verified_context", return_value=self.ctx):
            with self.assertRaisesRegex(Deny, "^CLAIM_EXPIRED$"):
                authorize_once({"QA_CLAIM_OIDC":TOKEN}, FIXTURE, trusted_sha256=DIGEST,
                               signer=self.signs.append, post=self.response, clock=lambda: next(ticks))
        self.assertEqual(self.signs,[])

    def test_only_http_201_and_no_redirect(self):
        with patch("scripts.qa_v2_signing_gate.http.client.HTTPSConnection") as client:
            for status in (200,302,404,409,503):
                with self.subTest(status=status):
                    connection=client.return_value
                    connection.reset_mock()
                    connection.getresponse.return_value.status = status
                    with self.assertRaisesRegex(Deny,"^CLAIM_NOT_CREATED$"):
                        post_claim(TOKEN,{"request_nonce":"x","unsigned_apk_sha256":DIGEST})
                    self.assertEqual(connection.request.call_count,1)
                    self.assertEqual(connection.close.call_count,1)

    def test_split_steps_recheck_claim_without_a_second_post(self):
        with patch("scripts.qa_v2_signing_gate.verified_context", return_value=self.ctx), \
             patch("scripts.qa_v2_signing_gate.http.client.HTTPSConnection") as network:
            proof = request_claim({}, FIXTURE, trusted_sha256=DIGEST, post=self.response,
                                  identity=lambda _env: TOKEN, clock=lambda: NOW)
            verify_staged_claim({}, FIXTURE, proof, trusted_sha256=DIGEST, clock=lambda: NOW)
            with self.assertRaisesRegex(Deny,"^CLAIM_MISMATCH$"):
                verify_staged_claim({}, FIXTURE, dict(proof,nonce="0"*32),
                                    trusted_sha256=DIGEST, clock=lambda: NOW)
            with self.assertRaisesRegex(Deny,"^ARTIFACT_MISMATCH$"):
                verify_staged_claim({}, b"alterado", proof, trusted_sha256=DIGEST, clock=lambda: NOW)
            with self.assertRaisesRegex(Deny,"^CLAIM_EXPIRED$"):
                verify_staged_claim({}, FIXTURE, proof, trusted_sha256=DIGEST, clock=lambda: NOW+20)
            network.assert_not_called()
