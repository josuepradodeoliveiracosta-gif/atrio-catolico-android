// QA Geral adapter: pure projection, no fetch, database, credentials or mutations.
// Only approved synthetic QA fixture paths; no private profiles, chats or groups.
import {classify, decide, safeNotice, VALID_ID} from './policy.js';
import {caseId} from './firestore.js';

export const QA_GENERAL_PROJECT='atrio-catolico-qa-general';
export const QA_GENERAL_DEMO='demo-atrio-v11';
const USERS=new Set(['qa-nav-alice','qa-nav-bob']);
const MAX=24;
const fixed=Object.freeze({
 'posts/qa-guardian-post-a':{kind:'post',owner:'qa-nav-alice'},
 'posts/qa-guardian-post-b':{kind:'post',owner:'qa-nav-bob'},
 'posts/qa-guardian-post-a/replies/qa-guardian-reply-b':{kind:'reply',owner:'qa-nav-bob'},
 'reports/qa-nav-bob_post_qa-guardian-post-a':{kind:'report',owner:'qa-nav-bob',target:'posts/qa-guardian-post-a'},
 'reports/qa-nav-alice_reply_qa-guardian-post-a_qa-guardian-reply-b':{kind:'report',owner:'qa-nav-alice',target:'posts/qa-guardian-post-a/replies/qa-guardian-reply-b'},
 'user_reports/qa-nav-alice__qa-nav-bob':{kind:'user_report',owner:'qa-nav-alice',target:'qa-nav-bob'}
});
export const QA_GENERAL_FIXTURE_PATHS=Object.freeze(Object.keys(fixed));
const denied=()=>{throw Error('qa_general_adapter_denied');};
const plain=x=>x!==null&&typeof x==='object'&&[Object.prototype,null].includes(Object.getPrototypeOf(x));
const has=(x,k)=>Object.hasOwn(x,k);
const keys=(x,required,optional=[])=>plain(x)&&required.every(k=>has(x,k))&&Reflect.ownKeys(x).every(k=>[...required,...optional].includes(k)&&has(Object.getOwnPropertyDescriptor(x,k),'value'));
const text=(s,min,max)=>typeof s==='string'&&s.trim().length>=min&&s.length<=max;
const ms=x=>Number.isSafeInteger(x)&&x>=0;
const deniedFlags=['remoteAuthorized','punishmentAuthorized','notificationDeliveryAuthorized'];

function validContext(c){
 return keys(c,['project','runtimeProject','mode','remoteAuthorized','punishmentAuthorized','notificationDeliveryAuthorized'])&&
   c.project===QA_GENERAL_PROJECT&&c.runtimeProject===QA_GENERAL_DEMO&&c.mode==='emulator-fixtures'&&deniedFlags.every(k=>c[k]===false);
}
function normalize(row,now){
 if(!keys(row,['path','data'])||typeof row.path!=='string'||!has(fixed,row.path))denied();
 const f=fixed[row.path],d=row.data;
 if(!plain(d)||!ms(d.createdAtMs)||d.createdAtMs>now)denied();
 if(f.kind==='post'||f.kind==='reply'){
   const common=['uid','authorName','body','createdAtMs'];
   if(!keys(d,f.kind==='post'?[...common,'title','category']:common,['updatedAtMs'])||
     d.uid!==f.owner||!text(d.authorName,2,35)||!text(d.body,f.kind==='post'?5:1,f.kind==='post'?1200:600)||
     (f.kind==='post'&&(!text(d.title,5,120)||!['Sagradas Escrituras','Apologética','Vida espiritual','História da Igreja','Liturgia','Santos','Juventude','Pedidos de oração'].includes(d.category)))||
     (has(d,'updatedAtMs')&&(!ms(d.updatedAtMs)||d.updatedAtMs<d.createdAtMs||d.updatedAtMs>now)))denied();
   return {kind:f.kind,path:row.path,owner:f.owner,revisionMs:d.updatedAtMs??d.createdAtMs,
     message:f.kind==='post'?d.title+' '+d.body:d.body};
 }
 if(f.kind==='report'){
   const parts=f.target.split('/');
   const isReply=parts.length===4;
   if(!keys(d,['reporterUid','postId','reason','createdAtMs',...(isReply?['replyId']:[])],['status','source'])||
       d.reporterUid!==f.owner||d.postId!==parts[1]||(isReply&&d.replyId!==parts[3])||
       !text(d.reason,5,300)||!['pending','dismissed','removed'].includes(d.status??'pending')||
       (has(d,'source')&&d.source!=='human'))denied();
   return {kind:f.kind,path:row.path,reporterUid:f.owner,target:f.target,status:d.status??'pending',createdAtMs:d.createdAtMs};
 }
 if(!keys(d,['reporterUid','targetUid','reason','createdAtMs'],['status'])||d.reporterUid!==f.owner||
   d.targetUid!==f.target||!USERS.has(d.targetUid)||d.targetUid===d.reporterUid||
   !text(d.reason,10,500)||!['pending','reviewed'].includes(d.status??'pending'))denied();
 return {kind:f.kind,path:row.path,reporterUid:f.owner,target:f.target,status:d.status??'pending',createdAtMs:d.createdAtMs};
}

// Input timestamps are explicitly projected to epoch milliseconds by emulator harness.
// A report is an allegation, not evidence of wrongdoing: never classify its text.
export async function adaptQaGeneralBatch(ctx,rows,now){
 if(!validContext(ctx)||!ms(now)||!Array.isArray(rows)||rows.length>MAX)denied();
 const normalized=new Map();
 for(const row of rows){
   const n=normalize(row,now);
   if(normalized.has(n.path))denied(); // no ambiguous or conflicting source snapshots
   normalized.set(n.path,n);
 }
 for(const n of normalized.values()){
   if(n.kind==='reply'&&!normalized.has(n.path.split('/').slice(0,2).join('/')))denied();
   if(n.kind==='report'&&n.status==='pending'&&!normalized.has(n.target))denied();
 }
 const proposals=[],humanReports=[];
 let clear=0,closedReports=0;
 for(const n of normalized.values()){
   if(n.kind==='report'||n.kind==='user_report'){
     if(n.status!=='pending'){closedReports++;continue;}
     humanReports.push({reportPath:n.path,reporterUid:n.reporterUid,target:n.target,kind:n.kind,
       createdAtMs:n.createdAtMs,status:'pending_human_review'});
     continue;
   }
   const finding=classify(n.message,{}),action=decide(finding);
   if(action==='clear'){clear++;continue;}
   if(!['warn','review'].includes(action)||!VALID_ID.test(n.owner))denied();
   const id=await caseId(n.path);
   // Stable case IDs are scoped by the eventual database; no production writes.
   // All signals are human review only, even hold_candidate.
   const notice=safeNotice(finding.rule,'review');
   const parts=n.path.split('/');
   proposals.push({caseId:id,casePath:'qa_guardian_cases/'+id,
     auditPath:'qa_guardian_audit/'+id,noticePath:'qa_guardian_notices/'+id,
     ownerUid:n.owner,targetPath:n.path,targetType:n.kind,postId:parts[1],
     ...(n.kind==='reply'?{replyId:parts[3]}:{}),
     sourceRevisionMs:n.revisionMs,status:'review',ruleCode:finding.rule,
     notice:{recipient:n.owner,event:'review_requested',title:notice.title,body:notice.body}});
 }
 return {status:'qa_general_emulator_projection',project:QA_GENERAL_PROJECT,remoteAuthorized:false,
   punishmentAuthorized:false,notificationDeliveryAuthorized:false,clear,closedReports,proposals,humanReports};
}
