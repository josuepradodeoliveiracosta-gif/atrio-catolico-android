package br.com.atriocatolico

import org.junit.Assert.*
import org.junit.Test

class FeedStateTest {
    private data class Post(
        val id: String, val author: String?, val time: Long?, val title: String? = null,
        val body: String? = null,
    )

    private fun page(vararg posts: Post) = FeedPage(posts.toList(), loading = false)

    private fun reduce(
        publications: List<FeedPage<Post>> = emptyList(),
        relations: List<FeedPage<Post>> = emptyList(),
        blocked: Set<String> = emptySet(),
        following: Boolean = false,
        searchOpen: Boolean = false,
        search: String = "",
        limit: Int = 20,
    ) = reduceFeedState(
        friends = setOf("friend"), publications = publications, relationPages = relations,
        blockedMembers = blocked, following = following, searchOpen = searchOpen,
        search = search, visibleCount = limit, idOf = Post::id, authorOf = Post::author,
        titleOf = Post::title, bodyOf = Post::body, timestampOf = Post::time,
    )

    @Test fun cachedAndAbsentSnapshotsNeverExposeDocuments() {
        assertEquals(FeedPage<String>(), confirmedFeedPage(listOf("private"), true, false))
        assertEquals(FeedPage<String>(), confirmedFeedPage<String>(null, false, false))
        assertEquals(FeedPage(listOf("server"), false, false), confirmedFeedPage(listOf("server"), false, false))
        assertEquals(FeedPage<String>(loading = false), confirmedFeedPage(emptyList<String>(), false, false))
    }

    @Test fun errorsFailClosedEvenIfDocumentsAccompanyError() {
        assertEquals(FeedPage<String>(loading = false, failed = true),
            confirmedFeedPage(listOf("private"), false, true))
        assertEquals(FeedPage<String>(loading = false, failed = true),
            confirmedFeedPage(listOf("private"), true, true))
    }

    @Test fun acceptedFriendsAreDeduplicatedAndBlockedOrPendingExcluded() {
        val outgoing = listOf(FeedFriendship("accepted", "me", "friend"),
            FeedFriendship("pending", "me", "pending"), FeedFriendship("accepted", "me", "blocked"),
            FeedFriendship("accepted", "me", null))
        val incoming = listOf(FeedFriendship("accepted", "friend", "me"),
            FeedFriendship("accepted", "other", "me"), FeedFriendship("rejected", "rejected", "me"))
        assertEquals(setOf("friend", "other"), acceptedFeedFriends(outgoing, incoming, setOf("blocked")))
        assertTrue(acceptedFeedFriends(emptyList(), emptyList(), emptySet()).isEmpty())
    }

    @Test fun orderUsesTimestampDescendingIdAscendingAndFirstDuplicate() {
        val first = Post("a", "friend", 10, "first")
        val result = reduce(listOf(page(Post("z", "friend", null), Post("b", "friend", 10), first),
            page(Post("a", "other", 99, "duplicate"), Post("new", "friend", 11))))
        assertEquals(listOf("new", "a", "b", "z"), result.posts.map { it.id })
        assertEquals(first, result.posts[1])
        assertNull(result.status)
    }

    @Test fun blockAppliesBeforeDedupAndSearchAcrossSources() {
        val blocked = Post("same", "blocked", 100, "esperança")
        val allowed = Post("same", "friend", 10, "Esperança")
        val body = Post("body", "other", 11, body = "Viva a ESPERANÇA")
        val different = Post("different", "friend", 12, "outra")
        val pages = listOf(page(blocked, allowed, body, different))
        assertEquals(listOf("body", "same"), reduce(pages, blocked = setOf("blocked"),
            searchOpen = true, search = "  esperança ").posts.map { it.id })
        assertEquals(listOf("different", "body", "same"), reduce(pages, blocked = setOf("blocked"),
            searchOpen = false, search = "esperança").posts.map { it.id })
    }

    @Test fun statusDistinguishesLoadingEmptyFollowingAndContent() {
        assertEquals(FeedVisualStatus.LOADING, reduce(relations = listOf(FeedPage())).status)
        assertEquals(FeedVisualStatus.EMPTY, reduce(listOf(page())).status)
        assertEquals(FeedVisualStatus.EMPTY_FOLLOWING, reduce(listOf(page()), following = true).status)
        assertNull(reduce(listOf(page(Post("a", "friend", 1))), relations = listOf(FeedPage())).status)
    }

    @Test fun partialFailureKeepsConfirmedOtherSourcesAndShowsError() {
        val allowed = Post("a", "friend", 1)
        val result = reduce(listOf(page(allowed), FeedPage(loading = false, failed = true)),
            relations = listOf(FeedPage()))
        assertEquals(listOf(allowed), result.posts)
        assertEquals(FeedVisualStatus.ERROR, result.status)
        assertEquals(FeedVisualStatus.ERROR, reduce(relations = listOf(FeedPage(loading = false, failed = true))).status)
    }

    @Test fun paginationRetainsOriginalGlobalAndPerSourceBoundary() {
        val a = Post("a", "friend", 3)
        val b = Post("b", "friend", 2)
        val c = Post("c", "friend", 1)
        assertEquals(listOf(a, b), reduce(listOf(page(a, b, c)), limit = 2).posts)
        assertTrue(reduce(listOf(page(a), page(b, c)), limit = 2).canLoadMore)
        assertTrue(reduce(listOf(page(a, b)), limit = 2, searchOpen = true, search = "missing").canLoadMore)
        assertFalse(reduce(listOf(page(a)), limit = 2).canLoadMore)
    }

    @Test fun disposedSubscriptionIgnoresLateCallbacksAndUnregistersOnce() {
        lateinit var callback: (String) -> Unit
        val delivered = mutableListOf<String>()
        var removes = 0
        val subscription = FeedSubscription<String>(delivered::add) { emit ->
            callback = emit
            val remove: () -> Unit = { removes++; emit("during-remove") }
            remove
        }
        callback("confirmed")
        subscription.close()
        callback("late")
        subscription.close()
        assertEquals(listOf("confirmed"), delivered)
        assertEquals(1, removes)
    }

    @Test fun newSubscriptionDoesNotReceivePreviousAccountOrRetryEvents() {
        lateinit var old: (String) -> Unit
        lateinit var next: (String) -> Unit
        val oldValues = mutableListOf<String>()
        val nextValues = mutableListOf<String>()
        val previous = FeedSubscription<String>(oldValues::add) { emit -> old = emit; {} }
        old("old-server")
        previous.close()
        val current = FeedSubscription<String>(nextValues::add) { emit -> next = emit; {} }
        old("late-private")
        next("new-server")
        assertEquals(listOf("old-server"), oldValues)
        assertEquals(listOf("new-server"), nextValues)
        current.close()
    }
}
