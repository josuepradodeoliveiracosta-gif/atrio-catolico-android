"""Inactive QA ledger candidate. No CLI; never import from an active workflow yet."""
import json
import re
from dataclasses import asdict, dataclass


class Refused(ValueError):
    """Fixed diagnostic codes only."""


PREFIX = "atrio-qa-consumed-"
REPO = "josuepradodeoliveiracosta-gif/atrio-catolico-android"


@dataclass(frozen=True)
class Claim:
    round: int
    run_id: int
    workflow_id: int
    route_sha: str
    source_sha: str
    source_tree: str
    attempt: int = 1

    def __post_init__(self):
        # 58 and 59 are consumed by their historical attempts; never reopen them.
        if type(self.round) is not int or not 60 <= self.round <= 2147483647:
            raise Refused("ROUND")
        if any(type(x) is not int or x <= 0 for x in (self.run_id, self.workflow_id)):
            raise Refused("IDENTITY")
        if type(self.attempt) is not int or self.attempt != 1:
            raise Refused("ATTEMPT")
        for value in (self.route_sha, self.source_sha, self.source_tree):
            if not isinstance(value, str) or not re.fullmatch(r"[0-9a-f]{40}", value):
                raise Refused("SHA")

    @property
    def tag(self):
        return PREFIX + str(self.round)

    @property
    def ref(self):
        return "refs/tags/" + self.tag

    @property
    def message(self):
        return json.dumps({"schema": 1, "repo": REPO, **asdict(self)}, sort_keys=True, separators=(",", ":"))


def validate_ruleset(ruleset, expected_id):
    if type(expected_id) is not int or expected_id <= 0 or not isinstance(ruleset, dict):
        raise Refused("PROTECTION")
    # GitHub omits bypass_actors without write access to the ruleset.
    # Missing visibility is not evidence of an empty bypass list.
    if "bypass_actors" not in ruleset:
        raise Refused("PROTECTION_UNVERIFIABLE")
    if (ruleset.get("id") != expected_id or ruleset.get("target") != "tag"
            or ruleset.get("source_type") != "Repository" or ruleset.get("source") != REPO
            or ruleset.get("enforcement") != "active" or ruleset.get("bypass_actors") != []
            or ruleset.get("conditions") != {"ref_name": {"include": ["refs/tags/" + PREFIX + "*"], "exclude": []}}):
        raise Refused("PROTECTION")
    rules = ruleset.get("rules")
    if not isinstance(rules, list) or any(not isinstance(x, dict) for x in rules):
        raise Refused("PROTECTION")
    if not {"update", "deletion"}.issubset({x.get("type") for x in rules}):
        raise Refused("PROTECTION")


def validate_run(run, claim):
    if not isinstance(run, dict) or any(run.get(k) != v for k, v in {
        "id": claim.run_id, "workflow_id": claim.workflow_id, "head_sha": claim.route_sha,
        "head_branch": "main", "event": "workflow_dispatch", "run_attempt": 1,
    }.items()):
        raise Refused("RUN_IDENTITY")
    if any(type(run.get(k)) is not int for k in ("id", "workflow_id", "run_attempt")):
        raise Refused("RUN_IDENTITY")


def verify_tag(tag, claim):
    if (not isinstance(tag, dict) or tag.get("tag") != claim.tag
            or tag.get("message") != claim.message or not isinstance(tag.get("object"), dict)
            or tag["object"].get("type") != "commit" or tag["object"].get("sha") != claim.route_sha
            or not isinstance(tag.get("sha"), str) or not re.fullmatch(r"[0-9a-f]{40}", tag["sha"])):
        raise Refused("RECEIPT")
    return tag["sha"]


def verify_ref(ref, claim, tag_sha):
    if (not isinstance(ref, dict) or ref.get("ref") != claim.ref
            or not isinstance(ref.get("object"), dict) or ref["object"].get("type") != "tag"
            or ref["object"].get("sha") != tag_sha):
        raise Refused("RECEIPT")


