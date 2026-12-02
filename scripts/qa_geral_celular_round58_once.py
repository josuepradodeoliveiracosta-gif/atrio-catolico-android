"""Fail closed if the protected round 58 workflow has any other main dispatch.

The public Actions history is an operational guard, not an immutable ledger.
Never delete runs to retry issuance. No token or additional permissions needed.
"""
import json
import os
import re
import sys
from urllib.request import Request, urlopen

RUNS_URL = (
    "https://api.github.com/repos/josuepradodeoliveiracosta-gif/"
    "atrio-catolico-android/actions/workflows/qa-geral-celular-58-https.yml/runs"
    "?event=workflow_dispatch&branch=main&per_page=2"
)


def validate_history(payload, run_id, sha):
    if type(run_id) is not int or run_id <= 0 or not re.fullmatch(r"[0-9a-f]{40}", sha):
        raise ValueError("Identidade da execução inválida.")
    if not isinstance(payload, dict) or type(payload.get("total_count")) is not int:
        raise ValueError("Histórico inválido.")
    runs = payload.get("workflow_runs")
    if payload["total_count"] != 1 or not isinstance(runs, list) or len(runs) != 1:
        raise ValueError("Histórico ausente ou mais de um disparo: emissão recusada.")
    run = runs[0]
    if not isinstance(run, dict) or (
        type(run.get("id")) is not int or run["id"] != run_id
        or run.get("head_sha") != sha or run.get("head_branch") != "main"
        or run.get("event") != "workflow_dispatch"
        or type(run.get("run_attempt")) is not int or run["run_attempt"] != 1
    ):
        raise ValueError("O histórico não identifica exclusivamente a execução atual.")


def check_current_dispatch():
    if os.environ.get("GITHUB_RUN_ATTEMPT") != "1":
        raise ValueError("Reexecução recusada.")
    if os.environ.get("GITHUB_REF") != "refs/heads/main":
        raise ValueError("Referência diferente da main.")
    run_id = int(os.environ["GITHUB_RUN_ID"])
    sha = os.environ["GITHUB_SHA"]
    request = Request(RUNS_URL, headers={
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "Cache-Control": "no-cache",
        "User-Agent": "atrio-qa58-single-dispatch",
    })
    with urlopen(request, timeout=15) as response:
        if response.status != 200 or response.geturl() != RUNS_URL:
            raise ValueError("Consulta de histórico não confirmada.")
        payload = json.load(response)
    validate_history(payload, run_id, sha)


def main():
    try:
        check_current_dispatch()
    except (OSError, ValueError, KeyError, TypeError) as exc:
        # Never print response bodies, headers or credentials.
        print("Emissão 58 recusada: histórico indisponível ou não exclusivo.", file=sys.stderr)
        return 1
    print("Emissão 58: único disparo identificado no histórico consultado.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
