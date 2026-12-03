import hashlib
import os
import subprocess
import textwrap
from types import SimpleNamespace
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

    def test_only_new_qa_geral_certificate_can_be_delivered(self):
        payload = b"fixture-only"
        recipient = "age1" + "a"*58
        config = {"QA_SIGNING_MODE": "qa-v2-approved", "ANDROID_HOME": "/fixture/sdk",
                  "QA_ROUND": "60", "QA_APPROVED_AGE_RECIPIENT": recipient,
                  "QA_APPROVED_RECIPIENT_SHA256": hashlib.sha256(recipient.encode()).hexdigest()}
        new_cert = "d2f59424080ddf4f3054c84667578c9c0ae534272eda1bd2648ed86406e046d2"
        old_cert = "63b26756491bb0103e44e561d63c5481c0d9a6e7374b322ff4e97e1cd5629e57"

        def authorized(env, artifact, *, trusted_sha256, signer):
            return signer(artifact)

        for certs, accepted in (([new_cert], True), ([old_cert], False),
                                ([new_cert, old_cert], False), ([], False)):
            with self.subTest(certs=certs, accepted=accepted), TemporaryDirectory() as d:
                def fake_command(args, *, check=True):
                    if "--print-certs" in args:
                        return SimpleNamespace(stdout="\n".join(
                            f"Signer #{i} certificate SHA-256 digest: {cert}"
                            for i, cert in enumerate(certs, 1)))
                    if "badging" in args:
                        return SimpleNamespace(stdout=(
                            "package: name='br.com.atriocatolico.qageral.celular' versionCode='60' "
                            "versionName='0.20.4'\n"))
                    if args[0] == "age":
                        args[-2].write_bytes(b"encrypted-fixture")
                    return SimpleNamespace(returncode=1 if not check else 0)

                with patch("scripts.qa_v2_apk_from_claim.command", side_effect=fake_command) as calls, \
                     patch("scripts.qa_v2_apk_from_claim.get_secret", return_value="Zml4dHVyZQ=="), \
                     patch("scripts.qa_v2_apk_from_claim.subprocess.run"):
                    target = Path(d, "result.age")
                    if accepted:
                        sign_confirmed(config, payload, target, authorize=authorized)
                        self.assertEqual(target.read_bytes(), b"encrypted-fixture")
                    else:
                        with self.assertRaisesRegex(Deny, "^SIGNING_CERTIFICATE$"):
                            sign_confirmed(config, payload, target, authorize=authorized)
                        self.assertFalse(target.exists())
                        self.assertFalse(any(c.args[0][0] == "age" for c in calls.call_args_list))

    def test_transport_step_passes_exact_identity_and_removes_it(self):
        workflow = (Path(__file__).resolve().parents[1] / ".github/workflows" /
                    "qa-single-signing-candidate.yml").read_text(encoding="utf-8")
        step = workflow.split("      - name: Decifrar o candidato", 1)[1].split(
            "      - name: Confirmar o hash do APK", 1)[0]
        shell = textwrap.dedent(step.split("        run: |\n", 1)[1])
        with TemporaryDirectory() as d:
            folder = Path(d)
            transfer = folder / "atrio-qa-v2-transfer"
            transfer.mkdir()
            (transfer / "unsigned.apk.age").write_bytes(b"encrypted-fixture")
            mock_age = folder / "age"
            mock_age.write_text(
                "#!/bin/bash\n"
                "set -euo pipefail\n"
                "[[ $# == 6 && $1 == -d && $2 == -i && $4 == -o ]]\n"
                "[[ ! -v QA_BUILD_IDENTITY ]]\n"
                "printf '%s\\n' '# fixture comment' 'fixture-identity' | cmp -s - \"$3\"\n"
                "[[ $(stat -c '%a' \"$3\") == 600 ]]\n"
                "[[ $(cat \"$6\") == encrypted-fixture ]]\n"
                "printf '%s' unsigned-fixture > \"$5\"\n", encoding="ascii")
            mock_age.chmod(0o700)
            env = dict(os.environ, PATH=f"{folder}:{os.defpath}", RUNNER_TEMP=d,
                       TMPDIR=d, QA_BUILD_IDENTITY="# fixture comment\nfixture-identity")
            run = subprocess.run(["/bin/bash", "-c", shell], env=env, check=False,
                                 capture_output=True, timeout=10)
            self.assertEqual(run.returncode, 0, run.stderr.decode())
            self.assertEqual((folder / "atrio-qa-v2-input/unsigned.apk").read_bytes(),
                             b"unsigned-fixture")
            self.assertFalse(list(folder.glob("tmp.*")))
