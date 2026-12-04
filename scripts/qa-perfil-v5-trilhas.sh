#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
test "${ATRIO_QA_FIREBASE_PROJECT:-}" = demo-atrio-v11
test "${ATRIO_QA_PROFILE_V5:-}" = 1
test -z "${GOOGLE_APPLICATION_CREDENTIALS:-}${ATRIO_PUSH_WORKER_URL:-}"
test "${ATRIO_QA_GERAL_REMOTE_BUILD:-0}" = 0
test "${ATRIO_QA_GERAL_PUSH_BUILD:-0}" = 0
test ! -e app/google-services.json
(
  cd tests/security
  exec ./node_modules/.bin/firebase emulators:start --only auth,firestore --project demo-atrio-v11
) > qa-v5-firebase.log 2>&1 & fb=$!
cleanup() { kill "$fb" 2>/dev/null || true; }
trap cleanup EXIT
for i in {1..50}; do
  kill -0 "$fb"
  if curl -sS --max-time 2 -o /dev/null http://127.0.0.1:9099/ &&
    curl -sS --max-time 2 -o /dev/null http://127.0.0.1:8089/; then break; fi
  sleep 2
done
curl -sS --max-time 2 -o /dev/null http://127.0.0.1:9099/
curl -sS --max-time 2 -o /dev/null http://127.0.0.1:8089/
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8089 tcp:8089
adb shell wm size 600x1080
adb shell wm density 240
bash scripts/qa-android-prebuild.sh await
adb install app/build/outputs/apk/qaGeral/app-qaGeral.apk
adb install app/build/outputs/apk/androidTest/qaGeral/app-qaGeral-androidTest.apk
adb shell am instrument -w -r -e class br.com.atriocatolico.ProfileV5TrailsConnectivityTest \
  br.com.atriocatolico.qageral.celular.test/br.com.atriocatolico.QaAndroidTestRunner | tee qa-v5-trilhas.txt
adb logcat -d -s PerfilV5Check:I
grep -Fq 'OK (2 tests)' qa-v5-trilhas.txt
