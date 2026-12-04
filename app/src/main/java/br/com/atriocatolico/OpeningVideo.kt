package br.com.atriocatolico

import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private const val MAX_OPENING_DURATION_MS = 15_000L

/**
 * Full-screen offline opening, using aspect-preserving fit without cropping the artwork.
 * The video plays once without a skip action. Playback failure or timeout keeps startup usable.
 * The sound follows Android's media volume. It does not indicate Firebase progress.
 */
@Composable
internal fun AtrioStartupVideo(
    activity: ComponentActivity,
    @RawRes videoResource: Int = R.raw.abertura_atrio,
    onFinished: () -> Unit,
) {
    val currentFinish by rememberUpdatedState(onFinished)
    var finished by remember { mutableStateOf(false) }
    var resumePositionMs by rememberSaveable(videoResource) { mutableStateOf(0) }
    val finishOnce: () -> Unit = {
        if (!finished) {
            finished = true
            currentFinish()
        }
    }

    val videoView = remember(activity) { VideoView(activity) }
    // Voltar fecha o aplicativo sem avançar para o app.
    // Uma nova abertura cria uma nova Activity e reinicia a apresentação.
    BackHandler(enabled = !finished) { activity.finish() }

    // Keep system bars hidden only during the video. Restore them for login/feed.
    DisposableEffect(activity) {
        val bars = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        bars.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }

    DisposableEffect(videoView, activity, videoResource) {
        val handler = Handler(Looper.getMainLooper())
        val watchdog = Runnable { finishOnce() }
        var prepared = false
        var disposed = false

        videoView.setOnPreparedListener { media: MediaPlayer ->
            if (!disposed) {
                prepared = true
                media.isLooping = false
                // Reproduz a trilha do MP4 respeitando o volume de mídia do aparelho.
                // O ganho do player não aumenta nem altera o volume do sistema.
                media.setVolume(1f, 1f)
                // VideoView may recreate its surface and decoder after backgrounding.
                if (resumePositionMs > 0 && resumePositionMs < media.duration) {
                    media.seekTo(resumePositionMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                }
                if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    videoView.start()
                }
            }
        }
        videoView.setOnCompletionListener {
            if (!disposed) finishOnce()
        }
        videoView.setOnErrorListener { _, _, _ ->
            if (!disposed) finishOnce()
            true
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    handler.removeCallbacks(watchdog)
                    handler.postDelayed(watchdog, MAX_OPENING_DURATION_MS)
                    if (prepared) videoView.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    handler.removeCallbacks(watchdog)
                    if (prepared) {
                        val position = videoView.currentPosition
                        if (position > 0) resumePositionMs = position
                        videoView.pause()
                    }
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(lifecycleObserver)
        // Local resource: works without internet, network permissions or a Worker.
        videoView.setVideoURI(
            Uri.parse("android.resource://${activity.packageName}/$videoResource")
        )
        if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            handler.postDelayed(watchdog, MAX_OPENING_DURATION_MS)
        }

        onDispose {
            disposed = true
            handler.removeCallbacks(watchdog)
            activity.lifecycle.removeObserver(lifecycleObserver)
            videoView.setOnPreparedListener(null)
            videoView.setOnCompletionListener(null)
            videoView.setOnErrorListener(null)
            videoView.stopPlayback()
        }
    }

    Box(Modifier.fillMaxSize().background(Paper).testTag("atrio-opening-fullscreen")) {
        AndroidView(
            factory = { videoView },
            modifier = Modifier.fillMaxSize().testTag("atrio-opening-video")
        )
    }
}


/**
 * Compatibilidade com a chamada antiga em OnlineAtrioApp.
 * A abertura agora pertence exclusivamente ao início de MainActivity:
 * autenticar uma conta nunca deve exibir o vídeo uma segunda vez.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun OpeningVideo(activity: ComponentActivity, authenticated: Boolean) = Unit
