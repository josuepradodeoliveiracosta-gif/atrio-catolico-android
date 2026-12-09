package br.com.atriocatolico

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

@Composable
internal fun rememberFeedLikeCountsReady(db: FirebaseFirestore, uid: String): Boolean {
    var ready by remember(db, uid) { mutableStateOf(false) }
    DisposableEffect(db, uid) {
        val listener = db.document("app_config/community_feed")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                ready = error == null && snapshot != null && !snapshot.metadata.isFromCache &&
                    !snapshot.metadata.hasPendingWrites() && snapshot.getBoolean("likeCountsReady") == true
            }
        onDispose { listener.remove() }
    }
    return ready
}

@Composable
internal fun rememberFeedLikeCount(db: FirebaseFirestore, uid: String, postId: String, ready: Boolean): Long? {
    var count by remember(db, uid, postId, ready) { mutableStateOf<Long?>(null) }
    if (ready) DisposableEffect(db, uid, postId) {
        val listener = db.document("feed_posts/$postId/metrics/engagement")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) count = null
                else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    count = if (!snapshot.exists()) 0L else snapshot.getLong("likeCount")?.takeIf { it >= 0 }
                }
            }
        onDispose { listener.remove() }
    }
    return count
}


// Não aceitar o modo Spark por configuração remota em variantes que não são QA Geral.
@Composable
internal fun rememberFeedSparkLikeMode(db: FirebaseFirestore, uid: String): String {
    val qaProject = BuildConfig.ATRIO_QA_GERAL_CELULAR_FUNCTIONAL &&
        db.app.options.projectId == "atrio-catolico-qa-general"
    val localPreview = BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
        db.app.options.projectId == "demo-atrio-v11" && db.firestoreSettings.host == "127.0.0.1:8089"
    if (!qaProject && !localPreview) return "off"
    var mode by remember(db, uid) { mutableStateOf("freeze") }
    DisposableEffect(db, uid) {
        val listener = db.document("app_config/community_feed")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                mode = if (error != null || snapshot == null || snapshot.metadata.isFromCache ||
                    snapshot.metadata.hasPendingWrites()) "freeze"
                else when (snapshot.get("sparkLikeWrites")) {
                    null, "off" -> "off"
                    "atomic" -> if (snapshot.getBoolean("likeCountsReady") == true) "atomic" else "freeze"
                    else -> "freeze"
                }
            }
        onDispose { listener.remove() }
    }
    return mode
}
