#!/usr/bin/env bash
# Preserve the functional test exit status and fail if visual evidence is missing.
set -euo pipefail
cd "$(dirname "$0")/.."
[[ "${ATRIO_QA_SUITE:-}" == AtrioNavigationPreviewEmulatorUiTest &&
   "${ATRIO_QA_NAVIGATION_PREVIEW:-}" == 1 &&
   "${ATRIO_QA_GERAL_REMOTE_BUILD:-}" != 1 &&
   "${ATRIO_QA_FIREBASE_PROJECT:-}" == demo-atrio-v11 ]] || {
  echo "Capturas permitidas somente na suíte focal isolada." >&2
  exit 2
}
status=0
bash scripts/run-qa-android-emulator.sh || status=$?
out=qa-android-suite-results/navigation-preview
mkdir -p "$out"
adb pull /data/local/tmp/atrio-navigation-preview/. "$out/" || status=1
for screen in 01-inicio 02-chat 03-loja 04-canais 05-perfil 06-publicar 07-mural; do
  if [[ ! -s "$out/$screen.png" ]]; then
    echo "Captura ausente: $screen" >&2
    status=1
  fi
done
if [[ "$status" == 0 ]]; then
  (cd "$out" && sha256sum -- 01-inicio.png 02-chat.png 03-loja.png 04-canais.png 05-perfil.png 06-publicar.png 07-mural.png > SHA256SUMS)
fi
exit "$status"
