// QA candidate: imports only synthetic heartbeat and public GitHub observation.
import {createIsolatedWorker} from './environment-boundary.js';
import {runQaPolicyHeartbeat} from './qa-policy-heartbeat.js';
import {qaMonitorAllowed,readQaWorkflowStatus} from './github-qa-monitor.js';
export default createIsolatedWorker('qa',{
  async scheduled(event,env,ctx){
    const heartbeat=runQaPolicyHeartbeat(env);
    if(heartbeat.status!=='disabled')console.log('guardian_v2_qa_policy_heartbeat',JSON.stringify(heartbeat));
    const when=event?.scheduledTime;
    if(qaMonitorAllowed(env)&&Number.isFinite(when)&&new Date(when).getUTCMinutes()===0){
      ctx.waitUntil((async()=>{
        const status=await readQaWorkflowStatus(env);
        console.log('guardian_v2_qa_monitor',JSON.stringify(status));
      })());
    }else console.log('guardian_v2_qa_cron_tick');
  }
});
