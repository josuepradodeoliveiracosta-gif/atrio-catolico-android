import {test} from 'node:test';
import assert from 'node:assert/strict';
import {isolatedConfig,createIsolatedWorker} from './environment-boundary.js';
const off=Object.fromEntries(['GUARDIAN_V2_ENABLED','GUARDIAN_V2_HOLD_ENABLED','GUARDIAN_V2_PRODUCTION_APPROVED','GUARDIAN_V2_IDENTITY_APPROVED','GUARDIAN_V2_HOLD_APPROVED','GUARDIAN_V2_ADMIN_WRITES_ENABLED','GUARDIAN_V2_QA_FIRESTORE_BRIDGE','GUARDIAN_V2_QA_SHADOW_READS','GUARDIAN_V2_QA_AUTO_DISPATCH','GUARDIAN_QA_DISPATCH_READY'].map(k=>[k,'false']));
const qa={...off,GUARDIAN_INSTANCE:'qa',GUARDIAN_TARGET_PROJECT:'atrio-catolico-qa-general',GUARDIAN_V2_TEST_MODE:'true',GUARDIAN_V2_QA_POLICY_HEARTBEAT:'true',GUARDIAN_V2_QA_RUN_MONITOR:'true'};
const prod={...off,GUARDIAN_INSTANCE:'production',GUARDIAN_TARGET_PROJECT:'atrio-catolico',GUARDIAN_V2_TEST_MODE:'false'};
const req=(path,method='GET')=>new Request('https://guardian.invalid'+path,{method});
test('profiles explicit and crossed identities denied',()=>{
 assert.ok(isolatedConfig('qa',qa));assert.ok(isolatedConfig('production',prod));
 for(const [kind,env] of [['qa',prod],['production',qa],['qa',{}],['qa',{...qa,GUARDIAN_TARGET_PROJECT:'atrio-catolico'}],['production',{...prod,GUARDIAN_TARGET_PROJECT:'atrio-catolico-qa-general'}],['qa',{...qa,GUARDIAN_TARGET_PROJECT:'atrio-catolico-qa-v2'}]])assert.equal(isolatedConfig(kind,env),null);
});
test('all approvals and missing flags fail closed in both profiles',()=>{
 for(const [kind,env] of [['qa',qa],['production',prod]])for(const k of Object.keys(off)){
  assert.equal(isolatedConfig(kind,{...env,[k]:'true'}),null);
  const missing={...env};delete missing[k];assert.equal(isolatedConfig(kind,missing),null);
 }
});
test('reject secrets, overrides, shared resources and unknown bindings',()=>{
 for(const key of ['GUARDIAN_FIREBASE_PROJECT_ID','GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON','GUARDIAN_V2_QA_READER_PROJECT','FIREBASE_WEB_API_KEY','GUARDIAN_QA_BUDGET_DB','GUARDIAN_QA_GLOBAL_LIMITER','OTHER'])for(const [kind,env] of [['qa',qa],['production',prod]])assert.equal(isolatedConfig(kind,{...env,[key]:'injected'}),null);
});
test('only health GET exposed; no backend routes even in correct configuration',async()=>{
 for(const [kind,env] of [['qa',qa],['production',prod]]){
  const w=createIsolatedWorker(kind,{scheduled:()=>{throw Error('unexpected core')}});
  assert.equal((await w.fetch(req('/health'),env)).status,200);
  for(const path of ['/admin/config','/admin/review','/admin/resolve','/qa/firebase-fixture','/health'])assert.equal((await w.fetch(req(path,'POST'),env)).status,404);
  assert.equal((await w.fetch(req('/health'),{})).status,503);
 }
});
test('production cron is inert; QA receives only frozen safe flags',async()=>{
 const calls=[];const core={scheduled:async(e,env,c)=>calls.push({e,env,c})};
 const q=createIsolatedWorker('qa',core),p=createIsolatedWorker('production',core);
 const event={scheduledTime:0},ctx={};
 await p.scheduled(event,prod,ctx);await p.scheduled(event,qa,ctx);await q.scheduled(event,prod,ctx);await q.scheduled(event,{...qa,GUARDIAN_V2_ENABLED:'true'},ctx);assert.equal(calls.length,0);
 await q.scheduled(event,qa,ctx);assert.equal(calls.length,1);assert.ok(Object.isFrozen(calls[0].env));assert.equal(calls[0].env.GUARDIAN_FIREBASE_PROJECT_ID,undefined);assert.equal(calls[0].env.GUARDIAN_TARGET_PROJECT,undefined);assert.equal(calls[0].env.GUARDIAN_V2_TEST_MODE,'true');
});

import {readFileSync} from 'node:fs';
import production from './production-entry.js';
test('candidate manifests use different Workers and entries and permit no deployment',async()=>{
 const load=kind=>JSON.parse(readFileSync(new URL('../deployment-profiles/'+kind+'.json',import.meta.url),'utf8'));
 const a=load('qa'),b=load('production');
 assert.equal(a.name,'atrio-guardian-v2-qa');assert.equal(b.name,'atrio-guardian-v2');
 assert.equal(a.entry,'src/qa-entry.js');assert.equal(b.entry,'src/production-entry.js');
 for(const [kind,profile] of [['qa',a],['production',b]]){
  assert.equal(profile.deploymentAuthorized,false);assert.equal(profile.cronChangesAuthorized,false);
  assert.deepEqual(profile.bindings,[]);assert.deepEqual(profile.secrets,[]);
  assert.ok(isolatedConfig(kind,profile.vars));
 }
 assert.equal((await production.fetch(req('/health'),b.vars)).status,200);
 assert.equal((await production.fetch(req('/health'),a.vars)).status,503);
 await production.scheduled({},b.vars,{waitUntil(){throw Error('production must remain inert')}});
});
