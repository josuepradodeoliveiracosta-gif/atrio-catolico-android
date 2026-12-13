// Offline deployment boundary. No cloud bindings or network access here.
const QA='qa', PROD='production';
const targets=Object.freeze({qa:'atrio-catolico-qa-general',production:'atrio-catolico'});
const disabled=['GUARDIAN_V2_ENABLED','GUARDIAN_V2_HOLD_ENABLED','GUARDIAN_V2_PRODUCTION_APPROVED','GUARDIAN_V2_IDENTITY_APPROVED','GUARDIAN_V2_HOLD_APPROVED','GUARDIAN_V2_ADMIN_WRITES_ENABLED','GUARDIAN_V2_QA_FIRESTORE_BRIDGE','GUARDIAN_V2_QA_SHADOW_READS','GUARDIAN_V2_QA_AUTO_DISPATCH','GUARDIAN_QA_DISPATCH_READY'];
const response=(status,code)=>new Response(JSON.stringify({status:code}),{status,headers:{'content-type':'application/json','cache-control':'no-store'}});
export function isolatedConfig(kind,env={}) {
  if(!Object.hasOwn(targets,kind)||env.GUARDIAN_INSTANCE!==kind||env.GUARDIAN_TARGET_PROJECT!==targets[kind])return null;
  if(env.GUARDIAN_V2_TEST_MODE!==(kind===QA?'true':'false')||disabled.some(k=>env[k]!=='false'))return null;
  // Reject every unknown binding, including credentials, data stores and project overrides.
  const optional=kind===QA?['GUARDIAN_V2_QA_POLICY_HEARTBEAT','GUARDIAN_V2_QA_RUN_MONITOR']:[];
  const allowed=new Set(['GUARDIAN_INSTANCE','GUARDIAN_TARGET_PROJECT','GUARDIAN_V2_TEST_MODE',...disabled,...optional]);
  if(Object.keys(env).some(k=>!allowed.has(k)))return null;
  if(optional.some(k=>env[k]!=='true'&&env[k]!=='false'))return null;
  return Object.freeze(Object.fromEntries([...allowed].filter(k=>k.startsWith('GUARDIAN_V2_')||k==='GUARDIAN_QA_DISPATCH_READY').map(k=>[k,env[k]])));
}
export function createIsolatedWorker(kind,qaCore) {
  if(kind!==QA&&kind!==PROD)throw Error('invalid_instance');
  return Object.freeze({
    async fetch(request,env) {
      if(!isolatedConfig(kind,env))return response(503,'isolation_denied');
      if(request.method==='GET'&&new URL(request.url).pathname==='/health')return response(200,kind===QA?'guardian_qa_isolated':'guardian_production_disabled');
      return response(404,'not_found');
    },
    async scheduled(event,env,ctx) {
      const safe=isolatedConfig(kind,env);
      // Production cannot reach the shared motor until identity/activation gates.
      if(!safe||kind!==QA)return;
      if(typeof qaCore?.scheduled==='function')await qaCore.scheduled(event,safe,ctx);
    }
  });
}
