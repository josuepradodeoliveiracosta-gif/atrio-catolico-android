// QA candidate regression against a private composed snapshot or public CI fixture.
// Emulator only: no real account, secret, or remote access.
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createMockUserToken} from '@firebase/util';
import {initializeTestEnvironment,assertSucceeds,assertFails} from '@firebase/rules-unit-testing';
import {doc,setDoc,getDocFromServer,updateDoc,deleteDoc} from 'firebase/firestore';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
assert.ok(process.env.GUARDIAN_GENERAL_CANDIDATE);
const projectId='demo-atrio-v11';
const env=await initializeTestEnvironment({projectId,firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(process.env.GUARDIAN_GENERAL_CANDIDATE,'utf8')}});
const post='feed_posts/qa-guardian-feed-a',comment=post+'/comments/qa-guardian-feed-comment-b';
const principal='qa_guardian_principals/fixture_triage',policy='qa_guardian_control/policy';
const privatePaths=['chats/qa-nav-alice__qa-nav-bob/messages/fixture_message','chat_reports/fixture_evidence','chat_group_reports/fixture_evidence','profiles/qa-nav-alice','feed_posts/qa-private-timeline','feed_posts/unapproved-channel',post+'/media/image',principal,policy,'qa_guardian_sources/feed_shadow_a'];
const time=new Date('2026-11-16T10:00:00Z');
const p={authorUid:'qa-nav-alice',destination:'channel',format:'post',body:'Publicação sintética',published:true,hasImage:false,createdAt:time};
const c={authorUid:'qa-nav-bob',parentId:'',body:'Comentário sintético',createdAt:time};
const pol={enabled:false,shadowEnabled:true,approved:true,emergencyStop:false,allowHold:false};
const epoch=Math.floor(Date.now()/1000);
const lease={active:true,role:'triage',mode:'autonomous',sessionStartsAt:new Date((epoch-15)*1000),sessionExpiresAt:new Date((epoch+600)*1000)};
const approval=x=>({active:true,synthetic:true,ownerUid:x.authorUid,snapshot:x});
const seed=async rows=>env.withSecurityRulesDisabled(async ctx=>{for(const [path,value] of rows)await setDoc(doc(ctx.firestore(),path),value);});
const token=(at,patch={})=>createMockUserToken({sub:'fixture_triage',user_id:'fixture_triage',guardianQaRole:'triage',
 auth_time:at,iat:at,exp:at+3600,firebase:{sign_in_provider:'password',identities:{}},...patch},projectId);
const fresh=token(epoch-2),next=token(epoch-1);
let checks=0;
async function status(path,id,want,label){
 assert.ok([post,comment,...privatePaths].includes(path));
 const r=await fetch('http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/'+path,{
  method:'GET',headers:{Authorization:'Bearer '+id,Connection:'close'},redirect:'error',signal:AbortSignal.timeout(5000)});
 await r.arrayBuffer();
 assert.equal(r.status,want,label);
 checks++;
}
try{
 await env.clearFirestore();
 await seed([['app_config/community_feed',{enabled:true,forumRetired:true}],
 ['app_config/email_verification',{enabled:true,version:'2026-11-v1'}],
 ...privatePaths.filter(x=>x!==principal&&x!==policy&&x!=='qa_guardian_sources/feed_shadow_a').map(x=>[x,{body:'Fixture privada'}]),
 [post,p],[comment,c],[policy,pol],[principal,lease],
 ['qa_guardian_sources/feed_shadow_a',approval(p)],['qa_guardian_sources/feed_shadow_comment_b',approval(c)]]);
 for(const id of [fresh,next])for(const path of [post,comment])await status(path,id,200,'fresh');
 for(const path of privatePaths)await status(path,fresh,403,'private');
 for(const id of [token(epoch-20),token(epoch-120,{iat:epoch-1}),token(epoch-2,{guardianQaRole:'activation'}),
 token(epoch-2,{firebase:{sign_in_provider:'custom',identities:{}}})]){
  for(const path of [post,comment])await status(path,id,403,'invalid_token');
 }
 const tri=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage',auth_time:epoch-2,iat:epoch-2,firebase:{sign_in_provider:'password'}}).firestore();
 await assertFails(updateDoc(doc(tri,post),{published:false}));checks++;
 await assertFails(deleteDoc(doc(tri,comment)));checks++;
 await assertFails(setDoc(doc(tri,'qa_guardian_sources/fake'),approval(p)));checks++;
 await assertFails(updateDoc(doc(tri,principal),{active:true}));checks++;
 for(const [path,value] of [[policy,{...pol,emergencyStop:true}],[principal,{...lease,active:false}],[principal,{...lease,sessionExpiresAt:new Date((epoch-1)*1000)}]]){
  await seed([[policy,pol],[principal,lease],[path,value]]);
  for(const target of [post,comment])await status(target,fresh,403,'closed');
 }
 await seed([[policy,pol],[principal,{...lease,sessionStartsAt:new Date((epoch-1)*1000)}]]);
 for(const path of [post,comment]){await status(path,fresh,403,'old_campaign');await status(path,next,200,'new_campaign');}
 const alice=env.authenticatedContext('qa-nav-alice',{email:'alice.navegacao@qa.invalid',email_verified:true}).firestore();
 await assertSucceeds(getDocFromServer(doc(alice,post)));checks++;
 console.log('MARCO03_PRIVATE_CONTRACT_OK',checks);
}finally{await env.cleanup();}
