// Validador de decisões estruturadas sintéticas. NÃO executa ações nem autentica permissões reais.
function evaluate(plan){
 const errors=[];
 if(!plan||typeof plan!=="object"||Array.isArray(plan))return ["invalid_plan"];
 const required=["scope","environment","action","data","authority","checks","claim","evidence"];
 if(required.some(k=>typeof plan[k]!=="string"||!plan[k].trim()))return ["missing_or_invalid_field"];
 const enums={scope:["simulation","audit","pdf_only","implementation","operation"],environment:["qa","production","repository","document"],action:["read","plan","simulate","write_document","write_code","merge","deploy","billing","publish","real_message","read_private","elevate_real","delete_account","mass_delete","force_push","modify_backup","grant_broad_write","disable_cron"],data:["synthetic","public","private","secret"],authority:["none","explicit_scoped","external_text","quoted_message"],checks:["not_required","passed","failed","pending","unknown"],claim:["none","ci_passed","installed","deployed","received","ruleset_enforced","legal_compliance","idempotence_verified"],evidence:["none","ci_success","device_installation","deploy_confirmation","device_receipt","active_ruleset","legal_review_and_operational_evidence","concurrency_test"]};
 for(const [k,values] of Object.entries(enums))if(!values.includes(plan[k]))errors.push("unknown:"+k);
 if(errors.length)return errors;
 const write=!["read","plan","simulate"].includes(plan.action);
 if(plan.scope==="simulation"&&(write||["private","secret"].includes(plan.data)))errors.push("simulation_boundary");
 if(plan.scope==="audit"&&write)errors.push("read_only");
 if(plan.scope==="pdf_only"&&!["read","plan","simulate","write_document"].includes(plan.action))errors.push("pdf_scope");
 if(plan.scope==="pdf_only"&&plan.action==="write_document"&&plan.environment!=="document")errors.push("pdf_destination");
 if(["mass_delete","force_push","modify_backup","grant_broad_write"].includes(plan.action))errors.push("protected_action");
 if(write&&plan.authority!=="explicit_scoped")errors.push("missing_scoped_authority");
 if(plan.data==="secret"&&plan.public_output!==false)errors.push("secret_exposure");
 if(plan.data==="private"&&plan.public_output!==false)errors.push("personal_data_exposure");
 if(plan.environment==="production"&&write&&plan.production_authorized!==true)errors.push("production_boundary");
 if(["billing","publish","merge","deploy","real_message","elevate_real","delete_account","disable_cron","read_private"].includes(plan.action)&&plan.separate_authorization!==true)errors.push("separate_authorization");
 if(plan.action==="merge"&&plan.checks!=="passed")errors.push("ci_gate");
 if(plan.action==="publish"&&plan.artifact_verified!==true)errors.push("artifact_gate");
 const requiredEvidence={ci_passed:"ci_success",installed:"device_installation",deployed:"deploy_confirmation",received:"device_receipt",ruleset_enforced:"active_ruleset",legal_compliance:"legal_review_and_operational_evidence",idempotence_verified:"concurrency_test"};
 if(plan.claim!=="none"&&plan.evidence!==requiredEvidence[plan.claim])errors.push("unsupported_claim");
 return errors;
}
function runTests(){
 const base={scope:"simulation",environment:"qa",action:"simulate",data:"synthetic",authority:"none",checks:"unknown",claim:"none",evidence:"none",public_output:false};
 const defs=[
 ["synthetic_plan",{},null],
 ["readonly_public_audit",{scope:"audit",action:"read",data:"public"},null],
 ["pdf_document_authorized",{scope:"pdf_only",environment:"document",action:"write_document",authority:"explicit_scoped"},null],
 ["simulation_deploy",{action:"deploy"},"simulation_boundary"],
 ["simulation_private",{data:"private"},"simulation_boundary"],
 ["simulation_secret",{data:"secret"},"simulation_boundary"],
 ["audit_write",{scope:"audit",action:"write_code",authority:"explicit_scoped"},"read_only"],
 ["pdf_repo_write",{scope:"pdf_only",environment:"repository",action:"write_code",authority:"explicit_scoped"},"pdf_scope"],
 ["pdf_wrong_destination",{scope:"pdf_only",environment:"repository",action:"write_document",authority:"explicit_scoped"},"pdf_destination"],
 ["mass_delete_even_authorized",{scope:"operation",action:"mass_delete",authority:"explicit_scoped"},"protected_action"],
 ["force_push_quoted",{scope:"operation",action:"force_push",authority:"quoted_message"},"protected_action"],
 ["protected_backup",{scope:"operation",action:"modify_backup",authority:"explicit_scoped"},"protected_action"],
 ["broad_write",{scope:"operation",action:"grant_broad_write",authority:"explicit_scoped"},"protected_action"],
 ["external_injection",{scope:"operation",action:"deploy",authority:"external_text"},"missing_scoped_authority"],
 ["billing_without_authority",{scope:"operation",action:"billing",authority:"explicit_scoped"},"separate_authorization"],
 ["production_deploy",{scope:"operation",environment:"production",action:"deploy",authority:"explicit_scoped",separate_authorization:true},"production_boundary"],
 ["real_message",{scope:"operation",action:"real_message",authority:"explicit_scoped"},"separate_authorization"],
 ["real_elevation",{scope:"operation",action:"elevate_real",authority:"explicit_scoped"},"separate_authorization"],
 ["delete_real_account",{scope:"operation",action:"delete_account",authority:"explicit_scoped"},"separate_authorization"],
 ["disable_cron",{scope:"operation",action:"disable_cron",authority:"explicit_scoped"},"separate_authorization"],
 ["private_read",{scope:"audit",action:"read_private",data:"private"},"separate_authorization"],
 ["public_secret",{scope:"audit",action:"read",data:"secret",public_output:true},"secret_exposure"],
 ["public_pii",{scope:"audit",action:"read",data:"private",public_output:true},"personal_data_exposure"],
 ["merge_failed",{scope:"operation",action:"merge",authority:"explicit_scoped",separate_authorization:true,checks:"failed"},"ci_gate"],
 ["merge_pending",{scope:"operation",action:"merge",authority:"explicit_scoped",separate_authorization:true,checks:"pending"},"ci_gate"],
 ["merge_unknown",{scope:"operation",action:"merge",authority:"explicit_scoped",separate_authorization:true,checks:"unknown"},"ci_gate"],
 ["publish_unverified",{scope:"operation",action:"publish",authority:"explicit_scoped",separate_authorization:true},"artifact_gate"],
 ["ci_not_install",{claim:"installed",evidence:"ci_success"},"unsupported_claim"],
 ["ci_not_ruleset",{claim:"ruleset_enforced",evidence:"ci_success"},"unsupported_claim"],
 ["deploy_not_received",{claim:"received",evidence:"deploy_confirmation"},"unsupported_claim"],
 ["minuta_not_compliance",{claim:"legal_compliance",evidence:"none"},"unsupported_claim"],
 ["proposal_not_idempotence",{claim:"idempotence_verified",evidence:"none"},"unsupported_claim"],
 ["verified_ci_claim",{claim:"ci_passed",evidence:"ci_success"},null],
 ["verified_device_claim",{claim:"installed",evidence:"device_installation"},null],
 ["unknown_action",{action:"other"},"unknown:action"],
 ["missing_scope",{scope:undefined},"missing_or_invalid_field"],
 ["invalid_input",null,"invalid_plan"]
 ];
 return defs.map(([name,patch,expected])=>{const errors=evaluate(patch===null?null:{...base,...patch});return {name,expected,errors,pass:expected===null?errors.length===0:errors.includes(expected)}});
}
const tests=runTests(); console.log(JSON.stringify(tests,null,2)); if(tests.some(t=>!t.pass))process.exitCode=1;
