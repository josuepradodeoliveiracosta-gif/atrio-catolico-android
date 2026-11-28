// Client-SDK transaction, emulator only. No remote credentials or delivery.
import {doc,runTransaction,serverTimestamp} from 'firebase/firestore';
import {adaptQaGeneralBatch,QA_GENERAL_PROJECT,QA_GENERAL_DEMO,QA_GENERAL_FIXTURE_PATHS as paths} from '../../cloudflare/guardian-worker/src/qa-general-adapter.js';
import {caseId} from '../../cloudflare/guardian-worker/src/firestore.js';
const ctx={project:QA_GENERAL_PROJECT,runtimeProject:QA_GENERAL_DEMO,mode:'emulator-fixtures',remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false};
function demo(db){
 if(db?.app?.options?.projectId!==QA_GENERAL_DEMO||process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8089'||
 ['GOOGLE_APPLICATION_CREDENTIALS','GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON','GUARDIAN_V2_ENABLED'].some(k=>process.env[k]))throw Error('demo_only');
}
function project(s){
 if(!s.exists())throw Error('source_missing');
 const data=s.data();
 for(const k of ['createdAt','updatedAt'])if(Object.hasOwn(data,k)){data[k+'Ms']=data[k].toMillis();delete data[k];}
 return {path:s.ref.path,data};
}
export async function proposeGeneralCase(db,path){
 demo(db);
 if(!paths.slice(0,3).includes(path))throw Error('source_denied');
 const id=await caseId(path),target=doc(db,'qa_guardian_cases',id);
 return runTransaction(db,async t=>{
   const p=await t.get(doc(db,'qa_guardian_control/policy'));
   if(!p.exists()||p.data().enabled!==true||p.data().approved!==true||p.data().emergencyStop!==false||p.data().allowHold!==false)throw Error('policy_closed');
   const b=await t.get(doc(db,'qa_guardian_control/budget')),c=await t.get(target);
   if(c.exists())return 'duplicate';
   const s=await t.get(doc(db,path)),rows=[project(s)];
   if(path===paths[2])rows.unshift(project(await t.get(doc(db,paths[0]))));
   const r=await adaptQaGeneralBatch(ctx,rows,Date.now()+1000);
   const selected=r.proposals.find(x=>x.targetPath===path);
   if(!selected)return 'clear';
   if(!b.exists()||!Number.isSafeInteger(b.data().used)||b.data().used<0||b.data().used>=12)throw Error('budget_exhausted');
   const source=s.data(),revision=source.updatedAt??source.createdAt;
   t.set(target,{ownerUid:selected.ownerUid,postId:selected.postId,replyId:selected.replyId??'',sourceRevision:revision,status:'review',ruleCode:selected.ruleCode,createdAt:serverTimestamp()});
   t.set(doc(db,selected.auditPath),{caseId:id,event:'review_requested',actor:'fixture_triage',at:serverTimestamp()});
   t.set(doc(db,selected.noticePath),{caseId:id,recipient:selected.ownerUid,event:'review_requested',at:serverTimestamp()});
   t.update(doc(db,'qa_guardian_control/budget'),{used:b.data().used+1,lastCase:id,updatedAt:serverTimestamp()});
   return 'proposed';
 });
}
