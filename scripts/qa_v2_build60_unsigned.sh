#!/usr/bin/env bash
# Preparação do QA60 sem assinatura: reutiliza apenas as funções de isolamento Linux.
source scripts/qa_geral_celular_build59_https.sh

set -euo pipefail
set +x
umask 077

candidate="${1:?Checkout do candidato ausente}"
sha="${2:?SHA do candidato ausente}"
tree="${3:?Árvore do candidato ausente}"
output="${4:?Destino do APK ausente}"
test ! -e "$output"
test ! -L "$output"
python3 -m scripts.qa_geral_celular_round42 source "$candidate" "$sha" "$tree"

sandbox="$(mktemp -d /tmp/qa60-v2-build.XXXXXX)"
builder="qa60-${sandbox##*.}"
builder_uid=
cleanup() {
    if [[ -n "$builder_uid" ]]; then
        kill_build_processes "$builder_uid"
        sudo userdel "$builder"
    fi
    sudo rm -rf -- "$sandbox"
}
trap cleanup EXIT
chmod 0711 "$sandbox"
mkdir "$sandbox/source" "$sandbox/home" "$sandbox/out" "$sandbox/home/tmp"
gradle_bin="$(readlink -f "$(command -v gradle)")"
gradle_root="$(dirname "$(dirname "$gradle_bin")")"
test -f "$gradle_root/lib/gradle-launcher-8.13.jar"
mkdir "$sandbox/gradle"
cp -a "$gradle_root/." "$sandbox/gradle/"
chmod -R a+rX,go-w "$sandbox/gradle"
git -C "$candidate" archive "$sha" -- . ':(exclude)app/google-services.json' |
    tar -x -C "$sandbox/source"

: "${ATRIO_QA_CELULAR_GOOGLE_SERVICES_JSON:?Configuração de QA ausente}"
test ! -e "$sandbox/home/firebase.json"
(set -o noclobber; printf '%s' "$ATRIO_QA_CELULAR_GOOGLE_SERVICES_JSON" > "$sandbox/home/firebase.json")
python3 scripts/qa_geral_remote_build_gate.py --registered "$sandbox/home/firebase.json"
unset ATRIO_QA_CELULAR_GOOGLE_SERVICES_JSON

sudo useradd --system --no-create-home --home-dir "$sandbox/home" --shell /usr/sbin/nologin "$builder"
builder_uid="$(id -u "$builder")"
sudo chown -R "$builder_uid" "$sandbox/source" "$sandbox/home" "$sandbox/out"
sudo -u "$builder" -- test ! -w "${GITHUB_WORKSPACE:?Área do workflow ausente}"
sudo -u "$builder" -- test ! -w "${RUNNER_TEMP:?Área privada do runner ausente}"
sudo -u "$builder" -- test -x "$sandbox/gradle/bin/gradle"
sudo -u "$builder" -- test ! -w "$sandbox/gradle/bin/gradle"
printf 'Build isolado: UID %s, staging %s\n' "$builder_uid" "$sandbox"
echo 'Gradle 8.13 somente leitura. Usuário do build sem escrita no workspace GitHub e na área privada do runner.'
sudo -u "$builder" -- env -i \
    HOME="$sandbox/home" PATH="$sandbox/gradle/bin:$PATH" TMPDIR="$sandbox/home/tmp" \
    JAVA_HOME="$JAVA_HOME" ANDROID_HOME="$ANDROID_HOME" \
    bash -c '
        set -euo pipefail
        test "$(gradle --version | grep -Fx "Gradle 8.13")" = "Gradle 8.13"
        cd "$1/source"
        config=app/src/qaGeral/google-services.json
        test ! -e "$config" && test ! -L "$config"
        install -m 600 "$HOME/firebase.json" "$config"
        rm -f -- "$HOME/firebase.json"
        python3 scripts/qa_geral_remote_build_gate.py --registered "$config"
        app_id="$(python3 -c "from scripts.qa_geral_remote_build_gate import REGISTERED_APP_ID; print(REGISTERED_APP_ID)")"
        ATRIO_QA_GERAL_BUILD=1 ATRIO_QA_GERAL_REMOTE_BUILD=1 \
        ATRIO_QA_GERAL_CELULAR_FUNCIONAL=1 ATRIO_QA_GERAL_CELULAR_RODADA60=1 \
        ATRIO_QA_GERAL_CELULAR_APP_ID="$app_id" \
            gradle :app:assembleQaGeral --no-daemon --max-workers=2
        shopt -s nullglob
        apks=(app/build/outputs/apk/qaGeral/*.apk)
        test "${#apks[@]}" -eq 1 && test -s "${apks[0]}"
        "$ANDROID_HOME/build-tools/36.0.0/zipalign" -P 16 4 "${apks[0]}" "$1/out/unsigned.apk"
    ' bash "$sandbox"
transfer_unsigned_apk "$builder_uid" "$sandbox/out/unsigned.apk" "$output"
