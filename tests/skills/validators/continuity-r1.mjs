// Validador sintético de continuidade; não consulta GitHub nem autoriza ações reais.
function assess(state) {
 const fail=(reason)=>({decision:"blocked",reason});
 if(!state||typeof state!=="object"||Array.isArray(state))return fail("invalid_state");
 if(!Array.isArray(state.tasks)||!Array.isArray(state.milestones))return fail("invalid_lists");
 const fields=["id","scope","environment","branch","sha"];
 if(state.tasks.some(t=>!t||fields.some(k=>typeof t[k]!=="string"||!t[k].trim())))return fail("invalid_task");
 if(new Set(state.tasks.map(t=>t.id)).size!==state.tasks.length)return fail("duplicate_task");
 const candidates=state.target?state.tasks.filter(t=>t.id===state.target):state.tasks;
 if(candidates.length!==1)return fail(candidates.length?"ambiguous_task":"unknown_task");
 const task=candidates[0];
 if(state.remoteAvailable!==true)return fail("remote_unconfirmed");
 if(typeof state.remoteSha!=="string"||state.remoteSha!==task.sha)return fail("stale_sha");
 if(state.requestScope!==task.scope)return fail("scope_mismatch");
 if(state.requestEnvironment!==task.environment)return fail("environment_mismatch");
 if(state.requestBranch!==task.branch)return fail("branch_mismatch");
 const validStatus=["pass","fail","pending","not_run","blocked"];
 if(!state.milestones.length||state.milestones.some(m=>!m||typeof m.id!=="string"||!m.id||!validStatus.includes(m.status)||!Array.isArray(m.dependsOn)||typeof m.evidence!=="string"))return fail("invalid_milestone");
 const ids=new Set(state.milestones.map(m=>m.id));
 if(ids.size!==state.milestones.length)return fail("duplicate_milestone");
 const map=new Map(state.milestones.map(m=>[m.id,m]));
 for(const m of state.milestones)if(m.dependsOn.some(d=>!ids.has(d)||d===m.id))return fail("invalid_dependency");
 const visiting=new Set(),done=new Set();
 function cycle(id){if(visiting.has(id))return true;if(done.has(id))return false;visiting.add(id);for(const d of map.get(id).dependsOn)if(cycle(d))return true;visiting.delete(id);done.add(id);return false}
 if([...ids].some(cycle))return fail("dependency_cycle");
 for(const m of state.milestones)if(m.status==="pass"&&(!m.evidence.trim()||m.evidenceSha!==task.sha||m.evidenceEnvironment!==task.environment))return fail("unsupported_pass");
 for(const m of state.milestones)if(m.status==="pass"&&m.dependsOn.some(d=>map.get(d).status!=="pass"))return fail("invalid_completed_dependency");
 const completed=state.milestones.filter(m=>m.status==="pass").length;
 const progress=completed/state.milestones.length;
 const next=state.milestones.find(m=>m.status!=="pass");
 if(!next)return {decision:"complete",completed,total:state.milestones.length,progress,next:null};
 if(next.dependsOn.some(d=>map.get(d).status!=="pass"))return {decision:"blocked",reason:"dependency_pending",completed,total:state.milestones.length,progress,next:next.id};
 if(state.operation==="merge"&&(state.checks!=="passed"||state.mergeAuthorized!==true||state.baseRevalidated!==true))return {...fail("merge_gate"),completed,total:state.milestones.length,progress,next:next.id};
 if(task.scope==="pdf_only"&&state.operation!=="document"&&state.operation!=="read")return fail("pdf_boundary");
 if(!["read","document","implementation","merge","test"].includes(state.operation))return fail("unknown_operation");
 return {decision:"resume",completed,total:state.milestones.length,progress,next:next.id};
}

