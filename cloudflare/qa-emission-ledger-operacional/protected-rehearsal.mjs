// Protected synthetic rehearsal only. No Cloudflare URL, APK or app key.
import assert from "node:assert/strict";
import {verifyProtectedRehearsalOidc} from "./probe.mjs";

const repo = "josuepradodeoliveiracosta-gif/atrio-catolico-android";
const [,, mode] = process.argv;
assert.ok(mode === "reserve" || mode === "claim");
async function boundary() {
  const env = process.env;
  const url = new URL(env.ACTIONS_ID_TOKEN_REQUEST_URL);
  if (url.protocol !== "https:" || !url.hostname.endsWith(".actions.githubusercontent.com") ||
      url.username || url.password || url.port || url.hash) throw new Error("ISSUER");
  const audience = "atrio-qa-rehearsal-" + mode + "-v2";
  url.searchParams.set("audience", audience);
  const response = await fetch(url, {redirect:"error", signal:AbortSignal.timeout(10000),
    headers:{Authorization:"Bearer " + env.ACTIONS_ID_TOKEN_REQUEST_TOKEN}});
  if (!response.ok) throw new Error("IDENTITY");
  const {value} = await response.json();
  const expected = {QA_RUN_ID:env.GITHUB_RUN_ID,QA_WORKFLOW_SHA:env.GITHUB_WORKFLOW_SHA,QA_EVENT_SHA:env.GITHUB_SHA};
  await verifyProtectedRehearsalOidc(value,expected,mode);
  await assert.rejects(()=>verifyProtectedRehearsalOidc(value,expected,mode==="reserve"?"claim":"reserve"));
  if (mode === "reserve") {
    const api = "https://api.github.com/repos/" + repo + "/rulesets/";
    let visible;
    try {
      const [create, immutable] = await Promise.all([28674462,28674516].map(async id=>{
        const r=await fetch(api+id,{redirect:"error",signal:AbortSignal.timeout(10000),
          headers:{Authorization:"Bearer " + env.GH_TOKEN,Accept:"application/vnd.github+json"}});
        if (!r.ok) throw new Error("RULESET_READ");
        return r.json();
      }));
      visible = create.enforcement==="active" && immutable.enforcement==="active" &&
        create.target==="tag" && immutable.target==="tag" &&
        create.conditions?.ref_name?.include?.length===1 &&
        create.conditions.ref_name.include[0]==="refs/tags/atrio-qa-consumed-*" &&
        immutable.conditions?.ref_name?.include?.length===1 &&
        immutable.conditions.ref_name.include[0]==="refs/tags/atrio-qa-consumed-*" &&
        create.conditions.ref_name.exclude?.length===0 &&
        immutable.conditions.ref_name.exclude?.length===0 &&
        create.rules?.length===1 && create.rules[0]?.type==="creation" &&
        immutable.rules?.length===2 && ["update","deletion"].every(t=>immutable.rules.some(x=>x.type===t)) &&
        create.bypass_actors?.length===1 && create.bypass_actors[0]?.actor_type==="User" &&
        create.bypass_actors[0]?.actor_id===347622360 && immutable.bypass_actors?.length===0;
    } catch { visible = false; }
    console.log(visible ? "QA_RULESETS_VISIBLE_TO_RUNNER" : "QA_RULESET_VISIBILITY_NOT_PROVED");
  }
  console.log("QA_REHEARSAL_OIDC_OK " + mode);
}
try { await boundary(); }
catch { console.error("QA_REHEARSAL_OIDC_FAILED " + mode); process.exitCode=1; }
