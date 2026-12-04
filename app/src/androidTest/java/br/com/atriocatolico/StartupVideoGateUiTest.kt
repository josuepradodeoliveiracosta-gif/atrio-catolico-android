package br.com.atriocatolico

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Verifica o MP4 instalado e a abertura offline, sem depender de Firebase. */
@RunWith(AndroidJUnit4::class)
class StartupVideoGateUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun legacyPrefs() =
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("atrio-startup-video", Context.MODE_PRIVATE)

    @Before fun startClean() {
        check(BuildConfig.DEBUG) { "Teste exclusivo do APK de testes" }
        check(legacyPrefs().edit().clear().commit())
    }

    @After fun cleanup() {
        legacyPrefs().edit().clear().commit()
    }

    @Test fun bundledOpeningHasThreeSecondsAndAnAudioTrack() {
        val extractor = MediaExtractor()
        try {
            compose.activity.resources.openRawResourceFd(R.raw.abertura_atrio).use { media ->
                extractor.setDataSource(media.fileDescriptor, media.startOffset, media.length)
            }
            val formats = (0 until extractor.trackCount).map(extractor::getTrackFormat)
            val video = formats.single { it.getString(MediaFormat.KEY_MIME) == "video/avc" }
            assertTrue("Duração da faixa de vídeo em microssegundos",
                video.getLong(MediaFormat.KEY_DURATION) in 2_950_000L..3_050_000L)
            assertTrue("MP4 sem faixa AAC",
                formats.any { it.getString(MediaFormat.KEY_MIME) == "audio/mp4a-latm" })
        } finally {
            extractor.release()
        }
    }

    @Test fun firstOpeningFinishesWithoutSkip() {
        verifyPlaybackWithoutSkip()
    }

    @Test fun previousWatchDoesNotUnlockSkip() {
        check(legacyPrefs().edit().putBoolean("watched_to_end", true).commit())
        verifyPlaybackWithoutSkip()
        assertTrue(legacyPrefs().getBoolean("watched_to_end", false))
    }

    @Test fun unusableResourceStillContinuesToTheApp() {
        val finished = AtomicBoolean(false)
        compose.setContent {
            AtrioTheme {
                AtrioStartupVideo(compose.activity, videoResource = 0) { finished.set(true) }
            }
        }
        // The error must release the app before the 15 s watchdog.
        compose.waitUntil(7_000) { finished.get() }
    }

    @Test fun leavingTheForegroundPausesPlaybackAndReturningFinishes() {
        val finished = AtomicBoolean(false)
        val scenario = compose.activityRule.scenario
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var root: View
        scenario.onActivity { root = it.window.decorView }
        compose.setContent {
            AtrioTheme { AtrioStartupVideo(compose.activity) { finished.set(true) } }
        }
        fun positionWhilePlaying(): Int? {
            var result: Int? = null
            instrumentation.runOnMainSync {
                val player = root.findOpeningPlayer()
                if (player?.isPlaying == true) result = player.currentPosition
            }
            return result
        }
        // Sample a nonzero position before the Activity leaves the foreground.
        compose.waitUntil(4_000) { (positionWhilePlaying() ?: 0) in 1_200..1_850 }
        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals("A abertura ainda tocava em segundo plano", null, positionWhilePlaying())
        // Wait longer than the complete clip: playback must not finish while paused.
        SystemClock.sleep(3_200)
        assertFalse("O vídeo terminou enquanto a Activity estava pausada", finished.get())
        val resumedAt = SystemClock.elapsedRealtime()
        scenario.moveToState(Lifecycle.State.RESUMED)
        // A restart at zero cannot get ahead of the time elapsed since resume.
        compose.waitUntil(5_000) {
            val position = positionWhilePlaying() ?: return@waitUntil false
            position.toLong() - (SystemClock.elapsedRealtime() - resumedAt) >= 350L
        }
        compose.waitUntil(8_000) { finished.get() }
    }

    @Test fun backClosesTheActivityWithoutContinuing() {
        val finished = AtomicBoolean(false)
        val scenario = compose.activityRule.scenario
        compose.setContent {
            AtrioTheme { AtrioStartupVideo(compose.activity) { finished.set(true) } }
        }
        compose.onNodeWithTag("atrio-opening-fullscreen").assertIsDisplayed()
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        // finish() is asynchronous; STARTED can be observed during the exit transition.
        val deadline = SystemClock.uptimeMillis() + 4_000
        while (scenario.state != Lifecycle.State.DESTROYED && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(20)
        }
        assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        assertFalse(finished.get())
    }

    private fun View.findOpeningPlayer(): VideoView? {
        if (this is VideoView) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) {
                getChildAt(index).findOpeningPlayer()?.let { return it }
            }
        }
        return null
    }

    private fun verifyPlaybackWithoutSkip() {
        val finishedAt = AtomicLong(0)
        val startedAt = SystemClock.elapsedRealtime()
        compose.setContent {
            AtrioTheme {
                AtrioStartupVideo(compose.activity) {
                    finishedAt.compareAndSet(0, SystemClock.elapsedRealtime())
                }
            }
        }
        compose.onNodeWithTag("atrio-opening-fullscreen").assertIsDisplayed()
        compose.onNodeWithTag("atrio-opening-skip").assertDoesNotExist()
        compose.onNodeWithText("Pular", ignoreCase = true).assertDoesNotExist()
        compose.waitUntil(10_000) { finishedAt.get() > 0 }
        assertTrue("O vídeo deve terminar antes do watchdog, mas não instantaneamente",
            finishedAt.get() - startedAt >= 2_700L)
    }
}
