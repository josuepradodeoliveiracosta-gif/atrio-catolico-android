#!/usr/bin/env python3
"""Read-only QA rules capture, private composition, and offline regression.
Never publishes a ruleset, reads remote document data, or signs a user in.
"""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
import signal
from guardian_qa_general_disabled_identities import verify_project, gcloud, snapshot, Stop, PROJECT, NUMBER
from guardian_qa_general_remote_rules_ci import reader, sanitized_env
from guardian_qa_compose_rules import compose
from guardian_identity_shadow_compose import validate_composed

ROOT=Path(__file__).resolve().parents[1]
BASE="74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568"
FRAGMENT_BLOB="bb5a2c0078a125e9a0b9a8112897ef8981da4a3d"
def sha(data):return hashlib.sha256(data).hexdigest()
def build(source, boundary):
    raw=source.encode("utf-8")
    if sha(raw)!=BASE:raise Stop("baseline_changed_requires_review")
    if hashlib.sha1(("blob "+str(len(boundary))+"\0").encode()+boundary).hexdigest()!=FRAGMENT_BLOB:
        raise Stop("boundary_integrity")
    legacy=source.replace("\r\n","\n").replace("\r","\n")
    extra=boundary.decode("utf-8")
    result,n=compose(legacy,extra)
    validate_composed(legacy,extra,result,n)
    return result.encode("utf-8"),n

def private_write(path,data):
    with os.fdopen(os.open(path,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600),"wb") as f:f.write(data)

def run_phase(cli,sec,env,cmd,logfile,name):
    # Separate process group so timeout/interrupt also stops emulator children.
    start=time.monotonic()
    with logfile.open("xb") as log:
        child=subprocess.Popen([str(cli),"emulators:exec","--config","firebase.json","--only","firestore","--project","demo-atrio-v11",cmd],cwd=sec,env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
        try:
            while True:
                try:return child.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    elapsed=int(time.monotonic()-start)
                    print(name+"_EM_ANDAMENTO:",elapsed,"s",flush=True)
                    if elapsed>=600:raise Stop(name.lower()+"_timeout")
        finally:
            if child.poll() is None:
                try:os.killpg(child.pid,signal.SIGTERM)
                except ProcessLookupError:pass
                try:child.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    try:os.killpg(child.pid,signal.SIGKILL)
                    except ProcessLookupError:pass
                    child.wait()

def main():
    os.umask(0o077)
    try:
        sec=ROOT/"tests/security"
        cli=sec/"node_modules/.bin/firebase"
        if not cli.is_file():raise Stop("dependencies_missing")
        # Only the existing gcloud operator session is used, before entering demo.
        verify_project()
        call=reader(gcloud("auth","print-access-token",json_output=False))
        old,source=snapshot(call)
        del call
        boundary=(sec/"guardian-identity-shadow.rules").read_bytes()
        candidate,n=build(source,boundary)
        print("BASELINE_SHA256:",sha(source.encode("utf-8")))
        print("CANDIDATE_SHA256:",sha(candidate))
        print("LEGACY_ALLOWS_GUARDED:",n)
        env=sanitized_env(os.environ)
        diagnostic=Path(tempfile.mkdtemp(prefix="guardian-marco03-diagnostic-",dir=Path.home()))
        print("DIAGNOSTICO_PRIVADO_LOCAL:",diagnostic,flush=True)
        with tempfile.TemporaryDirectory(prefix="guardian-private-") as tmp:
            temp=Path(tmp)
            isolated_home=temp/"home"
            isolated_home.mkdir(mode=0o700)
            env["HOME"]=str(isolated_home)
            env["XDG_CONFIG_HOME"]=str(isolated_home/".config")
            env["CLOUDSDK_CONFIG"]=str(isolated_home/".gcloud")
            baseline=temp/"baseline.rules"; out=temp/"candidate.rules"
            private_write(baseline,source.encode("utf-8"))
            private_write(out,candidate)
            # Use only demo project, exact rules files, and sanitized process environment.
            # Suppress emulator logs that could contain private rules or paths.
            basecmd="node --test --test-concurrency=1 qa-geral-celular.test.mjs && node guardian-qa-general-published-contract.test.mjs"
            for name,file in (("BASELINE",baseline),("CANDIDATE",out)):
                e=dict(env,GUARDIAN_GENERAL_CANDIDATE=str(file),GUARDIAN_GENERAL_PUBLISHED_CONTRACT=name.lower())
                cmd=basecmd
                if name=="CANDIDATE":cmd+=" && node guardian-qa-autonomous-published.test.mjs"
                logfile=diagnostic/(name+".log")
                print(name+"_INICIADO",flush=True)
                code=run_phase(cli,sec,e,cmd,logfile,name)
                print(name+"_EXIT:",code,flush=True)
                if code:raise Stop(name.lower()+"_regression_failed")
                if name=="CANDIDATE":
                    output=logfile.read_text(errors="replace")
                    if "MARCO03_PRIVATE_CONTRACT_OK 37" not in output:
                        raise Stop("candidate_marker_missing")
            # Reconfirm the original release after the emulator run.
            verify_project()
            call=reader(gcloud("auth","print-access-token",json_output=False))
            current,current_source=snapshot(call)
            if current!=old or sha(current_source.encode("utf-8"))!=BASE:raise Stop("release_changed")
            del call
            root=Path(tempfile.mkdtemp(prefix="guardian-marco03-reviewed-",dir=Path.home()))
            private_write(root/"baseline.rules",baseline.read_bytes())
            private_write(root/"candidate.rules",out.read_bytes())
            record={"project":PROJECT,"projectNumber":NUMBER,"oldRuleset":old,"baselineSha256":BASE,
                    "candidateSha256":sha(candidate),"published":False,"emulatorApproved":True}
            private_write(root/"manifest.json",json.dumps(record,indent=2).encode())
            print("DIRETORIO PRIVADO:",root)
        print("MARCO03_BASELINE_PRIVADA_OK")
        print("NENHUM LOGIN OU DOCUMENTO REMOTO CONSULTADO")
        print("NENHUMA REGRA PUBLICADA")
        print("NO_GO_DEPLOY_PRODUCAO")
        return 0
    except Stop as e:
        print("INTERROMPIDO:",str(e))
    except Exception:
        print("INTERROMPIDO: verificacao inconclusiva")
    return 2
if __name__=="__main__":raise SystemExit(main())
