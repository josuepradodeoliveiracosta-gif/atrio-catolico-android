package br.com.atriocatolico

import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

internal data class ProfileBlockedMembersState(
    val ids: Set<String> = emptySet(),
    val confirmed: Boolean = false
)

/**
 * Somente a sessão proprietária pode observar os bloqueios.
 * Cache pode conservar bloqueios conhecidos, mas nunca confirmar desbloqueio.
 */
@Composable
internal fun rememberProfileBlockedMembersState(
    db: FirebaseFirestore, viewerUid: String
): ProfileBlockedMembersState {
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var session by remember(auth) { mutableStateOf(auth.currentUser, referentialEqualityPolicy()) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { session = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val actor = session?.takeIf { it.uid == viewerUid && auth.currentUser === it }
    var state by remember(db, viewerUid, actor) { mutableStateOf(ProfileBlockedMembersState()) }
    DisposableEffect(db, viewerUid, actor) {
        var active = true
        val listener = if (actor == null) null else db.collection("users").document(viewerUid)
            .collection("blockedMembers")
            .addSnapshotListener(MetadataChanges.INCLUDE) { data, failure ->
                if (!active || auth.currentUser !== actor) return@addSnapshotListener
                val ids = data?.documents.orEmpty().map { it.id }.toSet()
                state = if (failure == null && data != null &&
                    !data.metadata.isFromCache && !data.metadata.hasPendingWrites()) {
                    ProfileBlockedMembersState(ids, confirmed = true)
                } else {
                    ProfileBlockedMembersState(state.ids + ids)
                }
            }
        onDispose { active = false; listener?.remove() }
    }
    return state
}

@Composable
internal fun rememberBlockedMembers(db: FirebaseFirestore, viewerUid: String): Set<String> =
    rememberProfileBlockedMembersState(db, viewerUid).ids
