"""Refuse unsigned-package transport not tied to the pinned build run and SHA."""
import os
from pathlib import Path

from scripts.qa_presign_guard import Deny, require, REPO
from scripts.qa_rules_snapshot import OWNER_ID
from scripts.qa_single_sign_preflight import load_public_evidence, number, sha

PRODUCER_PATH = ".github/workflows/qa-v2-build-candidate.yml"
PRODUCER_QA64_PATH = ".github/workflows/qa-v2-build64-candidate.yml"
PRODUCER_QA65_PATH = ".github/workflows/qa-v2-build65-candidate.yml"
PRODUCER_QA66_PATH = ".github/workflows/qa-v2-build66-candidate.yml"
PRODUCER_QA67_PATH = ".github/workflows/qa-v2-build67-candidate.yml"
PRODUCER_QA68_PATH = ".github/workflows/qa-v2-build68-candidate.yml"
PRODUCER_QA69_PATH = ".github/workflows/qa-v2-build69-candidate.yml"
PRODUCER_QA70_PATH = ".github/workflows/qa-v2-build70-candidate.yml"
PRODUCER_QA71_PATH = ".github/workflows/qa-v2-build71-candidate.yml"
PRODUCER_QA72_PATH = ".github/workflows/qa-v2-build72-candidate.yml"
PRODUCER_QA73_PATH = ".github/workflows/qa-v2-build73-candidate.yml"
PRODUCER_QA74_PATH = ".github/workflows/qa-v2-build74-candidate.yml"
PRODUCER_QA75_PATH = ".github/workflows/qa-v2-build75-candidate.yml"
PRODUCER_QA76_PATH = ".github/workflows/qa-v2-build76-candidate.yml"
PRODUCER_QA77_PATH = ".github/workflows/qa-v2-build77-candidate.yml"
PRODUCER_BY_ROUND = {63: PRODUCER_PATH, 64: PRODUCER_QA64_PATH, 65: PRODUCER_QA65_PATH, 66: PRODUCER_QA66_PATH, 67: PRODUCER_QA67_PATH, 68: PRODUCER_QA68_PATH, 69: PRODUCER_QA69_PATH, 70: PRODUCER_QA70_PATH, 71: PRODUCER_QA71_PATH, 72: PRODUCER_QA72_PATH, 73: PRODUCER_QA73_PATH, 74: PRODUCER_QA74_PATH, 75: PRODUCER_QA75_PATH, 76: PRODUCER_QA76_PATH, 77: PRODUCER_QA77_PATH}


def verify_origin(env, get=load_public_evidence):
    build = number(env.get("QA_BUILD_RUN_ID"))
    artifact = number(env.get("QA_BUILD_ARTIFACT_ID"))
    rnd = number(env.get("QA_ROUND"))
    require(rnd in PRODUCER_BY_ROUND, "ARTIFACT_ROUND_UNSUPPORTED")
    source = sha(env.get("SOURCE_SHA"))
    require(build != number(env.get("GITHUB_RUN_ID")), "ARTIFACT_RUN_COLLISION")
    token = env.get("GH_TOKEN")
    require(bool(token), "ARTIFACT_IDENTITY")
    run = get(f"/actions/runs/{build}", token)
    require(run.get("id")==build and run.get("head_repository",{}).get("full_name")==REPO
            and run.get("path")==PRODUCER_BY_ROUND[rnd] and run.get("event")=="workflow_dispatch"
            and run.get("head_branch")=="main" and (run.get("actor") or {}).get("id")==OWNER_ID
            and run.get("head_sha")==source and run.get("run_attempt")==1
            and run.get("status")=="completed" and run.get("conclusion")=="success",
            "ARTIFACT_RUN_MISMATCH")
    data = get(f"/actions/artifacts/{artifact}", token)
    origin = data.get("workflow_run") or {}
    require(data.get("id")==artifact and data.get("expired") is False
            and data.get("name")==f"qa-v2-unsigned-{rnd}-encrypted"
            and type(data.get("size_in_bytes")) is int and 0<data["size_in_bytes"]<=160000000
            and origin.get("id")==build and origin.get("head_sha")==source
            and origin.get("head_repository_id")==1432799501, "ARTIFACT_PROVENANCE")
    return build, artifact


def main():
    try:
        build, artifact = verify_origin(os.environ)
        with Path(os.environ["GITHUB_OUTPUT"]).open("a", encoding="ascii") as out:
            out.write(f"build_id={build}\nartifact_id={artifact}\n")
        return 0
    except (Deny, KeyError, OSError, ValueError):
        print("QA_ARTIFACT_PROVENANCE_BLOCKED")
        return 1


if __name__=="__main__":
    raise SystemExit(main())
