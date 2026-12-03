"""Protected signing job's first step. It never receives an Android key."""
import hashlib
import json
import os
from pathlib import Path

from scripts.qa_actions_oidc import claim_identity
from scripts.qa_presign_guard import Deny, require
from scripts.qa_v2_signing_gate import request_claim


def main():
    try:
        require(os.environ.get("QA_SIGNING_MODE")=="qa-v2-approved", "SIGNER_CLOSED")
        source = Path(os.environ["QA_UNSIGNED_APK"])
        require(source.is_absolute() and source.is_file() and not source.is_symlink(), "UNTRUSTED_ARTIFACT_PATH")
        out = Path(os.environ["GITHUB_OUTPUT"])
        require(out.is_absolute() and out.is_file(), "CLAIM_OUTPUT")
        folder = Path(os.environ["RUNNER_TEMP"]) / "atrio-qa-v2-claim"
        require(folder.is_absolute() and not folder.exists(), "ALREADY_STARTED")
        folder.mkdir(mode=0o700)
        with source.open("rb") as handle:
            artifact = handle.read(157286401)
        proof = request_claim(os.environ, artifact, trusted_sha256=os.environ.get("QA_TRUSTED_APK_SHA256"),
                              identity=claim_identity)
        raw = json.dumps(proof, sort_keys=True, separators=(",", ":")).encode("ascii")
        require(len(raw)<=8192, "CLAIM_RESPONSE_SIZE")
        with (folder/"proof.json").open("xb") as handle:
            handle.write(raw)
        with out.open("a", encoding="ascii") as output:
            output.write("verified="+hashlib.sha256(raw).hexdigest()+"\n")
        return 0
    except (Deny, KeyError, OSError, ValueError):
        print("QA_SIGNING_CLAIM_BLOCKED; no retry")
        return 1


if __name__=="__main__":
    raise SystemExit(main())
