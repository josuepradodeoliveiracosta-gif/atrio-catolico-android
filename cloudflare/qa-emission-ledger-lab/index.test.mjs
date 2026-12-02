import { test } from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import { readFileSync, mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { worker } from './index.mjs';
const schema = readFileSync(new URL('./schema.sql', import.meta.url),'utf8');
const dir = mkdtempSync(join(tmpdir(),'atrio-ledger-'));
const path = join(dir,'lab.sqlite');
let db = new DatabaseSync(path);
db.exec(schema);
const p = {mode:'lab',round:'lab-0123456789abcdef',sha:'a'.repeat(40),candidate_sha:'b'.repeat(40),candidate_tree:'c'.repeat(40),repository:'fixture/fixture',repository_id:'11',repository_owner_id:'10',actor:'fixture',actor_id:'12',ref:'refs/heads/qa/emission-d1-lab'};
p.workflow_ref=`${p.repository}/.github/workflows/qa-emission-d1-lab.yml@${p.ref}`;
p.sub=`repo:fixture@${p.repository_owner_id}/fixture@${p.repository_id}:ref:${p.ref}`;
const adapter = {prepare(sql){return {bind(...params){return {async first(){return db.prepare(sql).get(...params)||null},async run(){const r=db.prepare(sql).run(...params);return {success:true,meta:{changes:r.changes}}}}}}}};
const env={LAB_POLICY:JSON.stringify(p),LEDGER:adapter};
const keys=await crypto.subtle.generateKey({name:'RSASSA-PKCS1-v1_5',modulusLength:2048,publicExponent:new Uint8Array([1,0,1]),hash:'SHA-256'},true,['sign','verify']);
const jwk={...await crypto.subtle.exportKey('jwk',keys.publicKey),kid:'test',alg:'RS256',use:'sig'};
const app=worker(async url=>{assert.equal(url,'https://token.actions.githubusercontent.com/.well-known/jwks');return Response.json({keys:[jwk]})});
const enc = v=>Buffer.from(JSON.stringify(v)).toString('base64url');
async function token(overrides={},header={}) {
  const now=Math.floor(Date.now()/1000);
  const c={iss:'https://token.actions.githubusercontent.com',aud:'atrio-qa-emission-ledger-lab-v1',repository:p.repository,repository_id:p.repository_id,repository_owner_id:p.repository_owner_id,actor:p.actor,actor_id:p.actor_id,ref:p.ref,ref_type:'branch',sub:p.sub,event_name:'workflow_dispatch',workflow_ref:p.workflow_ref,workflow_sha:p.sha,sha:p.sha,run_attempt:'1',run_id:'123',iat:now,nbf:now,exp:now+300,...overrides};
  const data=enc({alg:'RS256',kid:'test',...header})+'.'+enc(c);
  return data+'.'+Buffer.from(await crypto.subtle.sign('RSASSA-PKCS1-v1_5',keys.privateKey,new TextEncoder().encode(data))).toString('base64url');
}
const count=()=>db.prepare('SELECT count(*) n FROM lab_reservations').get().n;
async function call(method='POST',t=null,e=env,opts={}) {return app.fetch(new Request('https://fixture.invalid/v1/lab/reservation',{method,headers:{Authorization:'Bearer '+(t??await token())},...opts}),e)}
await test('negative claims, signatures and payload preserve empty database',async()=>{
  const now=Math.floor(Date.now()/1000);
  for(const change of [{iss:'bad'},{aud:'wrong'},{aud:['atrio-qa-emission-ledger-lab-v1']},{repository:'other'},{repository_id:'13'},{repository_owner_id:'13'},{repository_owner_id:undefined},{actor:'other'},{actor_id:'13'},{ref:'refs/heads/main'},{ref_type:'tag'},{sub:'other'},{sub:'repo:fixture/fixture:ref:'+p.ref},{sub:'repo:fixture@99/fixture@11:ref:'+p.ref},{sub:'repo:fixture@10/fixture@99:ref:'+p.ref},{event_name:'pull_request'},{workflow_ref:'other'},{workflow_sha:'d'.repeat(40)},{sha:'d'.repeat(40)},{run_attempt:'2'},{run_id:'0'},{exp:now-1},{nbf:now+600},{iat:now+600},{exp:now+3600}]) assert.equal((await call('POST',await token(change))).status,403,JSON.stringify(change));
  for(const h of [{alg:'none'},{kid:'unknown'},{jku:'https://fixture.invalid'},{crit:['x']}]) assert.equal((await call('POST',await token({},h))).status,403);
  const t=await token();const parts=t.split('.');parts[2]=Buffer.alloc(256).toString('base64url');
  assert.equal((await call('POST',parts.join('.'))).status,403);
  assert.equal((await call('POST',t,env,{body:'{}'})).status,403);
  for(const round of ['58','59','60','lab-58']) assert.equal((await call('POST',t,{...env,LAB_POLICY:JSON.stringify({...p,round})})).status,403);
  for (const bad of [{repository_owner_id:'99'},{repository_owner_id:undefined},{sub:'repo:fixture/fixture:ref:'+p.ref}]) assert.equal((await call('POST',t,{...env,LAB_POLICY:JSON.stringify({...p,...bad})})).status,403);
  assert.equal((await call('DELETE',t)).status,404);
  assert.equal(count(),0);
});
await test('50 simultaneous requests: one create, all others blocked',async()=>{
  const tokens=await Promise.all(Array.from({length:50},(_,i)=>token({run_id:String(123+i)})));
  const results=await Promise.all(tokens.map(t=>call('POST',t)));
  assert.equal(results.filter(r=>r.status===201).length,1);
  assert.equal(results.filter(r=>r.status===409).length,49);
  assert.equal(count(),1);
});
const row=db.prepare('SELECT * FROM lab_reservations').get();
const winner=await token({run_id:row.run_id});
await test('scoped read, replay and run reuse blocked',async()=>{
  assert.equal((await call('GET',winner)).status,200);
  assert.equal((await call('GET',await token({run_id:'999'}))).status,404);
  assert.equal((await call('POST',winner)).status,409);
  assert.equal((await call('POST',winner,{...env,LAB_POLICY:JSON.stringify({...p,round:'lab-fedcba9876543210'})})).status,409);
  assert.equal(count(),1);
});
await test('UPDATE, DELETE, REPLACE and INSERT OR REPLACE denied even with recursive triggers off',()=>{
  db.exec('PRAGMA recursive_triggers=OFF');
  for(const sql of ["UPDATE lab_reservations SET receipt='x'","DELETE FROM lab_reservations","REPLACE INTO lab_reservations SELECT * FROM lab_reservations","INSERT OR REPLACE INTO lab_reservations SELECT * FROM lab_reservations"]) assert.throws(()=>db.exec(sql));
  assert.deepEqual(db.prepare('SELECT * FROM lab_reservations').get(),row);
});
await test('response lost after durable write: retry never grants; persists after reopen',async()=>{
  const p2={...p,round:'lab-1111111111111111'};const t=await token({run_id:'999'});
  const lost={prepare(sql){return {bind(...params){return {async run(){await adapter.prepare(sql).bind(...params).run();throw Error('response lost')}}}}}};
  const e={...env,LAB_POLICY:JSON.stringify(p2)};
  assert.equal((await call('POST',t,{...e,LEDGER:lost})).status,409);
  db.close();db=new DatabaseSync(path);
  assert.equal(count(),2);
  assert.equal((await call('POST',t,e)).status,409);
  assert.equal((await call('GET',t,e)).status,200);
});
await test('JWKS network error fails closed',async()=>{
  const unavailable=worker(async()=>{throw Error('offline')});
  assert.equal((await unavailable.fetch(new Request('https://fixture.invalid/v1/lab/reservation',{method:'POST',headers:{Authorization:'Bearer '+winner}}),env)).status,403);
  assert.equal(count(),2);
});
db.close();rmSync(dir,{recursive:true,force:true});
