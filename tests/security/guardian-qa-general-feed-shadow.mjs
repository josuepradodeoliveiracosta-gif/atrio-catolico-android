// Read-only candidate for synthetic channel fixtures, never timeline or media.
import {doc,runTransaction} from 'firebase/firestore';
import {classify,decide} from '../../cloudflare/guardian-worker/src/policy.js';
export const FEED_PATH='feed_posts/qa-guardian-feed-a';
export const COMMENT_PATH=FEED_PATH+'/comments/qa-guardian-feed-comment-b';
export async function runFeedShadow(db){
 if(db?.app?.options?.projectId!=='demo-atrio-v11'||process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8089'||['GOOGLE_APPLICATION_CREDENTIALS','GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON','GUARDIAN_V2_ENABLED','FIREBASE_TOKEN','GOOGLE_OAUTH_ACCESS_TOKEN'].some(k=>process.env[k]))throw Error('demo_only');
 try{
  return await runTransaction(db,async t=>{
   const policy=(await t.get(doc(db,'qa_guardian_control/policy'))).data();
   if(!policy||policy.enabled!==false||policy.shadowEnabled!==true||policy.approved!==true||policy.emergencyStop!==false||policy.allowHold!==false)throw Error('closed');
   const p=(await t.get(doc(db,FEED_PATH))).data(),c=(await t.get(doc(db,COMMENT_PATH))).data();
   if(!p||!c||p.authorUid!=='qa-nav-alice'||p.destination!=='channel'||p.published!==true||p.hasImage===true||c.authorUid!=='qa-nav-bob'||c.parentId!==''||c.removed===true||typeof p.body!=='string'||typeof c.body!=='string'||p.body.length>8000||c.body.length>2000||typeof (p.title??'')!=='string'||(p.title??'').length>140)throw Error('invalid_fixture');
   const findings=[(p.title??'')+' '+p.body,c.body].map(x=>decide(classify(x,{})));
   return {status:'feed_shadow_demo',documents:2,review:findings.filter(x=>x!=='clear').length,clear:findings.filter(x=>x==='clear').length,writes:0,remoteAuthorized:false};
  },{maxAttempts:1});
 }catch{throw Error('feed_shadow_denied');}
}
