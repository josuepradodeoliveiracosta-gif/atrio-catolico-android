package br.com.atriocatolico

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Firestore da sessão atual, sem ler nenhum documento privado de terceiro. */
internal val LocalAvatarFirestore = compositionLocalOf<FirebaseFirestore?> { null }

private object AvatarImageCache {
    private val bitmaps = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    @Synchronized fun get(url: String): Bitmap? = bitmaps.get(url)
    @Synchronized fun put(url: String, bitmap: Bitmap) = bitmaps.put(url, bitmap)

    fun valid(url: String): Boolean = runCatching {
        val u = URL(url)
        u.protocol == "https" && u.host == "res.cloudinary.com" &&
            u.path.contains("/image/upload/") && url.length < 500
    }.getOrDefault(false)

    fun download(url: String): Bitmap? {
        if (!valid(url)) return null
        get(url)?.let { return it }
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.instanceFollowRedirects = false
            if (connection.responseCode != 200) return null
            if (!connection.contentType.orEmpty().startsWith("image/")) return null
            if (connection.contentLengthLong > 2_000_000L) return null
            val bytes = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val chunk = ByteArray(8192)
                while (true) {
                    val count = input.read(chunk)
                    if (count < 0) break
                    if (bytes.size() + count > 2_000_000) return null
                    bytes.write(chunk, 0, count)
                }
            }
            val data = bytes.toByteArray()
            val bitmap = decodeRemoteAvatar(data) ?: return null
            put(url, bitmap)
            return bitmap
        } finally {
            connection.disconnect()
        }
    }
}

/** Limite de bytes e resolução antes de alocar os pixels; não altera a autorização da foto. */
internal fun decodeRemoteAvatar(data: ByteArray): Bitmap? {
    if (data.size !in 1..2_000_000) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    if (bounds.outWidth !in 1..2000 || bounds.outHeight !in 1..2000) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = remoteAvatarSampleSize(bounds.outWidth, bounds.outHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, options) ?: return null
    if (bitmap.width !in 1..512 || bitmap.height !in 1..512) {
        bitmap.recycle()
        return null
    }
    return bitmap
}

/** Cada item visível observa apenas profile_photos/{uid}; listagem proibida por regras. */
@Composable
internal fun rememberPublicAvatar(uid: String): ImageBitmap? {
    // Nunca consultar collection sem regras publicadas ou Worker configurado.
    if (!CloudinaryAvatarClient.enabled) return null
    val db = LocalAvatarFirestore.current
    val viewerUid = LocalProfileAvatar.current?.ownerUid
    val remoteUrl = rememberConfirmedAvatarUrl(db, uid, viewerUid)
    return rememberLoadedAvatar(db, uid, remoteUrl) { url ->
        withContext(Dispatchers.IO) {
            runCatching { AvatarImageCache.download(url)?.asImageBitmap() }.getOrNull()
        }
    }
}

internal fun confirmedAvatarUrl(url: String?, fromCache: Boolean, pendingWrites: Boolean): String =
    if (fromCache || pendingWrites) "" else url.orEmpty()

/** Cache de bytes não é autorização para exibir uma foto pública revogável. */
@Composable
internal fun rememberConfirmedAvatarUrl(
    db: FirebaseFirestore?, uid: String, viewerUid: String?
): String {
    val auth = remember(db) { db?.let { FirebaseAuth.getInstance(it.app) } }
    var session by remember(auth) { mutableStateOf(auth?.currentUser, referentialEqualityPolicy()) }
    DisposableEffect(auth) {
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { session = it.currentUser }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }
    val actor = session?.takeIf { (viewerUid == null || it.uid == viewerUid) && auth?.currentUser === it }
    var remoteUrl by remember(db, uid, actor, viewerUid) { mutableStateOf("") }
    DisposableEffect(db, uid, actor, viewerUid) {
        if (db == null || auth == null || actor == null || uid.isBlank()) {
            onDispose { }
        } else {
            var active = true
            val subscription = db.collection("profile_photos").document(uid)
                .addSnapshotListener(MetadataChanges.INCLUDE) { doc, failure ->
                    if (!active || auth.currentUser !== actor) return@addSnapshotListener
                    remoteUrl = if (failure != null || doc == null || !doc.exists()) "" else
                        confirmedAvatarUrl(doc.getString("photoUrl"),
                            doc.metadata.isFromCache, doc.metadata.hasPendingWrites())
                }
            onDispose {
                active = false
                subscription.remove()
            }
        }
    }
    return remoteUrl
}

/** A imagem só pertence à combinação atual de sessão, membro e URL.
 * Uma nova URL ou remoção invalida a anterior imediatamente, antes do download.
 */
@Composable
internal fun rememberLoadedAvatar(
    db: FirebaseFirestore?, uid: String, remoteUrl: String,
    load: suspend (String) -> ImageBitmap?
): ImageBitmap? {
    var bitmap by remember(db, uid, remoteUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(db, uid, remoteUrl) {
        if (remoteUrl.isNotBlank()) bitmap = load(remoteUrl)
    }
    return bitmap
}
