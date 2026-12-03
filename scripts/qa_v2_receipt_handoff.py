"""Transfer a signed D1 receipt between independently approved jobs of one run."""
import base64
import binascii
import json
import os
import re
import time
from datetime import datetime
from pathlib import Path

from scripts.qa_presign_guard import Deny, require, unique_object
from scripts.qa_single_sign_preflight import load_public_evidence, number, sha

REPOSITORY_ID = 1432799501
RECEIPT_ENV = ("D1_RECEIPT", "D1_RECEIPT_SIG")
MAX_SIZE = 16384
WAIT_SECONDS = 120
READY_MAX_SECONDS = 65


def format_receipt(values):
    require(type(values) is dict and set(values) == set(RECEIPT_ENV), "HANDOFF_FORMAT")
    for name, value in values.items():
        require(type(value) is str and 0 < len(value) <= 6000
                and "\n" not in value and "\r" not in value, "HANDOFF_FORMAT")
        try:
            raw = base64.b64decode(value, validate=True)
        except (ValueError, binascii.Error) as exc:
            raise Deny("HANDOFF_ENCODING") from exc
        require(value == base64.b64encode(raw).decode("ascii"), "HANDOFF_ENCODING")
        require(len(raw) == 64 if name == "D1_RECEIPT_SIG" else bool(raw), "HANDOFF_LENGTH")
    return values


def locate_once(run_id, expected_sha, token, get=load_public_evidence, *, ready_digest=None, clock=time.time):
    if ready_digest is not None:
        require(re.fullmatch(r"[0-9a-f]{64}", ready_digest), "HANDOFF_READY_DIGEST")
    name = (f"qa-v2-reservation-{run_id}" if ready_digest is None else
            f"qa-v2-ready-{run_id}-{ready_digest}")
    response = get(f"/actions/runs/{run_id}/artifacts?per_page=50", token)
    records = response.get("artifacts")
    require(type(records) is list and all(type(a) is dict for a in records), "HANDOFF_METADATA")
    require(type(response.get("total_count")) is int and response["total_count"] == len(records),
            "HANDOFF_METADATA")
    matches = [a for a in records if a.get("name") == name]
    require(len(matches) <= 1, "HANDOFF_DUPLICATE")
    if not matches:
        return None
    a = matches[0]
    origin = a.get("workflow_run")
    require(type(origin) is dict and origin.get("id") == run_id and origin.get("head_sha") == expected_sha
            and origin.get("head_repository_id") == REPOSITORY_ID
            and origin.get("repository_id") == REPOSITORY_ID and origin.get("head_branch") == "main",
            "HANDOFF_WRONG_ORIGIN")
    require(a.get("expired") is False and type(a.get("size_in_bytes")) is int
            and 0 < a["size_in_bytes"] <= MAX_SIZE
            and type(a.get("id")) is int and a["id"] > 0, "HANDOFF_METADATA")
    if ready_digest is not None:
        created = datetime.fromisoformat(a["created_at"])
        require(created.tzinfo is not None, "HANDOFF_READY_TIME")
        stamp, now = int(created.timestamp()), int(clock())
        expires = stamp + READY_MAX_SECONDS
        require(stamp <= now + 5 and now < expires, "HANDOFF_READY_STALE")
        return a["id"], expires
    return a["id"]


def append(path, lines):
    require(path.is_absolute() and path.is_file() and not path.is_symlink(), "HANDOFF_OUTPUT")
    with path.open("a", encoding="ascii") as f:
        f.write(lines)


def main():
    import sys

    try:
        require(len(sys.argv) == 2, "HANDOFF_MODE")
        action = sys.argv[1]
        temp = Path(os.environ["RUNNER_TEMP"])
        require(temp.is_absolute() and temp.is_dir() and not temp.is_symlink(), "HANDOFF_TEMP")
        if action == "publish":
            values = format_receipt({k: os.environ[k] for k in RECEIPT_ENV})
            with (temp / "verified-reservation.json").open("x", encoding="ascii") as f:
                json.dump(values, f, separators=(",", ":"))
        elif action in ("locate", "locate-ready"):
            run = number(os.environ["GITHUB_RUN_ID"])
            head = sha(os.environ["GITHUB_SHA"])
            token = os.environ["GH_TOKEN"]
            require(bool(token), "HANDOFF_TOKEN")
            # Read-only propagation wait. It cannot reserve, claim or retry either operation.
            expected = os.environ["QA_TRUSTED_APK_SHA256"] if action == "locate-ready" else None
            deadline = time.monotonic() + WAIT_SECONDS
            while time.monotonic() < deadline:
                found = locate_once(run, head, token, ready_digest=expected)
                if found is not None:
                    if action == "locate":
                        append(Path(os.environ["GITHUB_OUTPUT"]), f"receipt_artifact_id={found}\n")
                    else:
                        append(Path(os.environ["GITHUB_OUTPUT"]), f"ready_until={found[1]}\n")
                    return 0
                time.sleep(2)
            require(False, "HANDOFF_NOT_FOUND")
        elif action == "load":
            parent = temp / "atrio-qa-v2-receipt"
            path = parent / "verified-reservation.json"
            require(parent.is_dir() and not parent.is_symlink() and path.is_file()
                    and not path.is_symlink(), "HANDOFF_FILE")
            with path.open("rb") as f:
                raw = f.read(MAX_SIZE + 1)
            require(0 < len(raw) <= MAX_SIZE, "HANDOFF_FILE")
            values = format_receipt(json.loads(raw, object_pairs_hook=unique_object))
            # Only syntactic loading here. qa_v2_stage_claim verifies signature, binding and expiry.
            append(Path(os.environ["GITHUB_ENV"]), "".join(f"{k}={values[k]}\n" for k in RECEIPT_ENV))
        else:
            require(False, "HANDOFF_MODE")
        return 0
    except (Deny, KeyError, OSError, ValueError, TypeError):
        print("QA_RECEIPT_HANDOFF_BLOCKED")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
