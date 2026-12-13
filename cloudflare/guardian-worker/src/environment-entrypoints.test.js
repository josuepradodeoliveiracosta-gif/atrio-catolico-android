import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import qa from './qa-entry.js';
import production from './production-entry.js';
const load=kind=>JSON.parse(readFileSync(new URL('../deployment-profiles/'+kind+'.json',import.meta.url),'utf8')).vars;
const qaEnv=load('qa'),prodEnv=load('production');
const event=minutes=>({scheduledTime:Date.UTC(2026,10,28,12,minutes)});
test('real QA entry runs synthetic classifier and only public monitor at the hour',async()=>{
 const originalFetch=globalThis.fetch,originalLog=console.log;
 const calls=[],logs=[],pending=[];
 globalThis.fetch=async(url,options)=>{
  calls.push({url:String(url),method:options.method,headers:options.headers});
  return new Response(JSON.stringify({workflow_runs:[]}),{status:200});
 };
 console.log=(...args)=>logs.push(args);
 try{
  const ctx={waitUntil:p=>pending.push(p)};
  await qa.scheduled(event(15),qaEnv,ctx);
  assert.equal(calls.length,0);assert.equal(pending.length,0);
  assert.ok(logs.some(([name,value])=>name==='guardian_v2_qa_policy_heartbeat'&&JSON.parse(value).status==='passed'&&JSON.parse(value).checks===5));
  await qa.scheduled(event(0),qaEnv,ctx);await Promise.all(pending);
  assert.equal(calls.length,1);assert.equal(calls[0].method,'GET');
  assert.equal(new URL(calls[0].url).origin,'https://api.github.com');
  assert.equal(new Headers(calls[0].headers).has('authorization'),false);
  assert.ok(logs.some(([name,value])=>name==='guardian_v2_qa_monitor'&&JSON.parse(value).status==='missing'));
  await qa.scheduled(event(0),prodEnv,ctx);
  await qa.scheduled(event(0),{...qaEnv,GUARDIAN_FIREBASE_PROJECT_ID:'atrio-catolico'},ctx);
  await production.scheduled(event(0),prodEnv,ctx);
  await production.scheduled(event(0),qaEnv,ctx);
  assert.equal(calls.length,1);assert.equal(pending.length,1);
 }finally{globalThis.fetch=originalFetch;console.log=originalLog;}
});
