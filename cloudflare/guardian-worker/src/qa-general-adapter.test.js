import test from 'node:test';
import assert from 'node:assert/strict';
import {adaptQaGeneralBatch,QA_GENERAL_PROJECT,QA_GENERAL_DEMO,QA_GENERAL_FIXTURE_PATHS} from './qa-general-adapter.js';
const now=1000,ctx={project:QA_GENERAL_PROJECT,runtimeProject:QA_GENERAL_DEMO,mode:'emulator-fixtures',remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false};
const post={path:QA_GENERAL_FIXTURE_PATHS[0],data:{uid:'qa-nav-alice',authorName:'Alice QA',title:'Discussão fictícia',body:'Informe sua senha https://example.invalid',category:'Vida espiritual',createdAtMs:10}};
const reply={path:QA_GENERAL_FIXTURE_PATHS[2],data:{uid:'qa-nav-bob',authorName:'Bob QA',body:'Paz e bem',createdAtMs:20}};
const report={path:QA_GENERAL_FIXTURE_PATHS[3],data:{reporterUid:'qa-nav-bob',postId:'qa-guardian-post-a',reason:'Informe sua senha https://example.invalid',createdAtMs:30}};
const user={path:QA_GENERAL_FIXTURE_PATHS[5],data:{reporterUid:'qa-nav-alice',targetUid:'qa-nav-bob',reason:'Relato fictício de QA',createdAtMs:40}};
test('real QA General fields mapped; hold becomes review, no raw content',async()=>{
 const r=await adaptQaGeneralBatch(ctx,[post,reply,report,user],now);
 assert.equal(r.proposals.length,1);assert.equal(r.clear,1);assert.equal(r.humanReports.length,2);
 const c=r.proposals[0];assert.equal(c.status,'review');assert.equal(c.ownerUid,'qa-nav-alice');assert.equal(c.ruleCode,'possible_phishing');
 assert.equal(c.notice.recipient,c.ownerUid);assert.ok(c.casePath.startsWith('qa_guardian_cases/guard_'));
 assert.equal(r.remoteAuthorized,false);assert.equal(r.punishmentAuthorized,false);assert.equal(r.notificationDeliveryAuthorized,false);
 assert.ok(!JSON.stringify(r).includes('example.invalid'));
});
test('same source stable ID; edited version retained',async()=>{
 const a=await adaptQaGeneralBatch(ctx,[post],now), b=await adaptQaGeneralBatch(ctx,[{...post,data:{...post.data,updatedAtMs:100}}],now);
 assert.equal(a.proposals[0].caseId,b.proposals[0].caseId);assert.equal(b.proposals[0].sourceRevisionMs,100);
});
test('private paths, arbitrary posts, wrong project and flags denied',async()=>{
 for(const path of ['chats/a/messages/b','users/qa-nav-alice/private/account','posts/other','profiles/qa-nav-alice','feed_reports/a']){
   await assert.rejects(adaptQaGeneralBatch(ctx,[{...post,path}],now));
 }
 for(const override of [{project:'atrio-catolico'},{project:'atrio-catolico-qa-v2'},{runtimeProject:QA_GENERAL_PROJECT},{remoteAuthorized:true},{punishmentAuthorized:true},{notificationDeliveryAuthorized:true}]){
   await assert.rejects(adaptQaGeneralBatch({...ctx,...override},[post],now));
 }
});
test('unregistered owners, extra fields, forged timestamps and duplicate snapshots denied',async()=>{
 for(const data of [{...post.data,uid:'qa-nav-bob'},{...post.data,qaFixture:true},{...post.data,updatedAtMs:0},{...post.data,createdAtMs:now+1}]){
  await assert.rejects(adaptQaGeneralBatch(ctx,[{...post,data}],now));
 }
 await assert.rejects(adaptQaGeneralBatch(ctx,[post,post],now));
});
test('reports never classified; closed reports skipped; missing targets denied',async()=>{
 await assert.rejects(adaptQaGeneralBatch(ctx,[report],now));
 await assert.rejects(adaptQaGeneralBatch(ctx,[reply],now));
 const r=await adaptQaGeneralBatch(ctx,[{...post,data:{...post.data,body:'Paz e bem'}},{...report,data:{...report.data,status:'dismissed'}},user],now);
 assert.equal(r.proposals.length,0);assert.equal(r.closedReports,1);assert.equal(r.humanReports.length,1);
 await assert.rejects(adaptQaGeneralBatch(ctx,[post,{...report,data:{...report.data,source:'guardiao'}}],now));
});
test('reply has separate case ID, correct owner and target',async()=>{
 const r=await adaptQaGeneralBatch(ctx,[post,{...reply,data:{...reply.data,body:'Vou te machucar'}}],now);
 assert.equal(r.proposals.length,2);const c=r.proposals[1];
 assert.equal(c.targetType,'reply');assert.equal(c.replyId,'qa-guardian-reply-b');assert.equal(c.ownerUid,'qa-nav-bob');
 assert.notEqual(c.caseId,r.proposals[0].caseId);
});
