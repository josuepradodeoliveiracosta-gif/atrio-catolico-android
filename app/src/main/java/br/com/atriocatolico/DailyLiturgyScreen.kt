package br.com.atriocatolico

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val liturgyDateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
private const val cnbbLiturgyUrl = "https://www.cnbb.org.br/liturgia-diaria/"

@Composable
internal fun DailyLiturgyBookIcon(color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Canvas(Modifier.size(23.dp)) {
        val u = size.width / 24f
        val book = Path().apply {
            moveTo(12 * u, 6 * u)
            quadraticBezierTo(8 * u, 3 * u, 3 * u, 5 * u)
            lineTo(3 * u, 18 * u)
            quadraticBezierTo(8 * u, 16 * u, 12 * u, 20 * u)
            quadraticBezierTo(16 * u, 16 * u, 21 * u, 18 * u)
            lineTo(21 * u, 5 * u)
            quadraticBezierTo(16 * u, 3 * u, 12 * u, 6 * u)
            close()
            moveTo(12 * u, 6 * u)
            lineTo(12 * u, 20 * u)
        }
        drawPath(book, color, style = Stroke(width = 1.65f * u, join = StrokeJoin.Round))
    }
}

@Composable
internal fun DailyLiturgyDialog(
    annualReading: @Composable (LocalDate, String?) -> AnnualLiturgyDay? =
        { date, celebration -> rememberAnnualLiturgyDay(date, celebration) },
    onClose: () -> Unit,
) {
    val today = LocalLiturgicalDate.current
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = selectedEpoch?.let(LocalDate::ofEpochDay) ?: today
    val entry = rememberBrazilCalendarYear(date.year)?.getOrNull(date.dayOfYear - 1)
    val annual = annualReading(date, entry?.primary?.title)
    val references = remember(date, entry) { DailyMassReferences.lookup(date, entry?.primary?.title) }
    val themeDay = remember(date) { LiturgicalCalendarBR.day(date) }
    val liturgicalPalette = liturgicalColors(themeDay, isSystemInDarkTheme())
    val uri = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    fun select(next: LocalDate) {
        selectedEpoch = if (next == today) null else next.toEpochDay()
        linkFailed = false
    }
    FeedEditorialTheme {
        DailyHomePanel("Liturgia do Dia", "atrio-liturgy-screen", "atrio-liturgy-back", onClose,
            bottomAligned = true) {
            key(date) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        DailyLiturgyBookIcon()
                        Text("Leituras do dia", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Text(date.format(liturgyDateFormat), Modifier.testTag("atrio-liturgy-date"),
                        style = MaterialTheme.typography.labelLarge)
                    Text(entry?.primary?.title ?: themeDay.feast.ifBlank { themeDay.season.title },
                        Modifier.testTag("atrio-liturgy-title").semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall)
                    if (annual == null) {
                        Surface(color = liturgicalPalette.primaryContainer,
                            contentColor = liturgicalPalette.onPrimaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(themeDay.season.title, Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        if (entry == null) Text("Calendário temático. Edição litúrgica detalhada indisponível para esta data.",
                            Modifier.testTag("atrio-liturgy-thematic"))
                        DailyHomePreview.liturgyIntro(date, entry?.primary?.title)?.let { introduction ->
                            Text(introduction, Modifier.testTag("atrio-liturgy-introduction"),
                                style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    HorizontalDivider()
                    LiturgyDateControls(date == today, { select(date.minusDays(1)) },
                        { select(today) }, { select(date.plusDays(1)) })
                    HorizontalDivider()
                    if (annual != null) {
                        AnnualLiturgySections(annual)
                    } else {
                        Text("Leituras da Missa", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                        if (references == null) {
                            Text("Referências ainda não disponíveis para esta data no Átrio.",
                                Modifier.testTag("atrio-liturgy-readings-unavailable"))
                        } else {
                            LiturgyReference(DailyFeedChapter.FIRST.label, references.first, "first")
                            LiturgyReference("Salmo", references.psalm, "psalm")
                            references.second?.let { LiturgyReference(DailyFeedChapter.SECOND.label, it, "second") }
                            LiturgyReference("Evangelho", references.gospel, "gospel")
                            TextButton(onClick = {
                                linkFailed = try { uri.openUri(references.source); false }
                                catch (_: IllegalArgumentException) { true }
                            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fonte das referências") }
                        }
                        OutlinedButton(onClick = {
                            linkFailed = try { uri.openUri(cnbbLiturgyUrl); false } catch (_: IllegalArgumentException) { true }
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-liturgy-cnbb")) {
                            Text("Consultar na CNBB")
                        }
                        Text("Site externo. Requer internet; confirme a data no portal.")
                        if (linkFailed) Text("Não foi possível abrir a CNBB. Tente novamente.")
                    }
                }
            }
        }
    }
}


@Composable
private fun LiturgyDateControls(isToday: Boolean, previous: () -> Unit, today: () -> Unit, next: () -> Unit) {
    val previousButton: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(previous, modifier.heightIn(min = 48.dp).testTag("atrio-liturgy-previous"),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
            Text("Dia anterior", textAlign = TextAlign.Center)
        }
    }
    val todayButton: @Composable (Modifier) -> Unit = { modifier ->
        FilledTonalButton(today, modifier.heightIn(min = 48.dp).testTag("atrio-liturgy-today"),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            colors = if (isToday) ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            ) else ButtonDefaults.filledTonalButtonColors()) { Text("Hoje", textAlign = TextAlign.Center) }
    }
    val nextButton: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(next, modifier.heightIn(min = 48.dp).testTag("atrio-liturgy-next"),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
            Text("Próximo dia", textAlign = TextAlign.Center)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 305.dp || LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                previousButton(Modifier.fillMaxWidth())
                todayButton(Modifier.fillMaxWidth())
                nextButton(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                previousButton(Modifier.weight(1f))
                todayButton(Modifier.weight(0.72f))
                nextButton(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AnnualLiturgySections(day: AnnualLiturgyDay) {
    var formId by rememberSaveable(day.celebration, day.primary) { mutableStateOf(day.primary) }
    val form = day.forms.firstOrNull { it.id == formId } ?: day.forms.first { it.id == day.primary }
    if (day.forms.size > 1) {
        var showForms by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(
                onClick = { showForms = true },
                modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-liturgy-form-choice"),
            ) { Text(form.name) }
            DropdownMenu(expanded = showForms, onDismissRequest = { showForms = false }) {
                day.forms.forEach { choice ->
                    DropdownMenuItem(text = { Text(choice.name) }, onClick = {
                        formId = choice.id
                        showForms = false
                    })
                }
            }
        }
    }
    key(form.id) { AnnualLiturgyReadingText(form) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AnnualLiturgyReadingText(form: AnnualLiturgyForm, tagPrefix: String = "atrio-liturgy") {
    val firstHeading = remember { BringIntoViewRequester() }
    val secondHeading = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val second = form.second
    if (second != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { scope.launch { firstHeading.bringIntoView() } },
                label = { Text(DailyFeedChapter.FIRST.label) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("$tagPrefix-jump-first"))
            AssistChip(onClick = { scope.launch { secondHeading.bringIntoView() } },
                label = { Text(DailyFeedChapter.SECOND.label) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("$tagPrefix-jump-second"))
        }
    }
    DailyLiturgyEditorialReading(form.first, "first", DailyFeedChapter.FIRST.label, teaser = false, prefix = tagPrefix,
        headingModifier = Modifier.bringIntoViewRequester(firstHeading))
    if (second != null) {
        HorizontalDivider()
        DailyLiturgyEditorialReading(second, "second", DailyFeedChapter.SECOND.label, teaser = false, prefix = tagPrefix,
            headingModifier = Modifier.bringIntoViewRequester(secondHeading))
    }
    Text(BPM_LITURGY_EDITION, Modifier.testTag("$tagPrefix-edition"),
        style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun LiturgyReference(
    label: String,
    reference: String,
    key: String,
) {
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-liturgy-reading-$key")) {
        Column(Modifier.padding(12.dp)) {
            Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            Text(dailyLiturgyDisplayReference(reference), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
