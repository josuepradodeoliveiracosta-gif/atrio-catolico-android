"use strict";

// Read the CURRENT action inside the transaction. Delivery may repeat, arrive
// out of order, or race the historical import; none can apply a vote twice.
async function reconcileFeedLike(db, uid, postId, notify = false) {
  const post = db.doc(`feed_posts/${postId}`);
  const action = db.doc(`feed_post_actions/${uid}/items/${postId}`);
  const vote = post.collection("like_projection").doc(uid);
  const total = post.collection("metrics").doc("engagement");
  return db.runTransaction(async (tx) => {
    // Batch reads so concurrent transactions do not open one gRPC stream per document.
    const [entry, source, applied, aggregate] = await tx.getAll(post, action, vote, total);
    const cfg = notify ? await tx.get(db.doc("app_config/community_feed")) : null;
    const liked = entry.get("format") === "post" && source.get("liked") === true;
    if (liked === applied.exists) return;
    const current = aggregate.exists ? aggregate.get("likeCount") : 0;
    if (!Number.isSafeInteger(current) || current < 0 || (!liked && current === 0)) {
      throw new Error("Inconsistent feed like projection");
    }
    const author = entry.get("authorUid");
    const stamp = source.get("updatedAt");
    let notice;
    if (liked && cfg?.get("lacosActivityEnabled") === true && entry.get("published") === true &&
        typeof author === "string" && author && author !== uid && stamp?.toMillis) {
      const target = db.doc(`feed_notices/${author}/items/likes:${postId}`);
      const [prior, authorBlock, actorBlock] = await tx.getAll(
        target, db.doc(`users/${author}/blockedMembers/${uid}`),
        db.doc(`users/${uid}/blockedMembers/${author}`),
      );
      const ago = stamp.toMillis() - (prior.get("createdAt")?.toMillis() ?? 0);
      if (!authorBlock.exists && !actorBlock.exists && (!prior.exists || ago >= 15 * 60 * 1000)) {
        notice = target;
      }
    }
    tx.set(total, {likeCount: current + (liked ? 1 : -1)});
    if (liked) tx.set(vote, {counted: true});
    else tx.delete(vote);
    if (notice) tx.set(notice, {kind: "likes", postId, read: false, createdAt: stamp});
  });
}

// Bounded pages instead of downloading the collection into memory. The scanner
// and trigger use the same transaction, so reruns can safely restart.
async function importFeedLikes(db) {
  const source = db.collectionGroup("items").orderBy("__name__");
  let cursor;
  while (true) {
    const page = await (cursor ? source.startAfter(cursor) : source).limit(100).get();
    if (page.empty) return;
    for (const row of page.docs) {
      const path = row.ref.path.split("/");
      if (path.length === 4 && path[0] === "feed_post_actions" &&
          path[2] === "items" && row.get("liked") === true) {
        await reconcileFeedLike(db, path[1], path[3]);
      }
    }
    cursor = page.docs.at(-1);
  }
}

module.exports = {reconcileFeedLike, importFeedLikes};
