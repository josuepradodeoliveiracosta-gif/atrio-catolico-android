package br.com.atriocatolico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.format.DateTimeParseException
import java.util.Locale

private val firstMonth = YearMonth.of(2026, 1)
private val lastMonth = YearMonth.of(2027, 12)
private val brazilLocale = Locale.forLanguageTag("pt-BR")
private val calendarDateFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", brazilLocale)

@Composable
internal fun BrazilianLiturgicalCalendarDialog(
    onClose: () -> Unit,
    today: LocalDate = LocalLiturgicalDate.current,
) {
    val currentMonth = YearMonth.from(today)
    val initial = currentMonth.coerceIn(firstMonth, lastMonth)
    var year by rememberSaveable { mutableIntStateOf(initial.year) }
    var month by rememberSaveable { mutableIntStateOf(initial.monthValue) }
    var scrollToToday by rememberSaveable { mutableStateOf(initial == currentMonth) }
    var todayJump by rememberSaveable { mutableIntStateOf(0) }
    val selected = YearMonth.of(year, month)
    val annualEntries = rememberBrazilCalendarYear(year)
    val entries = remember(annualEntries, selected) {
        annualEntries?.subList(selected.atDay(1).dayOfYear - 1, selected.atEndOfMonth().dayOfYear)
    }
    fun select(value: YearMonth) {
        year = value.year
        month = value.monthValue
        scrollToToday = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
            ) {
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Fechar") }
                Text("Calendário litúrgico", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall)
                Text("Santos e celebrações do rito romano no Brasil · 2026–2027",
                    style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { select(selected.minusMonths(1)) }, enabled = selected > firstMonth) {
                        Text("Anterior")
                    }
                    TextButton(
                        onClick = { select(currentMonth); scrollToToday = true; todayJump++ },
                        enabled = currentMonth in firstMonth..lastMonth,
                    ) { Text("Hoje") }
                    TextButton(onClick = { select(selected.plusMonths(1)) }, enabled = selected < lastMonth) {
                        Text("Próximo")
                    }
                }
                val monthName = selected.month.getDisplayName(TextStyle.FULL, brazilLocale)
                    .replaceFirstChar { it.titlecase(brazilLocale) }
                Text(
                    "$monthName de $year",
                    Modifier.padding(vertical = 8.dp).semantics { heading() }.testTag("atrio-liturgical-month"),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (entries == null) {
                    Text("Não foi possível abrir os dados deste ano.", style = MaterialTheme.typography.bodyMedium)
                } else key(selected, scrollToToday, todayJump) {
                    val first = if (scrollToToday && selected == currentMonth) today.dayOfMonth - 1 else 0
                    LazyColumn(
                        modifier = Modifier.weight(1f).testTag("atrio-liturgical-days"),
                        state = rememberLazyListState(initialFirstVisibleItemIndex = first),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(entries, key = { it.date.toEpochDay() }) { entry ->
                            LiturgicalCalendarDateCard(entry, today == entry.date)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiturgicalCalendarDateCard(entry: BrazilianLiturgicalObservances.DateEntry, today: Boolean) {
    val colors = MaterialTheme.colorScheme
    val dateLabel = entry.date.format(calendarDateFormatter).replaceFirstChar { it.titlecase(brazilLocale) }
    Card(
        Modifier.fillMaxWidth().testTag("atrio-liturgical-date-${entry.date}"),
        colors = CardDefaults.cardColors(
            containerColor = if (today) colors.primaryContainer else colors.surfaceVariant,
            contentColor = if (today) colors.onPrimaryContainer else colors.onSurfaceVariant,
        ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (today) "Hoje · $dateLabel" else dateLabel, Modifier.semantics { heading() },
                style = MaterialTheme.typography.labelLarge)
            Text(entry.primary.title, style = MaterialTheme.typography.titleMedium)
            if (entry.primary.rank != BrazilianLiturgicalObservances.Rank.WEEKDAY &&
                entry.primary.rank != BrazilianLiturgicalObservances.Rank.SUNDAY
            ) {
                Text(entry.primary.rank.label, style = MaterialTheme.typography.labelMedium)
            }
            for (alternative in entry.alternatives) {
                HorizontalDivider(Modifier.padding(top = 4.dp))
                Text(alternative.title, style = MaterialTheme.typography.bodyMedium)
                Text(alternative.rank.label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun rememberBrazilCalendarYear(year: Int): List<BrazilianLiturgicalObservances.DateEntry>? {
    if (year !in firstMonth.year..lastMonth.year) return null
    val resources = LocalContext.current.resources
    return remember(resources, year) {
        val raw = if (year == 2026) R.raw.calendario_br_2026 else R.raw.calendario_br_2027
        try {
            resources.openRawResource(raw).reader(Charsets.UTF_8).use {
                BrazilianLiturgicalObservances.readYear(it, year)
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
