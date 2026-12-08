package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuestionsMuralScreen(
    db: FirebaseFirestore,
    uid: String,
    blockedMembers: Set<String>,
    onBack: () -> Unit,
) {
    var filter by rememberSaveable(uid) { mutableStateOf(MuralFilter.RECENT) }
    var selected by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var editing by rememberSaveable(uid) { mutableStateOf(false) }
    var limit by rememberSaveable(uid) { mutableStateOf(20) }
    var retry by remember(uid) { mutableStateOf(0) }
    var refreshing by remember(uid) { mutableStateOf(false) }
    val reading = rememberLazyListState()
    val back: () -> Unit = {
        when {
            selected != null -> { selected = null; retry++ }
            editing -> editing = false
            else -> onBack()
        }
    }
    BackHandler(onBack = back)
    if (editing) {
        LazyColumn(Modifier.fillMaxSize().testTag("atrio-mural-editor"),
            contentPadding = PaddingValues(16.dp)) {
            item { MuralHeading("Fazer uma pergunta", back) }
            item {
                ProfilePublicationComposer(db, uid, initiallyOpen = true, questionOnly = true,
                    onExit = { editing = false; retry++ })
            }
        }
        return
    }
    val state = observeCommunityFeed(db, uid, blockedMembers, following = false,
        questions = true, visibleCount = limit, retry = retry, detailOpen = selected != null,
        searchOpen = false, search = "")
    val detail = selected
    if (detail != null) {
        key(uid, detail) {
            FeedPublicationDetail(db, uid, detail, state.friends, blockedMembers,
                onBack = back, v2Image = true, fromMural = true)
        }
        return
    }

    val loading = state.status == FeedVisualStatus.LOADING
    LaunchedEffect(refreshing, loading) { if (!loading) refreshing = false }
    val counts = remember(db, uid, retry) { mutableStateMapOf<String, Long?>() }
    state.posts.forEach { post ->
        key(post.id) {
            ObserveMuralAnswers(post, retry, uid) { counts[post.id] = it }
        }
    }
    val matching = state.posts.filter { filter.includes(counts[it.id]) }
    val countsPending = filter != MuralFilter.RECENT && state.posts.any { !counts.containsKey(it.id) }
    val countsFailed = state.posts.any { counts.containsKey(it.id) && counts[it.id] == null }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = {
        if (!refreshing && !loading) { refreshing = true; retry++ }
    }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().testTag("atrio-mural"), state = reading,
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "header") { MuralHeading("Mural de perguntas", back) }
            item(key = "compose") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Um espaço para perguntar e partilhar respostas.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { editing = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-mural-ask")) {
                        Text("Fazer uma pergunta")
                    }
                    MuralFilterRow(filter) {
                        filter = it
                        reading.requestScrollToItem(0)
                    }
                }
            }
            items(matching, key = { "question:${it.id}" }) { post ->
                val count = counts[post.id]
                val summary = when (count) {
                    null -> if (counts.containsKey(post.id)) "Respostas indisponíveis" else "Consultando respostas…"
                    0L -> "Sem respostas"
                    1L -> "1 resposta"
                    else -> "$count respostas"
                }
                OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-mural-question")
                    .clickable(role = Role.Button, onClick = { selected = post.id })) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(post.getString("title").orEmpty(), style = MaterialTheme.typography.titleMedium)
                        Text(summary, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val status = when {
                state.status == FeedVisualStatus.ERROR -> "Não foi possível carregar todas as perguntas. Puxe para baixo para tentar novamente."
                countsPending || loading -> "Carregando perguntas…"
                matching.isEmpty() && countsFailed -> "Não foi possível conferir todas as respostas. Puxe para baixo para tentar novamente."
                matching.isEmpty() && state.canLoadMore -> "Nenhuma pergunta neste filtro nas páginas carregadas."
                matching.isEmpty() -> "Nenhuma pergunta neste filtro."
                else -> null
            }
            if (status != null) item(key = "status") {
                Text(status, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (state.canLoadMore) item(key = "more") {
                OutlinedButton(onClick = { limit += 20 }, modifier = Modifier.fillMaxWidth()) {
                    Text("Carregar mais perguntas")
                }
            }
        }
    }
}

@Composable
private fun MuralHeading(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
internal fun MuralFilterRow(selected: MuralFilter, onSelect: (MuralFilter) -> Unit) = FeedEditorialTheme {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("atrio-mural-filter-row")) {
        val stacked = maxWidth < 320.dp || LocalDensity.current.fontScale > 1.3f
        val tabs: @Composable () -> Unit = {
            MuralFilter.entries.forEach { filter ->
                val active = filter == selected
                Tab(
                    selected = active,
                    onClick = { onSelect(filter) },
                    modifier = (if (stacked) Modifier.fillMaxWidth() else Modifier)
                        .heightIn(min = 48.dp).testTag("atrio-mural-filter-${filter.name}"),
                    selectedContentColor = colors.primary,
                    unselectedContentColor = colors.onSurfaceVariant,
                ) {
                    Text(
                        text = filter.label,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                    // Na versão empilhada, cada aba conserva o indicador sem cortar o texto.
                    if (stacked && active) HorizontalDivider(thickness = 3.dp, color = colors.primary)
                }
            }
        }
        if (stacked) {
            Column(Modifier.fillMaxWidth().selectableGroup()) { tabs() }
        } else {
            TabRow(selectedTabIndex = selected.ordinal, containerColor = colors.background,
                contentColor = colors.primary) { tabs() }
        }
    }
}

// Somente para perguntas da página QA carregada. Sem consulta global,
// sem persistir contadores ou duplicar respostas no Firestore.
@Composable
private fun ObserveMuralAnswers(post: DocumentSnapshot, retry: Int, uid: String, onCount: (Long?) -> Unit) {
    DisposableEffect(post.reference, retry, uid) {
        var active = true
        val registration = post.reference.collection("comments")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (active) {
                    if (error != null) onCount(null)
                    else if (snapshot != null && !snapshot.metadata.isFromCache &&
                        !snapshot.metadata.hasPendingWrites()) {
                        onCount(snapshot.documents.count { it.getBoolean("removed") != true }.toLong())
                    }
                }
            }
        onDispose {
            active = false
            registration.remove()
        }
    }
}
