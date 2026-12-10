package br.com.atriocatolico

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val saintDayDate = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
internal fun SaintHaloIcon(modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24f
        val edge = Stroke(width = 1.7f * u, cap = StrokeCap.Round)
        drawOval(color, Offset(7f * u, 2.5f * u), Size(10f * u, 4f * u), style = edge)
        drawCircle(color, 4f * u, Offset(12f * u, 12f * u), style = edge)
        drawArc(color, 190f, 160f, false, Offset(4f * u, 17f * u), Size(16f * u, 12f * u), style = edge)
    }
}

internal data class SaintHomeContent(
    val day: BrazilianLiturgicalObservances.DateEntry?,
    val artwork: DailyArtwork?,
    val notes: Map<String, SaintOfDayContent.Note>,
    val highlight: DailySaintHighlights.Entry?,
) {
    val history: String?
        get() {
            val devotional = highlight
            return if (devotional != null) {
                highlightHistory(devotional, notes)
            } else {
                day?.primary?.title?.let { SaintOfDayContent.forTitle(notes, it)?.history }
            }
        }
}

private fun highlightHistory(entry: DailySaintHighlights.Entry, notes: Map<String, SaintOfDayContent.Note>) =
    (if (entry.reuse) SaintOfDayContent.forTitle(notes, entry.artworkTitle)?.history else null) ?: entry.history

@Composable
internal fun rememberSaintHomeContent(): SaintHomeContent {
    val today = LocalLiturgicalDate.current
    val day = rememberBrazilCalendarYear(today.year)?.getOrNull(today.dayOfYear - 1)
    val context = LocalContext.current
    val loaded by produceState<Pair<DailyArtwork, Map<String, SaintOfDayContent.Note>>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            val assets = context.assets
            val art = DailyArtwork(
                readSaintArtwork(assets, SaintArtworkIndex.ROOT),
                readSaintArtwork(assets, DailySaintHighlights.ROOT), readHighlights(assets),
            )
            val notes = try {
                context.resources.openRawResource(R.raw.santo_do_dia_conteudo)
                    .reader(Charsets.UTF_8).use(SaintOfDayContent::read)
            } catch (_: IOException) {
                emptyMap()
            } catch (_: IllegalArgumentException) {
                emptyMap()
            }
            art to notes
        }
    }
    return remember(today, day, loaded) {
        val art = loaded?.first
        SaintHomeContent(day, art, loaded?.second.orEmpty(), art?.let { it.highlights?.forDay(today, day, it.v2) })
    }
}

