package br.com.atriocatolico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal const val FEED_DEPTH_TITLE_MAX = 100
internal const val FEED_DEPTH_BODY_MAX = 6000

internal data class FeedDepthDraft(val title: String, val body: String) {
    val valid get() = title.isNotBlank() && title.length <= FEED_DEPTH_TITLE_MAX &&
        body.isNotBlank() && body.length <= FEED_DEPTH_BODY_MAX
    val minutes get() = ((Regex("\\S+").findAll(body.trim()).count() + 199) / 200).coerceIn(1, 30)
    fun fields(revision: String) = mapOf("title" to title.trim(), "body" to body.trim(),
        "revision" to revision, "minutes" to minutes)
}

internal fun DocumentReference.feedDepthReference() = collection("extensions").document("depth")

internal fun feedDepthMetadata(draft: FeedDepthDraft, revision: String) =
    mapOf("depthRevision" to revision, "depthMinutes" to draft.minutes)

internal fun feedDepthRemoval(): Map<String, Any> =
    mapOf("depthRevision" to FieldValue.delete(), "depthMinutes" to FieldValue.delete())

internal fun DocumentSnapshot.feedDepthMinutes(): Int? = if (
    getString("format") == "post" && getBoolean("published") == true &&
    !getString("depthRevision").isNullOrBlank()
) getLong("depthMinutes")?.takeIf { it in 1L..30L }?.toInt() else null

internal fun newFeedDepthRevision() = UUID.randomUUID().toString()

@Composable
internal fun FeedDepthFields(draft: FeedDepthDraft, enabled: Boolean, onChange: (FeedDepthDraft) -> Unit) {
    OutlinedTextField(draft.title, { onChange(draft.copy(title = it.take(FEED_DEPTH_TITLE_MAX))) },
        singleLine = true, label = { Text("Título do aprofundamento") }, enabled = enabled,
        modifier = Modifier.fillMaxWidth().testTag("atrio-depth-title-field"))
    OutlinedTextField(draft.body, { onChange(draft.copy(body = it.take(FEED_DEPTH_BODY_MAX))) },
        label = { Text("Texto do aprofundamento") }, enabled = enabled, minLines = 4,
        supportingText = { Text("${draft.body.length} / $FEED_DEPTH_BODY_MAX · Use # no início da linha para um subtítulo.") },
        modifier = Modifier.fillMaxWidth().testTag("atrio-depth-body-field"))
}

@Composable
internal fun FeedDepthAction(minutes: Int, focus: FocusRequester, tag: String = "atrio-depth-open", onClick: () -> Unit) {
    FilledTonalButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .focusRequester(focus).testTag(tag), colors = atrioEditorialButtonColors()) {
        DailyLiturgyBookIcon(color = atrioSemanticColors.editorialAction)
        Spacer(Modifier.width(8.dp))
        Text("Aprofundar · $minutes min")
    }
}

@Composable
internal fun FeedDepthOwnerMenu(hasDepth: Boolean, onEdit: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }, Modifier.testTag("atrio-depth-owner-menu")) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Opções de aprofundamento")
        }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(if (hasDepth) "Editar aprofundamento" else "Adicionar aprofundamento") },
                onClick = { expanded = false; onEdit() })
        }
    }
}

private sealed interface FeedDepthRead {
    data object Loading : FeedDepthRead
    data object Unavailable : FeedDepthRead
    data object Retry : FeedDepthRead
    data class Loaded(val snapshot: DocumentSnapshot) : FeedDepthRead
}

private fun feedDepthRead(snapshot: DocumentSnapshot?, error: Exception?, revision: String): FeedDepthRead =
    when {
        error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            FeedDepthRead.Unavailable
        error != null -> FeedDepthRead.Retry
        snapshot == null || snapshot.metadata.isFromCache -> FeedDepthRead.Retry
        snapshot.metadata.hasPendingWrites() -> FeedDepthRead.Loading
        !snapshot.exists() || snapshot.getString("revision") != revision -> FeedDepthRead.Unavailable
        else -> FeedDepthRead.Loaded(snapshot)
    }

@Composable
private fun observeFeedDepth(ref: DocumentReference, revision: String, attempt: Int): FeedDepthRead {
    val read = remember(ref, revision, attempt) { mutableStateOf<FeedDepthRead>(FeedDepthRead.Loading) }
    var receiveVersion by remember(read) { mutableIntStateOf(0) }
    DisposableEffect(ref, read) {
        val subscription = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (snapshot?.metadata?.isFromCache != true || read.value !is FeedDepthRead.Loading) {
                receiveVersion++
                read.value = feedDepthRead(snapshot, error, revision)
            }
        }
        onDispose { subscription.remove() }
    }
    LaunchedEffect(ref, read) {
        while (true) {
            // Use elapsed time rather than animation frames and never leave a stale
            // server result on-screen indefinitely if the SDK stops delivering events.
            val interval = if (read.value == FeedDepthRead.Loading) 5_000L else 12_000L
            withContext(Dispatchers.IO) { delay(interval) }
            if (read.value == FeedDepthRead.Unavailable) break
            val version = receiveVersion
            val checked = withContext(Dispatchers.IO) {
                try {
                    feedDepthRead(Tasks.await(ref.get(Source.SERVER), 5, TimeUnit.SECONDS), null, revision)
                } catch (error: ExecutionException) {
                    feedDepthRead(null, error.cause as? Exception ?: error, revision)
                } catch (_: TimeoutException) {
                    FeedDepthRead.Retry
                }
            }
            // A listener notification supersedes an older in-flight result.
            if (receiveVersion == version) read.value = checked
        }
    }
    return read.value
}

