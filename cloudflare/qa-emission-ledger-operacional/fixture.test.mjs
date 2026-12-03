import test from "node:test";
import assert from "node:assert/strict";
import {handle} from "./fixture.mjs";
const now=Math.floor(Date.now()/1000);
const endpoint="https://fixture.invalid/v2/fixture/reservation";
const req=(options={})=>new Request(endpoint,{method:"POST",headers:{Authorization:"Bearer unit"},...options});
const fixture="12345678-1234-1234-1234-123456789abc";
const op="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

function make() {
  let writes=0, attempts=0;
  const env={QA_MODE:"fixture-once",FIXTURE_D1_ID:fixture,OPERATIONAL_D1_ID:op,
    FIXTURE_EXPIRES:String(now+120), QA_RUN_ID:"23",QA_WORKFLOW_SHA:"a".repeat(40),FIXTURE:{
      prepare(sql){assert.match(sql,/^INSERT INTO qa_reservations /);return{bind(){
        return{run(){attempts++;if(writes)throw Error("duplicate"); writes++;return {success:true,meta:{changes:1}};}};
      }};}
  }};
  return {env,state:()=>({writes,attempts})};
}
const auth=async()=>{};

test("does not touch the database for absent, wrong, or content-bearing requests",async()=>{
  const {env,state}=make();
  assert.equal((await handle(req({headers:{}}),env,auth)).status,401);
  assert.equal((await handle(req(),env,async()=>{throw Error("invalid");})).status,403);
  assert.equal((await handle(req({body:"{}"}),env,auth)).status,400);
  assert.deepEqual(state(),{writes:0,attempts:0});
});

test("rejects operational binding, same database, and time window closed",async()=>{
  const {env,state}=make();
  for (const d of [{LEDGER:{}},{FIXTURE_D1_ID:op},{FIXTURE_EXPIRES:"1"},{QA_MODE:"production"}])
    assert.equal((await handle(req(),{...env,...d},auth)).status,503);
  assert.deepEqual(state(),{writes:0,attempts:0});
});

test("one reservation succeeds; a second request cannot become a grant",async()=>{
  const {env,state}=make();
  assert.equal((await handle(req(),env,auth)).status,201);
  assert.equal((await handle(req(),env,auth)).status,503);
  assert.deepEqual(state(),{writes:1,attempts:2});
});
