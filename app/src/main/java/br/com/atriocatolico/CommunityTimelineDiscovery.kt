package br.com.atriocatolico

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import kotlin.coroutines.resume

private val TimelineId = Regex("[A-Za-z0-9_-]{1,128}")
private val TimelineCursor = Regex("[A-Za-z0-9_-]{40,700}")
private data class Discovery(val ids: List<String> = emptyList(), val loading: Boolean = true, val failed: Boolean = false)
private data class DiscoveryPage(val ids: List<String>, val cursor: String?)

private fun discoveryRequest(token: String, cursor: String?): DiscoveryPage {
    require(cursor == null || TimelineCursor.matches(cursor))
    val request = URL("http://127.0.0.1:8098/v1/feed/community-timeline" +
        (cursor?.let { "?cursor=$it" } ?: "")).openConnection(Proxy.NO_PROXY) as HttpURLConnection
    try {
        request.instanceFollowRedirects = false
        request.useCaches = false
        request.connectTimeout = 4_000
        request.readTimeout = 5_000
        request.setRequestProperty("Authorization", "Bearer $token")
        request.setRequestProperty("Cache-Control", "no-store")
        check(request.responseCode == 200)
        val body = request.inputStream.bufferedReader(Charsets.UTF_8).use { input ->
            val buffer = CharArray(1024)
            buildString {
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    check(length + n <= 4096)
                    append(buffer, 0, n)
                }
            }
        }
        val payload = JSONObject(body)
        val list = payload.getJSONArray("ids")
        check(list.length() <= 20)
        val ids = (0 until list.length()).map { list.getString(it).also { id -> check(TimelineId.matches(id)) } }
        val next = payload.get("cursor")
        check(next == JSONObject.NULL || (next is String && TimelineCursor.matches(next) && next != cursor))
        return DiscoveryPage(ids.distinct(), next as? String)
    } finally {
        request.disconnect()
    }
}

private suspend fun FirebaseAuth.timelineToken(uid: String): String? = suspendCancellableCoroutine { continuation ->
    val member = currentUser?.takeIf { it.uid == uid }
    if (member == null) {
        continuation.resume(null)
    } else {
        member.getIdToken(false).addOnCompleteListener { token ->
            if (continuation.isActive) continuation.resume(
                if (token.isSuccessful && currentUser?.uid == uid) token.result?.token else null,
            )
        }
    }
}

@Composable
internal fun observeCommunityTimeline(
    db: FirebaseFirestore,
    uid: String,
    blocked: Set<String>,
    visibleCount: Int,
    retry: Int,
): FeedPage<DocumentSnapshot> {
    // Somente o APK de navegação sintético pode enviar um token a este
    // endereço; o leitor remoto depende da revisão/ativação do serviço.
    if (!BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW || db.app.options.projectId != "demo-atrio-v11" ||
        db.firestoreSettings.host != "127.0.0.1:8089"
    ) return FeedPage(loading = false)

    val discovery by produceState(Discovery(), db, uid, listOf(blocked.toSet(), visibleCount, retry)) {
        value = Discovery()
        val auth = FirebaseAuth.getInstance(db.app)
        try {
            val token = checkNotNull(auth.timelineToken(uid))
            val result = withContext(Dispatchers.IO) {
                val ids = linkedSetOf<String>()
                var cursor: String? = null
                repeat((visibleCount.coerceIn(20, 100) + 19) / 20 + 1) {
                    check(auth.currentUser?.uid == uid)
                    val page = discoveryRequest(token, cursor)
                    ids += page.ids
                    cursor = page.cursor
                    if (cursor == null || ids.size > visibleCount) return@withContext ids.toList()
                }
                ids.toList()
            }
            if (auth.currentUser?.uid == uid) value = Discovery(result, loading = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            value = Discovery(loading = false, failed = true)
        }
    }

    val documents = discovery.ids.mapNotNull { postId ->
        key(db, uid, postId) { liveTimelinePost(db, uid, postId) }
    }
    return FeedPage(documents, loading = discovery.loading, failed = discovery.failed)
}

@Composable
private fun liveTimelinePost(db: FirebaseFirestore, uid: String, id: String): DocumentSnapshot? {
    var post by remember(db, uid, id) { mutableStateOf<DocumentSnapshot?>(null) }
    DisposableEffect(db, uid, id) {
        var listening = true
        val sub = db.document("feed_posts/$id").addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
            if (listening) post = snapshot?.takeIf {
                failure == null && !it.metadata.isFromCache && !it.metadata.hasPendingWrites() &&
                    it.getString("audience") == "community" && it.getBoolean("published") == true &&
                    it.getString("destination") == "timeline" && it.getString("format") == "post"
            }
        }
        onDispose { listening = false; sub.remove() }
    }
    return post
}
