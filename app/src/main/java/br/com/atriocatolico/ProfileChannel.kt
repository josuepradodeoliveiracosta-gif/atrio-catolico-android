package br.com.atriocatolico

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ProfileChannel(
    db: FirebaseFirestore,
    ownerUid: String,
    viewerUid: String,
    ownerName: String,
    channelTabDetail: Boolean = false,
    onUnfollowStarted: () -> Unit = {},
    onUnfollowFinished: (Boolean) -> Unit = {},
) {
    val own = ownerUid == viewerUid
    val channel = remember(db, ownerUid) { db.document("feed_channels/$ownerUid") }
    var snapshot by remember(channel, viewerUid) { mutableStateOf<DocumentSnapshot?>(null) }
    var failed by remember(channel, viewerUid) { mutableStateOf(false) }
    var attempt by remember(channel, viewerUid) { mutableStateOf(0) }
    var editing by rememberSaveable(ownerUid, viewerUid) { mutableStateOf(false) }
    DisposableEffect(channel, viewerUid, attempt) {
        failed = false
        val listener = channel.addSnapshotListener(MetadataChanges.INCLUDE) { result, error ->
            if (result != null && !result.metadata.hasPendingWrites()) {
                snapshot = result.takeUnless { it.metadata.isFromCache }
            } else if (error != null) {
                snapshot = null
            }
            failed = error != null
        }
        onDispose { listener.remove() }
    }
    val current = snapshot
    if (channelTabDetail && !own) {
        val ready = current?.takeIf { it.exists() }
        Column(Modifier.fillMaxWidth().testTag("atrio-channel-detail"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                failed -> {
                    Text("Não foi possível carregar o canal.")
                    TextButton(onClick = { attempt++ }) { Text("Tentar novamente") }
                }
                current == null -> Text("Carregando canal…",
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                ready == null -> Text("Canal indisponível.")
                else -> {
                    ChannelDetailHeader(ready.getString("name").orEmpty().ifBlank { "Canal" },
                        ready.getString("description").orEmpty(), ready.getBlob("imageJpeg"))
                    FollowChannel(db, viewerUid, ownerUid, onUnfollowStarted, onUnfollowFinished)
                    FeedReportButton(db, viewerUid, ready, "channel")
                    Text("Publicações do canal", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() })
                    ProfilePublications(db, ownerUid, viewerUid, destination = "channel")
                }
            }
        }
        return
    }
    if (!own && current?.exists() != true) return

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Canal", style = MaterialTheme.typography.titleLarge)
        when {
            failed -> {
                Text("Não foi possível carregar o canal.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { attempt++ }) { Text("Tentar novamente") }
            }
            current == null -> Text("Carregando canal…")
            own && editing -> ChannelEditor(channel, current, onClose = { editing = false })
            !current.exists() -> Button(onClick = { editing = true }, colors = atrioInteractionButtonColors()) { Text("Criar canal") }
            else -> {
                FeedThumbnail(current.getBlob("imageJpeg"))
                Text(current.getString("name").orEmpty(), style = MaterialTheme.typography.titleMedium)
                if (ownerName.isNotBlank()) Text("Responsável: $ownerName",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                current.getString("description")?.takeIf { it.isNotBlank() }?.let { Text(it) }
                if (own) {
                    Button(onClick = { editing = true }, colors = atrioInteractionButtonColors()) { Text("Editar canal") }
                    ProfilePublicationComposer(db, uid = ownerUid, destination = "channel")
                } else {
                    FollowChannel(db, viewerUid, ownerUid)
                    FeedReportButton(db, viewerUid, current, "channel")
                }
                ProfilePublications(db, ownerUid, viewerUid, destination = "channel")
            }
        }
    }
}

@Composable
internal fun ChannelEditor(ref: DocumentReference, initial: DocumentSnapshot, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(ref.path) { mutableStateOf(initial.getString("name").orEmpty()) }
    var description by rememberSaveable(ref.path) {
        mutableStateOf(initial.getString("description").orEmpty())
    }
    var image by remember(ref) { mutableStateOf(initial.getBlob("imageJpeg")) }
    var busy by remember(ref) { mutableStateOf(false) }
    var error by remember(ref) { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            error = ""
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val source = ProfilePhotoStore.decodeSelection(context, uri)
                        val cropped = ProfilePhotoStore.crop(source, 1f, 0f, 0f)
                        Blob.fromBytes(ProfilePhotoStore.encodeUpload(cropped))
                    }
                }
                busy = false
                result.onSuccess { image = it }
                    .onFailure { error = "Não foi possível preparar a imagem." }
            }
        }
    }

    OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome do canal") },
        singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(description, { description = it.take(500) },
        label = { Text("Descrição opcional") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
    FeedThumbnail(image)
    OutlinedButton(enabled = !busy, onClick = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }) { Text("Escolher imagem") }
    if (image != null) {
        TextButton(enabled = !busy, onClick = { image = null }) { Text("Remover imagem") }
    }
    Button(enabled = !busy && name.isNotBlank(), colors = atrioInteractionButtonColors(), onClick = {
        busy = true
        error = ""
        val data = mutableMapOf<String, Any>(
            "name" to name.trim(),
            "description" to description.trim(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        image?.let { data["imageJpeg"] = it }
        ref.set(data).addOnCompleteListener {
            busy = false
            if (it.isSuccessful) onClose()
            else error = "Não foi possível salvar. Confira a conexão e tente novamente."
        }
    }) { Text("Salvar canal") }
    TextButton(enabled = !busy, onClick = onClose) { Text("Cancelar") }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun FeedThumbnail(
    image: Blob?, modifier: Modifier = Modifier.size(72.dp), fallback: @Composable () -> Unit = {},
) {
    if (image == null) {
        fallback()
        return
    }
    var bitmap by remember(image) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(image) {
        bitmap = withContext(Dispatchers.IO) {
            val bytes = image.toBytes()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outMimeType == "image/jpeg" && bounds.outWidth in 1..400 && bounds.outHeight in 1..400) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else null
        }
    }
    val decoded = bitmap
    if (decoded == null) fallback()
    else Image(decoded.asImageBitmap(), contentDescription = null, modifier = modifier)
}

@Composable
private fun ChannelDetailHeader(title: String, description: String, image: Blob?) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(64.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center) {
                FeedThumbnail(image, Modifier.size(64.dp)) {
                    Icon(Icons.Outlined.Podcasts, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            SectionTitle(title, Modifier.semantics { heading() })
            if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private data class ChannelFollowPending(val previous: Boolean, val target: Boolean, val acknowledged: Boolean = false)

@Composable
internal fun FollowChannel(
    db: FirebaseFirestore, viewerUid: String, ownerUid: String,
    onUnfollowStarted: () -> Unit = {},
    onUnfollowFinished: (Boolean) -> Unit = {},
) {
    val ref = remember(db, viewerUid, ownerUid) { db.document("feed_following/$viewerUid/channels/$ownerUid") }
    var confirmed by remember(ref) { mutableStateOf<Boolean?>(null) }
    var pending by remember(ref) { mutableStateOf<ChannelFollowPending?>(null) }
    var readFailed by remember(ref) { mutableStateOf(false) }
    var writeFailed by remember(ref) { mutableStateOf(false) }
    var attempt by remember(ref) { mutableStateOf(0) }
    DisposableEffect(ref, attempt) {
        val listener = ref.addSnapshotListener(MetadataChanges.INCLUDE) { result, error ->
            if (error != null) {
                confirmed = null
                readFailed = true
            } else if (result != null && !result.metadata.isFromCache && !result.metadata.hasPendingWrites()) {
                confirmed = result.exists()
                readFailed = false
                if (pending?.acknowledged == true) pending = null
            } else if (result?.metadata?.isFromCache == true) {
                confirmed = null
            }
        }
        onDispose { listener.remove() }
    }
    LaunchedEffect(ref, attempt, confirmed, readFailed, pending) {
        if (confirmed == null && !readFailed && pending == null) {
            delay(10_000)
            if (confirmed == null && pending == null) readFailed = true
        }
    }
    val active = confirmed
    ChannelFollowControls(
        following = pending?.previous ?: active,
        busy = pending != null,
        unavailable = active == null || readFailed,
        readFailed = readFailed,
        writeFailed = writeFailed,
        onRetryRead = { readFailed = false; attempt++ },
        onChange = {
            val previous = confirmed
            if (previous != null && pending == null && !readFailed) {
                val update = ChannelFollowPending(previous, !previous)
                pending = update
                writeFailed = false
                if (previous) onUnfollowStarted()
                val task = if (previous) ref.delete() else ref.set(mapOf("createdAt" to FieldValue.serverTimestamp()))
                task.addOnCompleteListener {
                    if (previous) onUnfollowFinished(it.isSuccessful)
                    if (it.isSuccessful) {
                        pending = if (confirmed == update.target) null else update.copy(acknowledged = true)
                    } else {
                        pending = null
                        writeFailed = true
                    }
                }
            }
        },
    )
}

@Composable
internal fun ChannelFollowControls(
    following: Boolean?, busy: Boolean, unavailable: Boolean, readFailed: Boolean, writeFailed: Boolean,
    onRetryRead: () -> Unit, onChange: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (following != null) {
            val action = Modifier.heightIn(min = AtrioDimensions.TouchTarget).testTag("atrio-channel-follow")
            if (following) {
                Text("Seguindo", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(enabled = !busy && !unavailable, onClick = onChange, modifier = action) {
                    Text("Deixar de seguir")
                }
            } else {
                Button(enabled = !busy && !unavailable, onClick = onChange, modifier = action,
                    colors = atrioInteractionButtonColors()) {
                    Text("Seguir canal")
                }
            }
        }
        val message = when {
            readFailed -> "Não foi possível verificar se você segue este canal."
            writeFailed -> "Não foi possível atualizar. Tente novamente."
            busy -> "Aguardando confirmação…"
            following == null -> "Verificando se você segue este canal…"
            else -> null
        }
        if (message != null) Text(message,
            color = if (readFailed || writeFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (readFailed) TextButton(onClick = onRetryRead) { Text("Tentar novamente") }
    }
}
