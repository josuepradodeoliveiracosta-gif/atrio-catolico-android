package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Test

class MuralFilterTest {
    @Test fun classifiesOnlyConfirmedCountsWithoutConfusingErrorsAndZero() {
        val counters = listOf(null, 0L, 1L, 4L)
        assertEquals(counters, counters.filter(MuralFilter.RECENT::includes))
        assertEquals(listOf(1L, 4L), counters.filter(MuralFilter.ANSWERED::includes))
        assertEquals(listOf(0L), counters.filter(MuralFilter.UNANSWERED::includes))
    }

    @Test fun keepsProductOrderAndLabels() {
        assertEquals(listOf("Recentes", "Respondidas", "Sem respostas"),
            MuralFilter.entries.map { it.label })
    }
}
