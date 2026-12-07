package br.com.atriocatolico

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
