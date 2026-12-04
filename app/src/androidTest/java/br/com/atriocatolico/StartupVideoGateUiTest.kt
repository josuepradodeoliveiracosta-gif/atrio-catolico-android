package br.com.atriocatolico

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicLong

/** Verifica o MP4 instalado e a abertura offline, sem depender de Firebase. */
@RunWith(AndroidJUnit4::class)
class StartupVideoGateUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun legacyPrefs() =
        compose.activity.getSharedPreferences("atrio-startup-video", Context.MODE_PRIVATE)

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
