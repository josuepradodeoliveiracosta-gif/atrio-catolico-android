package br.com.atriocatolico

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import java.text.DateFormat
import kotlinx.coroutines.launch

@Composable
internal fun FeedConversation(
    db: FirebaseFirestore,
    post: DocumentSnapshot,
    uid: String,
    questionMode: Boolean = false,
    editorialHeader: (@Composable () -> Unit)? = null,
    editorialBack: (@Composable () -> Unit)? = null,
) {
    val confirmSend = rememberFeedSendConfirmation()
    val comments = remember(post.reference) { post.reference.collection("comments") }
    var entries by remember(comments, uid) { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var limit by rememberSaveable(post.id, uid) { mutableStateOf(30L) }
    var retry by remember(comments, uid) { mutableStateOf(0) }
    var failed by remember(comments, uid) { mutableStateOf(false) }
    var confirmed by remember(comments, uid) { mutableStateOf(false) }
    val editorial = editorialHeader != null
    var body by rememberSaveable(post.id, uid) { mutableStateOf("") }
    var parentId by rememberSaveable(post.id, uid) { mutableStateOf<String?>(null) }
    var busy by remember(comments, uid) { mutableStateOf(false) }
    var feedback by remember(comments, uid) { mutableStateOf("") }

    DisposableEffect(comments, uid, retry, limit) {
        val listener = comments.orderBy("createdAt", Query.Direction.ASCENDING).limit(limit)
            .addSnapshotListener(MetadataChanges.INCLUDE) { result, error ->
                val server = result?.takeUnless {
                    it.metadata.isFromCache || (editorial && it.metadata.hasPendingWrites())
                }
                // Não confundir evento de cache com conversa vazia. Em recarga ou
                // paginação, mantenha a última página confirmada até a próxima chegar.
                if (!editorial || server != null || error != null) entries = server?.documents.orEmpty()
                confirmed = error == null && (confirmed || server != null)
                failed = error != null
            }
        onDispose { listener.remove() }
    }
    val parent = entries.firstOrNull { it.id == parentId }
    val children = remember(entries) { entries.groupBy { it.getString("parentId").orEmpty() } }
    val canSend = !busy && body.isNotBlank() && (parentId == null ||
        (parent != null && (!editorial || parent.getBoolean("removed") != true)))
    val submit: () -> Unit = {
        confirmSend(body) {
            busy = true
            feedback = ""
            val ref = comments.document()
            val batch = db.batch().set(ref, mapOf(
                "authorUid" to uid, "parentId" to parent?.id.orEmpty(),
                "body" to body.trim(), "createdAt" to FieldValue.serverTimestamp(),
            ))
            val recipients = mutableMapOf<String, String>()
            post.getString("authorUid")?.takeUnless { it == uid }?.let { recipients[it] = "comment" }
            parent?.getString("authorUid")?.takeUnless { it == uid }?.let { recipients[it] = "reply" }
            for ((recipient, kind) in recipients) {
                batch.set(db.document("feed_notices/$recipient/items/${ref.id}"), mapOf(
                    "postId" to post.id, "kind" to kind, "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                ))
            }
            batch.commit().addOnCompleteListener {
                busy = false
                if (it.isSuccessful) {
                    body = ""
                    parentId = null
                } else feedback = "Não foi possível enviar. Seu texto foi preservado."
            }
        }
    }
    if (editorialHeader != null) {
        val roots = children[""].orEmpty()
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
        val showCompact by remember(listState) {
            androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex > 0 }
        }
        val parentName = if (parent != null) feedAuthorName(db, parent.getString("authorUid").orEmpty()) else ""
        Column(Modifier.fillMaxSize().testTag("atrio-feed-conversation")) {
            editorialBack?.invoke()
            if (showCompact) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(post.getString("title").orEmpty().ifBlank { "Publicação" },
                            Modifier.weight(1f), maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { scrollScope.launch { listState.scrollToItem(0) } }) {
                            Text("Ver post")
                        }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("atrio-feed-conversation-list"),
                state = listState, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item("publication") { editorialHeader() }
                item("conversation-heading") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Conversa", Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall)
                            if (confirmed && !failed && entries.isNotEmpty()) {
                                val count = if (entries.size.toLong() < limit) "${entries.size} ao todo"
                                    else "${entries.size} carregados"
                                Text(count, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        HorizontalDivider()
                    }
                }
                if (failed || !confirmed || entries.isEmpty()) {
                    item("conversation-status") {
                        FeedEditorialConversationStatus(confirmed, failed) { retry++; failed = false }
                    }
                }
                items(roots, key = { "comment-${it.id}" }) { root ->
                    var expanded by rememberSaveable(post.id, uid, root.id) { mutableStateOf(false) }
                    val replies = children[root.id].orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FeedCommentRow(db, uid, post, root, onReply = { parentId = root.id }, editorial = true)
                        if (replies.isNotEmpty()) {
                            Column(Modifier.padding(start = 20.dp)) {
                                TextButton(onClick = { expanded = !expanded },
                                    modifier = Modifier.testTag("atrio-feed-thread-${root.id}")) {
                                    Text(if (expanded) "Ocultar respostas"
                                        else if (replies.size == 1) "Ver 1 resposta" else "Ver ${replies.size} respostas")
                                }
                                if (expanded) Surface(
                                    Modifier.fillMaxWidth().padding(start = 8.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (reply in replies) key(reply.id) {
                                            FeedCommentRow(db, uid, post, reply, editorial = true)
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
                if (entries.size.toLong() >= limit) {
                    item("conversation-more") {
                        TextButton(onClick = { limit += 30 }) { Text("Carregar mais comentários") }
                    }
                }
            }
            FeedEditorialComposer(body, { body = it.take(2000) }, busy, canSend,
                replying = parentId != null, parentName = parentName,
                parentUnavailable = parentId != null && (parent == null || parent.getBoolean("removed") == true),
                onCancel = { parentId = null }, onSend = submit, feedback = feedback)
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (questionMode) "Respostas" else "Conversa", style = MaterialTheme.typography.titleLarge)
            FeedReportButton(db, uid, post, "post")
            if (failed) {
                Text("Não foi possível carregar a conversa.", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { retry++ }) { Text("Tentar novamente") }
            }
            for (root in children[""].orEmpty()) {
                FeedCommentRow(db, uid, post, root, onReply = { parentId = root.id })
                for (reply in children[root.id].orEmpty()) {
                    Column(Modifier.padding(start = 16.dp)) { FeedCommentRow(db, uid, post, reply) }
                }
            }
            if (entries.size.toLong() >= limit) TextButton(onClick = { limit += 30 }) {
                Text("Carregar mais comentários")
            }
            if (parent != null) {
                Text("Respondendo a um comentário", color = MaterialTheme.colorScheme.primary)
                TextButton(enabled = !busy, onClick = { parentId = null }) { Text("Cancelar resposta") }
            }
            OutlinedTextField(body, { body = it.take(2000) }, enabled = !busy,
                label = { Text(if (parent == null && !questionMode) "Escreva um comentário" else "Escreva uma resposta") },
                modifier = Modifier.fillMaxWidth().testTag("atrio-feed-answer-body"))
            Button(modifier = Modifier.testTag("atrio-feed-answer-submit"),
                enabled = canSend, onClick = submit) {
                Text(if (parent == null && !questionMode) "Comentar" else "Responder")
            }
            if (feedback.isNotBlank()) Text(feedback, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun FeedEditorialConversationStatus(confirmed: Boolean, failed: Boolean, onRetry: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(when {
                failed -> "Não foi possível carregar a conversa."
                confirmed -> "Ainda não há comentários. O que este post fez você pensar?"
                else -> "Carregando conversa…"
            }, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (failed) TextButton(onClick = onRetry) { Text("Tentar novamente") }
        }
    }
}

@Composable
private fun FeedEditorialComposer(
    body: String, onBody: (String) -> Unit, busy: Boolean, canSend: Boolean,
    replying: Boolean, parentName: String, parentUnavailable: Boolean,
    onCancel: () -> Unit, onSend: () -> Unit, feedback: String,
) {
    Surface(Modifier.fillMaxWidth().testTag("atrio-feed-fixed-composer"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp) {
        Column {
            HorizontalDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (replying) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(when {
                            parentUnavailable -> "Comentário indisponível para responder"
                            parentName.isNotBlank() -> "Respondendo a $parentName"
                            else -> "Respondendo a um comentário"
                        }, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = onCancel, enabled = !busy) { Text("Cancelar") }
                    }
                }
                val field: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(body, onBody, enabled = !busy, minLines = 1, maxLines = 2,
                        label = { Text(if (replying) "Escreva uma resposta" else "Escreva um comentário") },
                        shape = RoundedCornerShape(12.dp), modifier = modifier.testTag("atrio-feed-answer-body"))
                }
                val send: @Composable () -> Unit = {
                    Button(onClick = onSend, enabled = canSend,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-answer-submit")) {
                        Text(if (busy) "Enviando…" else "Enviar")
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth < 320.dp || LocalDensity.current.fontScale > 1.3f) {
                        Column(horizontalAlignment = Alignment.End) { field(Modifier.fillMaxWidth()); send() }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) { field(Modifier.weight(1f)); send() }
                    }
                }
                if (feedback.isNotBlank()) Text(feedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun FeedCommentRow(
    db: FirebaseFirestore,
    uid: String,
    post: DocumentSnapshot,
    comment: DocumentSnapshot,
    onReply: (() -> Unit)? = null,
    editorial: Boolean = false,
) {
    val removed = comment.getBoolean("removed") == true
    val owner = comment.getString("authorUid").orEmpty()
    val name = feedAuthorName(db, owner)
    val actions: @Composable () -> Unit = {
        if (!removed && onReply != null) TextButton(onClick = onReply,
            modifier = if (editorial) Modifier.testTag("atrio-feed-reply-${comment.id}") else Modifier) {
            Text("Responder")
        }
        if (!removed) FeedReportButton(db, uid, post, "comment", comment)
        if (!removed && owner == uid) FeedRemoveComment(comment.reference)
    }
    val message = if (removed) "Comentário removido." else comment.getString("body").orEmpty()
    if (editorial) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(Modifier.size(36.dp), shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Text(name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull() }
                        .joinToString("").uppercase().ifBlank { "?" },
                        maxLines = 1, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.clearAndSetSemantics {})
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                comment.getTimestamp("createdAt")?.toDate()?.let { date ->
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(date),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(message, style = MaterialTheme.typography.bodyMedium)
                BoxWithConstraints {
                    if (maxWidth < 240.dp || LocalDensity.current.fontScale > 1.3f) Column { actions() }
                    else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
                }
            }
        }
    } else {
        Text(name, style = MaterialTheme.typography.labelLarge)
        Text(message)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
    }
}

@Composable
private fun FeedRemoveComment(ref: DocumentReference) {
    var confirm by remember(ref) { mutableStateOf(false) }
    var failed by remember(ref) { mutableStateOf(false) }
    var busy by remember(ref) { mutableStateOf(false) }
    TextButton(enabled = !busy, onClick = { confirm = true }) { Text("Remover") }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remover este comentário?") },
        text = { Text("As respostas ao comentário continuarão na conversa.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                busy = true
                ref.update("removed", true, "body", "").addOnCompleteListener {
                    busy = false
                    failed = !it.isSuccessful
                }
            }) { Text("Remover") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
    )
    if (failed) Text("Não foi possível remover.", color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun FeedReportButton(
    db: FirebaseFirestore,
    uid: String,
    target: DocumentSnapshot,
    type: String,
    comment: DocumentSnapshot? = null,
    depth: DocumentSnapshot? = null,
) {
    if (type == "depth" && depth?.getString("revision").isNullOrBlank()) return
    val targetUid = when (type) {
        "channel" -> target.id
        "comment" -> comment?.getString("authorUid")
        else -> target.getString("authorUid")
    }
    if (targetUid == null || targetUid == uid) return
    var open by remember(target.reference, comment?.reference, depth?.getString("revision"), uid) { mutableStateOf(false) }
    var reason by remember(target.reference, comment?.reference, depth?.getString("revision"), uid) { mutableStateOf("") }
    var busy by remember(target.reference, comment?.reference, depth?.getString("revision"), uid) { mutableStateOf(false) }
    var error by remember(target.reference, comment?.reference, depth?.getString("revision"), uid) { mutableStateOf(false) }
    var sent by remember(target.reference, comment?.reference, depth?.getString("revision"), uid) { mutableStateOf(false) }

    TextButton(enabled = !sent, onClick = { open = true }) {
        Text(if (sent) "Denúncia enviada" else "Denunciar")
    }
    if (!open) return
    AlertDialog(
        onDismissRequest = { if (!busy) open = false },
        title = { Text("Enviar denúncia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(reason, { reason = it.take(500) }, enabled = !busy,
                    label = { Text("Motivo da denúncia") })
                if (error) Text("Não foi possível enviar a denúncia.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && reason.trim().length >= 5, onClick = {
                busy = true
                error = false
                db.collection("feed_reports").document().set(mapOf(
                    "reporterUid" to uid, "targetUid" to targetUid,
                    "targetId" to target.id, "targetType" to type, "commentId" to comment?.id.orEmpty(),
                    "title" to when (type) {
                        "depth" -> depth?.getString("title").orEmpty()
                        "channel" -> target.getString("name").orEmpty()
                        "comment" -> ""
                        else -> target.getString("title").orEmpty()
                    },
                    "body" to when (type) {
                        "depth" -> depth?.getString("body").orEmpty()
                        "channel" -> target.getString("description").orEmpty()
                        "comment" -> comment?.getString("body").orEmpty()
                        else -> target.getString("body").orEmpty()
                    },
                    "reason" to reason.trim(), "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                ) + (if (type == "depth") mapOf("depthRevision" to depth?.getString("revision").orEmpty())
                    else emptyMap())).addOnCompleteListener {
                    busy = false
                    if (it.isSuccessful) { sent = true; open = false } else error = true
                }
            }) { Text("Enviar") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { open = false }) { Text("Cancelar") } },
    )
}

@Composable
internal fun FeedNotices(db: FirebaseFirestore, uid: String, unreadOnly: Boolean, onOpen: (String) -> Unit) {
    val notices = db.collection("feed_notices").document(uid).collection("items")
        .orderBy("createdAt", Query.Direction.DESCENDING)
    val page = feedPageForConversation(notices, uid)
    val groups = page.documents.filter { !unreadOnly || it.getBoolean("read") == false }
        .groupBy { it.getString("postId") to it.getString("kind") }
    for ((key, entries) in groups) {
        val (postId, kind) = key
        if (postId == null) continue
        val post = feedDocument(db, "feed_posts", postId)
        if (post?.getBoolean("published") != true) continue
        TextButton(onClick = {
            val unread = entries.filter { it.getBoolean("read") == false }
            if (unread.isNotEmpty()) {
                val batch = db.batch()
                unread.forEach { batch.update(it.reference, "read", true) }
                batch.commit()
            }
            onOpen(postId)
        }) {
            Text(when (kind) {
                "reply" -> "Responderam ao seu comentário"
                "likes" -> "Curtiram sua publicação"
                "prayer" -> "Alguém rezou por você"
                else -> "Comentaram na sua publicação"
            })
        }
    }
    if (page.failed) Text("Não foi possível carregar os avisos do feed.", color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun FeedReportsAdminPanel(db: FirebaseFirestore, uid: String) {
    val page = feedPageForConversation(db.collection("feed_reports").whereEqualTo("status", "pending"), uid)
    if (page.documents.isEmpty()) return
    Text("Denúncias do feed", style = MaterialTheme.typography.titleLarge)
    for (report in page.documents) {
        Text(when (report.getString("targetType")) {
            "post" -> "Publicação"
            "depth" -> "Aprofundamento"
            "comment" -> "Comentário"
            else -> "Canal"
        }, style = MaterialTheme.typography.titleMedium)
        report.getString("title")?.takeIf { it.isNotBlank() }?.let { Text(it) }
        report.getString("body")?.takeIf { it.isNotBlank() }?.let { Text(it) }
        Text(report.getString("reason").orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        var busy by remember(report.id, uid) { mutableStateOf(false) }
        var error by remember(report.id, uid) { mutableStateOf(false) }
        TextButton(enabled = !busy, onClick = {
            busy = true
            report.reference.update(mapOf(
                "status" to "reviewed", "reviewedBy" to uid, "reviewedAt" to FieldValue.serverTimestamp(),
            )).addOnCompleteListener {
                busy = false
                error = !it.isSuccessful
            }
        }) { Text("Marcar como analisada") }
        if (report.getString("targetType") == "depth") {
            var removing by remember(report.id, uid) { mutableStateOf(false) }
            TextButton(enabled = !busy, onClick = { removing = true }) { Text("Remover aprofundamento") }
            if (removing) AlertDialog(
                onDismissRequest = { removing = false }, title = { Text("Remover aprofundamento denunciado?") },
                text = { Text("O post e seus comentários permanecem. A retirada só vale para a revisão denunciada.") },
                dismissButton = { TextButton({ removing = false }) { Text("Cancelar") } },
                confirmButton = {
                    TextButton({
                        removing = false
                        val postId = report.getString("targetId").orEmpty()
                        if (postId.isNotBlank() && '/' !in postId) {
                            val post = db.collection("feed_posts").document(postId)
                            busy = true
                            error = false
                            db.batch()
                                .update(post, feedDepthRemoval())
                                .delete(post.feedDepthReference())
                                .update(report.reference, mapOf("status" to "reviewed", "reviewedBy" to uid,
                                    "reviewedAt" to FieldValue.serverTimestamp(), "resolution" to "depthRemoved"))
                                .commit().addOnCompleteListener {
                                    busy = false
                                    error = !it.isSuccessful
                                }
                        }
                    }) { Text("Remover") }
                },
            )
        }
        if (error) Text("Não foi possível registrar a análise.", color = MaterialTheme.colorScheme.error)
    }
}

private data class FeedConversationPage(
    val documents: List<DocumentSnapshot> = emptyList(),
    val failed: Boolean = false,
)

@Composable
private fun feedPageForConversation(query: Query, uid: String): FeedConversationPage {
    var page by remember(query, uid) { mutableStateOf(FeedConversationPage()) }
    var limit by remember(query, uid) { mutableStateOf(30L) }
    DisposableEffect(query, uid, limit) {
        val registration = query.limit(limit).addSnapshotListener(MetadataChanges.INCLUDE) { result, error ->
            page = FeedConversationPage(
                result?.takeUnless { it.metadata.isFromCache }?.documents.orEmpty(),
                error != null,
            )
        }
        onDispose { registration.remove() }
    }
    if (page.documents.size.toLong() >= limit) {
        TextButton(onClick = { limit += 30 }) { Text("Carregar mais") }
    }
    return page
}
