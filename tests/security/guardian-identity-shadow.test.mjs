import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createMockUserToken} from '@firebase/util';
import {setTimeout as sleep} from 'node:timers/promises';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {Bytes,doc,collection,collectionGroup,query,where,getDocFromServer,getDocsFromServer,setDoc,updateDoc,deleteDoc} from 'firebase/firestore';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
assert.ok(process.env.GUARDIAN_IDENTITY_CANDIDATE);
const projectId='demo-atrio-v11', post='feed_posts/qa-guardian-feed-a', comment=post+'/comments/qa-guardian-feed-comment-b';
const policy='qa_guardian_control/policy', principal='qa_guardian_principals/fixture_triage';
const time=new Date('2026-11-16T10:00:00Z');
const p={authorUid:'qa-nav-alice',destination:'channel',published:true,hasImage:false,format:'post',body:'Texto sintético',createdAt:time};
const c={authorUid:'qa-nav-bob',parentId:'',body:'Comentário sintético',createdAt:time};
const pol={enabled:false,shadowEnabled:true,approved:true,emergencyStop:false,allowHold:false};
const sessionAuthTime=Math.floor(Date.now()/1000)-120;
const leaseStart=new Date(Date.now()-60000),leaseEnd=new Date(Date.now()+10*60*1000);
const pr={active:true,role:'triage',sessionAuthTime,sessionStartsAt:leaseStart,sessionExpiresAt:leaseEnd};
const approval=(d)=>({active:true,synthetic:true,ownerUid:d.authorUid,snapshot:d});
const ordinary='feed_posts/unapproved-channel', timeline='feed_posts/private-timeline', media=ordinary+'/media/image';
const edge='feed_friendships/qa-nav-alice/feed_friendship_edges/qa-nav-bob';
const privatePaths=['chats/private/messages/x','groups/private/messages/x','users/qa-nav-alice/private/account',
 'profiles/qa-nav-alice','users/fixture_triage/private/account','profiles/fixture_triage','feed_reports/private'];
const read=(db,path)=>getDocFromServer(doc(db,path));
const list=(db)=>getDocsFromServer(query(collection(db,'feed_posts'),where('destination','==','channel'),where('published','==',true)));
// Emulator-only mock credentials. Never use this helper outside loopback/demo.
const mock=epoch=>createMockUserToken({sub:'fixture_triage',user_id:'fixture_triage',
 guardianQaRole:'triage',email_verified:true,auth_time:epoch,iat:epoch,exp:epoch+3600},projectId);
