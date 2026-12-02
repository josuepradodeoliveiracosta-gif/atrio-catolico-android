#!/usr/bin/env python3
"""Feed M0: 40 processos novos instrumentados no emulador efêmero do CI.
Nenhuma operação no Firebase oficial. Sem dependências Python externas.
"""
import json
import math
import os
import pathlib
import re
import statistics
import subprocess
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone

ROOT = pathlib.Path(__file__).resolve().parent.parent
os.chdir(ROOT)
PKG = "br.com.atriocatolico.qageral"
TEST_PKG = PKG + ".test"
RUNNER = TEST_PKG + "/br.com.atriocatolico.QaAndroidTestRunner"
PROJECT = "demo-atrio-v11"
DOC_ROOT = f"projects/{PROJECT}/databases/(default)/documents/"
FS = "http://127.0.0.1:8089/v1/" + DOC_ROOT.rstrip("/")
AUTH = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key-for-local-emulator-only"
REPORT = ROOT / "qa-android-suite-results/feed-m0-cold"
PREFIX = "m0cold-" + uuid.uuid4().hex
SOURCES = [f"{PREFIX}-author-{i}" for i in range(20)]
BLOCKED = PREFIX + "-blocked"
STRANGER = PREFIX + "-stranger"
SCENARIOS = (0, 1, 5, 20)
CREATED = []

def command(*args, timeout=90, check=True):
    result = subprocess.run(args, capture_output=True, text=True, timeout=timeout)
    if check and result.returncode:
        raise RuntimeError(f"Comando QA falhou: {args[0]} (status {result.returncode})")
    return result.stdout.replace("\r", "").strip()

def require(condition, label):
    if not condition:
        raise RuntimeError(label)

def preflight():
    for key, value in {"CI":"true","ATRIO_QA_SUITE_GROUP":"bots","ATRIO_QA_APK":"qaGeral",
                       "ATRIO_QA_GERAL_BUILD":"1","ATRIO_QA_FIREBASE_PROJECT":PROJECT}.items():
        require(os.environ.get(key) == value, "QA focal recusado: " + key)
    for key in ("ATRIO_QA_GERAL_REMOTE_BUILD","ATRIO_QA_GERAL_PUSH_BUILD","ATRIO_QA_GERAL_CELULAR_PILOT"):
        require(os.environ.get(key) != "1", "Modo remoto/push/piloto proibido")
    for key in ("GOOGLE_APPLICATION_CREDENTIALS","ATRIO_PUSH_WORKER_URL","ATRIO_GUARDIAN_V2_WORKER_URL",
                "ATRIO_AVATAR_WORKER_URL","ATRIO_SIGNING_STORE_FILE","ATRIO_SIGNING_STORE_PASSWORD",
                "ATRIO_SIGNING_KEY_ALIAS","ATRIO_SIGNING_KEY_PASSWORD"):
        require(not os.environ.get(key), "Variável de produção presente")
    for file in ("app/google-services.json","app/src/qaGeral/google-services.json",
                 "app/src/chatQa/google-services.json","app/src/perfilQa/google-services.json"):
        require(not pathlib.Path(file).exists(), "Configuração Firebase proibida")
    require(command("adb","get-serialno").startswith("emulator-"), "Apenas emulador")
    require(command("adb","shell","getprop","ro.kernel.qemu") == "1", "Dispositivo não virtual")
    reverse = command("adb","reverse","--list")
    require("tcp:9099 tcp:9099" in reverse and "tcp:8089 tcp:8089" in reverse, "ADB reverse ausente")
    aapt = sorted(pathlib.Path(os.environ["ANDROID_HOME"], "build-tools").glob("*/aapt2"))[-1]
    apk = ROOT / "app/build/outputs/apk/qaGeral/app-qaGeral.apk"
    tests = list((ROOT / "app/build/outputs/apk/androidTest/qaGeral").glob("*.apk"))
    require(apk.is_file() and len(tests) == 1, "APKs de teste ausentes ou ambíguos")
    for path, package in ((apk, PKG), (tests[0], TEST_PKG)):
        require(command(str(aapt),"dump","packagename",str(path)) == package, "Pacote QA incorreto")
        require("Success" in command("adb","install","-r",str(path)), "Instalação QA falhou")
    require(RUNNER in command("adb","shell","pm","list","instrumentation"), "Runner QA não encontrado")

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())

