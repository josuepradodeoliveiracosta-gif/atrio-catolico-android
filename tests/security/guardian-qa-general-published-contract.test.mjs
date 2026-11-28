// Exact published-contract regression. Synthetic emulator data only.
// Do not import or print private Rules. Must run independently on baseline/candidate.
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {collection,collectionGroup,doc,getDocFromServer,getDocsFromServer,query,where,limit,setDoc,updateDoc,deleteDoc,writeBatch,serverTimestamp,Timestamp} from 'firebase/firestore';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
assert.ok(['baseline','candidate'].includes(process.env.GUARDIAN_GENERAL_PUBLISHED_CONTRACT));
const candidate=process.env.GUARDIAN_GENERAL_PUBLISHED_CONTRACT==='candidate';
const env=await initializeTestEnvironment({projectId:'demo-atrio-v11',firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(process.env.GUARDIAN_GENERAL_CANDIDATE,'utf8')}});
const alice='qa-nav-alice',bob='qa-nav-bob',moderator='qa-nav-moderador';
const user=(uid,email,extra={})=>env.authenticatedContext(uid,{email,email_verified:true,...extra}).firestore();
const a=user(alice,'alice.navegacao@qa.invalid'),b=user(bob,'bob.navegacao@qa.invalid'),m=user(moderator,'moderador.navegacao@qa.invalid');
const tri=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage'}).firestore();
const forged=user(alice,'alice.navegacao@qa.invalid',{guardianQaRole:'triage'});
const guest=env.unauthenticatedContext().firestore();
const chat='chats/'+alice+'__'+bob,msg=chat+'/messages/fixture_message',evidence='chat_reports/fixture_evidence',groupEvidence='chat_group_reports/fixture_evidence',block='users/'+alice+'/blockedMembers/'+bob;
const channel='feed_channels/'+alice,post='feed_posts/fixture_native_channel',comment=post+'/comments/fixture_comment',notice='feed_notices/'+alice+'/items/fixture_comment',report='feed_reports/fixture_native_report',timeline='feed_posts/fixture_native_timeline',edge='feed_friendships/'+alice+'/feed_friendship_edges/'+bob;
const config='app_config/conversations',feed='app_config/community_feed';
const now=Timestamp.now(),expiry=Timestamp.fromMillis(now.toMillis()+86400000);
const open={enabled:true,minorPolicyApproved:true,version:'2026-11-v1',safetyReviewVersion:'2026-11-safety-v1',qaSimpleDirectEnabled:true,pushPilot:{enabled:true,projectId:'atrio-catolico-qa-general',databaseId:'(default)',roundId:'qa-199-push-isolado',ageMode:'eligible',expiresAt:expiry}};
const age={status:'eligible',minimumAge:18,policyVersion:'2026-11-18plus-qa-v1',reviewExpiresAt:expiry};
const read=(db,path)=>getDocFromServer(doc(db,path));
const seed=async rows=>env.withSecurityRulesDisabled(async x=>{for(const [path,data] of rows)await setDoc(doc(x.firestore(),path),data);});
async function reset(){
 await env.clearFirestore();
 await seed([[config,open],[feed,{enabled:true,forumRetired:true}],['admins/'+moderator,{enabled:true}],
 ...[alice,bob].map(uid=>['users/'+uid+'/chatAgeEligibility/current',age]),
 [chat,{participants:[alice,bob],requesterUid:alice,recipientUid:bob,status:'accepted',createdAt:now}],
 [msg,{uid:alice,text:'Mensagem sintética',kind:'text',createdAt:now}],
 [evidence,{reporterUid:alice,chatId:alice+'__'+bob}],[groupEvidence,{reporterUid:alice}],
 ['qa_guardian_principals/fixture_triage',{active:true,role:'triage'}],
 ['qa_guardian_control/policy',{enabled:false,shadowEnabled:true,approved:true,emergencyStop:false,allowHold:false}]]);
}
let count=0;const check=async(name,f)=>{await f();count++;console.log('PUBLISHED CONTRACT PASS',name);};
try{
 await reset();
 await check('active chat participant reads, no global inbox listing',async()=>{
  assert.ok((await assertSucceeds(read(a,chat))).exists());
  assert.ok((await assertSucceeds(read(b,msg))).exists());
  await assertSucceeds(getDocsFromServer(collection(a,chat+'/messages')));
  await assertFails(getDocsFromServer(query(collection(a,'chats'),where('participants','array-contains',alice),limit(100))));
  for(const db of [tri,guest,m])await assertFails(read(db,msg));
  if(candidate)await assertFails(read(forged,msg));
 });
 await check('blocked peer and revoked age gate close chat access',async()=>{
  await assertSucceeds(setDoc(doc(a,block),{createdAt:serverTimestamp()}));
  await assertFails(read(b,chat));await assertFails(read(a,msg));
  await assertSucceeds(deleteDoc(doc(a,block)));
  await assertSucceeds(read(b,msg));
  await seed([['users/'+bob+'/chatAgeEligibility/current',{...age,reviewExpiresAt:Timestamp.fromMillis(1)}]]);
  await assertFails(read(b,msg));
  await reset();
 });
 await check('private evidence retains owner/moderator access only',async()=>{
  for(const path of [evidence,groupEvidence]){
   await assertSucceeds(read(a,path));await assertSucceeds(read(m,path));
   await assertFails(read(b,path));await assertFails(read(tri,path));await assertFails(read(guest,path));
   if(candidate)await assertFails(read(forged,path));
  }
  await assertFails(getDocsFromServer(collection(a,'chat_reports')));
  await assertSucceeds(getDocsFromServer(collection(m,'chat_reports')));
 });
 await check('native feed channel, comment and recipient notice',async()=>{
  await assertSucceeds(setDoc(doc(a,channel),{name:'Canal QA',updatedAt:serverTimestamp()}));
  await assertSucceeds(setDoc(doc(a,post),{authorUid:alice,destination:'channel',format:'post',body:'Publicação sintética',published:true,createdAt:serverTimestamp()}));
  const batch=writeBatch(b);
  batch.set(doc(b,comment),{authorUid:bob,parentId:'',body:'Comentário sintético',createdAt:serverTimestamp()});
  batch.set(doc(b,notice),{postId:'fixture_native_channel',kind:'comment',createdAt:serverTimestamp(),read:false});
  await assertSucceeds(batch.commit());
  await assertSucceeds(read(a,notice));await assertFails(read(b,notice));await assertFails(read(tri,notice));
  await assertSucceeds(updateDoc(doc(a,notice),{read:true}));
  await assertFails(read(tri,post));await assertFails(read(tri,comment));
 });
 await check('feed report target evidence and review are preserved',async()=>{
  await assertSucceeds(setDoc(doc(b,report),{reporterUid:bob,targetUid:alice,targetId:'fixture_native_channel',targetType:'post',commentId:'',title:'',body:'Publicação sintética',reason:'Relato sintético',status:'pending',createdAt:serverTimestamp()}));
  await assertSucceeds(read(b,report));await assertSucceeds(read(m,report));
  await assertFails(read(a,report));await assertFails(read(tri,report));
  await assertFails(updateDoc(doc(b,report),{status:'reviewed',reviewedAt:serverTimestamp(),reviewedBy:bob}));
  await assertSucceeds(updateDoc(doc(m,report),{status:'reviewed',reviewedAt:serverTimestamp(),reviewedBy:moderator}));
  assert.equal((await read(m,report)).get('status'),'reviewed');
 });
 await check('private timeline friendship and revocation unchanged',async()=>{
  await assertSucceeds(setDoc(doc(a,timeline),{authorUid:alice,destination:'timeline',format:'post',body:'Linha sintética',published:true,createdAt:serverTimestamp()}));
  await assertFails(read(b,timeline));await assertFails(read(tri,timeline));
  await assertSucceeds(setDoc(doc(a,edge),{senderUid:alice,recipientUid:bob,status:'pending',createdAt:serverTimestamp()}));
  const incoming=await assertSucceeds(getDocsFromServer(query(collectionGroup(b,'feed_friendship_edges'),where('recipientUid','==',bob))));
  assert.equal(incoming.size,1);
  await assertSucceeds(updateDoc(doc(b,edge),{status:'accepted'}));
  await assertSucceeds(read(b,timeline));await assertFails(read(tri,timeline));
  await assertSucceeds(setDoc(doc(a,block),{createdAt:serverTimestamp()}));
  await assertFails(read(b,timeline));
  await assertSucceeds(deleteDoc(doc(a,block)));
  await assertSucceeds(deleteDoc(doc(b,edge)));await assertFails(read(b,timeline));
 });
 if(candidate)await check('legacy identities cannot enter reserved namespace; no nested edge writes',async()=>{
  await assertFails(setDoc(doc(a,'qa_guardian_sources/forged'),{active:true}));
  await assertFails(setDoc(doc(m,'qa_guardian_cases/forged'),{status:'review'}));
  await assertFails(setDoc(doc(a,'qa_guardian_sources/forged/feed_friendship_edges/'+bob),{senderUid:alice,recipientUid:bob,status:'pending'}));
  await assertFails(read(forged,post));await assertFails(read(forged,channel));
 });
 console.log('PUBLISHED CONTRACT:',count,'scenarios');
}finally{await env.cleanup();}
