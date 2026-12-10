package br.com.atriocatolico

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

internal fun authorizedRemoteTimeline(db: FirebaseFirestore): Boolean =
    BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.ATRIO_QA_GERAL_CELULAR_FUNCIONAL &&
        BuildConfig.ATRIO_QA_TIMELINE_ORIGIN == "https://atrio-timeline-qa.atrio-catolico.workers.dev" &&
        db.app.options.projectId == "atrio-catolico-qa-general" &&
        db.app.options.applicationId == BuildConfig.ATRIO_QA_GERAL_APP_ID &&
        db.firestoreSettings.host == "firestore.googleapis.com" && db.firestoreSettings.isSslEnabled

@Composable
internal fun rememberCommunityTimelineEnabled(db: FirebaseFirestore, uid: String): Boolean {
    val remote = authorizedRemoteTimeline(db)
    val synthetic = BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
        db.app.options.projectId == "demo-atrio-v11" && db.firestoreSettings.host == "127.0.0.1:8089"
    if (!remote && !synthetic) return false
    var active by remember(db, uid) { mutableStateOf(false) }
    DisposableEffect(db, uid) {
        var listening = true
        val sub = db.document("app_config/community_feed")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (listening) active = error == null && snap != null && !snap.metadata.isFromCache &&
                    !snap.metadata.hasPendingWrites() && snap.getBoolean("communityTimelineEnabled") == true &&
                    (!remote || ((snap.get("communityTimelinePilotMembers") as? List<*>)?.contains(uid) == true &&
                        (snap.getTimestamp("communityTimelinePilotUntil")?.seconds ?: 0L) >
                            System.currentTimeMillis() / 1000L))
            }
        onDispose { listening = false; sub.remove() }
    }
    return active
}

@Composable
internal fun RestrictTimelineAudience(post: DocumentSnapshot, uid: String) {
    if (post.getString("destination") != "timeline" || post.getString("audience") != "community" ||
        post.getString("authorUid") != uid || post.metadata.isFromCache || post.metadata.hasPendingWrites()
    ) return
    var busy by remember(post.reference, uid) { mutableStateOf(false) }
    var error by remember(post.reference, uid) { mutableStateOf(false) }
    OutlinedButton(enabled = !busy, onClick = {
        busy = true
        error = false
        post.reference.update("audience", FieldValue.delete()).addOnCompleteListener {
            busy = false
            error = !it.isSuccessful
        }
    }) { Text("Restringir a só amigos") }
    if (error) Text("Não foi possível mudar o público. Confira a conexão e tente novamente.")
}
