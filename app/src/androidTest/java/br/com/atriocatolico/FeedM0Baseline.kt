package br.com.atriocatolico

import android.content.Context
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * M0 / #517: exercita CommunityNewsFeed sem modificar o código do produto.
 * Fixture criada/removida somente no Firestore Emulator local; acesso da UI
 * e consultas de controle usam Firebase Auth comum, não o token de seed.
 * Tempo medido é até texto visível (inclui sincronização Compose e scroll).
 * Remontagem não equivale a inicialização fria do processo.
 */
internal class FeedM0Baseline(
    private val compose: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>,
) {
    private val project = "demo-atrio-v11"
    private val api = "http://127.0.0.1:8089/v1/projects/$project/databases/(default)"
    private val root = "projects/$project/databases/(default)/documents/"
    private val prefix = "m0-" + System.nanoTime().toString(36)
    private val sources = (0 until 20).map { "$prefix-author-$it" }
    private val blocked = "$prefix-blocked"
    private val stranger = "$prefix-stranger"
    private val created = linkedSetOf<String>()
    private val frames = ConcurrentLinkedQueue<Long>()
    private val droppedReports = java.util.concurrent.atomic.AtomicInteger()
    private val trial = mutableStateOf<Trial?>(null)
    private enum class FeedVariant { CURRENT, M0, M1, LIVE_STATE }
    private data class Trial(val uid: String, val sequence: Int, val variant: FeedVariant = FeedVariant.CURRENT)
    private var seq = 0
    private class FixtureHttpException(val code: Int) : IllegalStateException("Feed M0: fixture local HTTP $code")

    private fun request(method: String, suffix: String, body: JSONObject? = null, allowMissing: Boolean = false): JSONObject? {
        require(suffix.startsWith("/documents"))
        val conn = URL(api + suffix).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 30_000
            // Token reservado do emulador, nunca usado nas leituras da aplicação.
            conn.setRequestProperty("Authorization", "Bearer owner")
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (allowMissing && code == 404) return null
            if (code !in 200..299) throw FixtureHttpException(code)
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally { conn.disconnect() }
    }

    private fun str(v: String) = JSONObject().put("stringValue", v)
    private fun bool(v: Boolean) = JSONObject().put("booleanValue", v)
    private fun time(v: Instant) = JSONObject().put("timestampValue", v.toString())
    private fun fields(vararg pairs: Pair<String, JSONObject>) =
        JSONObject().apply { pairs.forEach { (k, v) -> put(k, v) } }
    private fun update(path: String, fields: JSONObject) = JSONObject().put(
        "update", JSONObject().put("name", root + path).put("fields", fields),
    )
    private fun deletion(path: String) = JSONObject().put("delete", root + path)
    private fun commit(writes: List<JSONObject>) {
        for (batch in writes.chunked(200)) {
            request("POST", "/documents:commit", JSONObject().put("writes", JSONArray(batch)))
        }
    }
    // Limpeza idempotente exclusivamente dos caminhos registrados por seed.
    // Não altera o tamanho dos lotes de preparação nem repete escritas de teste.
    private fun cleanupFixtures() {
        check(project == "demo-atrio-v11" && api.startsWith("http://127.0.0.1:8089/") &&
            BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral")
        val paths = created.toList().asReversed()
        check(paths.all { it in created && it.split('/').any { part -> part.startsWith(prefix) } })
        var removed = 0
        for ((index, batch) in paths.chunked(50).withIndex()) {
            val payload = JSONObject().put("writes", JSONArray(batch.map(::deletion)))
            for (attempt in 1..3) {
                try {
                    val result = requireNotNull(request("POST", "/documents:commit", payload))
                    check(result.optJSONArray("writeResults")?.length() == batch.size) {
                        "Feed QA: confirmação incompleta da limpeza no lote $index"
                    }
                    removed += batch.size
                    break
                } catch (failure: FixtureHttpException) {
                    // Repetição limitada de deletes idempotentes, apenas em 500/503.
                    // Qualquer outro erro ou esgotamento mantém o gate vermelho.
                    android.util.Log.w("AtrioFeedM0", "cleanup batch=$index size=${batch.size} attempt=$attempt http=${failure.code}")
                    if (failure.code !in setOf(500, 503) || attempt == 3) throw failure
                    Thread.sleep(500L * attempt)
                }
            }
        }
        check(removed == paths.size)
        report(JSONObject().put("scenario", "m3-fixture-cleanup")
            .put("passed", true).put("acknowledgedDeletes", removed))
    }

    private fun seed(path: String, fields: JSONObject): JSONObject {
        require(path.contains(prefix))
        check(created.add(path)) { "Fixture repetida" }
        return update(path, fields)
    }

    private fun title(kind: String, author: Int, item: Int) = "QA M0 $kind $author $item"
    private val epoch = Instant.parse("2090-01-01T00:00:00Z")

    private fun seedPosts() {
        val writes = mutableListOf<JSONObject>()
        for ((index, author) in sources.withIndex()) {
            writes += seed("public_profiles/$author", fields("displayName" to str("Autor QA $index")))
            writes += seed("feed_channels/$author", fields("name" to str("Canal QA $index"), "updatedAt" to time(epoch)))
            for (kind in listOf("channel", "timeline")) for (item in 0 until 60) {
                // Datas determinísticas; os itens 10 e 11 empatam.
                val offset = (if (kind == "timeline") 86_400 else 0) + (20 - index) * 120L - (if (item == 11) 10 else item)
                val post = "$prefix-$kind-$index-" + item.toString().padStart(2, '0')
                val hasImage = item == 59
                writes += seed("feed_posts/$post", fields(
                    "authorUid" to str(author), "destination" to str(kind),
                    "published" to bool(true), "format" to str(if (item == 58) "question" else "post"),
                    "title" to str(title(kind, index, item)), "body" to str("Conteúdo sintético de QA."),
                    "hasImage" to bool(hasImage), "createdAt" to time(epoch.plusSeconds(offset)),
                ))
                if (hasImage) writes += seed("feed_posts/$post/media/image", fields(
                    "contentType" to str("image/png"),
                    "bytes" to JSONObject().put("bytesValue",
                        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aP1sAAAAASUVORK5CYII="),
                ))
            }
        }
        for (author in listOf(blocked, stranger)) {
            writes += seed("feed_posts/$author-timeline", fields(
                "authorUid" to str(author), "destination" to str("timeline"), "published" to bool(true),
                "format" to str("post"), "title" to str("QA M0 oculto"),
                "body" to str("Fixture privada"), "createdAt" to time(epoch.plusSeconds(200_000)),
            ))
        }
        commit(writes)
    }

    private fun addRelations(uid: String, from: Int, until: Int) {
        val writes = mutableListOf<JSONObject>()
        for (i in from until until) {
            val author = sources[i]
            writes += seed("feed_friendships/$uid/feed_friendship_edges/$author", fields(
                "senderUid" to str(uid), "recipientUid" to str(author),
                "status" to str("accepted"), "createdAt" to time(epoch),
            ))
            writes += seed("feed_following/$uid/channels/$author", fields("createdAt" to time(epoch)))
        }
        commit(writes)
    }

    private fun scrollTo(text: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
                    .performScrollToNode(hasText(text))
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            } catch (_: AssertionError) { false }
        }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun millis(start: Long) = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
    private fun percentile(xs: List<Double>, p: Double): Double {
        require(xs.isNotEmpty())
        return xs.sorted()[(ceil(xs.size * p).toInt() - 1).coerceAtLeast(0)]
    }

    private fun feedQueries(db: FirebaseFirestore, n: Int, following: Boolean): List<Query> {
        val queries = mutableListOf<Query>()
        val kind = if (following) "channel" else "timeline"
        fun q(destination: String): Query = db.collection("feed_posts")
            .whereEqualTo("destination", destination).whereEqualTo("published", true)
            .orderBy("createdAt", Query.Direction.DESCENDING)
        if (!following) queries += q("channel")
        for (author in sources.take(n)) queries += q(kind).whereEqualTo("authorUid", author)
        return queries
    }

    private fun countQueryResults(db: FirebaseFirestore, n: Int, following: Boolean, limit: Long): Int =
        feedQueries(db, n, following).sumOf { Tasks.await(it.limit(limit).get(Source.SERVER), 15, TimeUnit.SECONDS).size() }

    // M4: comparação pareada de consultas, sem Compose, em uma fixture estável.
    // Mantém o snapshot como cursor (inclui desempate do SDK), nunca só a data.
    private data class QuerySequence(
        val prefixes: List<List<String>>,
        val documentsReturned: Int,
        val requests: Int,
        val elapsedMs: Double,
    )

    private fun querySequence(query: Query, size: Long, pages: Int, cursor: Boolean): QuerySequence {
        val accumulated = mutableListOf<String>()
        val prefixes = mutableListOf<List<String>>()
        var last: com.google.firebase.firestore.DocumentSnapshot? = null
        var exhausted = false
        var returned = 0
        var requests = 0
        val started = SystemClock.elapsedRealtimeNanos()
        for (page in 1..pages) {
            if (!cursor || !exhausted) {
                val previous = last
                val request = if (cursor) {
                    (if (previous == null) query else query.startAfter(previous)).limit(size)
                } else query.limit(size * page)
                val snapshot = Tasks.await(request.get(Source.SERVER), 15, TimeUnit.SECONDS)
                check(!snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites())
                val documents = snapshot.documents
                returned += documents.size
                requests++
                if (!cursor) accumulated.clear()
                accumulated.addAll(documents.map { it.id })
                check(accumulated.size == accumulated.toSet().size) { "M4: documento repetido em uma fonte" }
                last = documents.lastOrNull()
                exhausted = documents.size.toLong() < size
            }
            prefixes += accumulated.toList()
        }
        return QuerySequence(prefixes, returned, requests, millis(started))
    }

    private fun compareM4Queries(db: FirebaseFirestore) {
        for (following in listOf(false, true)) {
            var cumulativeDocuments = 0
            var cursorDocuments = 0
            var cumulativeRequests = 0
            var cursorRequests = 0
            var cumulativeMs = 0.0
            var cursorMs = 0.0
            val queries = feedQueries(db, 20, following)
            for ((index, query) in queries.withIndex()) {
                // Alterna a ordem por fonte para atenuar aquecimento sistemático.
                val (old, next) = if (index % 2 == 0) {
                    querySequence(query, 20, 3, false) to querySequence(query, 20, 3, true)
                } else {
                    val newFirst = querySequence(query, 20, 3, true)
                    querySequence(query, 20, 3, false) to newFirst
                }
                check(old.prefixes == next.prefixes) { "M4: cursores divergiram do prefixo autorizado da fonte" }
                cumulativeDocuments += old.documentsReturned
                cursorDocuments += next.documentsReturned
                cumulativeRequests += old.requests
                cursorRequests += next.requests
                cumulativeMs += old.elapsedMs
                cursorMs += next.elapsedMs
            }
            check(cursorDocuments < cumulativeDocuments)
            report(JSONObject().put("scenario", "m4-query-pair").put("passed", true)
                .put("mode", if (following) "following" else "recent").put("sources", queries.size)
                .put("cumulativeDocuments", cumulativeDocuments).put("cursorDocuments", cursorDocuments)
                .put("cumulativeRequests", cumulativeRequests).put("cursorRequests", cursorRequests)
                .put("cumulativeMs", cumulativeMs).put("cursorMs", cursorMs))
        }

        val timeline = feedQueries(db, 1, false).last()
        // A fixture empata itens 10/11; limite 11 divide esse empate.
        val tiedOld = querySequence(timeline, 11, 2, false)
        val tiedCursor = querySequence(timeline, 11, 2, true)
        check(tiedOld.prefixes == tiedCursor.prefixes && tiedCursor.prefixes.last().size == 22)
        val sparse = timeline.whereEqualTo("format", "question")
        val sparseOld = querySequence(sparse, 20, 3, false)
        val sparseCursor = querySequence(sparse, 20, 3, true)
        check(sparseOld.prefixes == sparseCursor.prefixes && sparseCursor.documentsReturned == 1 && sparseCursor.requests == 1)
        report(JSONObject().put("scenario", "m4-cursor-tie-sparse").put("passed", true))
    }

    // Experimento SERVER, somente Seguindo (canais públicos) e sem busca.
    // Não é substituição dos listeners ao vivo nem prova de faturamento.
    private fun compareM4ChannelGroups(db: FirebaseFirestore) {
        val authors = sources.take(20)
        fun query() = db.collection("feed_posts")
            .whereEqualTo("destination", "channel").whereEqualTo("published", true)
            .orderBy("createdAt", Query.Direction.DESCENDING)
        fun fetch(queries: List<Query>): List<com.google.firebase.firestore.QuerySnapshot> {
            val tasks = queries.map { it.get(Source.SERVER) }
            val snapshots = Tasks.await(Tasks.whenAllSuccess<com.google.firebase.firestore.QuerySnapshot>(tasks),
                30, TimeUnit.SECONDS)
            check(snapshots.size == queries.size)
            check(snapshots.all { !it.metadata.isFromCache && !it.metadata.hasPendingWrites() })
            return snapshots
        }
        fun state(pages: List<FeedPage<com.google.firebase.firestore.DocumentSnapshot>>, limit: Int) =
            reduceFeedState(
                friends = emptySet(), publications = pages, relationPages = emptyList(),
                blockedMembers = emptySet(), following = true, searchOpen = false,
                search = "", visibleCount = limit,
                idOf = { it.id }, authorOf = { it.getString("authorUid") },
                titleOf = { it.getString("title") }, bodyOf = { it.getString("body") },
                timestampOf = { it.getTimestamp("createdAt") },
            )
        for (limit in listOf(11, 20, 40, 60)) {
            val groups = authors.chunked(10)
            for (rep in 0 until 2) {
                var originalDocs = 0
                var groupedDocs = 0
                var groupedRequests = groups.size
                var fallbacks = 0
                fun original(): FeedUiState<com.google.firebase.firestore.DocumentSnapshot> {
                    val snapshots = fetch(authors.map { query().whereEqualTo("authorUid", it).limit(limit.toLong()) })
                    originalDocs = snapshots.sumOf { it.size() }
                    return state(snapshots.map { FeedPage(it.documents, loading = false) }, limit)
                }
                fun grouped(): FeedUiState<com.google.firebase.firestore.DocumentSnapshot> {
                    val snapshots = fetch(groups.map { query().whereIn("authorUid", it).limit(limit.toLong() + 1) })
                    groupedDocs = snapshots.sumOf { it.size() }
                    val pages = mutableListOf<FeedPage<com.google.firebase.firestore.DocumentSnapshot>>()
                    for ((index, snapshot) in snapshots.withIndex()) {
                        val group = groups[index]
                        val documents = snapshot.documents
                        check(documents.all { it.getString("destination") == "channel" &&
                            it.getBoolean("published") == true && it.getString("authorUid") in group })
                        val tiedBoundary = documents.size > limit &&
                            documents[limit - 1].getTimestamp("createdAt") == documents[limit].getTimestamp("createdAt")
                        if (tiedBoundary) {
                            // O desempate local (ID ASC) difere do cursor implícito DESC.
                            // Reproduzir os limites originais quando o empate cruza a fronteira.
                            fallbacks++
                            val full = fetch(group.map { query().whereEqualTo("authorUid", it).limit(limit.toLong()) })
                            groupedRequests += full.size
                            groupedDocs += full.sumOf { it.size() }
                            pages += full.map { FeedPage(it.documents, loading = false) }
                        } else {
                            pages += group.map { author ->
                                FeedPage(documents.filter { it.getString("authorUid") == author }.take(limit),
                                    loading = false)
                            }
                        }
                    }
                    return state(pages, limit)
                }
                val startFirst = SystemClock.elapsedRealtimeNanos()
                val first = if (rep == 0) original() else grouped()
                val firstMs = millis(startFirst)
                val startSecond = SystemClock.elapsedRealtimeNanos()
                val second = if (rep == 0) grouped() else original()
                val secondMs = millis(startSecond)
                check(first.posts.map { it.id } == second.posts.map { it.id } &&
                    first.status == second.status && first.canLoadMore == second.canLoadMore) {
                    "M4: agrupamento alterou a janela global"
                }
                if (limit == 11) check(fallbacks == groups.size) { "M4: empate esperado não exercitado" }
                if (limit in listOf(20, 40, 60)) check(groupedDocs < originalDocs && groupedRequests < authors.size)
                report(JSONObject().put("scenario", "m4-channel-group-pair").put("passed", true)
                    .put("limit", limit).put("rep", rep).put("sources", authors.size)
                    .put("originalDocuments", originalDocs).put("groupedDocuments", groupedDocs)
                    .put("originalRequests", authors.size).put("groupedRequests", groupedRequests)
                    .put("tieFallbacks", fallbacks)
                    .put("originalMs", if (rep == 0) firstMs else secondMs)
                    .put("groupedMs", if (rep == 0) secondMs else firstMs))
            }
        }
    }

    private fun report(json: JSONObject) {
        val text = "FEED_M0_METRIC " + json.toString()
        android.util.Log.i("AtrioFeedM0", text)
        println(text)
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply { putString("stream", "\n$text\n") })
    }

    fun run() {
        check(BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral")
        check(!BuildConfig.ATRIO_QA_GERAL_REMOTE && !BuildConfig.ATRIO_QA_GERAL_PUSH && BuildConfig.PUSH_RELAY_URL.isBlank())
        val context = compose.activity.applicationContext
        val app = requireNotNull(FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setApplicationId("1:1234567890:android:atrioqa")
            .setApiKey("local-emulator-test").setProjectId(project).build(), prefix))
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8089)
        check(app.options.projectId == project && db.firestoreSettings.host == "127.0.0.1:8089" && !db.firestoreSettings.isSslEnabled)

        val previous = request("GET", "/documents/app_config/community_feed", allowMissing = true)?.optJSONObject("fields")
        val newConfig = JSONObject(previous?.toString() ?: "{}").put("enabled", bool(true))
        val thread = HandlerThread("feed-m0-frames").apply { start() }
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, drops ->
            val ns = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (ns > 0) frames.add(ns)
            droppedReports.addAndGet(drops)
        }
        val window = compose.activity.window
        var attached = false
        try {
            commit(listOf(update("app_config/community_feed", newConfig)))
            val reader = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(
                "$prefix@qa.invalid", "FeedQaLocalOnly2026!"), 20, TimeUnit.SECONDS).user)
            val uid = reader.uid
            seedPosts()
            commit(listOf(
                seed("feed_friendships/$uid/feed_friendship_edges/$blocked", fields(
                    "senderUid" to str(uid), "recipientUid" to str(blocked),
                    "status" to str("accepted"), "createdAt" to time(epoch))),
                seed("users/$uid/blockedMembers/$blocked", fields("createdAt" to time(epoch))),
            ))
            val prefs = context.getSharedPreferences("atrio.appearance", Context.MODE_PRIVATE)
            // Reduz variância: preferência apenas da conta sintética.
            val welcomeKey = "account.$uid.welcome"
            check(prefs.edit().putBoolean(welcomeKey, false).commit())
            try {
                val searchOpen = mutableStateOf(false)
                val search = mutableStateOf("")
                val extraBlocked = mutableStateOf(emptySet<String>())
                val liveLimit = mutableStateOf(20)
                val liveState = java.util.concurrent.atomic.AtomicReference<FeedUiState<com.google.firebase.firestore.DocumentSnapshot>?>(null)
                fun assertLiveExpected(authors: List<String>, limit: Int, queryText: String = "") {
                    val tasks = authors.map { author ->
                        db.collection("feed_posts").whereEqualTo("destination", "channel")
                            .whereEqualTo("published", true).whereEqualTo("authorUid", author)
                            .orderBy("createdAt", Query.Direction.DESCENDING).limit(limit.toLong()).get(Source.SERVER)
                    }
                    val snapshots = if (tasks.isEmpty()) emptyList()
                        else Tasks.await(Tasks.whenAllSuccess<com.google.firebase.firestore.QuerySnapshot>(tasks), 30, TimeUnit.SECONDS)
                    check(snapshots.all { !it.metadata.isFromCache && !it.metadata.hasPendingWrites() })
                    val expected = reduceFeedState(
                        friends = emptySet(), publications = snapshots.map { FeedPage(it.documents, loading = false) },
                        relationPages = emptyList(), blockedMembers = emptySet(), following = true,
                        searchOpen = queryText.isNotEmpty(), search = queryText, visibleCount = limit,
                        idOf = { it.id }, authorOf = { it.getString("authorUid") },
                        titleOf = { it.getString("title") }, bodyOf = { it.getString("body") },
                        timestampOf = { it.getTimestamp("createdAt") },
                    )
                    compose.waitUntil(30_000) {
                        val actual = liveState.get()
                        actual != null && actual.posts.map { it.id } == expected.posts.map { it.id } &&
                            actual.status == expected.status && actual.canLoadMore == expected.canLoadMore
                    }
                }
                compose.setContent {
                    val current = trial.value
                    if (current != null) key(current.sequence) {
                        LiturgicalTheme {
                            when (current.variant) {
                                FeedVariant.CURRENT -> CommunityNewsFeed(db, current.uid, "Leitor QA", setOf(blocked) + extraBlocked.value,
                                    searchOpen.value, { search.value = it }, search.value, {}, { _, _ -> })
                                FeedVariant.LIVE_STATE -> {
                                    val value = observeCommunityFeed(db, current.uid,
                                        setOf(blocked) + extraBlocked.value, true, false, liveLimit.value, 0,
                                        false, searchOpen.value, search.value)
                                    androidx.compose.runtime.SideEffect { liveState.set(value) }
                                }
                                FeedVariant.M0 -> M4M0CommunityNewsFeed(db, current.uid, "Leitor QA", setOf(blocked) + extraBlocked.value,
                                    searchOpen.value, { search.value = it }, search.value, {}, { _, _ -> })
                                FeedVariant.M1 -> M4M1CommunityNewsFeed(db, current.uid, "Leitor QA", setOf(blocked) + extraBlocked.value,
                                    searchOpen.value, { search.value = it }, search.value, {}, { _, _ -> })
                            }
                        }
                    }
                }
                compose.runOnIdle {
                    window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
                    attached = true
                }
                @Suppress("DEPRECATION")
                val refresh = compose.activity.windowManager.defaultDisplay.refreshRate.toDouble()
                val budget = 1_000.0 / refresh
                var prior = 0
                for (n in listOf(0, 1, 5, 20)) {
                    addRelations(uid, prior, n)
                    prior = n
                    for (following in listOf(false, true)) {
                        val firstTimes = mutableListOf<Double>()
                        for (rep in 0 until 5) {
                            compose.runOnIdle { trial.value = null }
                            compose.waitForIdle()
                            frames.clear()
                            droppedReports.set(0)
                            val pssBefore = Debug.getPss()
                            val start = SystemClock.elapsedRealtimeNanos()
                            compose.runOnIdle { trial.value = Trial(uid, seq++) }
                            if (following) compose.onNodeWithTag("atrio-feed-seguindo").performClick()
                            val kind = if (following || n == 0) "channel" else "timeline"
                            val empty = following && n == 0
                            scrollTo(if (empty) "Ainda não há publicações de canais que você segue." else title(kind, 0, 0))
                            val first = millis(start)
                            firstTimes += first
                            val next = mutableListOf<Double>()
                            if (!empty) {
                                for (page in listOf(20, 40)) {
                                    scrollTo("Carregar mais")
                                    val pageStart = SystemClock.elapsedRealtimeNanos()
                                    compose.onNodeWithText("Carregar mais").performClick()
                                    scrollTo(title(kind, 0, page))
                                    next += millis(pageStart)
                                }
                                scrollTo(title(kind, 0, 59))
                                compose.onNodeWithTag("atrio-community-feed").performTouchInput { swipeUp() }
                                compose.waitForIdle()
                            }
                            val pssAfter = Debug.getPss()
                            val measured = frames.toList().map { it / 1_000_000.0 }
                            report(JSONObject().put("n", n).put("mode", if (following) "following" else "recent")
                                .put("rep", rep).put("empty", empty).put("freshMountMs", first)
                                .put("pagesMs", JSONArray(next)).put("pssBeforeKb", pssBefore).put("pssAfterKb", pssAfter)
                                .put("frames", measured.size).put("overBudgetFrames", measured.count { it > budget })
                                .put("frameP95Ms", if (measured.isEmpty()) JSONObject.NULL else percentile(measured, .95))
                                .put("droppedMetricReports", droppedReports.get()).put("refreshHz", refresh)
                                .put("sdk", android.os.Build.VERSION.SDK_INT).put("model", android.os.Build.MODEL))
                        }
                        // Controle separado, não instrumenta nem fatura os listeners da UI.
                        compose.runOnIdle { trial.value = null }
                        compose.waitForIdle()
                        val counts = listOf(20L, 40L, 60L).map { countQueryResults(db, n, following, it) }
                        report(JSONObject().put("n", n).put("mode", if (following) "following" else "recent")
                            .put("mountP50Ms", percentile(firstTimes, .5)).put("mountP95Ms", percentile(firstTimes, .95))
                            .put("mountSamplesMs", JSONArray(firstTimes)).put("serverQueryResultCounts", JSONArray(counts)))
                    }
                }
                // M4: comparação de telas históricas no mesmo AVD, conta e fixture
                // com 20 relações. Preserva as amostras originais da tela atual.
                for (following in listOf(false, true)) {
                    val kind = if (following) "channel" else "timeline"
                    for (rep in 0 until 4) {
                        val variants = if (rep % 2 == 0) listOf(FeedVariant.M0, FeedVariant.M1)
                            else listOf(FeedVariant.M1, FeedVariant.M0)
                        for (variant in variants) {
                            compose.runOnIdle { trial.value = null }
                            compose.waitForIdle()
                            frames.clear()
                            droppedReports.set(0)
                            val start = SystemClock.elapsedRealtimeNanos()
                            compose.runOnIdle { trial.value = Trial(uid, seq++, variant) }
                            if (following) compose.onNodeWithTag("atrio-feed-seguindo").performClick()
                            scrollTo(title(kind, 0, 0))
                            val mountMs = millis(start)
                            val pageTimes = mutableListOf<Double>()
                            val scrollTimes = mutableListOf<Double>()
                            for (page in listOf(20, 40)) {
                                // Item já abrangido pelo limite atual; não amplia consulta de posts.
                                val scrollStart = SystemClock.elapsedRealtimeNanos()
                                scrollTo(title(kind, 0, page - 1))
                                scrollTimes += millis(scrollStart)
                                scrollTo("Carregar mais")
                                val pageStart = SystemClock.elapsedRealtimeNanos()
                                compose.onNodeWithText("Carregar mais").performClick()
                                scrollTo(title(kind, 0, page))
                                pageTimes += millis(pageStart)
                            }
                            scrollTo(title(kind, 0, 59))
                            compose.waitForIdle()
                            val measured = frames.toList().map { it / 1_000_000.0 }
                            check(measured.isNotEmpty()) { "M4: sem métricas de frame na comparação histórica" }
                            report(JSONObject().put("scenario", "m4-historical-layout-sample")
                                .put("passed", true).put("variant", variant.name)
                                .put("rep", rep).put("n", 20)
                                .put("mode", if (following) "following" else "recent")
                                .put("mountMs", mountMs).put("pagesMs", JSONArray(pageTimes))
                                .put("scrollWithinPageMs", JSONArray(scrollTimes))
                                .put("frames", measured.size).put("overBudgetFrames", measured.count { it > budget })
                                .put("frameP95Ms", percentile(measured, .95))
                                .put("droppedMetricReports", droppedReports.get())
                                .put("refreshHz", refresh).put("sdk", android.os.Build.VERSION.SDK_INT))
                        }
                    }
                }
                compose.runOnIdle { trial.value = null }
                compose.waitForIdle()
                // Ensaio de dados após as medições de UI; não interfere nas amostras originais.
                compareM4Queries(db)
                compareM4ChannelGroups(db)
                // Usa o adaptador real e compara toda a janela, não apenas os cards montados.
                compose.runOnIdle { liveState.set(null); trial.value = Trial(uid, seq++, FeedVariant.LIVE_STATE) }
                assertLiveExpected(sources, 20)
                val liveId = "$prefix-m4-live-channel"
                val livePath = "feed_posts/$liveId"
                fun liveFields(published: Boolean) = fields(
                    "authorUid" to str(sources[0]), "destination" to str("channel"),
                    "published" to bool(published), "format" to str("post"),
                    "title" to str("QA M4 novo canal"), "body" to str("Fixture ao vivo"),
                    "hasImage" to bool(false), "createdAt" to time(epoch.plusSeconds(30_000)),
                )
                commit(listOf(seed(livePath, liveFields(true))))
                assertLiveExpected(sources, 20)
                check(liveState.get()?.posts?.firstOrNull()?.id == liveId)
                commit(listOf(update(livePath, liveFields(false))))
                assertLiveExpected(sources, 20)
                check(liveState.get()?.posts?.none { it.id == liveId } == true)
                compose.runOnIdle { liveLimit.value = 11 }
                assertLiveExpected(sources, 11)
                compose.runOnIdle { liveLimit.value = 40 }
                assertLiveExpected(sources, 40)
                compose.runOnIdle { liveLimit.value = 20 }
                assertLiveExpected(sources, 20)
                report(JSONObject().put("scenario", "m4-live-boundary-tie").put("passed", true))

                compose.runOnIdle { extraBlocked.value = setOf(sources[0]) }
                assertLiveExpected(sources.drop(1), 20)
                compose.runOnIdle { extraBlocked.value = emptySet() }
                assertLiveExpected(sources, 20)
                val edgePath = "feed_following/$uid/channels/${sources[0]}"
                check(edgePath in created)
                commit(listOf(deletion(edgePath)))
                assertLiveExpected(sources.drop(1), 20)
                commit(listOf(update(edgePath, fields("createdAt" to time(epoch)))))
                assertLiveExpected(sources, 20)
                compose.runOnIdle { searchOpen.value = true; search.value = "channel 19 0" }
                assertLiveExpected(sources, 20, "channel 19 0")
                check(liveState.get()?.posts?.isNotEmpty() == true)
                compose.runOnIdle { searchOpen.value = false; search.value = "" }
                assertLiveExpected(sources, 20)
                report(JSONObject().put("scenario", "m4-live-source-search").put("passed", true))

                Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
                try {
                    compose.waitUntil(30_000) {
                        val current = liveState.get()
                        current?.status == FeedVisualStatus.LOADING && current.posts.isEmpty()
                    }
                } finally { Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS) }
                assertLiveExpected(sources, 20)
                report(JSONObject().put("scenario", "m4-live-offline").put("passed", true))
                compose.runOnIdle { trial.value = null; liveState.set(null) }
                compose.waitForIdle()

                val m4PrivateQuery = feedQueries(db, 1, false).last()
                val m4PrivateCursor = Tasks.await(m4PrivateQuery.limit(20).get(Source.SERVER),
                    15, TimeUnit.SECONDS).documents.last()
                // Casos complementares separados das 40 amostras de desempenho.
                compose.runOnIdle { trial.value = Trial(uid, seq++) }
                val privateTitle = title("timeline", 0, 0)
                scrollTo(privateTitle)
                compose.onNodeWithText(privateTitle).performClick()
                compose.waitUntil(30_000) {
                    compose.onAllNodesWithText("Voltar ao feed").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Voltar ao feed").performClick()
                scrollTo(privateTitle)
                report(JSONObject().put("scenario", "detail-return").put("passed", true))

                Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
                try {
                    scrollTo("Carregando publicações…")
                    compose.onNodeWithText(privateTitle).assertDoesNotExist()
                } finally {
                    Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
                }
                scrollTo(privateTitle)
                report(JSONObject().put("scenario", "offline-reconnect").put("passed", true))

                // M2: troca de filtros e fontes sem remontar a composição.
                compose.runOnIdle { searchOpen.value = true; search.value = "timeline 0 58" }
                compose.onNodeWithTag("atrio-feed-perguntas").performClick()
                val question = title("timeline", 0, 58)
                scrollTo(question)
                compose.onNodeWithTag("atrio-feed-seguindo").performScrollTo().performClick()
                scrollTo("Ainda não há publicações de canais que você segue.")
                compose.onNodeWithText(question).assertDoesNotExist()
                compose.onNodeWithTag("atrio-feed-recentes").performScrollTo().performClick()
                scrollTo(question)
                compose.runOnIdle { extraBlocked.value = setOf(sources[0]) }
                scrollTo("Nenhuma publicação encontrada.")
                compose.onNodeWithText(question).assertDoesNotExist()
                compose.runOnIdle { extraBlocked.value = emptySet() }
                scrollTo(question)
                compose.onNodeWithTag("atrio-feed-perguntas").performScrollTo().performClick()
                compose.runOnIdle { searchOpen.value = false; search.value = "" }
                scrollTo(privateTitle)
                report(JSONObject().put("scenario", "m2-filter-source-switch").put("passed", true))

                // M3: somente após o benchmark, fixture de imagem protegida e leitura.
                val readingTitle = title("timeline", 0, 10)
                scrollTo(readingTitle)
                compose.onNodeWithText(readingTitle).performClick()
                compose.onNodeWithText("Voltar ao feed").assertIsDisplayed().performClick()
                // Sem rolar nem buscar novamente: a publicação deve continuar visível.
                compose.onNodeWithText(readingTitle).assertIsDisplayed()
                report(JSONObject().put("scenario", "m3-reading-return").put("passed", true))

                val imagePost = "$prefix-m3-image"
                val imageTitle = "QA M3 imagem protegida"
                val imagePath = "feed_posts/$imagePost/media/image"
                val bitmap = android.graphics.Bitmap.createBitmap(2048, 512, android.graphics.Bitmap.Config.ARGB_8888)
                val encoded = java.io.ByteArrayOutputStream().use { out ->
                    try {
                        bitmap.eraseColor(android.graphics.Color.BLUE)
                        check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out))
                        android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                    } finally { bitmap.recycle() }
                }
                val imageBytes = android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
                val downsampled = requireNotNull(decodeFeedBitmap(imageBytes))
                try {
                    check(downsampled.width == 1024 && downsampled.height == 256)
                } finally { downsampled.recycle() }
                check(decodeFeedBitmap(byteArrayOf(1, 2, 3, 4)) == null)
                check(decodeFeedBitmap(ByteArray(FEED_IMAGE_MAX_BYTES + 1)) == null)
                fun imageFields(bytes: String) = fields("contentType" to str("image/png"),
                    "bytes" to JSONObject().put("bytesValue", bytes))
                commit(listOf(
                    seed("feed_posts/$imagePost", fields(
                        "authorUid" to str(sources[0]), "destination" to str("timeline"),
                        "published" to bool(true), "format" to str("post"),
                        "title" to str(imageTitle), "body" to str("Imagem sintética."),
                        "hasImage" to bool(true), "createdAt" to time(epoch.plusSeconds(150_000)),
                    )),
                    seed(imagePath, imageFields(encoded)),
                ))
                fun imageNode(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
                fun waitImage(tag: String) {
                    compose.waitUntil(30_000) {
                        try {
                            compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
                                .performScrollToNode(hasTestTag(tag))
                            compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                        } catch (_: AssertionError) { false }
                    }
                    imageNode(tag).assertIsDisplayed()
                }
                scrollTo(imageTitle)
                waitImage("atrio-feed-image-ready")
                // Corromper somente o fixture local (não é escrita de usuário).
                commit(listOf(update(imagePath, imageFields("AQIDBA=="))))
                waitImage("atrio-feed-image-error")
                imageNode("atrio-feed-image-ready").assertDoesNotExist()
                waitImage("atrio-feed-image-retry")
                imageNode("atrio-feed-image-retry").assertHasClickAction().performClick()
                waitImage("atrio-feed-image-error")
                commit(listOf(update(imagePath, imageFields(encoded))))
                waitImage("atrio-feed-image-ready")
                imageNode("atrio-feed-image-ready").assertContentDescriptionEquals("Imagem da publicação")
                // O detalhe usa o mesmo leitor protegido, sem alterar o perfil.
                scrollTo(imageTitle)
                compose.onNodeWithText(imageTitle).performClick()
                compose.waitUntil(30_000) {
                    compose.onAllNodesWithTag("atrio-feed-image-ready", useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                imageNode("atrio-feed-image-ready").assertContentDescriptionEquals("Imagem da publicação")
                compose.onNodeWithText("Voltar ao feed").performClick()
                scrollTo(imageTitle)
                waitImage("atrio-feed-image-ready")
                // Nova confirmação após atualização explícita; mantém limite e filtros.
                compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
                    .performScrollToNode(hasTestTag("atrio-feed-refresh"))
                compose.onNodeWithTag("atrio-feed-refresh").performClick()
                scrollTo(imageTitle)
                waitImage("atrio-feed-image-ready")
                Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
                try {
                    scrollTo("Carregando publicações…")
                    imageNode("atrio-feed-image-ready").assertDoesNotExist()
                } finally { Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS) }
                scrollTo(imageTitle)
                waitImage("atrio-feed-image-ready")
                compose.runOnIdle { extraBlocked.value = setOf(sources[0]) }
                scrollTo(title("timeline", 1, 0))
                imageNode("atrio-feed-image-ready").assertDoesNotExist()
                compose.runOnIdle { extraBlocked.value = emptySet() }
                scrollTo(imageTitle)
                waitImage("atrio-feed-image-ready")
                report(JSONObject().put("scenario", "m3-image-refresh-offline-block").put("passed", true))

                // Negação no servidor com conta comum; nenhuma elevação da conta.
                for (author in listOf(blocked, stranger)) {
                    val denied = runCatching { Tasks.await(db.document("feed_posts/$author-timeline").get(Source.SERVER), 15, TimeUnit.SECONDS) }.exceptionOrNull()
                    check(denied?.cause is com.google.firebase.firestore.FirebaseFirestoreException &&
                        (denied.cause as com.google.firebase.firestore.FirebaseFirestoreException).code ==
                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) { "Leitura privada não foi negada pelo servidor" }
                }

                // Troca de conta no mesmo FirebaseFirestore, após desmontar a UI
                // como no limite de sessão. Não testa a navegação global do app.
                val privatePath = "feed_posts/$prefix-timeline-0-00"
                val mediaPath = "feed_posts/$prefix-timeline-0-59/media/image"
                val beforePost = requireNotNull(request("GET", "/documents/$privatePath")?.optJSONObject("fields"))
                val beforeMedia = requireNotNull(request("GET", "/documents/$mediaPath")?.optJSONObject("fields"))
                compose.runOnIdle { trial.value = null }
                compose.waitForIdle()
                auth.signOut()
                val second = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(
                    "$prefix-second@qa.invalid", "FeedQaLocalOnly2026!"), 20, TimeUnit.SECONDS).user)
                check(second.uid != uid)
                val secondWelcomeKey = "account.${second.uid}.welcome"
                check(prefs.edit().putBoolean(secondWelcomeKey, false).commit())
                try {
                    compose.runOnIdle { trial.value = Trial(second.uid, seq++) }
                    scrollTo(title("channel", 0, 0))
                    compose.runOnIdle { liveState.set(null); trial.value = Trial(second.uid, seq++, FeedVariant.LIVE_STATE) }
                    assertLiveExpected(emptyList(), 20)
                    check(liveState.get()?.posts?.isEmpty() == true)
                    report(JSONObject().put("scenario", "m4-live-account-isolation").put("passed", true))
                    compose.runOnIdle { trial.value = Trial(second.uid, seq++) }
                    scrollTo(title("channel", 0, 0))
                    compose.onNodeWithText(privateTitle).assertDoesNotExist()
                    compose.onNodeWithText(imageTitle).assertDoesNotExist()
                    compose.onNodeWithTag("atrio-feed-image-$imagePost", useUnmergedTree = true).assertDoesNotExist()
                    fun assertDenied(operation: () -> Unit) {
                        val error = runCatching(operation).exceptionOrNull()
                        val failure = generateSequence(error) { it.cause }
                            .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>().firstOrNull()
                        check(failure?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            "Conta sem amizade obteve acesso ou a operação não retornou negação de autorização"
                        }
                    }
                    assertDenied { Tasks.await(db.document(privatePath).get(Source.SERVER), 15, TimeUnit.SECONDS); Unit }
                    // Cursor de uma conta autorizada não concede acesso à conta seguinte.
                    assertDenied { Tasks.await(m4PrivateQuery.limit(20).get(Source.SERVER), 15, TimeUnit.SECONDS); Unit }
                    assertDenied { Tasks.await(m4PrivateQuery.startAfter(m4PrivateCursor).limit(20).get(Source.SERVER),
                        15, TimeUnit.SECONDS); Unit }
                    report(JSONObject().put("scenario", "m4-cursor-account-denial").put("passed", true))
                    assertDenied { Tasks.await(db.document(mediaPath).get(Source.SERVER), 15, TimeUnit.SECONDS); Unit }
                    assertDenied { Tasks.await(db.document(imagePath).get(Source.SERVER), 15, TimeUnit.SECONDS); Unit }
                    report(JSONObject().put("scenario", "m3-image-account-denial").put("passed", true))
                    assertDenied { Tasks.await(db.document(privatePath).update("published", false), 15, TimeUnit.SECONDS); Unit }
                    val afterPost = requireNotNull(request("GET", "/documents/$privatePath")?.optJSONObject("fields"))
                    val afterMedia = requireNotNull(request("GET", "/documents/$mediaPath")?.optJSONObject("fields"))
                    fun sameFields(a: JSONObject, b: JSONObject): Boolean =
                        a.length() == b.length() && a.keys().asSequence().all { k -> a.opt(k)?.toString() == b.opt(k)?.toString() }
                    check(sameFields(beforePost, afterPost) && sameFields(beforeMedia, afterMedia)) { "Negação alterou o estado persistido" }
                    report(JSONObject().put("scenario", "account-switch-denial").put("passed", true)
                        .put("postAndMediaUnchanged", true))
                } finally {
                    compose.runOnIdle { trial.value = null }
                    compose.waitForIdle()
                    prefs.edit().remove(secondWelcomeKey).commit()
                }
            } finally {
                compose.runOnIdle {
                    trial.value = null
                    if (attached) window.removeOnFrameMetricsAvailableListener(listener)
                }
                compose.waitForIdle()
                prefs.edit().remove(welcomeKey).commit()
            }
        } finally {
            thread.quitSafely()
            try {
                // Remoção pontual de documentos exclusivamente sintéticos; restaura a configuração local.
                cleanupFixtures()
            } finally {
                try {
                    commit(listOf(if (previous == null) deletion("app_config/community_feed")
                        else update("app_config/community_feed", previous)))
                } finally {
                    auth.signOut()
                    Tasks.await(db.terminate(), 15, TimeUnit.SECONDS)
                    app.delete()
                }
            }
        }
    }
}
