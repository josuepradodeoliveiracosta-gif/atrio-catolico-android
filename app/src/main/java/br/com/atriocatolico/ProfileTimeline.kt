package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

@Composable
internal fun ProfileTimeline(db: FirebaseFirestore, ownerUid: String, viewerUid: String) {
    val own = ownerUid == viewerUid
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Linha do tempo", style = MaterialTheme.typography.titleLarge)
        if (own) {
            ProfilePublicationComposer(db, ownerUid)
            ProfilePublications(db, ownerUid, viewerUid)
        } else {
            TimelineFriendship(db, ownerUid, viewerUid)
        }
    }
}

@Composable
private fun TimelineFriendship(db: FirebaseFirestore, ownerUid: String, viewerUid: String) {
    val outgoing = remember(db, ownerUid, viewerUid) {
        db.document("feed_friendships/$viewerUid/feed_friendship_edges/$ownerUid")
    }
    val incoming = remember(db, ownerUid, viewerUid) {
        db.document("feed_friendships/$ownerUid/feed_friendship_edges/$viewerUid")
    }
    var sent by remember(outgoing) { mutableStateOf<String?>(null) }
    var received by remember(incoming) { mutableStateOf<String?>(null) }
    var busy by remember(outgoing, incoming) { mutableStateOf(false) }
    var error by remember(outgoing, incoming) { mutableStateOf(false) }
    var attempt by remember(outgoing, incoming) { mutableStateOf(0) }

    DisposableEffect(outgoing, incoming, attempt) {
        sent = null
        received = null
        val sentListener = outgoing.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
            sent = if (failure == null && snapshot != null && !snapshot.metadata.isFromCache) {
                snapshot.getString("status").orEmpty()
            } else null
            if (failure != null) error = true
        }
        val receivedListener = incoming.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
            received = if (failure == null && snapshot != null && !snapshot.metadata.isFromCache) {
                snapshot.getString("status").orEmpty()
            } else null
            if (failure != null) error = true
        }
        onDispose {
            sentListener.remove()
            receivedListener.remove()
        }
    }

    val accepted = sent == "accepted" || received == "accepted"
    val communityTimeline = rememberCommunityTimelineEnabled(db, viewerUid)
    if (accepted) ProfilePublications(db, ownerUid, viewerUid)
    else if (communityTimeline) ProfilePublications(db, ownerUid, viewerUid, communityOnly = true)
    else Text("As publicações da linha do tempo são visíveis aos amigos.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (sent != null && received != null) {
        OutlinedButton(
            enabled = !busy,
            onClick = {
                busy = true
                error = false
                val task = when {
                    sent == "accepted" || sent == "pending" -> outgoing.delete()
                    received == "accepted" -> incoming.delete()
                    received == "pending" -> incoming.update("status", "accepted")
                    else -> outgoing.set(mapOf(
                        "status" to "pending", "createdAt" to FieldValue.serverTimestamp(),
                        "senderUid" to viewerUid, "recipientUid" to ownerUid,
                    ))
                }
                task.addOnCompleteListener {
                    busy = false
                    error = !it.isSuccessful
                }
            }
        ) {
            Text(when {
                accepted -> "Encerrar amizade"
                sent == "pending" -> "Cancelar convite"
                received == "pending" -> "Aceitar amizade"
                else -> "Adicionar amigo"
            })
        }
    }
    if (error) {
        Text("Não foi possível atualizar a amizade. Confira a conexão.",
            color = MaterialTheme.colorScheme.error)
        if (sent == null || received == null) {
            OutlinedButton(onClick = { error = false; attempt++ }) { Text("Tentar novamente") }
        }
    }
}

@Composable
internal fun ProfilePublications(
    db: FirebaseFirestore,
    ownerUid: String,
    viewerUid: String,
    destination: String = "timeline",
    communityOnly: Boolean = false,
) {
    var entries by remember(db, ownerUid, viewerUid, destination, communityOnly) { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var loading by remember(db, ownerUid, viewerUid, destination, communityOnly) { mutableStateOf(true) }
    var failed by remember(db, ownerUid, viewerUid, destination, communityOnly) { mutableStateOf(false) }
    var limit by rememberSaveable(ownerUid, viewerUid, destination, communityOnly) { mutableStateOf(10L) }
    var attempt by remember(db, ownerUid, viewerUid, destination, communityOnly) { mutableStateOf(0) }
    DisposableEffect(db, ownerUid, viewerUid, destination, communityOnly, limit, attempt) {
        loading = true
        failed = false
        val publications = db.collection("feed_posts")
            .whereEqualTo("published", true)
            .whereEqualTo("destination", destination)
            .whereEqualTo("authorUid", ownerUid)
        val allowed = if (communityOnly) publications.whereEqualTo("format", "post")
            .whereEqualTo("audience", "community") else publications
        val listener = allowed.orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                val confirmedSnapshot = snapshot?.takeUnless { it.metadata.isFromCache }
                entries = if (failure == null) confirmedSnapshot?.documents.orEmpty() else emptyList()
                loading = confirmedSnapshot == null && failure == null
                failed = failure != null
            }
        onDispose { listener.remove() }
    }
    var opened by rememberSaveable(ownerUid, viewerUid, destination, communityOnly) { mutableStateOf<String?>(null) }
    BackHandler(enabled = opened != null) { opened = null }
    if (opened != null) {
        TextButton(onClick = { opened = null }) { Text("Voltar às publicações") }
        val selected = feedDocument(db, "feed_posts", opened!!)
        if (selected != null && selected.getBoolean("published") == true) {
            FeedPublicationBody(selected, viewerUid)
            RestrictTimelineAudience(selected, viewerUid)
            FeedConversation(db, selected, viewerUid)
        } else Text("Publicação indisponível.")
        return
    }
    if (communityOnly) Text("Publicações para toda a comunidade", style = MaterialTheme.typography.labelMedium)
    for (entry in entries) {
        Card(onClick = { opened = entry.id }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (entry.getBoolean("hasImage") == true) {
                    FeedPublicationImage(entry, viewerUid)
                }
                if (entry.getString("format") == "question") {
                    Text("Pergunta", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
                entry.getString("title")?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.titleMedium)
                }
                entry.getString("body")?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    when {
        failed -> {
            Text("Não foi possível carregar as publicações.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { attempt++ }) { Text("Tentar novamente") }
        }
        loading -> Text("Carregando publicações…")
        entries.isEmpty() -> Text(
            if (destination == "timeline") "Ainda não há publicações na linha do tempo."
            else if (ownerUid == viewerUid) "Crie sua primeira publicação no canal."
            else "Este canal ainda não publicou."
        )
        entries.size.toLong() >= limit -> OutlinedButton(onClick = { limit += 10 }) {
            Text("Carregar mais publicações")
        }
    }
}

@Composable
internal fun FeedPublicationImage(entry: DocumentSnapshot, viewerUid: String) {
    var image by remember(entry.reference, viewerUid) {
        mutableStateOf<com.google.firebase.firestore.Blob?>(null)
    }
    DisposableEffect(entry.reference, viewerUid) {
        var active = true
        val listener = entry.reference.collection("media").document("image")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (active) image = if (error == null && snapshot != null && !snapshot.metadata.isFromCache)
                    snapshot.getBlob("bytes") else null
            }
        onDispose { active = false; listener.remove() }
    }
    FeedThumbnail(image)
}
