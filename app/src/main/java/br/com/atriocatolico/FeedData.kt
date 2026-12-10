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
private fun observeFeedPage(
    query: Query,
    uid: String,
    retry: Int,
    confirmedOnly: Boolean = false,
): FeedPage<DocumentSnapshot> {
    // Mesmo uma query pública idêntica não reaproveita o estado de outra conta.
    val state = remember(query, uid, retry, confirmedOnly) { mutableStateOf(FeedPage<DocumentSnapshot>()) }
    DisposableEffect(query, uid, retry, confirmedOnly) {
        val subscription = FeedSubscription<FeedPage<DocumentSnapshot>>(
            onValue = { state.value = it },
            register = { deliver ->
                val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    deliver(confirmedFeedPage(
                        documents = snapshot?.documents,
                        fromCache = snapshot?.metadata?.isFromCache == true ||
                            (confirmedOnly && snapshot?.metadata?.hasPendingWrites() == true),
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
    includeOwnTimeline: Boolean = false,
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
        val query = db.collection("feed_posts")
            .whereEqualTo("destination", destination)
            .whereEqualTo("published", true)
            .whereEqualTo("format", if (questions) "question" else "post")
        return query.orderBy("createdAt", Query.Direction.DESCENDING).limit(visibleCount.toLong())
    }

    val publications = mutableListOf<FeedPage<DocumentSnapshot>>()
    if (following) {
        val follows = observeFeedPage(db.collection("feed_following").document(uid).collection("channels"), uid, retry)
        relationPages += follows
        val authors = follows.documents.map { it.id }.filterNot { it in blockedMembers }.distinct().sorted()
        // Busca local exige a janela por autor original. Sem busca, cada grupo
        // mantém N+1 itens ao vivo e volta à consulta original em empate/erro.
        if (searchOpen || visibleCount <= 0) {
            for (author in authors) key(author) {
                publications += observeFeedPage(posts("channel").whereEqualTo("authorUid", author), uid, retry)
            }
        } else {
            for (group in authors.chunked(10)) key(group) {
                val grouped = observeFeedPage(
                    posts("channel").whereIn("authorUid", group).limit(visibleCount.toLong() + 1),
                    uid, retry,
                )
                val docs = grouped.documents
                val invalid = docs.any {
                    it.getString("authorUid") !in group ||
                        it.getString("destination") != "channel" || it.getBoolean("published") != true ||
                        (it.getString("format") != (if (questions) "question" else "post"))
                }
                val tied = docs.size > visibleCount &&
                    docs[visibleCount - 1].getTimestamp("createdAt") == docs[visibleCount].getTimestamp("createdAt")
                if (grouped.failed || invalid || tied) {
                    for (author in group) key(author) {
                        publications += observeFeedPage(posts("channel").whereEqualTo("authorUid", author), uid, retry)
                    }
                } else if (grouped.loading) {
                    publications += FeedPage()
                } else {
                    for (author in group) {
                        publications += FeedPage(
                            docs.filter { it.getString("authorUid") == author }.take(visibleCount),
                            loading = false,
                        )
                    }
                }
            }
        }
    } else {
        publications += observeFeedPage(posts("channel"), uid, retry)
        if (!questions && rememberCommunityTimelineEnabled(db, uid)) {
            publications += observeCommunityTimeline(db, uid, blockedMembers, visibleCount, retry)
        }
        // No Feed Editorial com Aprofundar, o autor precisa reencontrar seus
        // posts em Recentes para adicionar, editar e retirar o complemento.
        // O Mural e a rota sem a flag mantêm suas fontes anteriores.
        val timelineAuthors = if (questions || includeOwnTimeline) friends + uid else friends
        for (author in timelineAuthors.sorted()) {
            key(author) {
                publications += observeFeedPage(posts("timeline").whereEqualTo("authorUid", author), uid, retry)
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


// Observação leve apenas com o Início em primeiro plano. Reutiliza o
// escopo já permitido no Mural, sem acompanhar conversas ou seus contadores.
@Composable
internal fun observeMuralArrivals(
    db: FirebaseFirestore,
    uid: String,
    blocked: Set<String>,
): MuralArrivalBatch? = key(db, uid) {
    val edges = remember(db) { db.collectionGroup("feed_friendship_edges") }
    val outgoing = observeFeedPage(edges.whereEqualTo("senderUid", uid), uid, 0, confirmedOnly = true)
    val incoming = observeFeedPage(edges.whereEqualTo("recipientUid", uid), uid, 0, confirmedOnly = true)
    val friends = acceptedFeedFriends(outgoing.documents.map { it.feedFriendship() },
        incoming.documents.map { it.feedFriendship() }, blocked)
    fun questions(destination: String) = db.collection("feed_posts")
        .whereEqualTo("destination", destination).whereEqualTo("published", true)
        .whereEqualTo("format", "question").orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(12L)
    val pages = mutableMapOf("channel" to observeFeedPage(questions("channel"), uid, 0, confirmedOnly = true))
    // A própria linha do tempo não pode gerar alerta; não abre consulta para ela.
    for (friend in friends.sorted()) key(friend) {
        pages["timeline:$friend"] = observeFeedPage(questions("timeline").whereEqualTo("authorUid", friend), uid, 0,
            confirmedOnly = true)
    }
    if ((pages.values + outgoing + incoming).any { it.loading || it.failed }) null else MuralArrivalBatch(
        audience = MuralAudience(friends, blocked.toSet()),
        bySource = pages.mapValues { (_, page) ->
            page.documents.mapNotNull { post ->
                val author = post.getString("authorUid") ?: return@mapNotNull null
                val time = post.getTimestamp("createdAt") ?: return@mapNotNull null
                MuralIncomingQuestion(post.id, author, time.seconds * 1_000_000_000L + time.nanoseconds)
            }
        },
    )
}
