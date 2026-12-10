package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import java.text.BreakIterator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

internal const val DAILY_LITURGY_FEED_SLOT = "inicio-liturgia-post"

internal fun FirebaseFirestore.dailyLiturgyReceipt(uid: String): DocumentReference =
    document("users/$uid/private/daily_liturgy_feed")

@Stable
internal class DailyLiturgyFeedSession {
    var shownDay by mutableStateOf<Long?>(null)
        private set
    var claimingDay by mutableStateOf<Long?>(null)
        private set
    var deniedDay by mutableStateOf<Long?>(null)
        private set
    var generation by mutableIntStateOf(0)
        private set

    fun leave() {
        generation++
        shownDay = null
        claimingDay = null
        deniedDay = null
    }

    fun reserve(ref: DocumentReference, day: Long, mayReveal: () -> Boolean) {
        if (shownDay == day || claimingDay == day || deniedDay == day) return
        val token = generation
        claimingDay = day
        ref.firestore.runTransaction { tx ->
            val previous = tx.get(ref).getLong("epochDay")
            if (previous != null && previous >= day) return@runTransaction false
            tx.set(ref, mapOf("epochDay" to day))
            true
        }.addOnCompleteListener { result ->
            if (generation != token || claimingDay != day) return@addOnCompleteListener
            claimingDay = null
            if (result.isSuccessful && result.result == true && mayReveal()) shownDay = day
            else if (result.isSuccessful) deniedDay = day
            // Uma falha não concede a exibição. Reentrada da posição ou retomada
            // da observação confirmada volta a habilitar uma tentativa.
        }
    }
}

@Composable
internal fun rememberDailyLiturgyFeedSession(uid: String): DailyLiturgyFeedSession {
    val session = remember(uid) { DailyLiturgyFeedSession() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, session) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) session.leave()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return session
}

@Composable
internal fun rememberDailyLiturgyUnseen(ref: DocumentReference, day: Long, generation: Int): Boolean {
    var unseen by remember(ref, day, generation) { mutableStateOf(false) }
    DisposableEffect(ref, day, generation) {
        val listener = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            unseen = error == null && snapshot != null && !snapshot.metadata.isFromCache &&
                !snapshot.metadata.hasPendingWrites() && (snapshot.getLong("epochDay") ?: Long.MIN_VALUE) < day
        }
        onDispose { listener.remove() }
    }
    return unseen
}

private val dailyFeedLocale = Locale.forLanguageTag("pt-BR")
private val readingSpaces = Regex("\\s+")

internal fun dailyLiturgyTeaser(text: String): String {
    val clean = text.trim().replace(readingSpaces, " ")
    if (clean.length <= 148) return clean
    val firstSentence = BreakIterator.getSentenceInstance(dailyFeedLocale).apply { setText(clean) }.next()
    if (firstSentence in 45..148) return clean.take(firstSentence).trimEnd() + " […]"
    val word = BreakIterator.getWordInstance(dailyFeedLocale).apply { setText(clean) }
    val end = word.preceding(149).takeIf { it > 0 } ?: run {
        BreakIterator.getCharacterInstance(dailyFeedLocale).apply { setText(clean) }.preceding(149)
    }
    return clean.take(end.coerceAtLeast(0)).trimEnd() + " […]"
}

internal enum class DailyFeedChapter(val key: String, val label: String) {
    FIRST("first", "Primeira Leitura"),
    SECOND("second", "Segunda Leitura"),
    SAINT("saint", "Santo do Dia"),
}

internal data class DailyFeedChapterEntry(
    val kind: DailyFeedChapter,
    val title: String?,
    val reference: String? = null,
    val unavailable: String? = null,
)

internal fun dailyFeedChapters(form: AnnualLiturgyForm, saintTitle: String?): List<DailyFeedChapterEntry> {
    fun reading(kind: DailyFeedChapter, value: AnnualLiturgyExcerpt?): DailyFeedChapterEntry = when {
        value == null -> DailyFeedChapterEntry(kind, null, unavailable = "Não há Segunda Leitura nesta celebração")
        value.reference.isBlank() || value.text.isBlank() ->
            DailyFeedChapterEntry(kind, null, unavailable = "${kind.label} indisponível")
        else -> DailyFeedChapterEntry(kind, dailyLiturgyEditorialTitle(value.reference),
            dailyLiturgyDisplayReference(value.reference))
    }
    return listOf(
        reading(DailyFeedChapter.FIRST, form.first),
        reading(DailyFeedChapter.SECOND, form.second),
        saintTitle?.takeIf { it.isNotBlank() }?.let { DailyFeedChapterEntry(DailyFeedChapter.SAINT, it) }
            ?: DailyFeedChapterEntry(DailyFeedChapter.SAINT, null, unavailable = "Santo do Dia indisponível"),
    )
}

private val editorialFeedDate = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", dailyFeedLocale)
private fun dailyLiturgyDateLabel(date: LocalDate): String =
    date.format(editorialFeedDate).replaceFirstChar { it.titlecase(dailyFeedLocale) }

