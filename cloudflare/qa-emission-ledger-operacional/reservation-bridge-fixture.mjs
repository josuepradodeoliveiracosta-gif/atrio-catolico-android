// Local bridge fixture: real Worker handler and schema, no socket or real secrets.
import {webcrypto} from "node:crypto";
import {readFileSync} from "node:fs";
import {DatabaseSync} from "node:sqlite";
import {operational} from "./operational-candidate.mjs";

globalThis.crypto ??= webcrypto;
const {policy, body, fixtureKey} = JSON.parse(readFileSync(0, "utf8"));
const ledgerId = "12345678-1234-1234-1234-123456789abc";
if (policy?.ledger_id !== ledgerId || policy.round !== 2012120306)
  throw Error("FIXTURE_ONLY");
const sql = new DatabaseSync(":memory:");
sql.exec("PRAGMA foreign_keys=ON");
sql.exec(readFileSync(new URL("./schema.sql", import.meta.url), "utf8"));
try {
  const env = {OP_APPLICATION:"operational-v2",OP_POLICY:JSON.stringify(policy),
    QA_RUN_ID:policy.run_id,QA_WORKFLOW_SHA:policy.workflow_sha,QA_EVENT_SHA:policy.workflow_sha,
    D1_LEDGER_ID:ledgerId,D1_ED25519_PRIVATE_PKCS8:fixtureKey,
    OPS_LEDGER:{prepare(query){return{bind(...args){return{run(){
      return {success:true,meta:{changes:Number(sql.prepare(query).run(...args).changes)}};
    }};}};}}};
  const request = new Request("https://fixture.invalid/v2/reserve",{method:"POST",
    headers:{Authorization:"Bearer isolated.fixture.identity","Content-Type":"application/json"},
    body:JSON.stringify(body)});
  const response = await operational(request,env,async (token,_boundary,mode)=>{
    if(token!=="isolated.fixture.identity"||mode!=="reserve")throw Error("FIXTURE_IDENTITY");
  });
  const rows = sql.prepare("SELECT COUNT(*) AS n FROM qa_reservations").get().n;
  process.stdout.write(JSON.stringify({status:response.status,body:await response.json(),rows}));
} finally { sql.close(); }
