package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyFeedChaptersTest {
    private val first = AnnualLiturgyExcerpt("Is 40,1–5.9–11", "Primeira leitura integral")
    private val second = AnnualLiturgyExcerpt("Fl 4,4–7", "Segunda leitura integral")

    @Test fun chaptersKeepOrderAndUseExactReferences() {
        val form = AnnualLiturgyForm("principal", "Principal", first, second)
        val cards = dailyFeedChapters(form, "Santo fictício")
        assertEquals(DailyFeedChapter.entries, cards.map { it.kind })
        assertEquals("Consolai o meu povo", cards[0].title)
        assertEquals("Isaías 40,1–5.9–11", cards[0].reference)
        assertEquals("Alegrai-vos sempre no Senhor", cards[1].title)
        assertEquals("Santo fictício", cards[2].title)
        assertEquals(listOf(null, null, null), cards.map { it.unavailable })
    }

    @Test fun absentAndInvalidDataNeverBecomeClickableSubstitutes() {
        val absent = dailyFeedChapters(AnnualLiturgyForm("p", "P", first, null), null)
        assertEquals("Não há Segunda Leitura nesta celebração", absent[1].unavailable)
        assertEquals("Santo do Dia indisponível", absent[2].unavailable)
        val invalid = dailyFeedChapters(AnnualLiturgyForm("p", "P", first, second.copy(text = " ")), "")
        assertEquals("Segunda Leitura indisponível", invalid[1].unavailable)
        assertNull(invalid[1].reference)
    }

    @Test fun unknownTitleKeepsTheExactReference() {
        val value = first.copy(reference = "Is 40,2a")
        val card = dailyFeedChapters(AnnualLiturgyForm("p", "P", value, null), null).first()
        assertNull(card.title)
        assertNull(card.unavailable)
        assertEquals("Isaías 40,2a", card.reference)
    }
}
