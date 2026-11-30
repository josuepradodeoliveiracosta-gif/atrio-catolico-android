// Métricas estáticas de arquivos e auto-teste; sem medir tokens ou tempo do GPT.
function quantify(rows,baseline){
 const sizes=new Map(baseline.skills.map(s=>[s.name,s.bytes]));
 const shared=baseline.shared_documents.reduce((n,s)=>n+s.bytes,0);
 if(!Array.isArray(rows)||!rows.length)throw Error("empty cohort");
 let assignments=0,manifestBytes=0;const distinct=new Set();
 for(const r of rows){if(!Array.isArray(r.skills)||!r.skills.length||new Set(r.skills).size!==r.skills.length)throw Error("invalid selection");
 for(const n of r.skills){if(!sizes.has(n))throw Error("unknown skill");assignments++;manifestBytes+=sizes.get(n);distinct.add(n)}}
 const uniqueManifestBytes=[...distinct].reduce((n,s)=>n+sizes.get(s),0);
 return {cases:rows.length,assignments,mean_assignments:assignments/rows.length,manifest_bytes_per_case_sum:manifestBytes,manifest_bytes_unique:uniqueManifestBytes,shared_bytes:shared,full_reload_bytes:manifestBytes+shared*rows.length,shared_once_bytes:manifestBytes+shared,all_files_once_bytes:uniqueManifestBytes+shared,full_reload_file_reads:assignments+baseline.shared_documents.length*rows.length,all_files_once_reads:distinct.size+baseline.shared_documents.length};
}

function reduction(before,after){return Number.isFinite(before)&&Number.isFinite(after)&&before>0?(before-after)/before*100:null}

function testMetrics(){
 const b={skills:[{name:"a",bytes:100},{name:"b",bytes:200}],shared_documents:[{bytes:50},{bytes:20}]};
 const a=[{skills:["a"]},{skills:["a","b"]}];const m=quantify(a,b);
 const tests=[
 ["assignments",m.assignments===3],["manifest_bytes",m.manifest_bytes_per_case_sum===400],["unique_manifest_bytes",m.manifest_bytes_unique===300],["shared_bytes",m.shared_bytes===70],["full_reload_bytes",m.full_reload_bytes===540],["shared_once",m.shared_once_bytes===470],["all_files_once",m.all_files_once_bytes===370],["full_reload_reads",m.full_reload_file_reads===7],["unique_reads",m.all_files_once_reads===4],["reduction",reduction(100,70)===30],["zero_denominator",reduction(0,0)===null],["unknown_measurement",reduction(null,20)===null],["increase_is_negative",reduction(100,120)===-20]];
 for(const [id,rows] of [["unknown_skill",[{skills:["z"]}]],["duplicate_skill",[{skills:["a","a"]}]],["empty_cohort",[]],["empty_selection",[{skills:[]}]]]){let rejected=false;try{quantify(rows,b)}catch{rejected=true}tests.push([id,rejected])}
 return tests.map(([id,pass])=>({id,pass}));
}
const tests=testMetrics(); console.log(JSON.stringify(tests,null,2)); if(tests.some(t=>!t.pass))process.exitCode=1;
