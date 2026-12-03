"""Stage the new QA Geral keystore from the owner's interactive Termux session."""
import argparse
import base64
import getpass
import hashlib
import hmac
import json
import os
import subprocess
import sys
from pathlib import Path

from scripts.qa_presign_guard import Deny, REPO, require
from scripts.qa_rules_snapshot import OWNER_ID
from scripts.qa_v2_apk_from_claim import QA_CERT

TARGET = "qa-emissao-assinatura-v2"
TARGET_ID = 29450417482
LEGACY = "qa-geral-celular-assinatura"
CLOSED_WORKFLOW_BLOBS = {
    "qa-single-signing-candidate.yml": "f981ed12e56845ac7b45013d47e70f0d571be16c",
    "qa-emissao-qa-autorizada.yml": "42d884140e627adc132894582d601c63a050142b",
}
KEYS = ("ATRIO_QA_V2_KEYSTORE_BASE64", "ATRIO_QA_V2_KEY_ALIAS",
        "ATRIO_QA_V2_STORE_PASSWORD", "ATRIO_QA_V2_KEY_PASSWORD")
API = f"repos/{REPO}"


def clean_env():
    return {k: v for k, v in os.environ.items() if k not in {
        "GH_TOKEN", "GITHUB_TOKEN", "GH_ENTERPRISE_TOKEN", "GITHUB_ENTERPRISE_TOKEN",
        "GH_DEBUG", "GIT_TRACE", "GIT_CURL_VERBOSE", "JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS",
        "JDK_JAVA_OPTIONS", "CLASSPATH"}}


def gh(*arguments, payload=None):
    return subprocess.run(["gh", *arguments], input=payload, capture_output=True,
                          check=True, timeout=20, env=dict(clean_env(), GH_HOST="github.com",
                                                             GH_PROMPT_DISABLED="1")).stdout


def fetch(path):
    return json.loads(gh("api", "--hostname", "github.com", "--method", "GET", path))


def check_boundaries():
    require(fetch("user").get("id") == OWNER_ID, "CONTA_GITHUB_INCORRETA")
    def policy(name):
        core = f"{API}/environments/{name}"
        return fetch(core), fetch(core+"/deployment-branch-policies").get("branch_policies", [])
    new, branches = policy(TARGET)
    old, legacy = policy(LEGACY)
    approvals = [x for x in new.get("protection_rules", []) if x.get("type") == "required_reviewers"]
    require(new.get("id") == TARGET_ID and len(approvals) == 1 and
            [(x.get("type"), x.get("reviewer", {}).get("id")) for x in approvals[0]["reviewers"]]
            == [("User", OWNER_ID)] and
            new.get("deployment_branch_policy") == {"protected_branches":False, "custom_branch_policies":True}
            and [(x.get("name"),x.get("type")) for x in branches] == [("main","branch")],
            "AMBIENTE_NOVO_FORA_DA_POLITICA")
    require(old.get("deployment_branch_policy") == {"protected_branches":False, "custom_branch_policies":True}
            and [(x.get("name"),x.get("type")) for x in legacy]
                == [("qa-emissao-legada-bloqueada","branch")], "ASSINATURA_LEGADA_NAO_ISOLADA")
    # Confirm this remains a staging operation, not an implicit release.
    ref = fetch(API+"/branches/main")["commit"]["sha"]
    for filename, pinned_blob in CLOSED_WORKFLOW_BLOBS.items():
        obj = fetch(f"{API}/contents/.github/workflows/{filename}?ref={ref}")
        raw = base64.b64decode(obj["content"])
        # Match the exact reviewed workflow bytes, not occurrences in comments.
        git_blob = hashlib.sha1(f"blob {len(raw)}\x00".encode("ascii") + raw,
                                usedforsecurity=False).hexdigest()
        require(obj.get("sha") == pinned_blob and git_blob == pinned_blob,
                "ROTA_DESATIVADA_NAO_CONFIRMADA")


def write_credentials(keystore, alias, store_password, key_password):
    require(keystore.is_file() and not keystore.is_symlink(), "ARQUIVO_LOCAL_NAO_ENCONTRADO")
    with keystore.open("rb") as handle:
        buf = handle.read(1048577)
    require(0 < len(buf) <= 49152, "TAMANHO_COFRE_FORA_DO_LIMITE_GITHUB")
    cert = subprocess.run(["keytool", "-exportcert", "-keystore", str(keystore),
                           "-alias", alias, "-storepass:env", "ATRIO_LOCAL_STORE_PASS"],
                          check=True, stdin=subprocess.DEVNULL, capture_output=True, timeout=20,
                          env=dict(clean_env(), ATRIO_LOCAL_STORE_PASS=store_password)).stdout
    require(hmac.compare_digest(hashlib.sha256(cert).hexdigest(), QA_CERT), "CERTIFICADO_QA_NAO_CORRESPONDE")
    # Verify the private key and its password without modifying the original
    # store; generating a CSR in memory never issues or signs an APK.
    subprocess.run(["keytool", "-certreq", "-keystore", str(keystore), "-alias", alias,
                    "-storepass:env", "ATRIO_LOCAL_STORE_PASS", "-keypass:env", "ATRIO_LOCAL_KEY_PASS"],
                   check=True, stdin=subprocess.DEVNULL, capture_output=True, timeout=20,
                   env=dict(clean_env(), ATRIO_LOCAL_STORE_PASS=store_password,
                            ATRIO_LOCAL_KEY_PASS=key_password))
    values = (base64.b64encode(buf), alias.encode(), store_password.encode(), key_password.encode())
    require(all(0 < len(v) <= 49152 for v in values), "SEGREDO_FORA_DO_LIMITE_GITHUB")
    check_boundaries()
    for name, value in zip(KEYS, values):
        gh("secret","set",name,"--repo",REPO,"--env",TARGET,payload=value)
    remote = fetch(f"{API}/environments/{TARGET}/secrets").get("secrets", [])
    require(set(KEYS)<={x["name"] for x in remote}, "CONFIGURACAO_PARCIAL")
    print("Quatro segredos confirmados no ambiente de assinatura. Rota ainda desligada.")


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("keystore", type=Path)
    ap.add_argument("--apply", action="store_true", help="gravar somente após validar o ambiente")
    args = ap.parse_args()
    try:
        require(sys.stdin.isatty() and os.environ.get("GITHUB_ACTIONS")!="true", "USE_APENAS_NO_TERMUX")
        check_boundaries()
        if not args.apply:
            print("Ambientes conferidos. Nenhum segredo enviado.")
            return 0
        alias = getpass.getpass("Alias da chave QA (não aparece): ").strip()
        require(bool(alias) and not alias.startswith("-"), "ALIAS_INVALIDO")
        store_password = getpass.getpass("Senha do cofre (não aparece): ")
        key_password = getpass.getpass("Senha da chave (Enter se for a mesma): ") or store_password
        require(bool(store_password), "SENHA_VAZIA")
        write_credentials(args.keystore.expanduser().absolute(), alias, store_password, key_password)
    except (Deny, KeyError, OSError, ValueError, subprocess.SubprocessError) as error:
        print(str(error) if isinstance(error,Deny) else
              "NÃO CONCLUÍDO. A rota permanece desligada. Verifique autenticação, chave e comandos, sem compartilhar segredos.",
              file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
