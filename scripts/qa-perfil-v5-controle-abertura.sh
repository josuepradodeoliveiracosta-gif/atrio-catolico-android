set -euo pipefail
test ! -e app/google-services.json
test ! -e app/src/qaGeral/google-services.json
(cd tests/security && node prepare.mjs && exec ./node_modules/.bin/firebase emulators:start --only auth,firestore --project demo-atrio-v11) > qa-welcome-firebase.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for i in {1..50}; do
  kill -0 "$pid"
  if curl -sS --max-time 2 -o /dev/null http://127.0.0.1:9099/ &&
    curl -sS --max-time 2 -o /dev/null http://127.0.0.1:8089/; then break; fi
  sleep 2
done
curl -sS --max-time 2 -o /dev/null http://127.0.0.1:9099/
curl -sS --max-time 2 -o /dev/null http://127.0.0.1:8089/
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8089 tcp:8089
bash scripts/qa-android-prebuild.sh await
adb install app/build/outputs/apk/qaGeral/app-qaGeral.apk
adb install app/build/outputs/apk/androidTest/qaGeral/app-qaGeral-androidTest.apk
adb shell am instrument -w -r -e class 'br.com.atriocatolico.WelcomeVitralUiTest#realWelcomeNavigatesToLoginAndRegistrationInAllSixSeasons' \
  br.com.atriocatolico.qageral.test/br.com.atriocatolico.QaAndroidTestRunner | tee qa-welcome-result.log
grep -Fq 'OK (1 test)' qa-welcome-result.log
