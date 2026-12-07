package br.com.atriocatolico

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private sealed interface FeedImageState {
    data object Loading : FeedImageState
    data object Unavailable : FeedImageState
    data class Confirmed(val blob: Blob) : FeedImageState
}

// Limita decodificações concorrentes, não armazena dados de usuários.
private val feedDecodeSlots = Semaphore(2)

internal fun decodeFeedBitmap(bytes: ByteArray): Bitmap? {
    if (bytes.size !in 1..FEED_IMAGE_MAX_BYTES) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    return try {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val sample = feedImageSampleSize(bounds.outWidth, bounds.outHeight, bytes.size) ?: return null
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }) ?: return null
        if (maxOf(decoded.width, decoded.height) > FEED_IMAGE_MAX_EDGE) {
            decoded.recycle()
            null
        } else decoded
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
internal fun FeedCardImage(entry: DocumentSnapshot, viewerUid: String, editorial: Boolean = false) {
    val ref = entry.reference.collection("media").document("image")
    var retry by remember(ref, viewerUid) { mutableStateOf(0) }
    val snapshotState = remember(ref, viewerUid, retry) {
        mutableStateOf<FeedImageState>(FeedImageState.Loading)
    }
    DisposableEffect(ref, viewerUid, retry) {
        val subscription = FeedSubscription<FeedImageState>(
            onValue = { snapshotState.value = it },
            register = { deliver ->
                val registration = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    // Sem imagem de cache, escrita pendente ou documento ausente.
                    // A autorização continua na regra do documento protegido.
                    val value = when {
                        error != null -> FeedImageState.Unavailable
                        snapshot == null || snapshot.metadata.isFromCache ||
                            snapshot.metadata.hasPendingWrites() -> FeedImageState.Loading
                        else -> snapshot.getBlob("bytes")?.let { FeedImageState.Confirmed(it) }
                            ?: FeedImageState.Unavailable
                    }
                    deliver(value)
                }
                val remove: () -> Unit = { registration.remove() }
                remove
            },
        )
        onDispose { subscription.close() }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("atrio-feed-image-${entry.id}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        when (val state = snapshotState.value) {
            FeedImageState.Loading -> FeedImagePlaceholder(loading = true, onRetry = { retry++ })
            FeedImageState.Unavailable -> FeedImagePlaceholder(loading = false, onRetry = { retry++ })
            is FeedImageState.Confirmed -> key(ref, viewerUid, retry, state.blob) {
                // O grupo reinicia ao perder confirmação ou trocar de blob/conta.
                // Cancelamento descarta resultado atrasado, sem recuperar bitmap antigo.
                val decoded by produceState<FeedDecodeResult?>(null) {
                    value = FeedDecodeResult(withContext(Dispatchers.Default) {
                        feedDecodeSlots.withPermit { decodeFeedBitmap(state.blob.toBytes()) }
                    })
                }
                val result = decoded
                when {
                    result == null -> FeedImagePlaceholder(loading = true, onRetry = { retry++ })
                    result.bitmap == null -> FeedImagePlaceholder(loading = false, onRetry = { retry++ })
                    else -> Image(
                        bitmap = result.bitmap.asImageBitmap(),
                        contentDescription = "Imagem da publicação",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().aspectRatio(
                            if (editorial) (result.bitmap.width.toFloat() / result.bitmap.height).coerceIn(.8f, 1.65f)
                            else 1f,
                        ).testTag("atrio-feed-image-ready"),
                    )
                }
            }
        }
    }
}

// Um único job de decode por blob; o estado de conclusão não depende de timeout.
private data class FeedDecodeResult(val bitmap: Bitmap?)

@Composable
private fun FeedImagePlaceholder(loading: Boolean, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (loading) "Carregando imagem…" else "Imagem indisponível.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(if (loading) "atrio-feed-image-loading" else "atrio-feed-image-error"),
        )
        if (!loading) TextButton(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-image-retry"),
        ) { Text("Tentar carregar imagem novamente") }
    }
}
