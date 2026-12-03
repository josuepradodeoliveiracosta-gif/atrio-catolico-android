import {test} from 'node:test';
import assert from 'node:assert/strict';
import {diagnostic} from './diagnostic.mjs';
const now = Math.floor(Date.now()/1000);
const p = {mode:'lab',round:'lab-0123456789abcdef',sha:'a'.repeat(40),candidate_sha:'b'.repeat(40),candidate_tree:'c'.repeat(40),repository:'fixture/fixture',repository_id:'11',repository_owner_id:'10',actor:'fixture',actor_id:'12',ref:'refs/heads/qa/emission-d1-lab',diagnostic_until:now+600};
p.workflow_ref=`${p.repository}/.github/workflows/qa-emission-d1-lab.yml@${p.ref}`;
p.sub=`repo:fixture@10/fixture@11:ref:${p.ref}`;
const env={LAB_POLICY:JSON.stringify(p),get LEDGER(){throw Error('unexpected D1 access')}};
const pair=await crypto.subtle.generateKey({name:'RSASSA-PKCS1-v1_5',modulusLength:2048,publicExponent:new Uint8Array([1,0,1]),hash:'SHA-256'},true,['sign','verify']);
const jwk={...await crypto.subtle.exportKey('jwk',pair.publicKey),kid:'test',alg:'RS256',use:'sig'};
const enc=v=>Buffer.from(JSON.stringify(v)).toString('base64url');
const claims={iss:'https://token.actions.githubusercontent.com',aud:'atrio-qa-emission-ledger-lab-v1',repository:p.repository,repository_id:p.repository_id,repository_owner_id:p.repository_owner_id,actor:p.actor,actor_id:p.actor_id,ref:p.ref,ref_type:'branch',sub:p.sub,event_name:'workflow_dispatch',workflow_ref:p.workflow_ref,workflow_sha:p.sha,sha:p.sha,run_attempt:'1',run_id:'123',iat:now,nbf:now,exp:now+300};
async function token(change={}){const data=enc({alg:'RS256',kid:'test'})+'.'+enc({...claims,...change});return data+'.'+Buffer.from(await crypto.subtle.sign('RSASSA-PKCS1-v1_5',pair.privateKey,new TextEncoder().encode(data))).toString('base64url')}
const report=[];let fetches=0;
const keys=async url=>{assert.equal(url,'https://token.actions.githubusercontent.com/.well-known/jwks');fetches++;return Response.json({keys:[jwk]})};
const app=diagnostic(keys,s=>report.push(s));
async function call(method,t,e=env,service=app){return service.fetch(new Request('https://fixture.invalid/v1/lab/reservation',{method,headers:t?{Authorization:'Bearer '+t}:{}}),e)}
await test('valid identity reports only authenticated, never reservation',async()=>{assert.equal((await call('GET',await token())).status,503);assert.equal(report.pop(),'AUTHENTICATED')});
await test('POST always denied, no token or D1 access',async()=>{const n=fetches;assert.equal((await call('POST',await token())).status,403);assert.equal(fetches,n);assert.equal(report.length,0)});
await test('invalid claims produce only fixed stage names',async()=>{for(const [k,v] of Object.entries({aud:'wrong',sub:'wrong',actor_id:'999',workflow_sha:'x',event_name:'push'})){assert.equal((await call('GET',await token({[k]:v}))).status,403);assert.equal(report.pop(),'claim_'+k)}});
await test('expired diagnostic window, missing policy and bearer are closed',async()=>{assert.equal((await call('GET',await token(),{LAB_POLICY:JSON.stringify({...p,diagnostic_until:now-1})})).status,403);assert.equal(report.pop(),'diagnostic_window');assert.equal((await call('GET',await token(),{LAB_POLICY:'{}'})).status,403);assert.equal(report.pop(),'policy');assert.equal((await call('GET',null)).status,403);assert.equal(report.pop(),'bearer')});
await test('JWKS outage, invalid signature and time are differentiated privately',async()=>{const offline=diagnostic(async()=>{throw Error('private detail')},s=>report.push(s));assert.equal((await call('GET',await token(),env,offline)).status,403);assert.equal(report.pop(),'jwks_fetch');const parts=(await token()).split('.');parts[2]=Buffer.alloc(256).toString('base64url');assert.equal((await call('GET',parts.join('.'))).status,403);assert.equal(report.pop(),'signature');assert.equal((await call('GET',await token({exp:now-1}))).status,403);assert.equal(report.pop(),'run_and_time');assert.equal(report.length,0)});