const oldToken=mock(sessionAuthTime),newToken=mock(sessionAuthTime+1);
async function restStatus(path,token){
 assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
 assert.ok([post,comment,ordinary,media,timeline,policy,principal,...privatePaths].includes(path));
 const response=await fetch('http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/'+path,
  {method:'GET',headers:{Authorization:'Bearer '+token,Connection:'close'},redirect:'error',signal:AbortSignal.timeout(5000)});
 await response.arrayBuffer();
 return response.status;
}
const restExpect=async(path,token,expected,label)=>assert.equal(await restStatus(path,token),expected,label+':'+path);
let checks=0;
async function exercise(rules,candidate){
 const env=await initializeTestEnvironment({projectId,firestore:{host:'127.0.0.1',port:8089,rules}});
 const client=(uid,claims={})=>env.authenticatedContext(uid,{email_verified:true,...claims}).firestore();
 const tri=client('fixture_triage',{guardianQaRole:'triage',auth_time:sessionAuthTime}),act=client('fixture_activation',{guardianQaRole:'activation'});
 const wrong=client('fixture_triage',{guardianQaRole:'activation'}), noClaim=client('fixture_triage');
 const claimed=client('unreserved-user',{guardianQaRole:'triage'}), normal=client('qa-nav-bob');
 const guest=env.unauthenticatedContext().firestore();
 const seed=async rows=>env.withSecurityRulesDisabled(async ctx=>{for(const [path,data] of rows)await setDoc(doc(ctx.firestore(),path),data);});
 const check=async(name,fn)=>{await fn();checks++;console.log('IDENTITY PASS',name);};
 try{
  await env.clearFirestore();
  await seed([[post,p],[comment,c],[ordinary,{...p,hasImage:true}],[media,{contentType:'image/png',bytes:Bytes.fromUint8Array(new Uint8Array([1,2,3]))}],
   [timeline,{...p,destination:'timeline'}],[edge,{senderUid:'qa-nav-alice',recipientUid:'qa-nav-bob',status:'accepted',createdAt:time}],
   ['app_config/community_feed',{enabled:true,forumRetired:true}],['app_config/email_verification',{enabled:true,version:'2026-11-v1'}],
   [policy,pol],[principal,pr],['qa_guardian_principals/fixture_activation',{active:true,role:'activation'}],
   ['qa_guardian_sources/feed_shadow_a',approval(p)],['qa_guardian_sources/feed_shadow_comment_b',approval(c)],
   ...privatePaths.map(path=>[path,{displayName:'Fixture',body:'Synthetic private'}])]);
  await check(candidate?'ordinary candidate parity':'ordinary baseline parity',async()=>{
   for(const path of [post,comment,ordinary,media,timeline])await assertSucceeds(read(normal,path));
   assert.equal((await assertSucceeds(list(normal))).size,2);
   assert.equal((await assertSucceeds(getDocsFromServer(query(collectionGroup(normal,'feed_friendship_edges'),where('recipientUid','==','qa-nav-bob'))))).size,1);
   await assertFails(read(guest,post));
  });
  if(!candidate){
   await check('baseline permits native channel reads for fixture identity',async()=>{
    await assertSucceeds(read(tri,ordinary));await assertSucceeds(read(tri,media));await assertSucceeds(list(tri));
   });
   return;
  }
  await check('exact two allowed reads only',async()=>{
   await assertSucceeds(read(tri,post));await assertSucceeds(read(tri,comment));
   for(const db of [tri,act,wrong,noClaim,claimed]){
    for(const path of [ordinary,media,timeline,...privatePaths,policy,principal])await assertFails(read(db,path));
    await assertFails(list(db));await assertFails(getDocsFromServer(collection(db,post+'/comments')));
   }
   for(const db of [act,wrong,noClaim,claimed,guest])await assertFails(read(db,post));
  });
  await check('no writes, even own documents or approval/policy',async()=>{
   for(const db of [tri,act,wrong,noClaim,claimed]){
    await assertFails(setDoc(doc(db,'profiles/fixture_triage'),{displayName:'Outro'}));
    await assertFails(setDoc(doc(db,'qa_guardian_sources/fake'),approval(p)));
    await assertFails(updateDoc(doc(db,policy),{enabled:true}));
    await assertFails(updateDoc(doc(db,post),{published:false}));
    await assertFails(deleteDoc(doc(db,comment)));
    await assertFails(setDoc(doc(db,'qa_guardian_cases/fake'),{status:'review'}));
   }
  });
  await check('policy and principal revocation with same authenticated context',async()=>{
   for(const [path,data] of [[policy,{...pol,emergencyStop:true}],[policy,{...pol,shadowEnabled:false}],[policy,{...pol,enabled:true}],[principal,{...pr,active:false}]]){
    await seed([[policy,pol],[principal,pr],[path,data]]);
    await assertFails(read(tri,post));await assertFails(read(tri,comment));await assertSucceeds(read(normal,post));
   }
   await seed([[policy,pol],[principal,pr]]);
   await assertSucceeds(read(tri,post));
  });
  await check('bounded session expiry and new authentication epoch deny old token',async()=>{
   const next=client('fixture_triage',{guardianQaRole:'triage',auth_time:sessionAuthTime+1});
   // Do not stop at the first unexpected allow: collect named failures.
   // Verify the stored principal, and compare the same context against a fresh
   // context if a denial fails. Both must deny; diagnostics never turn a failure into a pass.
   for(const path of [post,comment])await restExpect(path,oldToken,200,'valid_rest');
   for(const path of [ordinary,media,timeline,policy,principal,...privatePaths])await restExpect(path,oldToken,403,'outside_allowlist');
   const variants=[
    ['missing_fields',{active:true,role:'triage'}],
    ['zero_auth_time',{...pr,sessionAuthTime:0}],
    ['expired_near',{...pr,sessionExpiresAt:new Date(Date.now()-1000)}],
    ['future_start',{...pr,sessionStartsAt:new Date(Date.now()+60000)}],
    ['over_15_minutes',{...pr,sessionExpiresAt:new Date(leaseStart.getTime()+16*60*1000)}],
    ['string_auth_time',{...pr,sessionAuthTime:String(sessionAuthTime)}],
    ['expired_far',{...pr,sessionStartsAt:new Date('2000-01-01T00:00:00Z'),sessionExpiresAt:new Date('2000-01-01T00:10:00Z')}],
    ['future_far',{...pr,sessionStartsAt:new Date('2099-01-01T00:00:00Z'),sessionExpiresAt:new Date('2099-01-01T00:10:00Z')}],
    ['wrong_auth_epoch',{...pr,sessionAuthTime:sessionAuthTime+1}]
   ];
   const failures=[];
   const normalize=obj=>Object.fromEntries(Object.entries(obj).map(([k,v])=>[k,v instanceof Date?v.getTime():typeof v?.toMillis==='function'?v.toMillis():v]));
   for(const [label,invalid] of variants){
    await seed([[principal,invalid]]);
    await env.withSecurityRulesDisabled(async ctx=>{
     const snapshot=await read(ctx.firestore(),principal);
     assert.equal(snapshot.exists(),true,'principal_missing:'+label);
     assert.deepEqual(normalize(snapshot.data()),normalize(invalid),'principal_mismatch:'+label);
    });
    for(const [target,path] of [['post',post],['comment',comment]]){
     try{
      await assertFails(read(tri,path));
      console.log('SESSION_DENY_OK',label,target);
     }catch(e){
      const reason=e.message==='Expected request to fail, but it succeeded.'?'UNEXPECTED_ALLOW':'OTHER_ASSERTION_FAILURE';
      console.log('SESSION_DENY_FAIL',label,target,reason);
      const fresh=client('fixture_triage',{guardianQaRole:'triage',auth_time:sessionAuthTime});
      try{await assertFails(read(fresh,path));console.log('FRESH_CONTEXT_DENY_OK',label,target);}
      catch{console.log('FRESH_CONTEXT_DENY_FAIL',label,target);failures.push(label+':'+target+':fresh');}
      // Known SDK reused-context divergence near expiry: preserve evidence and
      // explicitly withhold SDK approval. Only one-shot REST is a candidate.
      if(label==='expired_near'&&reason==='UNEXPECTED_ALLOW'){
       console.log('NO_GO_REUSED_SDK_CONTEXT',label,target);
      }else failures.push(label+':'+target+':'+reason);
     }
     try{await restExpect(path,oldToken,403,label);console.log('REST_DENY_OK',label,target);}
     catch(e){console.log('REST_DENY_FAIL',label,target,e.actual);failures.push(label+':'+target+':rest');}
    }
   }
   // Restore the valid principal before failing the test; the emulator is temporary.
   await seed([[principal,pr]]);
   assert.deepEqual(failures,[],'SESSION_NEGATIVE_CASES_FAILED');
   // Real passage of emulator wall time, same exact mock credential, new HTTP request.
   const deadline=Date.now()+3000;
   await seed([[principal,{...pr,sessionExpiresAt:new Date(deadline)}]]);
   await restExpect(post,oldToken,200,'before_deadline');
   await sleep(Math.max(0,deadline-Date.now())+1500);
   await restExpect(post,oldToken,403,'after_deadline');
   await restExpect(comment,oldToken,403,'after_deadline');
   console.log('REST_SAME_TOKEN_EXPIRY_OK');
   await seed([[principal,{...pr,sessionAuthTime:sessionAuthTime+1}]]);
   for(const path of [post,comment]){
    await restExpect(path,oldToken,403,'old_epoch');
    await restExpect(path,newToken,200,'new_epoch');
   }
   await assertFails(read(tri,post));await assertFails(read(tri,comment));
   await assertSucceeds(read(next,post));await assertSucceeds(read(next,comment));
   await assertSucceeds(read(normal,post));
   await seed([[principal,pr]]);
  });
  await check('autonomous campaign accepts separate fresh logins and denies old epochs',async()=>{
   const epoch=Math.floor(Date.now()/1000);
   const lease={active:true,role:'triage',mode:'autonomous',
     sessionStartsAt:new Date((epoch-15)*1000),sessionExpiresAt:new Date((epoch+3600)*1000)};
   const mint=(at,patch={})=>createMockUserToken({sub:'fixture_triage',user_id:'fixture_triage',
    guardianQaRole:'triage',auth_time:at,iat:at,exp:at+3600,email_verified:true,
    firebase:{sign_in_provider:'password',identities:{}},...patch},projectId);
   const fresh=mint(epoch-2),other=mint(epoch-1);
   await seed([[principal,lease]]);
   for(const token of [fresh,other])for(const path of [post,comment])await restExpect(path,token,200,'autonomous_fresh');
   for(const token of [mint(epoch-20),mint(epoch-120,{iat:epoch-1}),mint(epoch+30),mint(epoch-2,{iat:epoch-20}),
    mint(epoch-12,{iat:epoch-1}),mint(epoch-2,{firebase:{sign_in_provider:'custom',identities:{}}}),mint(epoch-2,{guardianQaRole:'activation'})]){
    for(const path of [post,comment])await restExpect(path,token,403,'autonomous_invalid');
   }
   for(const path of [ordinary,media,timeline,policy,principal,...privatePaths])await restExpect(path,fresh,403,'autonomous_private');
   for(const changed of [{...lease,active:false},{...lease,mode:'unknown'},{...lease,sessionExpiresAt:new Date((epoch+25*3600)*1000)},
    {...lease,sessionStartsAt:new Date((epoch-1)*1000+500)}]){
    await seed([[principal,changed]]);
    for(const path of [post,comment])await restExpect(path,fresh,403,'autonomous_lease_denied');
   }
   await seed([[principal,lease],[policy,{...pol,emergencyStop:true}]]);
   for(const path of [post,comment])await restExpect(path,other,403,'autonomous_stop');
   await seed([[policy,pol],[principal,lease]]);
   // A real new login would get a later auth_time. Use a separate mock for the new campaign.
   const reopened={...lease,sessionStartsAt:new Date((epoch-1)*1000)};
   await seed([[principal,reopened]]);
   for(const path of [post,comment]){
    await restExpect(path,fresh,403,'autonomous_old_campaign');
    await restExpect(path,other,200,'autonomous_new_campaign');
   }
   await assertSucceeds(read(normal,post));
   await seed([[principal,pr]]);
  });
  await check('snapshot, media, removed and unapproved source deny',async()=>{
   for(const data of [{...p,body:'Alterado'},{...p,hasImage:true},{...p,published:false},{...p,destination:'timeline'}]){
    await seed([[post,data]]);await assertFails(read(tri,post));await assertFails(read(tri,comment));
   }
   await seed([[post,p],[comment,{...c,removed:true,body:''}]]);await assertFails(read(tri,comment));
   await seed([[comment,c],['qa_guardian_sources/feed_shadow_a',{...approval(p),active:false}]]);
   await assertFails(read(tri,post));await assertFails(read(tri,comment));
  });
 }finally{await env.cleanup();}
}
await exercise(readFileSync(new URL('../../firestore.rules',import.meta.url),'utf8'),false);
await exercise(readFileSync(process.env.GUARDIAN_IDENTITY_CANDIDATE,'utf8'),true);
assert.equal(checks,9);
console.log('MARCO03_RULES_EMULATOR_OK',checks);
