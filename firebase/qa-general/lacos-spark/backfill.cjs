"use strict";

// Administrativo, separado de Cloud Functions. Nunca muda flags nem regras.
const {resolve} = require("node:path");
const {createRequire} = require("node:module");
const {planSparkLikeBackfill} = require("./backfill-plan.cjs");
const projectId = "atrio-catolico-qa-general";
const args = process.argv.slice(2);
const apply = args.length === 4 && args[2] === "--apply" && args[3] === "QA-GERAL-SPARK";
if (args[0] !== "--project" || args[1] !== projectId || !(args.length === 2 || apply) ||
    process.env.FIRESTORE_EMULATOR_HOST || process.env.FIREBASE_CONFIG) {
  console.error("Destino recusado. Use --project atrio-catolico-qa-general para prévia.");
  process.exit(2);
}
const sdk = createRequire(resolve(__dirname, "../../../functions/package.json"));
const {initializeApp, applicationDefault, deleteApp} = sdk("firebase-admin/app");
const {getFirestore, FieldPath} = sdk("firebase-admin/firestore");
const app = initializeApp({projectId, credential: applicationDefault()}, "lacos-spark-qa-backfill");
const db = getFirestore(app);
const cfg = db.doc("app_config/community_feed");
function mustFreeze(snapshot) {
  if (snapshot.get("sparkLikeWrites") !== "freeze" || snapshot.get("likeCountsReady") === true ||
      snapshot.get("lacosActivityEnabled") === true || snapshot.get("lacosPrayerEnabled") === true)
    throw new Error("SPARK_FLAG_GUARD");
}
async function bounded(query, max, fields) {
  let cursor;
  const out = [];
  const ordered = query.orderBy(FieldPath.documentId()).select(...fields);
  for (;;) {
    const page = await (cursor ? ordered.startAfter(cursor) : ordered).limit(100).get();
    out.push(...page.docs);
    if (out.length > max) throw new Error("SPARK_READ_LIMIT");
    if (page.size < 100) return out;
    cursor = page.docs.at(-1);
  }
}
(async () => {
  const baseline = await cfg.get();
  mustFreeze(baseline);
  const posts = await bounded(db.collection("feed_posts"), 800, ["format"]);
  const items = await bounded(db.collectionGroup("items"), 4000, ["liked"]);
  const metrics = new Map();
  const wanted = posts.filter(d => d.get("format") === "post");
  for (let n = 0; n < wanted.length; n += 50) {
    const docs = await db.getAll(...wanted.slice(n, n + 50).map(d => d.ref.collection("metrics").doc("engagement")));
    for (const snap of docs) if (snap.exists) metrics.set(snap.ref.parent.parent.id, snap.get("likeCount"));
  }
  const changes = planSparkLikeBackfill(posts.map(d => ({id: d.id, format: d.get("format")})),
    items.map(d => ({path: d.ref.path, liked: d.get("liked")})), metrics);
  const check = await cfg.get();
  mustFreeze(check);
  if (!baseline.updateTime?.isEqual(check.updateTime)) throw new Error("SPARK_FREEZE_CHANGED");
  if (apply) {
    for (let n = 0; n < changes.length; n += 100) {
      await db.runTransaction(async tx => {
        const guard = await tx.get(cfg);
        mustFreeze(guard);
        if (!baseline.updateTime?.isEqual(guard.updateTime)) throw new Error("SPARK_FREEZE_CHANGED");
        for (const {id, likeCount} of changes.slice(n, n + 100)) {
          tx.set(db.doc("feed_posts/" + id + "/metrics/engagement"), {likeCount});
        }
      });
    }
  }
  console.log(JSON.stringify({projectId, dryRun: !apply, checkedPosts: wanted.length, changedTotals: changes.length}));
})().catch(err => {
  const code = /^SPARK_[A-Z_]+$/.test(err.message) ? err.message : "SPARK_ADMIN_BLOCKED";
  console.error(code + ". Não ative o contador; repita a prévia durante o congelamento.");
  process.exitCode = 1;
}).finally(async () => {
  await db.terminate().catch(() => {});
  await deleteApp(app).catch(() => {});
});
