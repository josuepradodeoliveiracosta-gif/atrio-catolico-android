import test from "node:test";
import assert from "node:assert/strict";
import {webcrypto} from "node:crypto";
import {verifyOidc, verifyOperationalOidc, verifyProtectedRehearsalOidc, probe, audience} from "./probe.mjs";
globalThis.crypto ??= webcrypto;
const issuer="https://token.actions.githubusercontent.com";
const repo="josuepradodeoliveiracosta-gif/atrio-catolico-android";
const now=1790000000;
const ref="refs/pull/566/merge";
const boundary={QA_RUN_ID:"1234",QA_WORKFLOW_SHA:"a".repeat(40),QA_EVENT_SHA:"b".repeat(40)};
const base={iss:issuer,aud:audience,repository:repo,repository_id:"1432799501",
 repository_owner_id:"347622360",actor:"josuepradodeoliveiracosta-gif",actor_id:"347622360",
 event_name:"pull_request",ref,head_ref:"test/qa-presign-fail-closed",base_ref:"main",
 run_attempt:"1",run_id:"1234",runner_environment:"github-hosted",sub:"repo:"+repo+":pull_request",
 workflow_ref:repo+"/.github/workflows/qa-operational-oidc-probe.yml@"+ref,
 workflow_sha:boundary.QA_WORKFLOW_SHA,sha:boundary.QA_EVENT_SHA,iat:now-1,nbf:now-1,exp:now+30};
const pair=await crypto.subtle.generateKey({name:"RSASSA-PKCS1-v1_5",hash:"SHA-256",
 modulusLength:2048,publicExponent:new Uint8Array([1,0,1])},true,["sign","verify"]);
const jwk=await crypto.subtle.exportKey("jwk",pair.publicKey);
jwk.kid="unit";
const part=(o)=>Buffer.from(JSON.stringify(o)).toString("base64url");
const getKeys=async (url, options)=>{
  assert.equal(url,issuer+"/.well-known/jwks");
  assert.equal(options.redirect,"error");
  return Response.json({keys:[jwk]});
};
async function token(over={},header={}) {
  const sign=part({alg:"RS256",kid:"unit",...header})+"."+part({...base,...over});
  const signature=await crypto.subtle.sign("RSASSA-PKCS1-v1_5",pair.privateKey,new TextEncoder().encode(sign));
  return sign+"."+Buffer.from(signature).toString("base64url");
}
test("accepts one well-scoped, genuinely signed identity",async()=>{
  await verifyOidc(await token(),boundary,getKeys,now);
});

test("denies wrong audience, fork, workflow, retry and expired token",async()=>{
  for(const diffs of [{aud:"wrong"},{repository_id:"333"},{ref:"refs/pull/567/merge"},
    {head_ref:"fork"},{workflow_ref:"other"},{workflow_sha:"d".repeat(40)},{run_id:"44"},{run_attempt:"2"},{exp:now-1},{environment:"production"}]){
    const bad=await token(diffs);
    await assert.rejects(()=>verifyOidc(bad,boundary,()=>{throw new Error("unexpected JWKS call")},now),/IDENTITY_DENIED/);
  }
});

test("rejects tampered signatures and caller-supplied key locations",async()=>{
  const [h,p]= (await token()).split(".");
  await assert.rejects(()=>verifyOidc(h+"."+p+"."+Buffer.alloc(256).toString("base64url"),boundary,getKeys,now));
  const withKey=await token({}, {jku:"https://not-used.invalid"});
  await assert.rejects(()=>verifyOidc(withKey,boundary,()=>{throw Error("unexpected fetch")},now),/IDENTITY_DENIED/);
});

test("unauthorized request and any mutation path never touch D1",async()=>{
  const env={QA_MODE:"probe-only", LEDGER:{prepare(){throw Error("unexpected D1");}}};
  const url="https://fixture.invalid/v2/probe";
  assert.equal((await probe(new Request(url),env)).status,401);
  assert.equal((await probe(new Request(url,{headers:{Authorization:"Bearer invalid"}}),env,
                           async()=>{throw Error("invalid")})).status,403);
  assert.equal((await probe(new Request("https://fixture.invalid/v2/reserve",{method:"POST"}),env)).status,404);
});

test("authorized probe is read-only and closed on rows or wrong mode",async()=>{
  const req=new Request("https://fixture.invalid/v2/probe",{headers:{Authorization:"Bearer unit"}});
  let count=0;
  const db={prepare(sql){assert.match(sql,/^SELECT /);return{async first(){return {reservations:count,signing_claims:0};}};}};
  const env={QA_MODE:"probe-only",LEDGER:db};
  assert.equal((await probe(req,env,async()=>{})).status,200);
  count=1;
  assert.equal((await probe(req,env,async()=>{})).status,503);
  assert.equal((await probe(req,{QA_MODE:"live",LEDGER:db},async()=>{})).status,503);
});

test("operational identities pin the job and cannot cross reserve and signing",async()=>{
  const environment="qa-emissao-assinatura-v2";
  const op={aud:"atrio-qa-operational-claim-v2",event_name:"workflow_dispatch",ref:"refs/heads/main",
    sub:"repo:"+repo+":environment:"+environment,environment,
    workflow_ref:repo+"/.github/workflows/qa-emissao-qa-autorizada.yml@refs/heads/main",
    job_workflow_ref:repo+"/.github/workflows/qa-single-signing-candidate.yml@refs/heads/main",
    job_workflow_sha:boundary.QA_WORKFLOW_SHA};
  const correct=await token(op);
  await verifyOperationalOidc(correct,boundary,"claim",getKeys,now);
  await assert.rejects(()=>verifyOperationalOidc(correct,boundary,"reserve",getKeys,now));
  const foreignJob=await token({...op,job_workflow_sha:"f".repeat(40)});
  await assert.rejects(()=>verifyOperationalOidc(foreignJob,boundary,"claim",getKeys,now));
});

test("protected rehearsal pins each environment and distinct non-live audience",async()=>{
  const workflow_ref=repo+"/.github/workflows/qa-v2-ensaio-final.yml@refs/heads/main";
  for (const [mode,environment] of [["reserve","qa-emissao-autorizacao-v2"],["claim","qa-emissao-assinatura-v2"]]) {
    const expected={aud:"atrio-qa-rehearsal-"+mode+"-v2",event_name:"workflow_dispatch",ref:"refs/heads/main",
      sub:"repo:"+repo+":environment:"+environment,environment,workflow_ref};
    const good=await token(expected);
    await verifyProtectedRehearsalOidc(good,boundary,mode,getKeys,now);
    await assert.rejects(()=>verifyProtectedRehearsalOidc(good,boundary,mode==="claim"?"reserve":"claim",getKeys,now));
    await assert.rejects(()=>verifyOperationalOidc(good,boundary,mode,getKeys,now));
    for (const change of [{workflow_ref:"other"},{environment:"production"},{run_attempt:"2"},{aud:"wrong"},{run_id:"42"},{sha:"c".repeat(40)},{exp:now-1}]) {
      const other=await token({...expected,...change});
      await assert.rejects(()=>verifyProtectedRehearsalOidc(other,boundary,mode,getKeys,now),/IDENTITY_DENIED/);
    }
    const [h,p]=good.split(".");
    await assert.rejects(()=>verifyProtectedRehearsalOidc(h+"."+p+"."+Buffer.alloc(256).toString("base64url"),boundary,mode,getKeys,now),/IDENTITY_DENIED/);
  }
});
