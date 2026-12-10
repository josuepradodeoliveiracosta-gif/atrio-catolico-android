package br.com.atriocatolico

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.atriocatolico.LiturgicalCalendarBR.Season

@Composable
internal fun WelcomeVitralEntry(
    onCreate: () -> Unit,
    onLogin: () -> Unit,
    season: Season? = LocalLiturgicalDay.current.season,
    buildType: String = BuildConfig.BUILD_TYPE,
    loader: (Context, WelcomeVitralSpec, Int, Int) -> ImageBitmap? = ::decodeWelcomeVitral,
    session: WelcomeVitralSession? = null,
) {
    if (WelcomeVitralPolicy.resolve(buildType, season) == null) {
        RegistrationWelcomeDefault(onCreate, onLogin)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth.coerceAtMost(440.dp)
        val artHeight = width * (1800f / 790f)
        val density = LocalDensity.current
        val frame = rememberWelcomeVitralFrame(
            targetWidth = with(density) { width.roundToPx() },
            targetHeight = with(density) { artHeight.roundToPx() },
            season = season, buildType = buildType, loader = loader, session = session,
        )
        if (frame == null) RegistrationWelcomeDefault(onCreate, onLogin)
        else WelcomeVitralScreen(frame, onCreate, onLogin)
    }
}

@Composable
private fun WelcomeVitralScreen(frame: WelcomeVitralFrame, onCreate: () -> Unit, onLogin: () -> Unit) {
    val p = frame.spec
    // Keep the original stage/surround colors; only the overlaid panel is restyled.
    val surface = Color(p.readingSurface)
    val scroll = rememberScrollState()
    val surround = if (isSystemInDarkTheme()) Color(0xFF20171A) else surface

    BoxWithConstraints(
        Modifier.fillMaxSize().background(surround).testTag("atrio-signup-welcome")
            .statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val width = maxWidth.coerceAtMost(440.dp)
        val artHeight = width * (1800f / 790f)
        Column(Modifier.width(width).verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().heightIn(min = artHeight).background(surface)
                .testTag("atrio-welcome-season-" + p.assetName.substringAfterLast('/'))) {
                Image(
                    bitmap = frame.bitmap, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(artHeight).testTag("atrio-welcome-vitral"),
                    contentScale = ContentScale.Fit, alignment = Alignment.TopCenter,
                )
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(artHeight * 0.325f))
                    WelcomeEntryPanel(
                        onCreate = onCreate, onLogin = onLogin,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
