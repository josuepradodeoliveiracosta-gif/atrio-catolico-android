#!/usr/bin/env python3
"""Offline, pinned public source composition. Never publish or read private snapshots."""
import argparse
import hashlib
import os
from pathlib import Path
from guardian_qa_compose_rules import compose, structure, IDENTITY_GUARD, MARKER
ROOT = Path(__file__).resolve().parents[1]
BASE = "54cab49f7c779732ca0489f3552e1b6c1bf84414"
def blob(data):
    return hashlib.sha1(("blob "+str(len(data))+"\0").encode()+data).hexdigest()
def validate_composed(legacy, boundary, result, n):
    """Validate exactly two sibling database matches; keep single-root input parser strict."""
    delimiter = "\n  // " + MARKER + "\n  "
    if result.count(delimiter) != 1:
        raise ValueError("composition_marker_count")
    left, right = result.split(delimiter, 1)
    _, before = structure(legacy)
    _, guarded = structure(left + "\n}")
    _, extra = structure(boundary)
    _, appended = structure("rules_version = '2'; service cloud.firestore {\n" + right)
    if appended != extra:
        raise ValueError("boundary_changed")
    if n != before.count("allow") or guarded.count("allow") != n or left.count(IDENTITY_GUARD) != n:
        raise ValueError("legacy_guard_count")
    if result.count(IDENTITY_GUARD) != n:
        raise ValueError("unexpected_guard_count")
    # The original compositor enforces each allow and its exact guard; the
    # split validation above checks both roots independently, not a relaxed parser.

def candidate():
    raw = (ROOT/"firestore.rules").read_bytes()
    if blob(raw) != BASE:
        raise ValueError("public_baseline_changed")
    boundary = (ROOT/"tests/security/guardian-identity-shadow.rules").read_text()
    result, n = compose(raw.decode("utf-8"), boundary)
    validate_composed(raw.decode("utf-8"), boundary, result, n)
    return result, n
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--out",type=Path,required=True)
    a=p.parse_args()
    if a.out.resolve().is_relative_to(ROOT) or a.out.exists():
        raise SystemExit("exclusive_output_outside_checkout_required")
    result,n=candidate()
    with os.fdopen(os.open(a.out,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600),"w",encoding="utf-8") as f:
        f.write(result)
    print("LEGACY_ALLOWS_GUARDED:",n)
    print("CANDIDATE_SHA256:",hashlib.sha256(result.encode()).hexdigest())
    print("EMULATOR_ONLY; NO_GO_DEPLOY")
if __name__=="__main__":main()
