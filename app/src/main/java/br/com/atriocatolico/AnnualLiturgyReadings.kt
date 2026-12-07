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
import java.security.MessageDigest
import java.time.LocalDate
import java.time.Year

internal const val BPM_LITURGY_EDITION = "Bíblia Portuguesa Mundial"

internal data class AnnualLiturgyExcerpt(
    val reference: String,
    val text: String,
    val bpmReference: String? = null,
    val equivalentNote: String? = null,
)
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

private const val LITURGY_SCHEMA = 2

internal fun parseLiturgyCatalog(json: String): Map<String, String> {
    val catalog = JSONObject(json)
    require(catalog.get("schema") == LITURGY_SCHEMA)
    require(catalog.getString("edicao") == BPM_LITURGY_EDITION)
    require(catalog.getString("autorizacao").isNotBlank())
    val entries = catalog.getJSONObject("recortes")
    val digest = MessageDigest.getInstance("SHA-256")
    return buildMap {
        entries.keys().forEach { id ->
            val body = entries.get(id) as? String ?: throw IllegalArgumentException("Recorte inválido")
            require(body.isNotBlank())
            val expected = digest.digest(body.toByteArray(Charsets.UTF_8))
                .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
            require(id == expected)
            put(id, body)
        }
    }
}

internal fun parseAnnualLiturgy(json: String, year: Int, catalog: Map<String, String>): Map<String, AnnualLiturgyDay> {
    val bundle = JSONObject(json)
    require(bundle.get("schema") == LITURGY_SCHEMA && bundle.get("ano") == year)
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
                    first = form.getJSONObject("primeira").excerpt(catalog),
                    second = if (form.isNull("segunda")) null else form.getJSONObject("segunda").excerpt(catalog),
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

private fun JSONObject.excerpt(catalog: Map<String, String>): AnnualLiturgyExcerpt {
    val ref = getString("referencia").trim()
    require(!has("texto"))
    val text = requireNotNull(catalog[getString("recorte")])
    require(ref.isNotEmpty() && text.isNotBlank() && ref != text.trim())
    val note = optString("nota_recorte").takeIf { it.isNotBlank() }
    val bpm = if (note != null) getString("referencia_bpm").also { require(it.isNotBlank()) } else null
    return AnnualLiturgyExcerpt(ref, text, bpm, note)
}

private fun AssetManager.readAnnualLiturgy(year: Int): Map<String, AnnualLiturgyDay>? {
    return try {
        val json = open("leituras/$year.json").bufferedReader().use { it.readText() }
        val catalog = open("leituras/catalogo.json").bufferedReader().use { parseLiturgyCatalog(it.readText()) }
        parseAnnualLiturgy(json, year, catalog)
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
