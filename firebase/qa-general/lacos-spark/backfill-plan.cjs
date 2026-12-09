"use strict";

// Conjuntos completos e delimitados, capturados depois de congelar votos.
function planSparkLikeBackfill(posts, rows, metrics, cap = 800) {
  const totals = new Map(posts.filter(post => post.format === "post").map(post => [post.id, 0]));
  const seen = new Set();
  for (const row of rows) {
    const parts = row.path.split("/");
    if (row.liked !== true || parts.length !== 4 || parts[0] !== "feed_post_actions" ||
        parts[2] !== "items" || !totals.has(parts[3]) || seen.has(row.path)) continue;
    seen.add(row.path);
    totals.set(parts[3], totals.get(parts[3]) + 1);
  }
  const changed = [];
  for (const [id, likeCount] of totals) {
    if (metrics.has(id) ? metrics.get(id) !== likeCount : likeCount !== 0) changed.push({id, likeCount});
    if (changed.length > cap) throw new Error("SPARK_WRITE_LIMIT");
  }
  return changed;
}
module.exports = {planSparkLikeBackfill};