@Composable
internal fun DailyLiturgyFeedCard(
    date: LocalDate,
    day: AnnualLiturgyDay,
    form: AnnualLiturgyForm,
    saintTitle: String?,
    focus: (DailyFeedChapter) -> FocusRequester,
    onOpen: (DailyFeedChapter) -> Unit,
) {
    val chapters = remember(form, saintTitle) { dailyFeedChapters(form, saintTitle) }
    val palette = MaterialTheme.colorScheme
    val gold = atrioSemanticColors.editorialAction
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-daily-readings-post"),
        colors = CardDefaults.outlinedCardColors(containerColor = palette.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DailyLiturgyBookIcon()
                Column(Modifier.weight(1f)) {
                    Text("Liturgia do Dia", style = MaterialTheme.typography.labelLarge)
                    Text(dailyLiturgyDateLabel(date), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(day.celebration, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text("Escolha um capítulo para ler.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            chapters.forEach { entry ->
                val kind = entry.kind
                val row = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("atrio-daily-chapter-${kind.key}")
                if (entry.unavailable != null) {
                    Column(row.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(kind.label, style = MaterialTheme.typography.labelLarge)
                        Text(entry.unavailable, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Button(
                        onClick = { onOpen(kind) },
                        modifier = row.focusRequester(focus(kind)),
                        // A cápsula padrão recorta as letras dos cantos com fonte ampliada.
                        shape = RoundedCornerShape(14.dp),
                        colors = atrioEditorialButtonColors(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (kind == DailyFeedChapter.SAINT) SaintHaloIcon(color = gold)
                        else DailyLiturgyBookIcon(color = gold)
                        Column(Modifier.weight(1f).padding(start = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(kind.label, style = MaterialTheme.typography.labelLarge)
                            entry.title?.let {
                                Text(it, Modifier.testTag("atrio-daily-readings-card-title-${kind.key}"),
                                    style = MaterialTheme.typography.titleSmall)
                            }
                            entry.reference?.let {
                                Text(it, Modifier.testTag("atrio-daily-readings-card-reference-${kind.key}"),
                                    style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null,
                            modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DailyLiturgyEditorialReading(
    excerpt: AnnualLiturgyExcerpt,
    key: String,
    label: String,
    teaser: Boolean,
    prefix: String = if (teaser) "atrio-daily-readings-card" else "atrio-daily-readings",
    headingModifier: Modifier = Modifier,
) {
    val title = dailyLiturgyEditorialTitle(excerpt.reference)
    val group = if (teaser) Modifier else Modifier.testTag("$prefix-reading-$key")
    Column(group.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, (if (title == null) headingModifier else Modifier).semantics { if (title == null) heading() },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (title != null) Text(title, headingModifier.testTag("$prefix-title-$key").semantics { heading() },
            style = MaterialTheme.typography.titleLarge)
        Text(dailyLiturgyDisplayReference(excerpt.reference), Modifier.testTag("$prefix-reference-$key"),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (teaser) {
            Text(dailyLiturgyTeaser(excerpt.text), Modifier.testTag("atrio-daily-readings-teaser-$key"),
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else {
            excerpt.equivalentNote?.let { note ->
                Text("Recorte equivalente na BPM: ${excerpt.bpmReference}. $note",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(excerpt.text, Modifier.padding(top = 4.dp).testTag("$prefix-text-$key"),
                style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun DailyLiturgyFeedPanel(
    date: LocalDate,
    day: AnnualLiturgyDay,
    form: AnnualLiturgyForm,
    chapter: DailyFeedChapter? = null,
    onClose: () -> Unit,
) {
    if (chapter == DailyFeedChapter.SAINT || (chapter == DailyFeedChapter.SECOND && form.second == null)) return
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val second = form.second
    FeedEditorialTheme {
        DailyHomePanel(chapter?.label ?: "Aprofundar", "atrio-daily-readings-panel", "atrio-daily-readings-close", onClose,
            closeDescription = "Voltar ao post da Liturgia", bottomAligned = true) {
            if (second != null && chapter == null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(list.firstVisibleItemIndex < 2,
                        onClick = { scope.launch { list.scrollToItem(1) } },
                        label = { Text(DailyFeedChapter.FIRST.label) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("atrio-daily-readings-jump-first"))
                    FilterChip(list.firstVisibleItemIndex >= 2,
                        onClick = { scope.launch { list.scrollToItem(2) } },
                        label = { Text(DailyFeedChapter.SECOND.label) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("atrio-daily-readings-jump-second"))
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("atrio-daily-readings-text-list"),
                state = list, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item("date") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(dailyLiturgyDateLabel(date), style = MaterialTheme.typography.labelLarge)
                        Text(day.celebration, style = MaterialTheme.typography.titleMedium)
                        if (day.forms.size > 1) Text(form.name, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (chapter != DailyFeedChapter.SECOND) item("first") {
                    DailyLiturgyEditorialReading(form.first, "first", DailyFeedChapter.FIRST.label, teaser = false)
                }
                if (second != null && chapter != DailyFeedChapter.FIRST) item("second") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (chapter == null) HorizontalDivider()
                        DailyLiturgyEditorialReading(second, "second", DailyFeedChapter.SECOND.label, teaser = false)
                    }
                }
                item("edition") {
                    Text(BPM_LITURGY_EDITION, Modifier.testTag("atrio-daily-readings-edition"),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
