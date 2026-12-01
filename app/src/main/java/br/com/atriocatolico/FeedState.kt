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
    val displayed = publications.flatMap { it.documents }
        .filterNot { authorOf(it) in blockedMembers }
        .filter { search.isBlank() || !searchOpen ||
            listOf(titleOf(it), bodyOf(it)).any { value ->
                value?.contains(search.trim(), ignoreCase = true) == true
            }
        }
        .distinctBy(idOf)
        .sortedWith(compareByDescending<T>(timestampOf).thenBy(idOf))
    val pages = relationPages + publications
    val status = when {
        pages.any { it.failed } -> FeedVisualStatus.ERROR
        displayed.isNotEmpty() -> null
        pages.any { it.loading } -> FeedVisualStatus.LOADING
        following -> FeedVisualStatus.EMPTY_FOLLOWING
        else -> FeedVisualStatus.EMPTY
    }
    return FeedUiState(
        friends = friends,
        posts = displayed.take(visibleCount),
        status = status,
        canLoadMore = displayed.size > visibleCount ||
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
