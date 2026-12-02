"""Round 59: fail closed; retry only read-only transient queries.

History is not an immutable ledger. Never delete or repeat a dispatch.
Preflight expects zero dispatches; it is not authorization.
"""
import json
import os
import re
import sys
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

RUNS_URL = (
    "https://api.github.com/repos/josuepradodeoliveiracosta-gif/"
    "atrio-catolico-android/actions/workflows/qa-geral-celular-59-https.yml/runs"
    "?event=workflow_dispatch&branch=main&per_page=2"
)
DELAYS = (2, 4, 8)


class Refused(ValueError):
    """Only fixed diagnostic codes; never include response content."""


class Temporary(Refused):
    pass


def history_runs(payload):
    if not isinstance(payload, dict) or type(payload.get("total_count")) is not int:
        raise Refused("SCHEMA")
    total = payload["total_count"]
    runs = payload.get("workflow_runs")
    if total < 0 or not isinstance(runs, list):
        raise Refused("SCHEMA")
    if total != len(runs) and total <= 2:
        raise Refused("SCHEMA")
    return total, runs


def validate_history(payload, run_id, sha):
    if type(run_id) is not int or run_id <= 0 or not re.fullmatch(r"[0-9a-f]{40}", sha):
        raise Refused("LOCAL_IDENTITY")
    total, runs = history_runs(payload)
    if total == 0 and not runs:
        raise Temporary("NOT_VISIBLE")
    if total != 1 or len(runs) != 1:
        raise Refused("NOT_EXCLUSIVE")
    run = runs[0]
    if not isinstance(run, dict) or (
        type(run.get("id")) is not int or run["id"] != run_id
        or run.get("head_sha") != sha or run.get("head_branch") != "main"
        or run.get("event") != "workflow_dispatch"
        or type(run.get("run_attempt")) is not int or run["run_attempt"] != 1
    ):
        raise Refused("RUN_IDENTITY")


def validate_preflight(payload):
    total, runs = history_runs(payload)
    if total != 0 or runs:
        raise Refused("PREFLIGHT_NOT_EMPTY")


def fetch_history():
    request = Request(RUNS_URL, headers={
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "Cache-Control": "no-cache",
        "User-Agent": "atrio-qa59-single-dispatch",
    })
    try:
        with urlopen(request, timeout=15) as response:
            if response.geturl() != RUNS_URL:
                raise Refused("REDIRECT")
            if response.status != 200:
                raise Refused("HTTP_UNEXPECTED")
            try:
                return json.load(response)
            except (ValueError, UnicodeError):
                raise Refused("JSON") from None
    except HTTPError as exc:
        if exc.code in (404, 429, 500, 502, 503, 504):
            raise Temporary("HTTP_" + str(exc.code)) from None
        raise Refused("HTTP_" + str(exc.code)) from None
    except (URLError, TimeoutError, OSError):
        raise Temporary("NETWORK") from None


def check_current_dispatch(preflight=False):
    if os.environ.get("GITHUB_REF") != "refs/heads/main":
        raise Refused("LOCAL_REF")
    if os.environ.get("GITHUB_RUN_ATTEMPT") != "1":
        raise Refused("LOCAL_ATTEMPT")
    if preflight:
        if os.environ.get("GITHUB_EVENT_NAME") != "push":
            raise Refused("LOCAL_EVENT")
        validate = validate_preflight
    else:
        if os.environ.get("GITHUB_EVENT_NAME") != "workflow_dispatch":
            raise Refused("LOCAL_EVENT")
        try:
            run_id = int(os.environ["GITHUB_RUN_ID"])
            sha = os.environ["GITHUB_SHA"]
        except (ValueError, KeyError):
            raise Refused("LOCAL_IDENTITY") from None
        if run_id <= 0 or not re.fullmatch(r"[0-9a-f]{40}", sha):
            raise Refused("LOCAL_IDENTITY")
        validate = lambda payload: validate_history(payload, run_id, sha)
    for index in range(len(DELAYS) + 1):
        try:
            validate(fetch_history())
            return
        except Temporary as exc:
            if index == len(DELAYS):
                raise
            print("Consulta temporariamente indisponivel:", str(exc), file=sys.stderr)
            sleep(DELAYS[index])


def main():
    args = sys.argv[1:]
    if args not in ([], ["--preflight"]):
        print("Emissao 59 recusada: ARGUMENTS", file=sys.stderr)
        return 1
    try:
        check_current_dispatch(preflight=bool(args))
    except Refused as exc:
        print("Emissao 59 recusada:", str(exc), file=sys.stderr)
        return 1
    except (OSError, ValueError, KeyError, TypeError):
        print("Emissao 59 recusada: UNEXPECTED", file=sys.stderr)
        return 1
    print("Preflight 59: historico vazio confirmado; nao autoriza emissao." if args
          else "Emissao 59: unico disparo identificado no historico consultado.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
