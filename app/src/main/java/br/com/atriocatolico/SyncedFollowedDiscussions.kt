package br.com.atriocatolico

import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Opção remota, desativada até o administrador publicar regras e habilitar
 * app_config/engagement.enabled. Em modo antigo usa somente lista local.
 */
internal data class SyncedFollowState(
    val ids: Set<String> = emptySet(),
    val loading: Boolean = false,
    val failed: Boolean = false
)

@Composable
internal fun rememberSyncedFollowedDiscussions(
    db: FirebaseFirestore, uid: String, enabled: Boolean
): SyncedFollowState {
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var session by remember(auth) { mutableStateOf(auth.currentUser, referentialEqualityPolicy()) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { session = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val actor = session?.takeIf { it.uid == uid && auth.currentUser === it }
    var state by remember(db, uid, enabled, actor) {
        mutableStateOf(SyncedFollowState(loading = enabled && actor != null, failed = enabled && actor == null))
    }
    DisposableEffect(db, uid, enabled, actor) {
        if (!enabled || actor == null) {
            state = SyncedFollowState(failed = enabled && actor == null)
            onDispose {}
        } else {
            var active = true
            val listener = db.collection("users").document(uid)
                .collection("followedPosts").limit(40)
                .addSnapshotListener(MetadataChanges.INCLUDE) { documents, failure ->
                    if (active && auth.currentUser === actor) {
                        state = when {
                            failure != null || documents == null || documents.metadata.isFromCache ->
                                SyncedFollowState(failed = true)
                            documents.metadata.hasPendingWrites() -> SyncedFollowState(loading = true)
                            else -> SyncedFollowState(ids = documents.documents.map { it.id }.toSet())
                        }
                    }
                }
            onDispose { active = false; listener.remove() }
        }
    }

    return state
}

internal object SyncedFollowedDiscussions {
    /**
     * A escrita depende de autenticação e das regras de segurança publicadas.
     * Um documento por discussão/UID; set e delete são idempotentes.
     */
    fun change(
        db: FirebaseFirestore, uid: String, postId: String, isFollowing: Boolean,
        done: (Boolean) -> Unit
    ) {
        val auth = FirebaseAuth.getInstance(db.app)
        val actor = auth.currentUser
        if (actor == null || actor.uid != uid || uid.isBlank() ||
            !Regex("^[a-zA-Z0-9_-]{1,128}$").matches(postId)) {
            done(false)
            return
        }
        val ref = db.collection("users").document(uid).collection("followedPosts").document(postId)
        val operation = if (isFollowing) ref.delete()
        else ref.set(mapOf("createdAt" to FieldValue.serverTimestamp()))
        operation.addOnCompleteListener { task -> if (auth.currentUser === actor) done(task.isSuccessful) }
    }
}