def verify(api, claim, ruleset_id, tag_sha):
    """Read-only gate before build and sign; claim must come from trusted job context."""
    validate_ruleset(api.ruleset(ruleset_id), ruleset_id)
    validate_run(api.run(claim.run_id), claim)
    if not isinstance(tag_sha, str) or not re.fullmatch(r"[0-9a-f]{40}", tag_sha):
        raise Refused("RECEIPT")
    verify_ref(api.ref(claim.ref), claim, tag_sha)
    if verify_tag(api.tag(tag_sha), claim) != tag_sha:
        raise Refused("RECEIPT")


def consume(api, claim, ruleset_id):
    """Only a successful atomic CREATE is a grant. Never retry a mutation or adopt a prior claim."""
    validate_ruleset(api.ruleset(ruleset_id), ruleset_id)
    validate_run(api.run(claim.run_id), claim)
    tag_sha = verify_tag(api.create_tag(claim.tag, claim.message, claim.route_sha), claim)
    # Adapter contract: returns only on HTTP 201; all other/ambiguous outcomes raise.
    verify_ref(api.create_ref(claim.ref, tag_sha), claim, tag_sha)
    verify(api, claim, ruleset_id, tag_sha)
    return tag_sha


class GitHubAPI:
    """Fixed-host REST adapter. No automatic retries, redirects or environment credentials."""
    def __init__(self, token=None, connection_factory=None):
        from http.client import HTTPSConnection
        self._token = token
        self._connect = connection_factory or HTTPSConnection

    def _request(self, method, path, expected, payload=None):
        from http.client import HTTPException
        if method == "POST" and not self._token:
            raise Refused("WRITE_NOT_AUTHORIZED")
        headers = {"Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28",
                   "User-Agent": "atrio-qa-ledger", "Cache-Control": "no-cache"}
        if self._token:
            headers["Authorization"] = "Bearer " + self._token
        body = None
        if payload is not None:
            body = json.dumps(payload, separators=(",", ":")).encode()
            headers["Content-Type"] = "application/json"
        conn = None
        try:
            conn = self._connect("api.github.com", timeout=15)
            conn.request(method, "/repos/" + REPO + path, body=body, headers=headers)
            response = conn.getresponse()
            if response.status != expected:
                raise Refused("HTTP_" + str(response.status))
            raw = response.read(1048577)
            if len(raw) > 1048576:
                raise Refused("RESPONSE_SIZE")
            return json.loads(raw)
        except Refused:
            raise
        except (OSError, HTTPException, ValueError, TypeError):
            raise Refused("UNKNOWN_WRITE_OUTCOME" if method == "POST" else "READ_FAILED") from None
        finally:
            if conn is not None:
                conn.close()

    def ruleset(self, identity):
        if type(identity) is not int or identity <= 0:
            raise Refused("IDENTITY")
        return self._request("GET", "/rulesets/" + str(identity), 200)

    def run(self, identity):
        if type(identity) is not int or identity <= 0:
            raise Refused("IDENTITY")
        return self._request("GET", "/actions/runs/" + str(identity), 200)

    @staticmethod
    def _tag_name(name):
        if not isinstance(name, str) or not re.fullmatch(PREFIX + r"[1-9][0-9]*", name):
            raise Refused("REF")
        if not 60 <= int(name[len(PREFIX):]) <= 2147483647:
            raise Refused("ROUND")
        return name

    @staticmethod
    def _sha(value):
        if not isinstance(value, str) or not re.fullmatch(r"[0-9a-f]{40}", value):
            raise Refused("SHA")
        return value

    def create_tag(self, name, message, target):
        return self._request("POST", "/git/tags", 201, {"tag": self._tag_name(name),
            "message": message, "object": self._sha(target), "type": "commit"})

    def create_ref(self, ref, sha):
        if not isinstance(ref, str) or not ref.startswith("refs/tags/"):
            raise Refused("REF")
        self._tag_name(ref[len("refs/tags/"):])
        return self._request("POST", "/git/refs", 201, {"ref": ref, "sha": self._sha(sha)})

    def ref(self, ref):
        if not isinstance(ref, str) or not ref.startswith("refs/tags/"):
            raise Refused("REF")
        return self._request("GET", "/git/ref/tags/" + self._tag_name(ref[len("refs/tags/"):]), 200)

    def tag(self, sha):
        return self._request("GET", "/git/tags/" + self._sha(sha), 200)