def request(url, method="GET", payload=None, owner=True, missing=False):
    require(url.startswith(("http://127.0.0.1:8089/", "http://127.0.0.1:9099/")), "Endpoint não local")
    headers = {"Content-Type":"application/json"}
    if owner:
        require(url.startswith("http://127.0.0.1:8089/"), "Seed privilegiado apenas no Firestore Emulator")
        headers["Authorization"] = "Bearer owner"
    body = None if payload is None else json.dumps(payload).encode()
    try:
        with OPENER.open(urllib.request.Request(url, data=body, headers=headers, method=method), timeout=30) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        if missing and error.code == 404:
            return None
        raise RuntimeError(f"Emulador HTTP {error.code}") from None

def field(value):
    if isinstance(value, bool):
        return {"booleanValue": value}
    if isinstance(value, datetime):
        return {"timestampValue": value.isoformat().replace("+00:00", "Z")}
    return {"stringValue": value}

def update(path, fields):
    return {"update":{"name":DOC_ROOT+path,"fields":fields}}

def seed(path, **values):
    require(PREFIX in path, "Fixture sem namespace")
    CREATED.append(path)
    return update(path, {key:field(value) for key,value in values.items()})

def commit(writes):
    for i in range(0, len(writes), 200):
        request(FS + ":commit", "POST", {"writes":writes[i:i+200]})

