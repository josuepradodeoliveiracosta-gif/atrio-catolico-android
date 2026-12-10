package br.com.atriocatolico

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import br.com.atriocatolico.LiturgicalCalendarBR.Season
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A arte e a paleta só são publicadas juntas, após uma decodificação válida. */
internal data class WelcomeVitralFrame(val spec: WelcomeVitralSpec, val bitmap: ImageBitmap)

internal data class WelcomeVitralRequest(
    val context: Context,
    val spec: WelcomeVitralSpec,
    val targetWidth: Int,
    val targetHeight: Int,
    val retry: Int,
    val loader: (Context, WelcomeVitralSpec, Int, Int) -> ImageBitmap?,
)

/** Uma única arte da sessão de entrada, usada apenas na thread de composição. */
internal class WelcomeVitralSession {
    private var loaded: Pair<WelcomeVitralRequest, WelcomeVitralFrame>? = null

    fun find(request: WelcomeVitralRequest): WelcomeVitralFrame? =
        loaded?.takeIf { it.first == request }?.second

    fun save(request: WelcomeVitralRequest, frame: WelcomeVitralFrame) {
        loaded = request to frame
    }
}

internal fun welcomeVitralSampleSize(
    sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int,
): Int {
    require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
    var sample = 1
    while (sourceWidth / sample / 2 >= targetWidth &&
        sourceHeight / sample / 2 >= targetHeight) {
        sample *= 2
    }
    return sample
}

internal fun decodeWelcomeVitral(
    context: Context, spec: WelcomeVitralSpec, targetWidth: Int, targetHeight: Int,
): ImageBitmap? {
    if (targetWidth <= 0 || targetHeight <= 0) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(spec.assetName).use { BitmapFactory.decodeStream(it, null, bounds) }
        // As seis artes verificadas têm 790 x 1800 px; rejeitar dimensões inesperadas.
        if (bounds.outWidth != 790 || bounds.outHeight != 1800) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = welcomeVitralSampleSize(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight)
        }
        context.assets.open(spec.assetName).use {
            BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
        }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

/**
 * Um retorno à mesma arte começa com o quadro já pronto. Uma chave diferente
 * (contexto, tema, tamanho, tentativa ou decodificador) nunca usa o quadro antigo.
 * No primeiro acesso ou se a arte não carregar, preserva o visual padrão.
 * Sem rede, sem I/O na thread principal.
 */
@Composable
internal fun rememberWelcomeVitralFrame(
    targetWidth: Int,
    targetHeight: Int,
    season: Season? = LocalLiturgicalDay.current.season,
    buildType: String = BuildConfig.BUILD_TYPE,
    retry: Int = 0,
    loader: (Context, WelcomeVitralSpec, Int, Int) -> ImageBitmap? = ::decodeWelcomeVitral,
    session: WelcomeVitralSession? = null,
): WelcomeVitralFrame? {
    val context = LocalContext.current
    val spec = WelcomeVitralPolicy.resolve(buildType, season) ?: return null
    if (targetWidth <= 0 || targetHeight <= 0) return null
    val request = WelcomeVitralRequest(context, spec, targetWidth, targetHeight, retry, loader)
    return key(session, request) {
        val frame by produceState(initialValue = session?.find(request)) {
            if (value == null) {
                val bitmap = withContext(Dispatchers.IO) {
                    loader(context, spec, targetWidth, targetHeight)
                }
                if (bitmap != null) {
                    val ready = WelcomeVitralFrame(spec, bitmap)
                    session?.save(request, ready)
                    value = ready
                }
            }
        }
        frame
    }
}
