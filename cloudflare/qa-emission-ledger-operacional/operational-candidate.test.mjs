import test from "node:test";
import assert from "node:assert/strict";
import {webcrypto} from "node:crypto";
import {operational} from "./operational-candidate.mjs";

globalThis.crypto ??= webcrypto;
const now=Math.floor(Date.now()/1000);
const art="f".repeat(64);
const ledger="12345678-1234-1234-1234-123456789abc";
const route="a".repeat(40);
const pair=await crypto.subtle.generateKey("Ed25519",true,["sign","verify"]);
const key=async()=>pair.privateKey;
function context() {
  let writes=0,signs=0;
  const plan={scope:"qa-one-approved-run",round:2012120303,run_id:"9",workflow_sha:route,
    source_sha:"b".repeat(40),source_tree:"c".repeat(40),marker_sha:"d".repeat(40),
    ledger_id:ledger,authorization_sha256:"e".repeat(64),unsigned_apk_sha256:art,
    valid_from:now-5,expires_at:now+300};
  const env={OP_APPLICATION:"operational-v2",OP_POLICY:JSON.stringify(plan),
    QA_RUN_ID:"9",QA_WORKFLOW_SHA:route,QA_EVENT_SHA:route,D1_LEDGER_ID:ledger,
    OPS_LEDGER:{prepare(sql){return{bind(){return{run(){
      writes++;
      if(sql.includes("qa_signing_claims")&&signs++)throw Error("DUPLICATE");
      return {success:true,meta:{changes:1}};
    }};}};}}};
  return {env,count:()=>writes};
}
const req=(path,body,include=true)=>new Request("https://fixture.invalid"+path,{
  method:"POST",headers:include?{Authorization:"Bearer fixture"}:{},...(body===undefined?{}:{body})
});
const accepted=async()=>{};
const claim=(n="1")=>JSON.stringify({request_nonce:n.repeat(32),unsigned_apk_sha256:art});

async function unpack(r) {
  assert.equal(r.status,201);
  const data=await r.json();
  const raw=Buffer.from(data.payload,"base64"),sig=Buffer.from(data.signature,"base64");
  assert.equal(await crypto.subtle.verify("Ed25519",pair.publicKey,sig,raw),true);
  return JSON.parse(raw);
}

test("reserves and issues a signed claim only for the pinned hash and request nonce",async()=>{
  const {env,count}=context();
  const reserve=await unpack(await operational(req("/v2/reserve",JSON.stringify({authorization_sha256:"e".repeat(64)})),env,accepted,key));
  assert.equal(reserve.kind,"qa-d1-reserved-v1");
  const got=await unpack(await operational(req("/v2/claim",claim()),env,accepted,key));
  assert.equal(got.kind,"qa-d1-signing-claimed-v1");
  assert.equal(got.unsigned_apk_sha256,art);
  assert.equal(got.request_nonce,"1".repeat(32));
  assert.equal(got.authorization_sha256,reserve.authorization_sha256);
  assert.equal((await operational(req("/v2/claim",claim("2")),env,accepted,key)).status,503);
  assert.equal(count(),3);
});

test("closed mode, denied identity, invalid body and missing key do not write",async()=>{
  const {env,count}=context();
  assert.equal((await operational(req("/v2/claim",claim()),{...env,OP_APPLICATION:"disabled"},accepted,key)).status,503);
  assert.equal((await operational(req("/v2/claim",claim(),false),env,accepted,key)).status,401);
  assert.equal((await operational(req("/v2/claim",claim()),env,async()=>{throw Error("OIDC");},key)).status,403);
  assert.equal((await operational(req("/v2/reserve","{}"),env,accepted,key)).status,400);
  assert.equal((await operational(req("/v2/claim",claim()),env,accepted,async()=>{throw Error("KEY");})).status,503);
  assert.equal(count(),0);
});