@Composable
internal fun FeedDepthPreview(draft: FeedDepthDraft, author: String, onClose: () -> Unit) {
    DailyHomePanel("Prévia do aprofundamento", "atrio-depth-preview", "atrio-depth-preview-close",
        onClose, closeDescription = "Fechar prévia") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FeedDepthText(draft.title, draft.body, author, draft.minutes)
        }
    }
}

@Composable
private fun FeedDepthText(title: String, body: String, author: String, minutes: Int) {
    Text(title, Modifier.testTag("atrio-depth-title").semantics { heading() },
        style = MaterialTheme.typography.headlineSmall)
    if (author.isNotBlank()) Text("$author · $minutes min", style = MaterialTheme.typography.labelLarge)
    HorizontalDivider()
    body.trim().split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }.forEach { block ->
        val lines = block.lines()
        if (lines.first().startsWith("# ") && lines.first().length > 2) {
            Text(lines.first().removePrefix("# ").trim(), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            val paragraph = lines.drop(1).joinToString("\n").trim()
            if (paragraph.isNotEmpty()) Text(paragraph, style = MaterialTheme.typography.bodyLarge)
        } else Text(block, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun FeedDepthDialog(
    post: DocumentSnapshot, uid: String, author: String, editRequested: Boolean, onClose: () -> Unit,
) {
    val canEdit = post.getString("authorUid") == uid
    val ref = post.reference.feedDepthReference()
    val revision = post.getString("depthRevision")
    var attempt by remember(post.id, revision) { mutableIntStateOf(0) }
    val current = if (revision != null) observeFeedDepth(ref, revision, attempt) else FeedDepthRead.Unavailable
    val snapshot = (current as? FeedDepthRead.Loaded)?.snapshot
    var editing by remember(post.id, uid) { mutableStateOf(editRequested && canEdit) }
    var modified by remember(post.id, uid) { mutableStateOf(false) }
    var expected by remember(post.id, uid) { mutableStateOf(revision) }
    var draft by remember(post.id, uid) { mutableStateOf(FeedDepthDraft("", "")) }
    var saving by remember(post.id, uid) { mutableStateOf(false) }
    var failed by remember(post.id, uid) { mutableStateOf(false) }
    var preview by remember(post.id, uid) { mutableStateOf(false) }
    var remove by remember(post.id, uid) { mutableStateOf(false) }
    val confirmation = rememberFeedSendConfirmation()

    LaunchedEffect(snapshot, editing) {
        if (editing && !modified && snapshot != null) {
            expected = snapshot.getString("revision")
            draft = FeedDepthDraft(snapshot.getString("title").orEmpty(), snapshot.getString("body").orEmpty())
        }
    }
    fun submit(erase: Boolean) {
        if (saving) return
        val update = draft
        val next = newFeedDepthRevision()
        val baseline = expected
        saving = true
        failed = false
        post.reference.firestore.runTransaction { tx ->
            val actual = tx.get(post.reference)
            check(actual.getBoolean("published") == true && actual.getString("depthRevision") == baseline)
            if (erase) {
                tx.update(post.reference, feedDepthRemoval())
                tx.delete(ref)
            } else {
                tx.update(post.reference, feedDepthMetadata(update, next))
                tx.set(ref, update.fields(next))
            }
            Unit
        }.addOnCompleteListener {
            saving = false
            failed = !it.isSuccessful
            if (it.isSuccessful) onClose()
        }
    }

    DailyHomePanel(if (editing) "Editar aprofundamento" else "Aprofundar",
        "atrio-depth-panel", "atrio-depth-close", { if (!saving) onClose() },
        closeDescription = "Fechar aprofundamento") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val editReady = revision == null || snapshot != null || modified
            when {
                editing && editReady -> {
                    FeedDepthFields(draft, !saving) { modified = true; draft = it }
                    OutlinedButton({ preview = true }, enabled = !saving && draft.valid) { Text("Prévia") }
                    Button({ confirmation(draft.title + "\n" + draft.body) { submit(false) } },
                        modifier = Modifier.testTag("atrio-depth-save"),
                        enabled = !saving && draft.valid && revision == expected) { Text(if (saving) "Salvando…" else "Salvar") }
                    if (expected != null) TextButton({ remove = true }, enabled = !saving && revision == expected) {
                        Text("Remover aprofundamento")
                    }
                    if (revision != expected) Text("O texto mudou. Feche e abra novamente para editar a versão atual.")
                    if (failed) Text("Não foi possível salvar. O texto digitado foi preservado enquanto o painel estiver aberto.",
                        color = MaterialTheme.colorScheme.error)
                }
                snapshot != null -> {
                    FeedDepthText(snapshot.getString("title").orEmpty(), snapshot.getString("body").orEmpty(),
                        author, post.feedDepthMinutes() ?: 1)
                    FeedReportButton(post.reference.firestore, uid, post, "depth", depth = snapshot)
                }
                current == FeedDepthRead.Retry -> {
                    Text("Não foi possível carregar o aprofundamento.", Modifier.testTag("atrio-depth-retry").semantics { liveRegion = LiveRegionMode.Polite })
                    AtrioRetryButton(onRetry = { attempt++ })
                }
                current == FeedDepthRead.Loading -> Text("Carregando aprofundamento…",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                else -> Text("Aprofundamento indisponível.", Modifier.testTag("atrio-depth-unavailable"))
            }
        }
    }
    if (preview) FeedDepthPreview(draft, author) { preview = false }
    if (remove) AlertDialog(
        onDismissRequest = { remove = false }, title = { Text("Remover aprofundamento?") },
        text = { Text("O post e os comentários serão mantidos.") },
        confirmButton = { TextButton({ remove = false; submit(true) }) { Text("Remover") } },
        dismissButton = { TextButton({ remove = false }) { Text("Cancelar") } },
    )
}
