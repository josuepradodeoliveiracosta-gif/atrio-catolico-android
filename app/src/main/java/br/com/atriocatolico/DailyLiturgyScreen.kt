package br.com.atriocatolico

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val liturgyDateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
private const val cnbbLiturgyUrl = "https://www.cnbb.org.br/liturgia-diaria/"

@Composable
internal fun DailyLiturgyBookIcon() {
    val color = MaterialTheme.colorScheme.onSecondaryContainer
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
internal fun DailyLiturgyDialog(onClose: () -> Unit) {
    val today = LocalLiturgicalDate.current
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = selectedEpoch?.let(LocalDate::ofEpochDay) ?: today
    val entry = rememberBrazilCalendarYear(date.year)?.getOrNull(date.dayOfYear - 1)
    val references = remember(date, entry) { DailyMassReferences.lookup(date, entry?.primary?.title) }
    val themeDay = remember(date) { LiturgicalCalendarBR.day(date) }
    val liturgicalPalette = liturgicalColors(themeDay, isSystemInDarkTheme())
    val uri = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    fun select(next: LocalDate) {
        selectedEpoch = if (next == today) null else next.toEpochDay()
        linkFailed = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("atrio-liturgy-screen")) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClose, Modifier.testTag("atrio-liturgy-back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar para Início")
                    }
                    Text("Liturgia do Dia", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                }
                HorizontalDivider()
                key(date) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(date.format(liturgyDateFormat), Modifier.testTag("atrio-liturgy-date"),
                            style = MaterialTheme.typography.labelLarge)
                        Text(entry?.primary?.title ?: themeDay.feast.ifBlank { themeDay.season.title },
                            Modifier.testTag("atrio-liturgy-title").semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall)
                        Surface(color = liturgicalPalette.primaryContainer,
                            contentColor = liturgicalPalette.onPrimaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(themeDay.season.title, Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        if (entry == null) Text("Calendário temático. Edição litúrgica detalhada indisponível para esta data.",
                            Modifier.testTag("atrio-liturgy-thematic"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton({ select(date.minusDays(1)) }, Modifier.weight(1f).heightIn(min = 48.dp)
                                .testTag("atrio-liturgy-previous"), contentPadding = PaddingValues(2.dp)) { Text("Dia anterior") }
                            TextButton({ select(today) }, Modifier.weight(0.7f).heightIn(min = 48.dp)
                                .testTag("atrio-liturgy-today"), contentPadding = PaddingValues(2.dp)) { Text("Hoje") }
                            TextButton({ select(date.plusDays(1)) }, Modifier.weight(1f).heightIn(min = 48.dp)
                                .testTag("atrio-liturgy-next"), contentPadding = PaddingValues(2.dp)) { Text("Próximo dia") }
                        }
                        Text("Leituras da Missa", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                        if (references == null) {
                            Text("Referências ainda não disponíveis para esta data no Átrio.",
                                Modifier.testTag("atrio-liturgy-readings-unavailable"))
                        } else {
                            LiturgyReference("Primeira leitura", references.first, "first")
                            LiturgyReference("Salmo", references.psalm, "psalm")
                            references.second?.let { LiturgyReference("Segunda leitura", it, "second") }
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
private fun LiturgyReference(label: String, reference: String, key: String) {
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-liturgy-reading-$key")) {
        Column(Modifier.padding(12.dp)) {
            Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            Text(reference, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
