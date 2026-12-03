import hashlib
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from scripts.qa_presign_guard import Deny
from scripts.qa_v2_apk_from_claim import sign_confirmed


class SignBoundary(unittest.TestCase):
    def test_blocked_by_default_and_no_key_access(self):
        with TemporaryDirectory() as d, patch("scripts.qa_v2_apk_from_claim.get_secret") as secret:
            output=Path(d,"result.age")
            with self.assertRaisesRegex(Deny,"^SIGNER_CLOSED$"):
                sign_confirmed({},b"fixture",output)
            secret.assert_not_called()
            self.assertFalse(output.exists())

    def test_no_claim_means_no_child_process_or_key_read(self):
        payload=b"fixture-only"
        recipient="age1" + "a"*58
        config={"QA_SIGNING_MODE":"qa-v2-approved","ANDROID_HOME":"/fixture/path","QA_ROUND":"60",
                "QA_APPROVED_AGE_RECIPIENT":recipient,"QA_APPROVED_RECIPIENT_SHA256":hashlib.sha256(
                recipient.encode()).hexdigest(),"QA_TRUSTED_APK_SHA256":hashlib.sha256(payload).hexdigest()}
        def denied(env,artifact,**params):
            self.assertIs(artifact,payload)
            self.assertEqual(params["trusted_sha256"],config["QA_TRUSTED_APK_SHA256"])
            raise Deny("CLAIM_NOT_CREATED")
        with TemporaryDirectory() as d, patch("scripts.qa_v2_apk_from_claim.get_secret") as secret, \
                patch("scripts.qa_v2_apk_from_claim.command") as command:
            target=Path(d,"result.age")
            with self.assertRaisesRegex(Deny,"^CLAIM_NOT_CREATED$"):
                sign_confirmed(config,payload,target,authorize=denied)
            self.assertFalse(target.exists())
            secret.assert_not_called()
            command.assert_not_called()