def seed_posts():
    epoch = datetime(2090,1,1,tzinfo=timezone.utc)
    writes = []
    for index, author in enumerate(SOURCES):
        writes += [seed("public_profiles/"+author, displayName=f"Autor QA {index}"),
                   seed("feed_channels/"+author, name=f"Canal QA {index}", updatedAt=epoch)]
        for kind in ("channel","timeline"):
            for item in range(60):
                offset = (86400 if kind == "timeline" else 0) + (20-index)*120 - (10 if item == 11 else item)
                path = f"feed_posts/{PREFIX}-{kind}-{index}-{item:02}"
                writes.append(seed(path, authorUid=author,destination=kind,published=True,
                                   format="question" if item == 58 else "post",title=f"QA M0 cold {kind} {index} {item}",
                                   body="Conteúdo sintético de QA.",hasImage=item==59,createdAt=epoch+timedelta(seconds=offset)))
                if item == 59:
                    media = path + "/media/image"
                    CREATED.append(media)
                    writes.append(update(media, {"contentType":field("image/png"), "bytes":{"bytesValue":
                        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aP1sAAAAASUVORK5CYII="}}))
    for author in (BLOCKED, STRANGER):
        writes.append(seed("feed_posts/"+author+"-timeline",authorUid=author,destination="timeline",published=True,
                           format="post",title="QA M0 cold oculto",body="Fixture privada",hasImage=False,
                           createdAt=epoch+timedelta(seconds=200000)))
    commit(writes)

def seed_reader(n):
    email = f"{PREFIX}-{n}@qa.invalid"
    response = request(AUTH, "POST", {"email":email,"password":"FeedQaLocalOnly2026!","returnSecureToken":True}, owner=False)
    uid = response["localId"]
    require(re.fullmatch(r"[A-Za-z0-9_-]+",uid), "UID sintético inválido")
    epoch = datetime(2090,1,1,tzinfo=timezone.utc)
    writes = []
    for author in SOURCES[:n] + [BLOCKED]:
        writes.append(seed(f"feed_friendships/{uid}/feed_friendship_edges/{author}",
                           senderUid=uid,recipientUid=author,status="accepted",createdAt=epoch))
        if author != BLOCKED:
            writes.append(seed(f"feed_following/{uid}/channels/{author}",createdAt=epoch))
    writes.append(seed(f"users/{uid}/blockedMembers/{BLOCKED}",createdAt=epoch))
    commit(writes)
    return email, uid

def sample(n, mode, rep, email, uid):
    # Não limpar dados nem matar pacote de produção: somente QA Geral no AVD.
    command("adb","shell","am","force-stop",PKG)
    command("adb","shell","am","force-stop",TEST_PKG)
    require(not command("adb","shell","pidof",PKG,check=False), "Processo anterior ainda presente")
    result = command("adb","shell","am","instrument","-w","-r",
        "-e","class","br.com.atriocatolico.FeedM0ColdProcessTest#coldFeed",
        "-e","feedM0Cold","1","-e","feedEmail",email,"-e","feedUid",uid,
        "-e","feedN",str(n),"-e","feedMode",mode,"-e","feedRep",str(rep),
        "-e","feedBlocked",BLOCKED,RUNNER,timeout=90)
    lines = [line.split("FEED_M0_COLD ",1)[1] for line in result.splitlines() if "FEED_M0_COLD " in line]
    require("OK (1 test)" in result and "INSTRUMENTATION_CODE: -1" in result and
            "FAILURES!!!" not in result and len(lines) == 1, "Amostra focal não aprovada")
    row = json.loads(lines[0])
    require((row["n"],row["mode"],row["rep"]) == (n,mode,rep), "Identidade de cenário divergente")
    require(0 < row["mountToVisibleMs"] <= row["processToVisibleMs"], "Métrica inválida")
    return row

def main():
    preflight()
    REPORT.mkdir(parents=True,exist_ok=True)
    old = request(FS + "/app_config/community_feed",missing=True)
    old_fields = None if old is None else old.get("fields",{})
    cfg = dict(old_fields or {})
    cfg["enabled"] = field(True)
    records = []
    identities = set()
    try:
        commit([update("app_config/community_feed",cfg)])
        seed_posts()
        for n in SCENARIOS:
            email,uid = seed_reader(n)
            for mode in ("recent","following"):
                for rep in range(5):
                    row = sample(n,mode,rep,email,uid)
                    identity = (row["pid"],row["processStartElapsedMs"])
                    require(identity not in identities, "Processo reutilizado")
                    identities.add(identity)
                    records.append(row)
                    (REPORT / "samples.json").write_text(json.dumps(records,indent=2)+"\n")
                    print("FEED_M0_COLD_SAMPLE",json.dumps(row),flush=True)
        require(len(records)==40 and len(identities)==40,"Amostras incompletas")
        groups = []
        for n in SCENARIOS:
            for mode in ("recent","following"):
                rows = [x for x in records if (x["n"],x["mode"]) == (n,mode)]
                require(len(rows)==5,"Grupo incompleto")
                group = {"n":n,"mode":mode}
                for metric in ("processToVisibleMs","mountToVisibleMs"):
                    values = sorted(x[metric] for x in rows)
                    group[metric] = {"p50":statistics.median(values),"p95":values[math.ceil(.95*len(values))-1]}
                groups.append(group)
        (REPORT / "summary.json").write_text(json.dumps({"checkout":command("git","rev-parse","HEAD"),
            "samples":len(records),"groups":groups,"note":"Processo instrumentado a frio com autenticação local; não é MainActivity nem cold cache."},indent=2)+"\n")
    finally:
        try:
            command("adb","shell","am","force-stop",PKG)
            commit([{"delete":DOC_ROOT+path} for path in reversed(CREATED)])
        finally:
            commit([{"delete":DOC_ROOT+"app_config/community_feed"}] if old_fields is None
                   else [update("app_config/community_feed",old_fields)])

if __name__ == "__main__":
    main()
