// A read-only cycle, isolated to the local emulator. No writer or credentials.
// Exact three synthetic fixture paths; all-or-nothing aggregate, no content logs.
import {doc,runTransaction} from 'firebase/firestore';
import {adaptQaGeneralBatch,QA_GENERAL_PROJECT,QA_GENERAL_DEMO,QA_GENERAL_FIXTURE_PATHS as paths} from '../../cloudflare/guardian-worker/src/qa-general-adapter.js';
const ctx=Object.freeze({project:QA_GENERAL_PROJECT,runtimeProject:QA_GENERAL_DEMO,mode:'emulator-fixtures',remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false});
function checkPolicy(p){
 if(!p.exists()||p.data().shadowEnabled!==true||p.data().enabled!==false||p.data().approved!==true||p.data().emergencyStop!==false||p.data().allowHold!==false)throw Error('shadow_closed');
}
export async function runGeneralShadow(db){
 if(db?.app?.options?.projectId!==QA_GENERAL_DEMO||process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8089'||['GOOGLE_APPLICATION_CREDENTIALS','GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON','GUARDIAN_V2_ENABLED','FIREBASE_TOKEN','GOOGLE_OAUTH_ACCESS_TOKEN'].some(k=>process.env[k]))throw Error('demo_only');
 try{
  return await runTransaction(db,async t=>{
   checkPolicy(await t.get(doc(db,'qa_guardian_control/policy')));
   const rows=[];
   for(const path of paths.slice(0,3)){
    const s=await t.get(doc(db,path));
    if(!s.exists())throw Error('source_missing');
    const data=s.data();
    for(const k of ['createdAt','updatedAt'])if(Object.hasOwn(data,k)){data[k+'Ms']=data[k].toMillis();delete data[k];}
    rows.push({path,data});
   }
   const report=await adaptQaGeneralBatch(ctx,rows,Date.now()+1000);
   return {status:'shadow_read_only_demo',documents:rows.length,clear:report.clear,review:report.proposals.length,remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false,writes:0};
  },{maxAttempts:1});
 }catch{throw Error('qa_general_shadow_denied');}
}
