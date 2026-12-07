package br.com.atriocatolico

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions

internal data class FeedPostFlags(val liked: Boolean = false, val saved: Boolean = false)
internal enum class FeedPostAction(val field: String) { Like("liked"), Save("saved") }

/** Marcadores privados do feed_posts. Não reutiliza os IDs do fórum antigo. */
internal class FeedPostActions(
    private val db: FirebaseFirestore,
    private val uid: String,
) {
    private val items = db.collection("feed_post_actions").document(uid).collection("items")
    private var ready by mutableStateOf(emptySet<String>())
    private var known by mutableStateOf(emptyMap<String, FeedPostFlags>())
    private var pending by mutableStateOf(emptySet<String>())
    var feedback by mutableStateOf<String?>(null)
        private set

    fun flags(id: String): FeedPostFlags? = if (id in ready) known[id] ?: FeedPostFlags() else null
    fun busy(id: String): Boolean = id in pending

    fun listen(ids: Set<String>): () -> Unit {
        ready = emptySet()
        known = known.filterKeys { it in ids }
        var active = true
        val listeners = ids.sorted().chunked(30).map { group ->
            val keys = group.toSet()
            items.whereIn(FieldPath.documentId(), group)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (!active) return@addSnapshotListener
                    if (error != null) {
                        ready = ready - keys
                        known = known - keys
                        feedback = "Não foi possível carregar curtidas e salvos."
                    } else if (snapshot != null && !snapshot.metadata.isFromCache &&
                        !snapshot.metadata.hasPendingWrites()
                    ) {
                        known = (known - keys) + snapshot.documents.associate {
                            it.id to FeedPostFlags(it.getBoolean("liked") == true, it.getBoolean("saved") == true)
                        }
                        ready = ready + keys
                    }
                }
        }
        return {
            active = false
            listeners.forEach { it.remove() }
        }
    }

    fun toggle(id: String, action: FeedPostAction) {
        val flags = flags(id) ?: return
        if (busy(id)) return
        val next = when (action) {
            FeedPostAction.Like -> !flags.liked
            FeedPostAction.Save -> !flags.saved
        }
        pending = pending + id
        feedback = null
        items.document(id).set(mapOf(action.field to next, "updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge()).addOnSuccessListener {
                // A confirmação do servidor evita contagem/estado especulativos.
                val current = known[id] ?: flags
                known = known + (id to when (action) {
                    FeedPostAction.Like -> current.copy(liked = next)
                    FeedPostAction.Save -> current.copy(saved = next)
                })
                pending = pending - id
            }.addOnFailureListener {
                pending = pending - id
                feedback = "Não foi possível atualizar a publicação. Tente novamente."
            }
    }
}

@Composable
internal fun rememberFeedPostActions(db: FirebaseFirestore, uid: String, ids: Set<String>): FeedPostActions {
    val actions = remember(db, uid) { FeedPostActions(db, uid) }
    DisposableEffect(actions, ids) {
        val remove = actions.listen(ids)
        onDispose { remove() }
    }
    return actions
}
