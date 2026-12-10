#!/usr/bin/env bash
# Gera somente um candidato local; jamais publica regras ou consulta o Firebase.
set -euo pipefail
cd "$(dirname "$0")/../../.."
[[ "$(git hash-object firestore.rules)" == 7d872085576c6d2731c5824a3e180b68671c2e15 ]] ||
  { echo "Mudou a base de regras: revise a composição do piloto Spark." >&2; exit 2; }
tmp=$(mktemp -d)
trap 'rm -f -- "$tmp/firestore.rules"; rmdir -- "$tmp"' EXIT
case "${1:-}" in
  "") source=firestore.rules ;;
  --parity)
    node firebase/qa-general/compose-parity-rules.mjs
    source=tests/security/qa-parity.generated.rules
    ;;
  *) exit 2 ;;
esac
cp -- "$source" "$tmp/firestore.rules"
patch --batch --forward --no-backup-if-mismatch --fuzz=0 --reject-file=- -d "$tmp" -p1 < firebase/qa-general/lacos-spark/firestore.patch
install -m 600 "$tmp/firestore.rules" tests/security/firestore.spark.generated.rules
