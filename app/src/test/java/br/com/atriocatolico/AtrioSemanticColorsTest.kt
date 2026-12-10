package br.com.atriocatolico

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import java.time.LocalDate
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
            for (season in LiturgicalCalendarBR.Season.values()) {
                for (red in listOf(false, true)) {
                    val scheme = liturgicalColors(LiturgicalCalendarBR.Day(season, "", red, 0), dark)
                    val colors = atrioSemanticPalette(scheme)
                    val feed = if (dark) Color(0xFF19141E) else Color(0xFFFCF7F0)
                    val chapter = if (dark) Color(0xFF302537) else Color(0xFFF0E6EE)
                    assertEquals(scheme.primary, colors.interaction)
                    assertEquals(scheme.onPrimary, colors.onInteraction)
                    assertEquals(scheme.primaryContainer, colors.interactionContainer)
                    assertEquals(scheme.onPrimaryContainer, colors.onInteractionContainer)
                    assertReadable(colors.profileLink, feed)
                    assertReadable(colors.profileLink, scheme.surface)
                    assertReadable(colors.editorialAction, chapter)
                    assertReadable(colors.editorialAction, scheme.surfaceVariant)
                    assertReadable(colors.interaction, feed)
                    assertReadable(colors.interaction, scheme.surface)
                    assertReadable(colors.onInteractionContainer, colors.interactionContainer)
                    assertReadable(colors.onInteraction, colors.interaction)
                }
            }
        }
    }

    @Test fun switchingDaysChangesInteractionButNotTheMeaningOfGold() {
        for (dark in listOf(false, true)) {
            fun colors(date: String) = atrioSemanticPalette(
                liturgicalColors(LiturgicalCalendarBR.day(LocalDate.parse(date)), dark))
            val ordinary = colors("2027-07-01")
            val advent = colors("2027-11-28")
            val pentecost = colors("2027-05-16")
            assertEquals(3, setOf(ordinary.interaction, advent.interaction, pentecost.interaction).size)
            assertEquals(3, setOf(ordinary.interactionContainer, advent.interactionContainer, pentecost.interactionContainer).size)
            assertEquals(ordinary.profileLink, advent.profileLink)
            assertEquals(ordinary.editorialAction, pentecost.editorialAction)
            for (palette in listOf(ordinary, advent, pentecost, colors("2027-12-25"), colors("2027-03-28"))) {
                assertNotEquals(palette.editorialAction, palette.interaction)
            }
        }
    }
}
