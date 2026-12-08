package br.com.atriocatolico

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

@Composable
private fun confirmedPrayerDocument(ref: DocumentReference): Boolean? {
    var exists by remember(ref) { mutableStateOf<Boolean?>(null) }
    DisposableEffect(ref) {
        val listener = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
            exists = snap?.takeIf { error == null && !it.metadata.isFromCache && !it.metadata.hasPendingWrites() }?.exists()
        }
        onDispose { listener.remove() }
    }
    return exists
}

@Composable
internal fun FeedPrayerAction(db: FirebaseFirestore, uid: String, postId: String, authorUid: String) {
    val owner = authorUid == uid
    val request = remember(db, postId) { db.document("feed_posts/$postId/prayer_request/current") }
    val open = confirmedPrayerDocument(request) ?: return
    if (!owner && !open) return
    val prayer = remember(db, postId, uid) { db.document("feed_posts/$postId/prayers/$uid") }
    val prayed = if (!owner) confirmedPrayerDocument(prayer) else false
    var busy by remember(db, uid, postId) { mutableStateOf(false) }
    var failed by remember(db, uid, postId) { mutableStateOf(false) }
    val label = when {
        owner -> if (open) "Encerrar pedido de oração" else "Pedir oração nesta publicação"
        prayed == true -> "Oração registrada"
        else -> "Rezei por você"
    }
    TextButton(modifier = Modifier.testTag("atrio-feed-prayer"), enabled = !busy && prayed == false, onClick = {
        if (!busy) {
            busy = true
            failed = false
            val fields = mapOf("createdAt" to FieldValue.serverTimestamp())
            val operation = if (owner) {
                if (open) request.delete() else request.set(fields)
            } else prayer.set(fields)
            operation.addOnCompleteListener {
                busy = false
                failed = !it.isSuccessful
            }
        }
    }) { Text(label) }
    if (failed) Text("Não foi possível registrar. Tente novamente.", color = MaterialTheme.colorScheme.error)
}
