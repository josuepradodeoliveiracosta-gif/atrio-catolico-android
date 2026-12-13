import {test} from 'node:test';
import assert from 'node:assert/strict';
import {runQaGeneralFeedIdentity as run} from './qa-general-feed-identity.js';
const project='atrio-catolico-qa-general',root='projects/'+project+'/databases/(default)/documents/';
const p='feed_posts/qa-guardian-feed-a',c=p+'/comments/qa-guardian-feed-comment-b';
const now=Date.UTC(2026,10,29),t=now/1000;
const context={project,mode:'qa-general-feed-shadow',approvedSynthetic:true,productionAuthorized:false,writesAuthorized:false};
const claims={iss:'https://securetoken.google.com/'+project,aud:project,sub:'fixture_triage',user_id:'fixture_triage',
 guardianQaRole:'triage',firebase:{sign_in_provider:'password'},iat:t-30,auth_time:t-60,exp:t+300};
const enc=x=>Buffer.from(JSON.stringify(x)).toString('base64url');
const token=(patch={},header={alg:'RS256',kid:'fake-test'})=>enc(header)+'.'+enc({...claims,...patch})+'.fake_signature';
const str=stringValue=>({stringValue}),bool=booleanValue=>({booleanValue});
const date={timestampValue:'2026-11-16T10:00:00Z'};
const doc=(path,patch={})=>({name:root+path,fields:path===p?{
 authorUid:str('qa-nav-alice'),destination:str('channel'),published:bool(true),hasImage:bool(false),
 body:str('Informe sua senha https://example.invalid'),createdAt:date,...patch
 }:{authorUid:str('qa-nav-bob'),parentId:str(''),body:str('Paz e bem'),createdAt:date,...patch}});
const json=x=>new Response(JSON.stringify(x),{status:200});
const denied=promise=>assert.rejects(promise,{message:'qa_general_feed_identity_denied'});
test('fixed QA GETs only, original token, redirect manual, aggregate response',async()=>{
 const calls=[];const id=token();
 const r=await run(context,id,async(url,opts)=>{
  calls.push({url,opts});return json(doc(calls.length===1?p:c));
 },()=>now);
 assert.deepEqual(r,{status:'qa_general_feed_read_only',documents:2,review:1,clear:1,writes:0,productionAuthorized:false});
 assert.deepEqual(calls.map(x=>x.url),[p,c].map(x=>'https://firestore.googleapis.com/v1/'+root+x));
 for(const {opts} of calls){assert.equal(opts.method,'GET');assert.equal(opts.redirect,'manual');assert.equal(opts.headers.Authorization,'Bearer '+id);assert.equal(opts.body,undefined);}
 assert.ok(!JSON.stringify(r).includes('example.invalid'));
});
test('cross-project context and arbitrary paths, writes, credential objects denied before I/O',async()=>{
 let calls=0;const f=()=>{calls++;throw Error('unexpected')};
 for(const patch of [{project:'atrio-catolico'},{project:'atrio-catolico-qa-v2'},{productionAuthorized:true},{writesAuthorized:true},{approvedSynthetic:false},{path:'chats/a'},{serviceAccount:'unexpected'}])
  await denied(run({...context,...patch},token(),f,()=>now));
 await denied(run(context,{access_token:'fake'},f,()=>now));assert.equal(calls,0);
});
test('wrong role, issuer, audience, uid, provider, expiry and long lifetime rejected before I/O',async()=>{
 let calls=0;const f=()=>{calls++;throw Error('unexpected')};
 for(const patch of [{guardianQaRole:'activation'},{sub:'fixture_activation'},{user_id:'other'},{aud:'atrio-catolico'},
 {iss:'https://securetoken.google.com/atrio-catolico'},{firebase:{sign_in_provider:'custom'}},{exp:t},{iat:t+1},{auth_time:t+1},{exp:t+4000}])
  await denied(run(context,token(patch),f,()=>now));
 await denied(run(context,token({},{alg:'none',kid:'fake'}),f,()=>now));
 await denied(run(context,'oauth-token',f,()=>now));assert.equal(calls,0);
});
test('structurally plausible token cannot bypass upstream authentication or Rules',async()=>{
 for(const code of [401,403,404,429,500,302]){
  let calls=0;await denied(run(context,token(),async()=>{calls++;return new Response(null,{status:code});},()=>now));
  assert.equal(calls,1);
 }
});
test('policy closure between reads discards result and does not retry',async()=>{
 let calls=0;await denied(run(context,token(),async()=>++calls===1?json(doc(p)):new Response(null,{status:403}),()=>now));
 assert.equal(calls,2);
});
test('wrong path or private response, oversized payload, malformed JSON denied',async()=>{
 for(const r of [()=>json({...doc(p),name:root+'chats/private'}),()=>new Response('x'.repeat(8193)),()=>new Response('{')]){
  let calls=0;await denied(run(context,token(),async()=>{calls++;return r()},()=>now));assert.equal(calls,1);
 }
});
test('ineligible channel and comments rejected without emitting findings',async()=>{
 for(const patch of [{destination:str('timeline')},{published:bool(false)},{hasImage:bool(true)},{authorUid:str('other')},{body:str('x'.repeat(3900))}]){
  let calls=0;await denied(run(context,token(),async()=>json(++calls===1?doc(p,patch):doc(c)),()=>now));
 }
 for(const patch of [{removed:bool(true)},{parentId:str('nested')},{authorUid:str('other')}]) {
  let calls=0;await denied(run(context,token(),async()=>json(++calls===1?doc(p):doc(c,patch)),()=>now));
 }
});

test('expiry during first response blocks second GET without refresh',async()=>{
 let current=now,calls=0;
 await denied(run(context,token({exp:t+1}),async()=>{calls++;current+=1000;return json(doc(p));},()=>current));
 assert.equal(calls,1);
});
test('expiry during second response discards all findings',async()=>{
 let current=now,calls=0;
 await denied(run(context,token({exp:t+2}),async()=>{calls++;current+=1000;return json(doc(calls===1?p:c));},()=>current));
 assert.equal(calls,2);
});
test('clock rollback or invalid time fails closed without additional reads',async()=>{
 for(const value of [now-1,NaN,Infinity]){
  let current=now,calls=0;
  await denied(run(context,token(),async()=>{calls++;current=value;return json(doc(p));},()=>current));
  assert.equal(calls,1);
 }
});
test('session deadline blocks further reads even with valid token',async()=>{
 let current=now,calls=0;
 await denied(run(context,token(),async()=>{calls++;current+=15000;return json(doc(p));},()=>current));
 assert.equal(calls,1);
});
test('fresh clock checks allow a bounded two-read session only',async()=>{
 let current=now,calls=0;
 const result=await run(context,token(),async()=>{calls++;current+=100;return json(doc(calls===1?p:c));},()=>current);
 assert.equal(calls,2);assert.equal(result.documents,2);assert.equal(result.writes,0);
});
