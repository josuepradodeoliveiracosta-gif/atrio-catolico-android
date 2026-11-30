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
import androidx.compose.runtime.key
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

/** A sessão é vinculada à instância Firebase e à identidade atual, não só ao UID apresentado. */
@Composable
internal fun rememberProfileFeedActor(db: FirebaseFirestore, viewerUid: String): FirebaseUser? {
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var session by remember(auth) { mutableStateOf(auth.currentUser, referentialEqualityPolicy()) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { session = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    return session?.takeIf { it.uid == viewerUid && auth.currentUser === it }
}

@Composable
internal fun ProfileTimeline(db: FirebaseFirestore, ownerUid: String, viewerUid: String) {
    val actor = rememberProfileFeedActor(db, viewerUid) ?: return
    key(db, actor, ownerUid) { ProfileTimelineContent(db, ownerUid, viewerUid, actor) }
}

@Composable
private fun ProfileTimelineContent(db: FirebaseFirestore, ownerUid: String, viewerUid: String, actor: FirebaseUser) {
    val own = ownerUid == viewerUid
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Linha do tempo", style = MaterialTheme.typography.titleLarge)
        if (own) {
            ProfilePublicationComposer(db, ownerUid)
            ProfilePublications(db, ownerUid, viewerUid)
        } else {
            TimelineFriendship(db, ownerUid, viewerUid, actor)
        }
    }
}

@Composable
private fun TimelineFriendship(db: FirebaseFirestore, ownerUid: String, viewerUid: String, actor: FirebaseUser) {
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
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

    DisposableEffect(outgoing, incoming, actor, attempt) {
        var active = true
        sent = null
        received = null
        val sentListener = outgoing.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
            if (!active || auth.currentUser !== actor) return@addSnapshotListener
            sent = if (failure == null && snapshot != null && !snapshot.metadata.isFromCache &&
                !snapshot.metadata.hasPendingWrites()) {
                snapshot.getString("status").orEmpty()
            } else null
            if (failure != null) error = true
        }
        val receivedListener = incoming.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
            if (!active || auth.currentUser !== actor) return@addSnapshotListener
            received = if (failure == null && snapshot != null && !snapshot.metadata.isFromCache &&
                !snapshot.metadata.hasPendingWrites()) {
                snapshot.getString("status").orEmpty()
            } else null
            if (failure != null) error = true
        }
        onDispose {
            active = false
            sentListener.remove()
            receivedListener.remove()
        }
    }

    val accepted = sent != null && received != null &&
        (sent == "accepted" || received == "accepted")
    if (accepted) ProfilePublications(db, ownerUid, viewerUid)
    else Text("As publicações da linha do tempo são visíveis aos amigos.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (sent != null && received != null) {
        OutlinedButton(
            enabled = !busy,
            onClick = {
                if (auth.currentUser !== actor || busy || sent == null || received == null) return@OutlinedButton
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
                    if (auth.currentUser !== actor) return@addOnCompleteListener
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
) {
    val actor = rememberProfileFeedActor(db, viewerUid) ?: return
    key(db, actor, ownerUid, destination) {
        ProfilePublicationsContent(db, ownerUid, viewerUid, destination, actor)
    }
}

@Composable
private fun ProfilePublicationsContent(
    db: FirebaseFirestore, ownerUid: String, viewerUid: String, destination: String, actor: FirebaseUser
) {
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var entries by remember(db, ownerUid, viewerUid, destination) { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var loading by remember(db, ownerUid, viewerUid, destination) { mutableStateOf(true) }
    var failed by remember(db, ownerUid, viewerUid, destination) { mutableStateOf(false) }
    var limit by rememberSaveable(ownerUid, viewerUid, destination) { mutableStateOf(10L) }
    var attempt by remember(db, ownerUid, viewerUid, destination) { mutableStateOf(0) }
    var opened by remember(db, actor, ownerUid, destination) { mutableStateOf<String?>(null) }
    DisposableEffect(db, ownerUid, actor, destination, limit, attempt) {
        var active = true
        loading = true
        failed = false
        val listener = db.collection("feed_posts")
            .whereEqualTo("published", true)
            .whereEqualTo("destination", destination)
            .whereEqualTo("authorUid", ownerUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                if (!active || auth.currentUser !== actor) return@addSnapshotListener
                val confirmedSnapshot = snapshot?.takeIf { failure == null &&
                    !it.metadata.isFromCache && !it.metadata.hasPendingWrites() }
                entries = confirmedSnapshot?.documents.orEmpty().filter {
                    it.getString("authorUid") == ownerUid &&
                        it.getString("destination") == destination && it.getBoolean("published") == true
                }
                if (opened != null && entries.none { it.id == opened }) opened = null
                loading = confirmedSnapshot == null && failure == null
                failed = failure != null
            }
        onDispose { active = false; listener.remove() }
    }
    BackHandler(enabled = opened != null) { opened = null }
    if (opened != null) {
        TextButton(onClick = { opened = null }) { Text("Voltar às publicações") }
        // O detalhe nunca contorna a consulta autorizada e confirmada da lista.
        val selected = entries.firstOrNull { it.id == opened }
        if (selected != null && auth.currentUser === actor) {
            FeedPublicationBody(selected, viewerUid)
            FeedConversation(db, selected, viewerUid)
        } else Text("Publicação indisponível.")
        return
    }
    for (entry in entries) {
        // A inserção/reordenação de posts não reinicia a composição das demais imagens.
        key(entry.id) {
            Card(onClick = {
                if (auth.currentUser === actor && entries.any { it.id == entry.id }) opened = entry.id
            }, modifier = Modifier.fillMaxWidth().testTag("atrio-profile-feed-post-${entry.id}")) {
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
    val db = entry.reference.firestore
    val actor = rememberProfileFeedActor(db, viewerUid) ?: return
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var image by remember(entry.reference, actor) {
        mutableStateOf<com.google.firebase.firestore.Blob?>(null)
    }
    DisposableEffect(entry.reference, actor) {
        var active = true
        val listener = entry.reference.collection("media").document("image")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (active && auth.currentUser === actor) image =
                    if (error == null && snapshot != null && !snapshot.metadata.isFromCache &&
                        !snapshot.metadata.hasPendingWrites()) snapshot.getBlob("bytes") else null
            }
        onDispose { active = false; listener.remove() }
    }
    FeedThumbnail(image)
}
