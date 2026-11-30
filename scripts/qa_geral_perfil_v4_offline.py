#!/usr/bin/env python3
"""Offline only: derive a narrow Profile V4 policy from the audited QA release.
No network, credentials, deployment, or modification of source files.
Never commit the remote input or generated output.
"""
import argparse
import hashlib
import os
from pathlib import Path

REMOTE_SHA = "74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568"
SOURCE_BLOB = "54cab49f7c779732ca0489f3552e1b6c1bf84414"
PUBLIC = "    match /public_profiles/{uid} {"
PRIVATE = "    match /users/{uid}/private/account {"
HELPERS = "    function v3InterestKeys() {"
PREFS = "    match /users/{uid}/private/preferences {"
WITHDRAW = "    function v3WithdrawalPreservesPublicProfile(uid) {"
V3 = "    match /users/{uid}/private/profile_v3 {"

def sha(data):
    return hashlib.sha256(data).hexdigest()

def blob(data):
    return hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()

def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError("unexpected anchor")
    return text.replace(old, new, 1)

def section(text, anchor):
    if text.count(anchor) != 1:
        raise ValueError("unexpected section")
    start = text.index(anchor)
    end = text.index("\n    }\n", start) + len("\n    }\n")
    return text[start:end]

def build(remote_bytes, source_bytes):
    if sha(remote_bytes) != REMOTE_SHA or blob(source_bytes) != SOURCE_BLOB:
        raise ValueError("unreviewed input")
    remote = remote_bytes.decode("utf-8")
    source = source_bytes.decode("utf-8")
    for guard in (
        "    function me(uid) { return qaOwner(uid); }",
        "    function signedIn() { return qaTester(); }",
        "    function emailVerificationAllowsCommunityAccess() { return qaTester(); }",
        "    function qaForumOpen() {",
        "    match /{document=**} {\n      allow read, write: if false;\n    }",
    ):
        if remote.count(guard) != 1:
            raise ValueError("missing boundary")
    for anchor in (HELPERS, PREFS, WITHDRAW, V3):
        if anchor in remote:
            raise ValueError("existing V3 rules")
    old_public = section(remote, PUBLIC)
    if "allow get: if qaReader() && qaMemberUid(uid);" not in old_public:
        raise ValueError("public reader boundary changed")
    helpers = source[source.index(HELPERS):source.index(PUBLIC)]
    # Do not allow new links to posts of non-QA users or a retired forum.
    helpers = once(helpers,
        "|| (emailVerificationAllowsCommunityAccess() && existsAfter(post)\n          && validId(getAfter(post).data.uid)",
        "|| (qaForumOpen() && emailVerificationAllowsCommunityAccess() && existsAfter(post)\n          && qaMemberUid(getAfter(post).data.uid)\n          && validId(getAfter(post).data.uid)")
    public = section(source, PUBLIC)
    public = once(public, "allow get: if signedIn();",
        "allow get: if qaReader() && qaMemberUid(uid);")
    public = once(public, "        && request.resource.data.joinedAt ==\n",
        "        && request.resource.data.joinedAt is timestamp\n        && request.resource.data.joinedAt ==\n")
    extra = "\n".join(section(source, x) for x in (PREFS, WITHDRAW, V3)) + "\n"
    new_public = helpers + public
    candidate = once(remote, old_public, new_public)
    candidate = once(candidate, PRIVATE, extra + PRIVATE)
    if once(once(candidate, new_public, old_public), extra + PRIVATE, PRIVATE) != remote:
        raise ValueError("unexpected modifications")
    if len(candidate.encode("utf-8")) > 240000:
        raise ValueError("size limit")
    return candidate.encode("utf-8")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--baseline", type=Path, required=True)
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    os.umask(0o077)
    if args.out.exists() or args.out.is_symlink():
        raise SystemExit("OUTPUT_EXISTS")
    try:
        original = args.baseline.read_bytes()
        candidate = build(original, args.source.read_bytes())
        with args.out.open("xb") as file:
            file.write(candidate)
    except (ValueError, OSError) as error:
        raise SystemExit("CANDIDATE_BLOCKED: " + str(error)) from None
    print("BASELINE_SHA256=" + sha(original))
    print("CANDIDATE_SHA256=" + sha(candidate))
    print("SCOPE_REVERSIBLE=OK")
    print("DEPLOY=NOT_PERFORMED")

if __name__ == "__main__":
    main()
