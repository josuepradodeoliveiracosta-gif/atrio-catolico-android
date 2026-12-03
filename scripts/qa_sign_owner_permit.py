"""On the owner's Debian, sign one prepared QA permit (no network writes)."""
import argparse
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path
from tempfile import TemporaryDirectory

from scripts.qa_presign_guard import Deny, REPO, WORKFLOW_FIELDS, unique_object
from scripts.qa_rules_snapshot import (
    ATTESTATION_FIELD, CREATION_RULESET, IMMUTABLE_RULESET, OWNER_ID,
    PERMIT_SECONDS, snapshot_digest,
)

CONTEXT = set(WORKFLOW_FIELDS) | {"repo", "attempt", "ruleset_id", "marker_sha", "scope", "environment"}


def gh_read(path, *args):
    # Never read or expose the CLI's cached authentication credential.
    env = dict(os.environ)
    for name in ("GH_TOKEN", "GITHUB_TOKEN", "GH_ENTERPRISE_TOKEN", "GITHUB_ENTERPRISE_TOKEN",
                 "GH_DEBUG", "GIT_TRACE", "GIT_CURL_VERBOSE"):
        env.pop(name, None)
    env.update(GH_PROMPT_DISABLED="1", GH_HOST="github.com")
    return subprocess.run(["gh", "api", "--hostname", "github.com", "--method", "GET", path, *args],
                          env=env, stdin=subprocess.DEVNULL, capture_output=True,
                          check=True, timeout=15).stdout


def bind_context(context, round_id, run_id, now, creation, immutable):
    if (type(context) is not dict or set(context) != CONTEXT
            or context["repo"] != REPO or context["scope"] != "qa-sign"
            or context["environment"] != "qa-emissao-assinatura-v2"
            or any(type(context[k]) is not int or context[k] <= 0
                   for k in ("round", "run_id", "workflow_id", "ruleset_id", "attempt"))
            or context["attempt"] != 1 or context["ruleset_id"] != IMMUTABLE_RULESET
            or context["round"] != round_id or context["run_id"] != run_id
            or not 60 <= round_id <= 2147483647
            or any(not isinstance(context[k], str) or not re.fullmatch(r"[0-9a-f]{40}", context[k])
                   for k in ("route_sha", "source_sha", "source_tree", "marker_sha"))):
        raise Deny("INVALID_CONTEXT")
    digest = snapshot_digest(creation, immutable, owner_read=True, now=now)
    return dict(context, issued=now, expires=now + PERMIT_SECONDS, **{ATTESTATION_FIELD: digest})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--context", type=Path, required=True,
                        help="JSON da única execução autorizada, sem issued, expires ou atestado")
    parser.add_argument("--round", type=int, required=True)
    parser.add_argument("--run", type=int, required=True)
    parser.add_argument("--supervisor-key", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path, required=True, help="diretório novo, fora do repositório")
    args = parser.parse_args()
    try:
        if os.environ.get("GITHUB_ACTIONS") == "true":
            raise Deny("OWNER_DEBIAN_ONLY")
        with args.context.open("rb") as f:
            context = json.loads(f.read(4097), object_pairs_hook=unique_object)
        if gh_read("user", "--jq", ".id").strip() != str(OWNER_ID).encode("ascii"):
            raise Deny("WRONG_GITHUB_ACCOUNT")
        rules = [json.loads(gh_read(f"repos/{REPO}/rulesets/{i}"), object_pairs_hook=unique_object)
                 for i in (CREATION_RULESET, IMMUTABLE_RULESET)]
        source = bind_context(context, args.round, args.run, int(time.time()), *rules)
        raw = json.dumps(source, sort_keys=True, separators=(",", ":")).encode("ascii")
        with TemporaryDirectory() as area:
            message = Path(area, "permit.json")
            message.write_bytes(raw)
            result = subprocess.run(["openssl", "pkeyutl", "-sign", "-rawin",
                                     "-in", str(message),
                                     "-inkey", str(args.supervisor_key.resolve(strict=True))],
                                    stdin=subprocess.DEVNULL, capture_output=True, check=True, timeout=10)
        if len(result.stdout) != 64:
            raise Deny("INVALID_SUPERVISOR_SIGNATURE")
        os.umask(0o077)
        args.output_dir.mkdir(mode=0o700)
        (args.output_dir / "permit.json").write_bytes(raw)
        (args.output_dir / "permit.sig").write_bytes(result.stdout)
        print("Comprovação assinada; nenhuma regra ou emissão foi alterada.")
    except (Deny, OSError, ValueError, subprocess.SubprocessError) as error:
        print(str(error) if isinstance(error, Deny) else "COMPROVACAO_INDISPONIVEL",
              file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
