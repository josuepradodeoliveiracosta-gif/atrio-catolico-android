package br.com.atriocatolico

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

@Composable
private fun observeFeedPage(query: Query, uid: String, retry: Int): FeedPage<DocumentSnapshot> {
    // Mesmo uma query pública idêntica não reaproveita o estado de outra conta.
    val state = remember(query, uid, retry) { mutableStateOf(FeedPage<DocumentSnapshot>()) }
    DisposableEffect(query, uid, retry) {
        val subscription = FeedSubscription<FeedPage<DocumentSnapshot>>(
            onValue = { state.value = it },
            register = { deliver ->
                val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    deliver(confirmedFeedPage(
                        documents = snapshot?.documents,
                        fromCache = snapshot?.metadata?.isFromCache == true,
                        failed = error != null,
                    ))
                }
                val remove: () -> Unit = { registration.remove() }
                remove
            },
        )
        onDispose { subscription.close() }
    }
    return state.value
}

private fun DocumentSnapshot.feedFriendship() =
    FeedFriendship(getString("status"), getString("senderUid"), getString("recipientUid"))

@Composable
internal fun observeCommunityFeed(
    db: FirebaseFirestore,
    uid: String,
    blockedMembers: Set<String>,
    following: Boolean,
    questions: Boolean,
    visibleCount: Int,
    retry: Int,
    detailOpen: Boolean,
    searchOpen: Boolean,
    search: String,
): FeedUiState<DocumentSnapshot> = key(db, uid) {
    val relationPages = mutableListOf<FeedPage<DocumentSnapshot>>()
    val friends = if (!following || detailOpen) {
        val edges = remember(db) { db.collectionGroup("feed_friendship_edges") }
        val outgoing = observeFeedPage(edges.whereEqualTo("senderUid", uid), uid, retry)
        val incoming = observeFeedPage(edges.whereEqualTo("recipientUid", uid), uid, retry)
        relationPages += outgoing
        relationPages += incoming
        acceptedFeedFriends(outgoing.documents.map { it.feedFriendship() },
            incoming.documents.map { it.feedFriendship() }, blockedMembers)
    } else emptySet()

    fun posts(destination: String): Query {
        var query = db.collection("feed_posts")
            .whereEqualTo("destination", destination)
            .whereEqualTo("published", true)
        if (!following && questions) query = query.whereEqualTo("format", "question")
        return query.orderBy("createdAt", Query.Direction.DESCENDING).limit(visibleCount.toLong())
    }

    val publications = mutableListOf<FeedPage<DocumentSnapshot>>()
    if (following) {
        val follows = observeFeedPage(db.collection("feed_following").document(uid).collection("channels"), uid, retry)
        relationPages += follows
        for (edge in follows.documents.filterNot { it.id in blockedMembers }) {
            key(edge.id) {
                publications += observeFeedPage(posts("channel").whereEqualTo("authorUid", edge.id), uid, retry)
            }
        }
    } else {
        publications += observeFeedPage(posts("channel"), uid, retry)
        for (friend in friends.sorted()) {
            key(friend) {
                publications += observeFeedPage(posts("timeline").whereEqualTo("authorUid", friend), uid, retry)
            }
        }
    }
    reduceFeedState(
        friends = friends, publications = publications, relationPages = relationPages,
        blockedMembers = blockedMembers, following = following, searchOpen = searchOpen,
        search = search, visibleCount = visibleCount,
        idOf = { it.id }, authorOf = { it.getString("authorUid") },
        titleOf = { it.getString("title") }, bodyOf = { it.getString("body") },
        timestampOf = { it.getTimestamp("createdAt") },
    )
}
