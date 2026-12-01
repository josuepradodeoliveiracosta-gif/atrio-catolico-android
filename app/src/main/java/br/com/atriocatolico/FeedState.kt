package br.com.atriocatolico

// Estado e regras de apresentação do feed, sem Android, Compose ou Firestore.
internal data class FeedPage<T>(
    val documents: List<T> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)

internal enum class FeedVisualStatus { LOADING, EMPTY, EMPTY_FOLLOWING, ERROR }

internal data class FeedUiState<T>(
    val friends: Set<String>,
    val posts: List<T>,
    val status: FeedVisualStatus?,
    val canLoadMore: Boolean,
)

internal fun <T> confirmedFeedPage(
    documents: List<T>?,
    fromCache: Boolean,
    failed: Boolean,
): FeedPage<T> = when {
    failed -> FeedPage(loading = false, failed = true)
    documents == null || fromCache -> FeedPage()
    else -> FeedPage(documents = documents, loading = false)
}

internal data class FeedFriendship(val status: String?, val senderUid: String?, val recipientUid: String?)

internal fun acceptedFeedFriends(
    outgoing: List<FeedFriendship>,
    incoming: List<FeedFriendship>,
    blockedMembers: Set<String>,
): Set<String> = (
    outgoing.filter { it.status == "accepted" }.mapNotNull { it.recipientUid } +
        incoming.filter { it.status == "accepted" }.mapNotNull { it.senderUid }
    ).toSet() - blockedMembers

private data class RankedFeedPost<T, K : Comparable<K>>(val post: T, val id: String, val timestamp: K?)

internal fun <T, K : Comparable<K>> reduceFeedState(
    friends: Set<String>,
    publications: List<FeedPage<T>>,
    relationPages: List<FeedPage<T>>,
    blockedMembers: Set<String>,
    following: Boolean,
    searchOpen: Boolean,
    search: String,
    visibleCount: Int,
    idOf: (T) -> String,
    authorOf: (T) -> String?,
    titleOf: (T) -> String?,
    bodyOf: (T) -> String?,
    timestampOf: (T) -> K?,
): FeedUiState<T> {
    require(visibleCount >= 0)
    // Limita a ordenação às publicações que cabem na janela global. Extrai
    // chaves uma vez, preservando filtro antes da primeira ocorrência do ID.
    val needle = if (searchOpen) search.trim() else ""
    val seen = HashSet<String>()
    val order = compareByDescending<RankedFeedPost<T, K>> { it.timestamp }.thenBy { it.id }
    val top = java.util.PriorityQueue<RankedFeedPost<T, K>>(order.reversed())
    for (page in publications) for (post in page.documents) {
        if (authorOf(post) in blockedMembers) continue
        if (needle.isNotEmpty() &&
            titleOf(post)?.contains(needle, ignoreCase = true) != true &&
            bodyOf(post)?.contains(needle, ignoreCase = true) != true) continue
        val id = idOf(post)
        if (!seen.add(id) || visibleCount == 0) continue
        val ranked = RankedFeedPost(post, id, timestampOf(post))
        if (top.size < visibleCount) top.add(ranked)
        else if (order.compare(ranked, top.peek()) < 0) {
            top.poll()
            top.add(ranked)
        }
    }
    val displayed = top.sortedWith(order).map { it.post }
    val pages = relationPages + publications
    val status = when {
        pages.any { it.failed } -> FeedVisualStatus.ERROR
        seen.isNotEmpty() -> null
        pages.any { it.loading } -> FeedVisualStatus.LOADING
        following -> FeedVisualStatus.EMPTY_FOLLOWING
        else -> FeedVisualStatus.EMPTY
    }
    return FeedUiState(
        friends = friends,
        posts = displayed,
        status = status,
        canLoadMore = seen.size > visibleCount ||
            publications.any { it.documents.size >= visibleCount },
    )
}

// O registro e seus callbacks são serializados na main thread pelo adaptador
// Firestore. Fecha antes de remover, de forma idempotente, e descarta eventos
// atrasados daquela inscrição sem compartilhá-los com a inscrição nova.
internal class FeedSubscription<T>(
    onValue: (T) -> Unit,
    register: ((T) -> Unit) -> (() -> Unit),
) {
    private var active = true
    private val unregister = register { value -> if (active) onValue(value) }

    fun close() {
        if (!active) return
        active = false
        unregister()
    }
}
