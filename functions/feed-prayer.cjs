"use strict";

async function reconcilePrayerNotice(db, postId, uid) {
  const post = db.doc(`feed_posts/${postId}`);
  const request = post.collection("prayer_request").doc("current");
  const prayer = post.collection("prayers").doc(uid);
  const config = db.doc("app_config/community_feed");
  await db.runTransaction(async tx => {
    const [p, r, vote, cfg] = await Promise.all([post, request, prayer, config].map(ref => tx.get(ref)));
    const author = p.get("authorUid");
    if (!vote.exists || vote.get("notified") === true || cfg.get("lacosPrayerEnabled") !== true ||
        p.get("published") !== true || !r.exists || !author || author === uid) return;
    const notice = db.doc(`feed_notices/${author}/items/prayers:${postId}`);
    const [prior, authorBlock, actorBlock] = await Promise.all([
      notice, db.doc(`users/${author}/blockedMembers/${uid}`),
      db.doc(`users/${uid}/blockedMembers/${author}`),
    ].map(ref => tx.get(ref)));
    const stamp = vote.get("createdAt");
    if (!authorBlock.exists && !actorBlock.exists && stamp?.toMillis &&
        (!prior.exists || stamp.toMillis() - (prior.get("createdAt")?.toMillis() ?? 0) >= 15 * 60 * 1000)) {
      tx.set(notice, {kind: "prayer", postId, read: false, createdAt: stamp});
    }
    tx.update(prayer, {notified: true});
  });
}

module.exports = {reconcilePrayerNotice};
