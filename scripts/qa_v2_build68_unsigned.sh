#!/usr/bin/env bash
# Preparação do QA68 sem assinatura: reutiliza apenas as funções de isolamento Linux.
set -euo pipefail
source scripts/qa_geral_celular_build59_https.sh

set -euo pipefail
set +x
umask 077

candidate="${1:?Checkout do candidato ausente}"
sha="${2:?SHA do candidato ausente}"
tree="${3:?Árvore do candidato ausente}"
output="${4:?Destino do APK ausente}"
overlay="${5:?Arquivo de overlay privado do Perfil V5 ausente}"
test ! -e "$output"
test ! -L "$output"
python3 -m scripts.qa_geral_celular_round42 source "$candidate" "$sha" "$tree"

sandbox="$(mktemp -d /tmp/qa68-v2-build.XXXXXX)"
builder="qa68-${sandbox##*.}"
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

# Aceita somente o pacote privado já conferido. Nunca extrai caminhos livres do ZIP.
python3 - "$overlay" "$sandbox/source" <<'PY'
import hashlib
import io
from pathlib import Path
import sys
import zipfile

source = Path(sys.argv[1])
if not source.is_file() or source.is_symlink():
    raise SystemExit("Overlay privado inválido")
with source.open("rb") as zipped:
    contents = zipped.read(512_001)
if len(contents) > 512_000:
    raise SystemExit("Overlay acima do limite")
if hashlib.sha256(contents).hexdigest() != (
    "422884175b5a3c34fc4aa57ccc564b35c53a0f526783c695886ddbcdd3f3c9cd"
):
    raise SystemExit("Overlay diferente do pacote aprovado")

folder = "app/src/qaGeral/res/drawable-nodpi"
motifs = {"advento", "natal", "comum", "quaresma", "triduo", "pascal", "institucional"}
expected = {f"{folder}/perfil_v5_vitral_{m}.webp" for m in motifs}
root = Path(sys.argv[2]).resolve(strict=True)
target = root / folder
target.mkdir(parents=True, exist_ok=True)
if target.resolve(strict=True) != target:
    raise SystemExit("Destino do overlay fora do checkout")
with zipfile.ZipFile(io.BytesIO(contents)) as bundle:
    entries = bundle.infolist()
    if len(entries) != len(expected) or {entry.filename for entry in entries} != expected:
        raise SystemExit("O overlay precisa conter somente os sete vitrais")
    for entry in entries:
        if not 0 < entry.file_size <= 120_000:
            raise SystemExit("Tamanho de vitral fora do limite")
        path = root / entry.filename
        with path.open("xb") as output:
            output.write(bundle.read(entry))
print("Overlay privado validado: sete vitrais.")
PY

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
        config_dir=app/src/qaGeral
        config="$config_dir/google-services.json"
        if [[ ! -d "$config_dir" || "$(realpath -e -- "$config_dir")" != "$1/source/$config_dir" ||
              -e "$config" || -L "$config" ]]; then
            echo "Destino da configuração de QA já existe ou não está no checkout isolado." >&2
            exit 2
        fi
        install -m 600 "$HOME/firebase.json" "$config"
        rm -f -- "$HOME/firebase.json"
        python3 scripts/qa_geral_remote_build_gate.py --registered "$config"
        app_id="$(python3 -c "from scripts.qa_geral_remote_build_gate import REGISTERED_APP_ID; print(REGISTERED_APP_ID)")"
        ATRIO_QA_GERAL_BUILD=1 ATRIO_QA_GERAL_REMOTE_BUILD=1 \
        ATRIO_QA_GERAL_CELULAR_FUNCIONAL=1 ATRIO_QA_GERAL_CELULAR_RODADA68=1 ATRIO_QA_CELULAR_NAVIGATION=1 ATRIO_QA_PROFILE_V5=1 ATRIO_QA_PROFILE_V6=1 \
        ATRIO_QA_GERAL_CELULAR_APP_ID="$app_id" \
            gradle :app:assembleQaGeral --no-daemon --max-workers=2
        mapfile -t configs < <(find app/build/generated -type f -path "*/br/com/atriocatolico/BuildConfig.java")
        if [[ "${#configs[@]}" -ne 1 ]] ||
           ! grep -Eq "boolean ATRIO_QA_CELULAR_NAVIGATION[[:space:]]*=[[:space:]]*true[[:space:]]*;" "${configs[0]}"; then
            echo "BuildConfig do QA68 deve ativar a navegação e o Feed 2.0." >&2
            exit 2
        fi
        grep -Eq "boolean ATRIO_QA_PROFILE_V5_FUNCTIONAL[[:space:]]*=[[:space:]]*true[[:space:]]*;" "${configs[0]}"
        grep -Eq "boolean ATRIO_QA_PROFILE_V6[[:space:]]*=[[:space:]]*true[[:space:]]*;" "${configs[0]}"
        grep -Eq "boolean ATRIO_QA_GERAL_PUSH[[:space:]]*=[[:space:]]*false[[:space:]]*;" "${configs[0]}"
        shopt -s nullglob
        apks=(app/build/outputs/apk/qaGeral/*.apk)
        if [[ "${#apks[@]}" -ne 1 ]]; then
            echo "Esperado exatamente um APK de QA." >&2
            exit 2
        fi
        apk="${apks[0]}"
        if [[ ! -f "$apk" || ! -s "$apk" || -L "$apk" ||
              "$(realpath -e -- "$apk")" != "$1/source/$apk" ||
              "$(realpath -e -- "$1/out")" != "$1/out" ]]; then
            echo "APK ou destino fora da área isolada." >&2
            exit 2
        fi
        "$ANDROID_HOME/build-tools/36.0.0/zipalign" -P 16 4 "$apk" "$1/out/unsigned.apk"
    ' bash "$sandbox"
wait_for_build_exit "$builder_uid"
raw="$sandbox/out/unsigned.apk"
if [[ "$(sudo realpath -e -- "$raw")" != "$raw" ]]; then
    echo 'APK fora da área privada de build.' >&2
    exit 2
fi
transfer_unsigned_apk "$builder_uid" "$raw" "$output"
