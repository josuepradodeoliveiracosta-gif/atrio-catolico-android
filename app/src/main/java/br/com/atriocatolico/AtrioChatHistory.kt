package br.com.atriocatolico

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source

internal const val AtrioChatPageSize = 40

internal fun atrioChatServerText(doc: DocumentSnapshot): String? {
    val original = doc.getString("text") ?: return null
    if (doc.getBoolean("deletedForAll") == true) return "[Mensagem removida]"
    return doc.getString("editedText") ?: original
}

/**
 * Intervals are contiguous in server order. The recent interval ends at its initial
 * cutoff, so arrivals cannot push that cutoff out while an older page is in flight.
 * Historical intervals stay live, including deletion markers and edits. Only active
 * screen state is retained; reopening fetches again using the session's reading depth.
 */
internal class AtrioChatHistory(
    messages: Query,
    restorePages: Int,
    private val canRead: () -> Boolean,
    private val onDepth: (Int) -> Unit,
    private val onDenied: () -> Unit,
    private val restoreAnchorId: String? = null,
    private val readPage: (Query) -> Task<QuerySnapshot> = { it.get(Source.SERVER) },
) {
    private val ordered = messages.orderBy("createdAt", Query.Direction.DESCENDING)
        .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
    private class Segment(var rows: List<DocumentSnapshot>? = null,
        var registration: ListenerRegistration? = null)
    private val segments = mutableListOf<Segment>()
    private var desiredPages = restorePages.coerceAtLeast(1)
    private var boundary: DocumentSnapshot? = null
    private var generation = 0
    private var active = false
    private var fatal = false
    private var pending: Segment? = null
    private var slidingRecent = false

    var documents by mutableStateOf<List<DocumentSnapshot>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var hasOlder by mutableStateOf(false)
        private set
    var restoring by mutableStateOf(desiredPages > 1 || restoreAnchorId != null)
        private set
    var error by mutableStateOf(false)
        private set

    fun start() {
        stop()
        if (!canRead()) return
        active = true
        fatal = false
        error = false
        restoring = desiredPages > 1 || restoreAnchorId != null
        load()
    }

    fun stop() {
        active = false
        generation++
        pending?.registration?.remove()
        pending = null
        segments.forEach { it.registration?.remove() }
        segments.clear()
        boundary = null
        slidingRecent = false
        documents = emptyList()
        loading = false
        hasOlder = false
    }

    fun loadOlderOrRetry() {
        if (!active || !canRead() || loading) return
        if (fatal || segments.isEmpty()) {
            start()
        } else if (hasOlder) {
            desiredPages = maxOf(desiredPages, segments.size + 1)
            if (slidingRecent) freezeRecent() else load()
        }
    }

    private fun current(token: Int): Boolean = active && token == generation && canRead()

    private fun failure(exception: Exception?, terminal: Boolean) {
        if ((exception as? FirebaseFirestoreException)?.code ==
            FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            (exception as? FirebaseFirestoreException)?.code ==
            FirebaseFirestoreException.Code.UNAUTHENTICATED
        ) {
            stop()
            onDenied()
            return
        }
        if (terminal) {
            stop()
            active = true
            fatal = true
        }
        error = true
        loading = false
        // Keep the old viewport anchor during a failed automatic restoration.
        // Exposing a partial recent window here would replace it with the newest row.
    }

    private fun publish() {
        documents = if (segments.all { it.rows != null }) {
            segments.flatMap { it.rows.orEmpty() }.distinctBy { it.id }.asReversed()
        } else emptyList()
    }

    private fun freezeRecent() {
        val cutoff = boundary ?: return
        val token = generation
        val previous = segments.single()
        val fixed = Segment()
        loading = true
        error = false
        pending = fixed
        var installed = false
        fixed.registration = ordered.endAt(cutoff).addSnapshotListener(MetadataChanges.INCLUDE) { result, problem ->
            if (!current(token)) return@addSnapshotListener
            if (problem != null) {
                if (!installed) {
                    fixed.registration?.remove()
                    pending = null
                }
                failure(problem, terminal = installed)
                return@addSnapshotListener
            }
            if (result == null || result.metadata.isFromCache || result.metadata.hasPendingWrites()) {
                if (installed) {
                    fixed.rows = null
                    publish()
                }
                return@addSnapshotListener
            }
            fixed.rows = result.documents
            if (!installed) {
                installed = true
                previous.registration?.remove()
                segments[0] = fixed
                pending = null
                slidingRecent = false
                boundary = cutoff
                loading = false
                publish()
                load()
            } else publish()
        }
    }

    private fun load() {
        val token = generation
        if (!current(token) || loading) return
        loading = true
        error = false
        val start = boundary
        val query = if (start == null) ordered else ordered.startAfter(start)
        readPage(query.limit((AtrioChatPageSize + 1).toLong())).addOnCompleteListener { task ->
            if (!current(token)) return@addOnCompleteListener
            if (!task.isSuccessful) {
                failure(task.exception, terminal = false)
                return@addOnCompleteListener
            }
            val snapshot = task.result
            if (snapshot.metadata.isFromCache || snapshot.metadata.hasPendingWrites()) {
                failure(null, terminal = false)
                return@addOnCompleteListener
            }
            val raw = snapshot.documents
            val end = raw.take(AtrioChatPageSize).lastOrNull()
            val more = raw.size > AtrioChatPageSize
            // Do not show one-shot rows before the range listener confirms fresh state.
            if (end == null && start != null) {
                hasOlder = false
                loading = false
                restoring = false
                onDepth(segments.size)
                return@addOnCompleteListener
            }
            // A saved anchor requires a fixed first range even if this first read finds it.
            // New arrivals between this read and the listener may push it outside a moving window.
            val sliding = start == null && desiredPages == 1 && restoreAnchorId == null
            val interval = when {
                sliding -> query.limit((AtrioChatPageSize + 1).toLong())
                end == null -> query
                else -> query.endAt(end)
            }
            val segment = Segment()
            var installed = false
            pending = segment
            segment.registration = interval.addSnapshotListener(MetadataChanges.INCLUDE) { fresh, problem ->
                if (!current(token) || (installed && segment !in segments)) return@addSnapshotListener
                if (problem != null) {
                    segment.registration?.remove()
                    failure(problem, terminal = true)
                    return@addSnapshotListener
                }
                if (fresh == null || fresh.metadata.isFromCache || fresh.metadata.hasPendingWrites()) {
                    segment.rows = null
                    if (installed) publish()
                    return@addSnapshotListener
                }
                segment.rows = if (sliding) fresh.documents.take(AtrioChatPageSize) else fresh.documents
                if (sliding) {
                    boundary = segment.rows?.lastOrNull()
                    hasOlder = fresh.size() > AtrioChatPageSize
                }
                if (!installed) {
                    installed = true
                    pending = null
                    segments.add(segment)
                    slidingRecent = sliding
                    if (!sliding) {
                        boundary = end
                        hasOlder = more
                    }
                    loading = false
                    val anchorFound = restoreAnchorId == null ||
                        segments.any { it.rows.orEmpty().any { row -> row.id == restoreAnchorId } }
                    if (!hasOlder || (segments.size >= desiredPages && anchorFound)) {
                        restoring = false
                        onDepth(segments.size)
                    }
                    publish()
                    if (restoring) load()
                } else publish()
            }
        }
    }
}
