"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {planSparkLikeBackfill} = require("./backfill-plan.cjs");
test("conta votos únicos, zera totais antigos, preserva murais e respeita o limite", () => {
  const post = (id, format = "post") => ({id, format});
  const row = (path, liked = true) => ({path, liked});
  const rows = [row("feed_post_actions/a/items/x"), row("feed_post_actions/a/items/x"),
    row("feed_post_actions/b/items/x"), row("feed_post_actions/b/items/y", false),
    row("feed_saved/a/items/y"), row("feed_post_actions/a/items/mural")];
  const posts = [post("x"), post("y"), post("zero"), post("mural", "question")];
  const metrics = new Map([["x", 1], ["y", 3], ["mural", 7]]);
  assert.deepEqual(planSparkLikeBackfill(posts, rows, metrics), [{id: "x", likeCount: 2}, {id: "y", likeCount: 0}]);
  assert.deepEqual(planSparkLikeBackfill(posts, rows, new Map([["x", 2], ["y", 0]])), []);
  assert.throws(() => planSparkLikeBackfill(posts, rows, metrics, 1), /SPARK_WRITE_LIMIT/);
});
