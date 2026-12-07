package br.com.atriocatolico

import android.content.res.AssetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.Year

internal const val BPM_LITURGY_EDITION = "Bíblia Portuguesa Mundial"

internal data class AnnualLiturgyExcerpt(val reference: String, val text: String)
internal data class AnnualLiturgyForm(
    val id: String,
    val name: String,
    val first: AnnualLiturgyExcerpt,
    val second: AnnualLiturgyExcerpt?,
)
internal data class AnnualLiturgyDay(
    val celebration: String,
    val primary: String,
    val forms: List<AnnualLiturgyForm>,
)

internal fun parseAnnualLiturgy(json: String, year: Int): Map<String, AnnualLiturgyDay> {
    val bundle = JSONObject(json)
    require(bundle.getInt("schema") == 1 && bundle.getInt("ano") == year)
    require(bundle.getString("edicao") == BPM_LITURGY_EDITION)
    require(bundle.getString("autorizacao").isNotBlank())
    val entries = bundle.getJSONArray("dias")
    val expected = Year.of(year).length()
    require(entries.length() == expected)
    val days = buildMap {
        repeat(entries.length()) { index ->
            val entry = entries.getJSONObject(index)
            val iso = entry.getString("data")
            require(iso !in this)
            val forms = entry.getJSONArray("formularios")
            val primary = entry.getString("principal")
            val parsedForms = List(forms.length()) { formIndex ->
                val form = forms.getJSONObject(formIndex)
                require(form.has("segunda"))
                AnnualLiturgyForm(
                    id = form.getString("id").also { require(it.isNotBlank()) },
                    name = form.getString("nome").also { require(it.isNotBlank()) },
                    first = form.getJSONObject("primeira").excerpt(),
                    second = if (form.isNull("segunda")) null else form.getJSONObject("segunda").excerpt(),
                )
            }
            require(parsedForms.map { it.id }.distinct().size == parsedForms.size)
            require(parsedForms.any { it.id == primary })
            put(iso, AnnualLiturgyDay(entry.getString("celebracao"), primary, parsedForms))
        }
    }
    require((1..expected).all { LocalDate.ofYearDay(year, it).toString() in days })
    return days
}

private fun JSONObject.excerpt(): AnnualLiturgyExcerpt {
    val ref = getString("referencia").trim()
    val text = getString("texto").trim()
    require(ref.isNotEmpty() && text.isNotEmpty() && ref != text)
    return AnnualLiturgyExcerpt(ref, text)
}

private fun AssetManager.readAnnualLiturgy(year: Int): Map<String, AnnualLiturgyDay>? {
    return try {
        val json = open("leituras/$year.json").bufferedReader().use { it.readText() }
        parseAnnualLiturgy(json, year)
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: JSONException) {
        null
    }
}

@Composable
internal fun rememberAnnualLiturgyDay(date: LocalDate, celebration: String?): AnnualLiturgyDay? {
    if (date.year !in 2026..2027 || celebration == null) return null
    val assets = LocalContext.current.assets
    val year = date.year
    // Key by year so a completed data load never leaks into another year.
    return key(assets, year) {
        val days by produceState<Map<String, AnnualLiturgyDay>?>(null, assets, year) {
            value = withContext(Dispatchers.IO) { assets.readAnnualLiturgy(year) }
        }
        days?.get(date.toString())?.takeIf { it.celebration == celebration }
    }
}
