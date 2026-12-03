"""APK signing entrypoint behind the disabled QA Geral v2 route."""
import base64
import hashlib
import json
import os
import re
import subprocess
import tempfile
from pathlib import Path

from scripts.qa_presign_guard import Deny, require, unique_object
from scripts.qa_v2_signing_gate import authorize_once, verify_staged_claim

PACKAGE = "br.com.atriocatolico.qageral.celular"
# New QA Geral certificate only. Never use for production or legacy signing.
QA_CERT = "d2f59424080ddf4f3054c84667578c9c0ae534272eda1bd2648ed86406e046d2"
MAX_BYTES = 157286400
APPROVED_SIGN_SCRIPT = Path(__file__).resolve().with_name("qa_geral_celular_manual.sh")


def command(args, *, check=True):
    return subprocess.run(args, check=check, text=True, capture_output=True,
                          stdin=subprocess.DEVNULL, timeout=120, env={"PATH": os.defpath, "LC_ALL": "C"})


def get_secret(env, name):
    value = env.get(name)
    require(type(value) is str and bool(value), "SIGNING_CONFIGURATION")
    return value


def sign_confirmed(env, artifact, output, authorize=authorize_once):
    """The trusted launcher must supply approved identity, provenance and recipient."""
    require(env.get("QA_SIGNING_MODE") == "qa-v2-approved", "SIGNER_CLOSED")
    require(isinstance(output, Path) and output.suffix == ".age" and not output.exists(),
            "ENCRYPTED_DESTINATION")
    tools = Path(env.get("ANDROID_HOME", "")) / "build-tools" / "36.0.0"
    require(tools.is_absolute(), "SDK_REQUIRED")
    round_id = env.get("QA_ROUND", "")
    require(re.fullmatch(r"[1-9][0-9]{0,9}", round_id) and int(round_id) >= 60, "WRONG_ROUND")
    recipient = env.get("QA_APPROVED_AGE_RECIPIENT", "")
    require(re.fullmatch(r"age1[0-9a-z]{58}", recipient) and hashlib.sha256(
        recipient.encode("ascii")).hexdigest() == env.get("QA_APPROVED_RECIPIENT_SHA256"),
        "WRONG_RECIPIENT")
    with tempfile.TemporaryDirectory() as d:
        folder = Path(d)
        unsigned, signed, keyfile, encrypted = (
            folder / name for name in ("unsigned.apk", "signed.apk", "qa.p12", "delivery.age")
        )

        def signer(exact):
            # The callback is entered only after the live, signed one-use response.
            require(exact is artifact, "ARTIFACT_SNAPSHOT")
            unsigned.write_bytes(exact)
            badging = command([tools/"aapt", "dump", "badging", unsigned]).stdout
            headers = [line for line in badging.splitlines() if line.startswith("package:")]
            expected = f"package: name='{PACKAGE}' versionCode='{round_id}' "
            require(len(headers)==1 and headers[0].startswith(expected), "APK_IDENTITY")
            command([tools/"zipalign", "-c", "-P", "16", "4", unsigned])
            require(command([tools/"apksigner", "verify", unsigned], check=False).returncode!=0,
                    "INPUT_ALREADY_SIGNED")
            raw_key = base64.b64decode(get_secret(env, "ATRIO_QA_V2_KEYSTORE_BASE64"), validate=True)
            require(0 < len(raw_key) <= 1048576, "KEYSTORE_FORMAT")
            keyfile.write_bytes(raw_key)
            explicit = {"PATH": os.defpath, "LC_ALL": "C", "ANDROID_HOME": env["ANDROID_HOME"]}
            explicit.update(ATRIO_QA_CELULAR_KEY_ALIAS=get_secret(env, "ATRIO_QA_V2_KEY_ALIAS"),
                            ATRIO_QA_CELULAR_STORE_PASSWORD=get_secret(env, "ATRIO_QA_V2_STORE_PASSWORD"),
                            ATRIO_QA_CELULAR_KEY_PASSWORD=get_secret(env, "ATRIO_QA_V2_KEY_PASSWORD"))
            subprocess.run(["/bin/bash", APPROVED_SIGN_SCRIPT, "sign", unsigned, signed, keyfile],
                           env=explicit, check=True, capture_output=True, timeout=120)
            keyfile.unlink()
            certs = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})$",
                               command([tools/"apksigner","verify","--print-certs",signed]).stdout, re.M)
            require(certs == [QA_CERT], "SIGNING_CERTIFICATE")
            command(["age","--encrypt","-r",recipient,"-o",encrypted,signed])
            with output.open("xb") as target:
                target.write(encrypted.read_bytes())

        return authorize(env, artifact, trusted_sha256=env.get("QA_TRUSTED_APK_SHA256"), signer=signer)


def main():
    try:
        require(os.environ.get("QA_SIGNING_MODE") == "qa-v2-approved", "SIGNER_CLOSED")
        source = Path(os.environ["QA_UNSIGNED_APK"])
        require(source.is_absolute() and source.is_file() and not source.is_symlink(),
                "UNTRUSTED_ARTIFACT_PATH")
        with source.open("rb") as stream:
            artifact = stream.read(MAX_BYTES+1)
        transaction = Path(os.environ["RUNNER_TEMP"]) / "atrio-qa-v2-claim"
        proof_path = transaction / "proof.json"
        require(transaction.is_absolute() and transaction.is_dir() and not transaction.is_symlink()
                and proof_path.is_file() and not proof_path.is_symlink(), "CLAIM_PROOF_REQUIRED")
        with proof_path.open("rb") as handle:
            raw = handle.read(8193)
        require(0 < len(raw) <= 8192 and hashlib.sha256(raw).hexdigest() ==
                os.environ.get("QA_CLAIM_PROOF_SHA256"), "CLAIM_PROOF_MISMATCH")
        proof = json.loads(raw, object_pairs_hook=unique_object)

        def complete_once(env, candidate, *, trusted_sha256, signer):
            verify_staged_claim(env, candidate, proof, trusted_sha256=trusted_sha256)
            # This run already claimed the round. The local barrier also prevents
            # an accidental second invocation in the same step, even on failure.
            with (transaction / "signing-started").open("xb"):
                pass
            return signer(candidate)

        return sign_confirmed(os.environ, artifact, Path(os.environ["QA_ENCRYPTED_OUTPUT"]),
                              authorize=complete_once) or 0
    except (Deny, KeyError, ValueError, OSError, subprocess.SubprocessError):
        print("QA_V2_BLOCKED; no retry permitted")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
