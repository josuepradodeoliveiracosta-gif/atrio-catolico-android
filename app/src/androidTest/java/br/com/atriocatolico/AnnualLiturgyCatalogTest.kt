package br.com.atriocatolico

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest
import java.time.LocalDate
import java.time.Year

@RunWith(AndroidJUnit4::class)
class AnnualLiturgyCatalogTest {
    @Test
    fun sameOfflineBodyIsResolvedInBothYearsWithoutLosingTheReference() {
        val body = "Texto de teste, com acento."
        val id = MessageDigest.getInstance("SHA-256").digest(body.toByteArray())
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        val rawCatalog = JSONObject()
            .put("schema", 2)
            .put("edicao", BPM_LITURGY_EDITION)
            .put("autorizacao", "Fixture")
            .put("recortes", JSONObject().put(id, body))
        val catalog = parseLiturgyCatalog(rawCatalog.toString())
        for (year in 2026..2027) {
            val rawYear = sampleYear(year, id)
            val day = parseAnnualLiturgy(rawYear, year, catalog).getValue("$year-01-01")
            assertEquals(AnnualLiturgyExcerpt("Ref $year", body), day.forms.single().first)
            assertNull(day.forms.single().second)
            assertThrows(IllegalArgumentException::class.java) { parseAnnualLiturgy(rawYear, year, emptyMap()) }
        }
        rawCatalog.put("recortes", JSONObject().put(id, "Alterado"))
        assertThrows(IllegalArgumentException::class.java) { parseLiturgyCatalog(rawCatalog.toString()) }
    }

    @Test
    fun packagedAssetsResolveAllDaysAndDocumentEditorialEquivalencesOffline() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        fun read(name: String): String = assets.open("leituras/$name.json").bufferedReader().use { it.readText() }
        val catalog = parseLiturgyCatalog(read("catalogo"))
        val first = parseAnnualLiturgy(read("2026"), 2026, catalog)
        val second = parseAnnualLiturgy(read("2027"), 2027, catalog)
        assertEquals(365, first.size)
        assertEquals(365, second.size)
        assertEquals(682, catalog.size)
        val blessing = first.getValue("2026-06-04").forms.first()
        assertTrue(blessing.first.text.contains("para não se esquecer"))
        assertTrue(blessing.first.equivalentNote.orEmpty().isNotBlank())
        assertTrue(blessing.second?.text.orEmpty().isNotBlank())
        assertEquals(first.getValue("2026-08-24").forms.first().first.text,
            second.getValue("2027-08-24").forms.first().first.text)
        assertNull(second.getValue("2027-08-24").forms.first().second)
        assertEquals("Sf 3,14–17", second.getValue("2027-05-31").forms.first().first.bpmReference)
    }

    private fun sampleYear(year: Int, id: String): String {
        val days = JSONArray()
        for (ordinal in 1..Year.of(year).length()) {
            val reading = JSONObject().put("referencia", "Ref $year").put("recorte", id)
            val form = JSONObject().put("id", "dia").put("nome", "Dia")
                .put("primeira", reading).put("segunda", JSONObject.NULL)
            days.put(JSONObject().put("data", LocalDate.ofYearDay(year, ordinal).toString())
                .put("celebracao", "Teste").put("principal", "dia").put("formularios", JSONArray().put(form)))
        }
        return JSONObject().put("schema", 2).put("ano", year).put("dias", days).toString()
    }
}
