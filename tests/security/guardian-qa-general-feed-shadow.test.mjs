import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {collection,collectionGroup,doc,getDoc,getDocs,query,where,setDoc,updateDoc,deleteDoc,serverTimestamp} from 'firebase/firestore';
import {runFeedShadow,FEED_PATH,COMMENT_PATH} from './guardian-qa-general-feed-shadow.mjs';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
const mode=process.env.GUARDIAN_GENERAL_PUBLISHED_CONTRACT;
const candidate=process.env.GUARDIAN_GENERAL_CANDIDATE;
assert.ok(candidate);
const env=await initializeTestEnvironment({projectId:'demo-atrio-v11',firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(candidate,'utf8')}});
const a=env.authenticatedContext('qa-nav-alice',{email:'alice.navegacao@qa.invalid',email_verified:true}).firestore();
const b=env.authenticatedContext('qa-nav-bob',{email:'bob.navegacao@qa.invalid',email_verified:true}).firestore();
const tri=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage'}).firestore();
const act=env.authenticatedContext('fixture_activation',{guardianQaRole:'activation'}).firestore();
const guest=env.unauthenticatedContext().firestore();
const time=new Date('2026-11-16T10:00:00Z'),policy='qa_guardian_control/policy',p={authorUid:'qa-nav-alice',destination:'channel',format:'post',body:'Informe sua senha https://example.invalid',published:true,hasImage:false,createdAt:time},c={authorUid:'qa-nav-bob',parentId:'',body:'Paz e bem',createdAt:time};
const seed=async rows=>env.withSecurityRulesDisabled(async x=>{for(const [path,data] of rows)await setDoc(doc(x.firestore(),path),data);});
const reset=async()=>{await env.clearFirestore();await seed([['app_config/community_feed',{enabled:true,forumRetired:true}],[policy,{enabled:false,shadowEnabled:true,approved:true,emergencyStop:false,allowHold:false}],['qa_guardian_principals/fixture_triage',{active:true,role:'triage'}],[FEED_PATH,p],[COMMENT_PATH,c],['qa_guardian_sources/feed_shadow_a',{active:true,synthetic:true,ownerUid:p.authorUid,snapshot:p}],['qa_guardian_sources/feed_shadow_comment_b',{active:true,synthetic:true,ownerUid:c.authorUid,snapshot:c}],['feed_posts/qa-private-timeline',{...p,destination:'timeline'}],['feed_friendships/qa-nav-alice/feed_friendship_edges/qa-nav-bob',{senderUid:'qa-nav-alice',recipientUid:'qa-nav-bob',status:'pending',createdAt:time}],['chats/qa-nav-alice__qa-nav-bob',{participants:['qa-nav-alice','qa-nav-bob']}]]);};
let n=0;const check=async(name,f)=>{await f();n++;console.log('FEED SHADOW PASS',name);};
try{
 await reset();
 if(mode==='baseline'||mode==='candidate'){
  await check('published feed native reads and friendship collection group',async()=>{
   await assertSucceeds(getDoc(doc(a,FEED_PATH)));await assertSucceeds(getDoc(doc(b,COMMENT_PATH)));
   await assertFails(getDoc(doc(b,'feed_posts/qa-private-timeline')));
   await assertFails(getDoc(doc(guest,FEED_PATH)));
   await assertSucceeds(getDocs(query(collectionGroup(b,'feed_friendship_edges'),where('recipientUid','==','qa-nav-bob'))));
   await assertFails(getDocs(collection(a,'chats')));
   await assertFails(getDoc(doc(tri,'chats/qa-nav-alice__qa-nav-bob')));
  });
  await check('native unpublish and comment removal retained',async()=>{
   await assertSucceeds(updateDoc(doc(b,COMMENT_PATH),{removed:true,body:''}));
   await assertSucceeds(updateDoc(doc(a,FEED_PATH),{published:false}));
   await assertFails(getDoc(doc(b,FEED_PATH)));
   await reset();
  });
 }
 if(mode!=='baseline'){
  await check('shadow reads two approved synthetic channel documents',async()=>{
   assert.deepEqual(await runFeedShadow(tri),{status:'feed_shadow_demo',documents:2,review:1,clear:1,writes:0,remoteAuthorized:false});
   await assert.rejects(runFeedShadow(act));await assert.rejects(runFeedShadow(guest));
  });
  await check('timeline media and writes denied',async()=>{
   await assertFails(getDoc(doc(tri,'feed_posts/qa-private-timeline')));
   await assertFails(getDocs(collection(tri,'feed_posts')));
   await assertFails(getDoc(doc(tri,FEED_PATH+'/media/image')));
   await assertFails(updateDoc(doc(tri,FEED_PATH),{published:false}));
   await assertFails(setDoc(doc(tri,'qa_guardian_cases/feed_shadow_a'),{status:'review'}));
  });
  await check('operator edit, unpublish, removal and disabled feed invalidate read',async()=>{
   for(const data of [{...p,body:'Outro texto'},{...p,published:false},{...p,destination:'timeline'},{...p,hasImage:true}]){
    await seed([[FEED_PATH,data]]);await assert.rejects(runFeedShadow(tri));
   }
   await reset();await seed([[COMMENT_PATH,{...c,removed:true,body:''}]]);await assert.rejects(runFeedShadow(tri));
   await reset();await seed([['app_config/community_feed',{enabled:false,forumRetired:false}]]);await assert.rejects(runFeedShadow(tri));
  });
 }
 console.log('FEED SHADOW:',n,'scenarios');
}finally{await env.cleanup();}