@Composable
internal fun SaintOfDayDialog(homeContent: SaintHomeContent? = null, onClose: () -> Unit) {
    val today = LocalLiturgicalDate.current
    val assets = LocalContext.current.assets
    val data = homeContent ?: rememberSaintHomeContent()
    val day = data.day
    val notes = data.notes
    val opening = data.history?.takeIf { DailyHomePreview.teaser(it) != null }
    DailyHomePanel("Santo do Dia", "atrio-saint-screen", "atrio-saint-back", onClose) {
        key(today) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(today.format(saintDayDate), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.testTag("atrio-saint-date"))
                opening?.let {
                Text(it, Modifier.testTag("atrio-saint-introduction"), style = MaterialTheme.typography.bodyLarge)
            }
            val themeDay = LiturgicalCalendarBR.day(today)
                val art = when (themeDay.season) {
                    LiturgicalCalendarBR.Season.ADVENT -> R.drawable.inicio_vitral_advento
                    LiturgicalCalendarBR.Season.CHRISTMAS -> R.drawable.inicio_vitral_natal
                    LiturgicalCalendarBR.Season.LENT -> R.drawable.inicio_vitral_quaresma
                    LiturgicalCalendarBR.Season.TRIDUUM -> R.drawable.inicio_vitral_triduo
                    LiturgicalCalendarBR.Season.EASTER -> R.drawable.inicio_vitral_pascal
                    else -> R.drawable.inicio_vitral_comum
                }
                val collection = data.artwork
                val index = collection?.v2
                val highlight = data.highlight
                if (day == null) {
                    Text("Tempo litúrgico · ${themeDay.season.title}",
                        Modifier.testTag("atrio-saint-tempo-liturgico"),
                        style = MaterialTheme.typography.labelLarge)
                    if (themeDay.feast.isNotBlank()) {
                        Text(themeDay.feast, Modifier.testTag("atrio-saint-celebracao-tematica"),
                            style = MaterialTheme.typography.titleMedium)
                    }
                    Text("A edição detalhada do calendário litúrgico não está disponível para este ano.",
                        style = MaterialTheme.typography.bodyMedium)
                    if (highlight != null) {
                        HorizontalDivider()
                        DailyHighlightCard(assets, collection, highlight, notes, art, historyShown = opening != null)
                    }
                } else {
                    val primary = index?.forTitle(day.primary.title)
                    val hasOptionalArt = day.alternatives.any { index?.forTitle(it.title) != null }
                    if (highlight != null) {
                        if (primary == null) {
                            Text("Liturgia do dia · ${day.primary.rank.label}", Modifier.semantics { heading() },
                                style = MaterialTheme.typography.labelLarge)
                            Text(day.primary.title, Modifier.testTag("atrio-saint-liturgical-title"),
                                style = MaterialTheme.typography.titleMedium)
                        } else {
                            SaintDayEntry(day.primary, notes, optional = false, assets = assets,
                                illustration = primary, members = index?.members(primary).orEmpty(), fallback = null)
                        }
                        HorizontalDivider()
                        DailyHighlightCard(assets, collection, highlight, notes, art, historyShown = opening != null)
                    } else SaintDayEntry(
                        day.primary, notes, optional = false, assets = assets,
                        illustration = primary, members = primary?.let { index?.members(it) }.orEmpty(),
                        fallback = art.takeUnless { hasOptionalArt && primary == null }, historyShown = opening != null,
                    )
                    day.alternatives.forEach { entry ->
                        HorizontalDivider()
                        val illustration = index?.forTitle(entry.title)
                        SaintDayEntry(
                            entry, notes, optional = true, assets = assets,
                            illustration = illustration,
                            members = illustration?.let { index?.members(it) }.orEmpty(),
                            fallback = null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaintDayEntry(
    entry: BrazilianLiturgicalObservances.Observance,
    notes: Map<String, SaintOfDayContent.Note>,
    optional: Boolean,
    assets: AssetManager,
    illustration: SaintArtworkIndex.Art?,
    members: List<SaintArtworkIndex.Art>,
    fallback: Int?,
    historyShown: Boolean = false,
) {
    SaintArtwork(assets, illustration, fallback)
    val note = SaintOfDayContent.forTitle(notes, entry.title)
    Text(if (optional) entry.rank.label else "Celebração principal · ${entry.rank.label}",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(entry.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    if (note != null && !historyShown) {
        Text("História", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(note.history, style = MaterialTheme.typography.bodyLarge)
    }
    val reflection = note?.reflection ?: if (entry.rank == BrazilianLiturgicalObservances.Rank.SUNDAY)
        "Como a alegria do Domingo pode se transformar em cuidado concreto por alguém nesta semana?"
    else "Que pequeno gesto de serviço, oração ou reconciliação posso escolher hoje?"
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Para refletir", style = MaterialTheme.typography.titleMedium)
            Text(reflection, style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (members.isNotEmpty()) {
        var expanded by rememberSaveable(entry.title) { mutableStateOf(false) }
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("atrio-saint-group")) {
            Text(if (expanded) "Ocultar artes individuais" else "Ver artes individuais do grupo")
        }
        if (expanded) {
            for (member in members) {
                Text(member.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                SaintArtwork(assets, member, fallback = null)
            }
        }
    }
}

internal data class DailyArtwork(
    val v2: SaintArtworkIndex?,
    val highlightsArt: SaintArtworkIndex?,
    val highlights: DailySaintHighlights?,
)

internal fun readHighlights(assets: AssetManager): DailySaintHighlights? = try {
    assets.open(DailySaintHighlights.ROOT + "destaques.tsv").reader(Charsets.UTF_8)
        .use(DailySaintHighlights::read)
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: DateTimeParseException) {
    null
}

@Composable
private fun DailyHighlightCard(
    assets: AssetManager, collection: DailyArtwork?, entry: DailySaintHighlights.Entry,
    notes: Map<String, SaintOfDayContent.Note>, fallback: Int, historyShown: Boolean,
) {
    val art = if (entry.reuse) collection?.v2?.forTitle(entry.artworkTitle)
        else collection?.highlightsArt?.forTitle(entry.artworkTitle)
    val note = if (entry.reuse) SaintOfDayContent.forTitle(notes, entry.artworkTitle) else null
    val history = highlightHistory(entry, notes)
    val reflection = note?.reflection ?: entry.reflection
    Text("Santo em destaque", Modifier.testTag("atrio-saint-devotional").semantics { heading() },
        style = MaterialTheme.typography.titleLarge)
    Text("Recordação devocional · não substitui a liturgia do dia",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SaintArtwork(assets, art, fallback,
        if (entry.reuse) SaintArtworkIndex.ROOT else DailySaintHighlights.ROOT)
    Text(entry.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    if (!historyShown && history.isNotBlank()) {
        Text("História", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(history, style = MaterialTheme.typography.bodyLarge)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Para refletir", style = MaterialTheme.typography.titleMedium)
            Text(reflection.ifBlank { "Que gesto de caridade posso praticar hoje?" },
                style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (entry.source.isNotBlank()) {
        val uri = LocalUriHandler.current
        TextButton(onClick = {
            try { uri.openUri(entry.source) } catch (_: IllegalArgumentException) { }
        }) { Text("Fonte da recordação") }
    }
}

internal fun readSaintArtwork(assets: AssetManager, root: String): SaintArtworkIndex? = try {
    assets.open(root + "indice.tsv").reader(Charsets.UTF_8)
        .use(SaintArtworkIndex::read)
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

@Composable
private fun SaintArtwork(
    assets: AssetManager, art: SaintArtworkIndex.Art?, fallback: Int?, root: String = SaintArtworkIndex.ROOT,
) {
    // A chave evita manter o bitmap anterior ao mudar a data ou o membro em exibição.
    key(root, art?.id) {
        val bitmap by produceState<Bitmap?>(null, assets) {
            if (art != null) value = withContext(Dispatchers.IO) {
                try {
                    val bytes = art.readBytes(assets.open(root + art.file))
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } catch (_: IOException) {
                    null
                }
            }
        }
        val loaded = bitmap
        val frame = Modifier.fillMaxWidth().aspectRatio(448f / 290f).clip(MaterialTheme.shapes.large)
        if (loaded != null && art != null) {
            val pixels = remember(loaded) { loaded.asImageBitmap() }
            // O nome da celebração ou do membro já é anunciado pelo título adjacente.
            Image(pixels, null, frame.testTag("atrio-saint-art-${art.id}"), contentScale = ContentScale.Crop)
        } else if (fallback != null) {
            Image(painterResource(fallback), null, frame.testTag("atrio-saint-season-art"), contentScale = ContentScale.Crop)
        }
    }
}
