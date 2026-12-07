package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
private val dailyFeedDate = DateTimeFormatter.ofPattern("d 'de' MMMM", dailyFeedLocale)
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

@Composable
internal fun DailyLiturgyFeedCard(
    date: LocalDate, day: AnnualLiturgyDay, form: AnnualLiturgyForm, focus: FocusRequester, onOpen: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-daily-readings-post")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Liturgia do dia · Átrio", style = MaterialTheme.typography.labelLarge)
            Text(date.format(dailyFeedDate), style = MaterialTheme.typography.labelMedium)
            Text(day.celebration, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text("Primeira leitura · ${form.first.reference}", style = MaterialTheme.typography.titleSmall)
            Text(dailyLiturgyTeaser(form.first.text), Modifier.testTag("atrio-daily-readings-teaser-first"),
                style = MaterialTheme.typography.bodyMedium)
            form.second?.let { second ->
                Text("Segunda leitura · ${second.reference}", style = MaterialTheme.typography.titleSmall)
                Text(dailyLiturgyTeaser(second.text), Modifier.testTag("atrio-daily-readings-teaser-second"),
                    style = MaterialTheme.typography.bodyMedium)
            }
            val minutes = FeedDepthDraft(day.celebration, form.first.text + "\n" + form.second?.text.orEmpty()).minutes
            FeedDepthAction(minutes, focus, tag = "atrio-daily-readings-open", onClick = onOpen)
        }
    }
}

@Composable
internal fun DailyLiturgyFeedPanel(date: LocalDate, day: AnnualLiturgyDay, form: AnnualLiturgyForm, onClose: () -> Unit) {
    DailyHomePanel("Aprofundar", "atrio-daily-readings-panel", "atrio-daily-readings-close", onClose,
        closeDescription = "Voltar ao post da Liturgia") {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Liturgia do dia · ${date.format(dailyFeedDate)}", style = MaterialTheme.typography.labelLarge)
            Text(day.celebration, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            if (day.forms.size > 1) Text(form.name, style = MaterialTheme.typography.labelMedium)
            AnnualLiturgyReadingText(form, "atrio-daily-readings")
        }
    }
}
