package br.com.atriocatolico

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

internal fun validStoredAvatar(mime: String?, width: Int, height: Int): Boolean =
    mime == "image/jpeg" && width == 400 && height == 400

internal fun removeStoredAvatarFiles(file: File): Boolean {
    val temporary = File(file.parentFile, file.name + ".tmp")
    val removedPhoto = !file.exists() || file.delete()
    val removedTemporary = !temporary.exists() || temporary.delete()
    return removedPhoto && removedTemporary
}

/**
 * Foto privada no próprio aparelho, separada por UID. Não é um upload público.
 *
 * O Firestore atual impede leitura de profiles de terceiros e não há regras de
 * Firebase Storage aprovadas. Evita simular uma sincronização que não existe.
 */
internal object ProfilePhotoStore {
    private const val MAX_INPUT_BYTES = 5L * 1024 * 1024
    private const val MAX_ORIGINAL_SIDE = 10000
    private const val OUTPUT_SIZE = 400
    private const val MAX_OUTPUT_BYTES = 180 * 1024
    private val supportedImageTypes = setOf("image/jpeg", "image/png", "image/webp")

    private fun requireSupportedInput(mime: String, length: Long) {
        if (mime !in supportedImageTypes) throw ProfilePhotoInputException(ProfilePhotoProblem.UNSUPPORTED_FORMAT)
        if (length !in -1L..MAX_INPUT_BYTES) throw ProfilePhotoInputException(ProfilePhotoProblem.TOO_LARGE)
    }

    private fun file(context: Context, uid: String): File {
        require(uid.isNotBlank())
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(it) }
        return File(File(context.filesDir, "private-profile-photos"), hash + ".jpg")
    }

    @Synchronized
    fun load(context: Context, uid: String): Bitmap? = runCatching {
        val f = file(context, uid)
        if (!f.isFile || f.length() !in 1L..MAX_OUTPUT_BYTES.toLong()) return@runCatching null
        val bytes = f.readBytes()
        if (bytes.size !in 1..MAX_OUTPUT_BYTES) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!validStoredAvatar(bounds.outMimeType, bounds.outWidth, bounds.outHeight)) {
            return@runCatching null
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun decodeSelection(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        // Alguns provedores de nuvem não informam o tamanho antecipadamente.
        // A falha dessa consulta não deve rejeitar uma foto que pode ser lida.
        val length = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        requireSupportedInput(mime, length)
        // Mesmo provedores que não informam length precisam respeitar os 5 MB.
        val encoded = (resolver.openInputStream(uri) ?: error("Não foi possível abrir a imagem.")).use { input ->
            val output = ByteArrayOutputStream()
            val block = ByteArray(8192)
            while (true) {
                val read = input.read(block)
                if (read < 0) break
                if (output.size() + read > MAX_INPUT_BYTES) throw ProfilePhotoInputException(ProfilePhotoProblem.TOO_LARGE)
                output.write(block, 0, read)
            }
            output.toByteArray()
        }
        return decodeImage(mime, encoded.size.toLong()) { java.io.ByteArrayInputStream(encoded) }
    }

    /**
     * Separar a decodificação do provedor Android permite reproduzir o fluxo
     * real (JPG/PNG/WebP) no emulador com imagem sintética, sem galeria externa.
     */
    internal fun decodeImage(
        mime: String, length: Long, openStream: () -> java.io.InputStream?
    ): Bitmap {
        requireSupportedInput(mime, length)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // BitmapFactory.decodeStream retorna null DE PROPÓSITO com
        // inJustDecodeBounds=true. O resultado válido são outWidth/outHeight.
        // Antes, o ?: error() rejeitava TODAS as fotos, mesmo as válidas.
        val boundsStream = openStream() ?: error("Não foi possível abrir a imagem.")
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth !in 1..MAX_ORIGINAL_SIDE || bounds.outHeight !in 1..MAX_ORIGINAL_SIDE) {
            throw ProfilePhotoInputException(ProfilePhotoProblem.INVALID_IMAGE)
        }
        // O tipo informado pelo provedor não comprova o formato real do arquivo.
        if (bounds.outMimeType !in supportedImageTypes) throw ProfilePhotoInputException(ProfilePhotoProblem.UNSUPPORTED_FORMAT)
        var sample = 1
        while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return (openStream() ?: error("Não foi possível reabrir a imagem.")).use {
            BitmapFactory.decodeStream(it, null, options)
                ?: error("Não foi possível decodificar a imagem.")
        }
    }

    /** O recorte quadrado no preview é o mesmo recorte salvo, sem distorção. */
    fun crop(source: Bitmap, zoom: Float, horizontal: Float, vertical: Float): Bitmap {
        require(zoom in 1f..3f && horizontal in -1f..1f && vertical in -1f..1f)
        val side = minOf(source.width, source.height) / zoom
        val travelX = (source.width - side).coerceAtLeast(0f)
        val travelY = (source.height - side).coerceAtLeast(0f)
        val left = ((horizontal + 1f) * 0.5f * travelX).toInt()
        val top = ((vertical + 1f) * 0.5f * travelY).toInt()
        val src = Rect(
            left.coerceIn(0, source.width - 1), top.coerceIn(0, source.height - 1),
            (left + side.toInt().coerceAtLeast(1)).coerceAtMost(source.width),
            (top + side.toInt().coerceAtLeast(1)).coerceAtMost(source.height)
        )
        val out = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, src, Rect(0, 0, OUTPUT_SIZE, OUTPUT_SIZE),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }

    /** JPEG 400×400 sem EXIF; também usado para upload privado no backend. */
    fun encodeUpload(bitmap: Bitmap): ByteArray {
        require(bitmap.width == OUTPUT_SIZE && bitmap.height == OUTPUT_SIZE)
        val image = ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output))
            output.toByteArray()
        }
        if (image.size > MAX_OUTPUT_BYTES) throw ProfilePhotoInputException(ProfilePhotoProblem.INVALID_IMAGE)
        return image
    }

    fun save(context: Context, uid: String, bitmap: Bitmap) {
        val image = encodeUpload(bitmap)
        synchronized(this) {
            val dest = file(context, uid)
            check(dest.parentFile?.mkdirs() == true || dest.parentFile?.isDirectory == true)
            val tmp = File(dest.parentFile, dest.name + ".tmp")
            try {
                tmp.outputStream().use { it.write(image) }
                check(tmp.renameTo(dest)) { "Não foi possível salvar a foto." }
            } finally {
                tmp.delete()
            }
        }
    }

    @Synchronized
    fun remove(context: Context, uid: String): Boolean =
        removeStoredAvatarFiles(file(context, uid))
}
