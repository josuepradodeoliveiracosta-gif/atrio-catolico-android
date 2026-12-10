package br.com.atriocatolico

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class AtrioSemanticColorsTest {
    private fun assertReadable(foreground: Color, background: Color) {
        val a = foreground.luminance()
        val b = background.luminance()
        val contrast = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
        assertTrue("Contraste de texto: $foreground sobre $background = $contrast", contrast >= 4.5f)
    }

    @Test fun semanticColorsAreReadableOnFeedAndLiturgicalShell() {
        for (dark in listOf(false, true)) {
            val colors = atrioSemanticPalette(dark)
            val feed = if (dark) Color(0xFF19141E) else Color(0xFFFCF7F0)
            val chapter = if (dark) Color(0xFF302537) else Color(0xFFF0E6EE)
            val shell = if (dark) Color(0xFF232223) else Color.White
            assertReadable(colors.profileLink, feed)
            assertReadable(colors.profileLink, shell)
            assertReadable(colors.editorialAction, chapter)
            assertReadable(colors.interaction, feed)
            assertReadable(colors.interaction, shell)
            assertReadable(colors.interaction, colors.interactionContainer)
            assertReadable(colors.onInteraction, colors.interaction)
        }
    }
}
