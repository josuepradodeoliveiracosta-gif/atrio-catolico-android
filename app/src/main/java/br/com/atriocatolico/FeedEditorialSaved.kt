package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import java.time.LocalDate

/** The liturgy is bundled content: store just its date, privately per account on this device. */
@Composable
internal fun rememberSavedLiturgy(uid: String): Pair<List<LocalDate>, (LocalDate) -> Unit> {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("atrio-saved-liturgy", 0) }
    var dates by remember(prefs, uid) {
        mutableStateOf(prefs.getStringSet(uid, emptySet()).orEmpty().mapNotNull {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }.distinct().sortedDescending())
    }
    val toggle: (LocalDate) -> Unit = { date ->
        dates = (if (date in dates) dates - date else dates + date).sortedDescending()
        prefs.edit().putStringSet(uid, dates.map { it.toString() }.toSet()).apply()
    }
    return dates to toggle
}

@Composable
internal fun FeedEditorialSaved(
    db: FirebaseFirestore, uid: String, blocked: Set<String>,
    liturgy: List<LocalDate>, toggleLiturgy: (LocalDate) -> Unit,
    onOpen: (String) -> Unit, onBack: () -> Unit,
) {
    var limit by remember(uid) { mutableStateOf(20L) }
    var retry by remember(uid) { mutableStateOf(0) }
    var ids by remember(db, uid, limit, retry) { mutableStateOf<List<String>?>(null) }
    var failed by remember(db, uid, limit, retry) { mutableStateOf(false) }
    var reading by remember(uid) { mutableStateOf<LocalDate?>(null) }
    val date = reading
    if (date != null) {
        val entry = rememberBrazilCalendarYear(date.year)?.getOrNull(date.dayOfYear - 1)
        val day = rememberAnnualLiturgyDay(date, entry?.primary?.title)
        val form = day?.forms?.firstOrNull { it.id == day.primary }
        if (day != null && form != null) DailyLiturgyFeedPanel(date, day, form) { reading = null }
        else AlertDialog(onDismissRequest = { reading = null },
            title = { Text("Liturgia salva") },
            text = { Text("Carregando as leituras do calendário neste aparelho.") },
            confirmButton = { TextButton(onClick = { reading = null }) { Text("Voltar") } })
    }
    BackHandler { if (reading != null) reading = null else onBack() }
    DisposableEffect(db, uid, limit, retry) {
        val listener = db.collection("feed_post_actions").document(uid).collection("items")
            .whereEqualTo("saved", true).limit(limit)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                failed = error != null
                ids = snapshot?.takeIf { !failed && !it.metadata.isFromCache && !it.metadata.hasPendingWrites() }
                    ?.documents?.map { it.id }
            }
        onDispose { listener.remove() }
    }
    FeedEditorialTheme {
        LazyColumn(Modifier.fillMaxSize().testTag("atrio-editorial-saved"), contentPadding = PaddingValues(16.dp)) {
            item {
                TextButton(onClick = onBack) { Text("Voltar ao feed") }
                Text("Salvos", style = MaterialTheme.typography.headlineSmall)
                Text("Só você vê esta lista.")
                if (failed) TextButton(onClick = { retry++ }) { Text("Tentar carregar publicações novamente") }
                else if (ids == null) Text("Buscando publicações salvas…")
                else if (ids.orEmpty().isEmpty() && liturgy.isEmpty()) Text("Nenhuma publicação salva.")
            }
            items(ids.orEmpty(), key = { "post:$it" }) { id ->
                val post = feedDocument(db, "feed_posts", id)
                val owner = post?.getString("authorUid")
                if (post != null && !post.metadata.hasPendingWrites() && owner != null && owner !in blocked &&
                    post.getBoolean("published") == true && post.getString("format") == "post") {
                    TextButton(onClick = { onOpen(id) }) {
                        Text(post.getString("title")?.takeIf { it.isNotBlank() }
                            ?: post.getString("body")?.take(90)?.takeIf { it.isNotBlank() } ?: "Publicação")
                    }
                }
            }
            if (ids?.size?.toLong() == limit) item {
                TextButton(onClick = { limit += 20 }) { Text("Carregar mais publicações") }
            }
            if (liturgy.isNotEmpty()) item { Text("Liturgias neste aparelho", style = MaterialTheme.typography.titleMedium) }
            items(liturgy, key = { "reading:$it" }) { savedDate ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(onClick = { reading = savedDate }, modifier = Modifier.weight(1f)) {
                        Text("Liturgia · " + savedDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    }
                    TextButton(onClick = { toggleLiturgy(savedDate) }) { Text("Remover") }
                }
            }
        }
    }
}