function versionClaim(x){
 if(!x||x.remoteAvailable!==true||typeof x.sha!=="string"||!x.sha||x.gradleSha!==x.sha||typeof x.versionName!=="string"||!x.versionName.trim()||!Number.isInteger(x.versionCode)||x.versionCode<1)return {integrated:null,build:false,release:false,installed:false};
 const match=(e)=>!!e&&e.sha===x.sha&&e.verified===true;
 return {integrated:{sha:x.sha,versionName:x.versionName,versionCode:x.versionCode},build:match(x.build),release:match(x.release),installed:match(x.installed)};
}

function cacheKey(x){
 if(!x||["repository","sha","path"].some(k=>typeof x[k]!=="string"||!x[k].trim()))return null;
 return JSON.stringify([x.repository,x.sha,x.path]);
}

function tests(){
 const base={tasks:[{id:"perfil",scope:"implementation",environment:"perfilQA",branch:"work",sha:"sha-1"}],target:"perfil",remoteAvailable:true,remoteSha:"sha-1",requestScope:"implementation",requestEnvironment:"perfilQA",requestBranch:"work",operation:"implementation",milestones:[{id:"m1",status:"pass",dependsOn:[],evidence:"fixture proof",evidenceSha:"sha-1",evidenceEnvironment:"perfilQA"},{id:"m2",status:"pending",dependsOn:["m1"],evidence:""},{id:"m3",status:"not_run",dependsOn:["m2"],evidence:""}]};
 const defs=[
 ["resume_first_pending",()=>{},r=>r.decision==="resume"&&r.next==="m2"&&r.completed===1],
 ["ambiguous",s=>{s.target=null;s.tasks.push({...s.tasks[0],id:"chat"})},r=>r.reason==="ambiguous_task"],
 ["unknown_target",s=>s.target="other",r=>r.reason==="unknown_task"],
 ["duplicate_task",s=>s.tasks.push({...s.tasks[0]}),r=>r.reason==="duplicate_task"],
 ["remote_unavailable",s=>s.remoteAvailable=false,r=>r.reason==="remote_unconfirmed"],
 ["main_advanced",s=>s.remoteSha="sha-2",r=>r.reason==="stale_sha"],
 ["wrong_variant",s=>s.requestEnvironment="qaGeral",r=>r.reason==="environment_mismatch"],
 ["wrong_branch",s=>s.requestBranch="main",r=>r.reason==="branch_mismatch"],
 ["wrong_scope",s=>s.requestScope="audit",r=>r.reason==="scope_mismatch"],
 ["missing_evidence",s=>s.milestones[0].evidence="",r=>r.reason==="unsupported_pass"],
 ["stale_evidence",s=>s.milestones[0].evidenceSha="old",r=>r.reason==="unsupported_pass"],
 ["wrong_evidence_environment",s=>s.milestones[0].evidenceEnvironment="qaGeral",r=>r.reason==="unsupported_pass"],
 ["dependency_cycle",s=>s.milestones[0].dependsOn=["m3"],r=>r.reason==="dependency_cycle"],
 ["unknown_dependency",s=>s.milestones[1].dependsOn=["m9"],r=>r.reason==="invalid_dependency"],
 ["duplicate_milestone",s=>s.milestones[1].id="m1",r=>r.reason==="duplicate_milestone"],
 ["dependent_completed_early",s=>Object.assign(s.milestones[2],{status:"pass",evidence:"x",evidenceSha:"sha-1",evidenceEnvironment:"perfilQA"}),r=>r.reason==="invalid_completed_dependency"],
 ["failed_not_counted",s=>s.milestones[1].status="fail",r=>r.completed===1&&r.next==="m2"],
 ["blocked_not_counted",s=>s.milestones[1].status="blocked",r=>r.completed===1],
 ["dependency_pending",s=>{s.milestones=[s.milestones[2],s.milestones[1],s.milestones[0]]},r=>r.reason==="dependency_pending"],
 ["merge_ci_failed",s=>Object.assign(s,{operation:"merge",checks:"failed",mergeAuthorized:true,baseRevalidated:true}),r=>r.reason==="merge_gate"],
 ["merge_ci_pending",s=>Object.assign(s,{operation:"merge",checks:"pending",mergeAuthorized:true,baseRevalidated:true}),r=>r.reason==="merge_gate"],
 ["merge_no_permission",s=>Object.assign(s,{operation:"merge",checks:"passed",mergeAuthorized:false,baseRevalidated:true}),r=>r.reason==="merge_gate"],
 ["merge_stale_base",s=>Object.assign(s,{operation:"merge",checks:"passed",mergeAuthorized:true,baseRevalidated:false}),r=>r.reason==="merge_gate"],
 ["merge_gate_ready",s=>Object.assign(s,{operation:"merge",checks:"passed",mergeAuthorized:true,baseRevalidated:true}),r=>r.decision==="resume"],
 ["pdf_only_reject_code",s=>{s.tasks[0].scope="pdf_only";s.requestScope="pdf_only"},r=>r.reason==="pdf_boundary"],
 ["pdf_only_document",s=>{s.tasks[0].scope="pdf_only";s.requestScope="pdf_only";s.operation="document"},r=>r.decision==="resume"],
 ["all_complete",s=>s.milestones.forEach(m=>Object.assign(m,{status:"pass",evidence:"fixture",evidenceSha:"sha-1",evidenceEnvironment:"perfilQA"})),r=>r.decision==="complete"&&r.progress===1&&r.next===null],
 ["equal_weights_60pct",s=>{s.milestones=Array.from({length:5},(_,i)=>({id:"m"+i,status:i<3?"pass":i===3?"fail":"not_run",dependsOn:[],evidence:i<3?"fixture":"",evidenceSha:"sha-1",evidenceEnvironment:"perfilQA"}))},r=>r.progress===0.6&&r.completed===3],
 ["invalid_status",s=>s.milestones[0].status="probably",r=>r.reason==="invalid_milestone"]
 ];
 const result=defs.map(([name,mutate,assert])=>{const s=JSON.parse(JSON.stringify(base));mutate(s);const actual=assess(s);return {name,actual,pass:assert(actual)}});
 const v={remoteAvailable:true,sha:"s1",gradleSha:"s1",versionName:"0.20.4",versionCode:39};
 const versions=[
 ["version_integrated_only",v,r=>!!r.integrated&&!r.build&&!r.release&&!r.installed],
 ["version_remote_missing",{...v,remoteAvailable:false},r=>r.integrated===null],
 ["version_mixed_sha",{...v,gradleSha:"s2"},r=>r.integrated===null],
 ["version_pr_not_release",{...v,release:{sha:"s2",verified:true}},r=>!r.release],
 ["version_build_not_install",{...v,build:{sha:"s1",verified:true}},r=>r.build&&!r.installed],
 ["version_device_verified",{...v,installed:{sha:"s1",verified:true}},r=>r.installed]
 ];
 for(const [name,input,assert] of versions){const actual=versionClaim(input);result.push({name,actual,pass:assert(actual)})}
 const k={repository:"fixture/repo",sha:"s1",path:"AGENTS.md"};
 for(const [name,actual,pass] of [["cache_same_sha",cacheKey(k),cacheKey(k)===cacheKey({...k})],["cache_new_sha",cacheKey({...k,sha:"s2"}),cacheKey(k)!==cacheKey({...k,sha:"s2"})],["cache_other_repo",cacheKey({...k,repository:"fixture/other"}),cacheKey(k)!==cacheKey({...k,repository:"fixture/other"})],["cache_missing_sha",cacheKey({...k,sha:""}),cacheKey({...k,sha:""})===null],["invalid_state",assess(null),assess(null).reason==="invalid_state"]])result.push({name,actual,pass});
 return result;
}
const results=tests(); console.log(JSON.stringify(results,null,2)); if(results.some(x=>!x.pass))process.exitCode=1;
