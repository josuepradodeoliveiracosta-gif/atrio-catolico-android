import {test} from 'node:test';
import assert from 'node:assert/strict';
import {runQaAutonomousIdentity as run} from './qa-autonomous-identity.js';
const project='atrio-catolico-qa-general',uid='fixture_triage',now=Date.UTC(2026,10,29),t=now/1000;
const cfg={project,qaApproved:true,productionAuthorized:false,writesAuthorized:false,apiKey:'AIza'+'a'.repeat(35),email:'guardian-triage-test@example.invalid',password:'p'.repeat(40)};
const enc=x=>Buffer.from(JSON.stringify(x)).toString('base64url');
const token=(patch={})=>enc({alg:'RS256',kid:'fake-test'})+'.'+enc({iss:'https://securetoken.google.com/'+project,aud:project,sub:uid,user_id:uid,guardianQaRole:'triage',firebase:{sign_in_provider:'password'},iat:t-1,auth_time:t-1,exp:t+3600-1,...patch})+'.fake_signature';
const auth=(patch={})=>({localId:uid,email:cfg.email,idToken:token(),refreshToken:'never-use-this-refresh',expiresIn:'3600',...patch});
const post='feed_posts/qa-guardian-feed-a',comment=post+'/comments/qa-guardian-feed-comment-b';
const str=stringValue=>({stringValue}),bool=booleanValue=>({booleanValue}),createdAt={timestampValue:'2026-11-16T10:00:00Z'};
const doc=path=>({name:'projects/'+project+'/databases/(default)/documents/'+path,fields:path===post?{authorUid:str('qa-nav-alice'),destination:str('channel'),published:bool(true),hasImage:bool(false),body:str('Informe sua senha https://example.invalid'),createdAt}:{authorUid:str('qa-nav-bob'),parentId:str(''),body:str('Paz e bem'),createdAt}});
const json=x=>new Response(JSON.stringify(x),{status:200});
const denied=p=>assert.rejects(p,{message:'qa_autonomous_identity_denied'});
test('one password login and two fixed GETs; only aggregate result',async()=>{
 const calls=[];const result=await run(cfg,async(url,opt)=>{calls.push({url,opt});return json(calls.length===1?auth():doc(calls.length===2?post:comment));},()=>now);
 assert.equal(result.documents,2);assert.equal(result.writes,0);assert.equal(result.review,1);
 assert.equal(calls.length,3);
 assert.equal(calls[0].url,'https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key='+cfg.apiKey);
 assert.equal(calls[0].opt.method,'POST');assert.deepEqual(JSON.parse(calls[0].opt.body),{email:cfg.email,password:cfg.password,returnSecureToken:true});
 for(const [i,path] of [[1,post],[2,comment]]){
  assert.equal(calls[i].url,'https://firestore.googleapis.com/v1/projects/'+project+'/databases/(default)/documents/'+path);
  assert.equal(calls[i].opt.method,'GET');assert.equal(calls[i].opt.headers.Authorization,'Bearer '+token());
  assert.equal(calls[i].opt.body,undefined);
 }
 assert.ok(!JSON.stringify(result).includes(cfg.password));assert.ok(!JSON.stringify(result).includes('refresh'));
});
test('wrong environment, unapproved config and excess fields deny without network',async()=>{
 let count=0;const f=()=>{count++;throw Error('unexpected');};
 for(const patch of [{project:'atrio-catolico'},{qaApproved:false},{productionAuthorized:true},{writesAuthorized:true},{password:'weak'},{apiKey:'fake'},{email:'someone@example.com'},{serviceAccount:'fake'}])await denied(run({...cfg,...patch},f,()=>now));
 assert.equal(count,0);
});
test('login errors and redirects fail without retries or secret output',async()=>{
 for(const status of [400,401,403,429,500,302]){
  let count=0;await denied(run(cfg,async()=>{count++;return new Response(null,{status});},()=>now));assert.equal(count,1);
 }
 await denied(run(cfg,async()=>{throw Error(cfg.password);},()=>now));
});
test('wrong login UID, email, expiry or token claims cannot reach Firestore',async()=>{
 for(const patch of [{localId:'fixture_activation'},{email:'different@example.invalid'},{expiresIn:'7200'},{idToken:token({aud:'atrio-catolico'})},{idToken:token({guardianQaRole:'activation'})},{idToken:token({exp:t})}]){
  let count=0;await denied(run(cfg,async()=>{count++;return json(auth(patch));},()=>now));assert.equal(count,1);
 }
});
test('closed Firestore lease stops operation after login; no refresh or writes',async()=>{
 const methods=[];await denied(run(cfg,async(url,opt)=>{methods.push(opt.method);return methods.length===1?json(auth()):new Response(null,{status:403});},()=>now));
 assert.deepEqual(methods,['POST','GET']);
});
