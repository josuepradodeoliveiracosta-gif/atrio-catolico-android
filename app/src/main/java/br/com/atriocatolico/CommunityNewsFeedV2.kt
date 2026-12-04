package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommunityNewsFeedV2(
    db: FirebaseFirestore,
    uid: String,
    memberName: String,
    blockedMembers: Set<String>,
    searchOpen: Boolean,
    onTextSearch: (String) -> Unit,
    search: String,
    onPublish: () -> Unit,
    onAuthor: (String, String) -> Unit,
    onLegacyForums: (() -> Unit)? = null,
    onLegacySaved: (() -> Unit)? = null,
) {
    // O SaveableStateProvider do Início é separado por UID: restaura a leitura ao trocar de aba.
    val reading = rememberSaveable(db, uid, saver = LazyListState.Saver) { LazyListState() }
    var following by rememberSaveable(uid) { mutableStateOf(false) }
    var questions by rememberSaveable(uid) { mutableStateOf(false) }
    var visibleCount by rememberSaveable(uid) { mutableStateOf(20) }
    var retry by remember(uid) { mutableStateOf(0) }
    var detail by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var channel by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    val state = observeCommunityFeed(
        db = db, uid = uid, blockedMembers = blockedMembers,
        following = following, questions = questions, visibleCount = visibleCount,
        retry = retry, detailOpen = detail != null, searchOpen = searchOpen, search = search,
    )

    BackHandler(enabled = detail != null || channel != null) {
        if (detail != null) detail = null else channel = null
    }
    if (detail != null) {
        key(db, uid, detail) {
            FeedPublicationDetail(db, uid, detail!!, state.friends, blockedMembers, onBack = { detail = null }, v2Image = true)
        }
        return
    }
    if (channel != null) {
        val owner = channel!!
        val name = feedAuthorName(db, owner)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TextButton(onClick = { channel = null }) { Text("Voltar ao feed") } }
            if (owner !in blockedMembers) item { ProfileChannel(db, owner, uid, name) }
        }
        return
    }

    val showWelcome by welcomePreference(uid)
    var refreshing by remember(uid) { mutableStateOf(false) }
    val loading = state.status == FeedVisualStatus.LOADING
    LaunchedEffect(refreshing, loading) {
        if (!loading) refreshing = false
    }
    val refresh = {
        if (!loading && !refreshing) {
            refreshing = true
            retry++
        }
    }
    val resetFiltersPage = {
        visibleCount = 20
        reading.requestScrollToItem(if (showWelcome) 1 else 0)
    }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("atrio-community-feed"),
            state = reading,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showWelcome) item(key = "inicio-welcome") { LiturgicalWelcome(memberName, compact = true) }
            item(key = "inicio-controls") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeedVisualHeader(onPublish, refresh, refreshEnabled = !loading && !refreshing)
                    if (onLegacyForums != null || onLegacySaved != null) Row {
                        if (onLegacyForums != null) TextButton(onClick = onLegacyForums) { Text("Fóruns") }
                        if (onLegacySaved != null) TextButton(onClick = onLegacySaved) { Text("Salvos") }
                    }
                    FeedVisualFilters(
                        following = following, questions = questions,
                        onRecent = { if (following) { following = false; resetFiltersPage() } },
                        onFollowing = { if (!following) { following = true; resetFiltersPage() } },
                        onQuestions = { questions = !questions; resetFiltersPage() },
                    )
                    if (searchOpen) OutlinedTextField(
                        search, onTextSearch, label = { Text("Buscar no feed") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            items(state.posts, key = { "inicio-post:${it.id}" }) { entry ->
                val authorUid = entry.getString("authorUid").orEmpty()
                val author = feedAuthorName(db, authorUid)
                val isChannel = entry.getString("destination") == "channel"
                val channelName = if (isChannel) feedChannelName(db, authorUid) else null
                val createdAt = entry.getTimestamp("createdAt")?.toDate()
                val dateLabel = remember(createdAt) {
                    createdAt?.let {
                        java.text.SimpleDateFormat("dd/MM/yyyy 'às' HH:mm",
                            java.util.Locale.forLanguageTag("pt-BR")).format(it)
                    }
                }
                FeedVisualCard(
                    author = author, authorEnabled = authorUid.isNotEmpty(),
                    channelName = if (isChannel) channelName ?: "Canal" else null,
                    dateLabel = dateLabel,
                    title = entry.getString("title").orEmpty(),
                    body = entry.getString("body").orEmpty(),
                    question = entry.getString("format") == "question",
                    onAuthor = { onAuthor(authorUid, author) },
                    onChannel = { channel = authorUid },
                    onOpen = { detail = entry.id },
                    media = { if (entry.getBoolean("hasImage") == true) FeedCardImage(entry, uid) },
                )
            }
            state.status?.let { status ->
                item {
                    FeedVisualState(status, onlyQuestions = questions, onAction = {
                        when (status) {
                            FeedVisualStatus.ERROR -> retry++
                            FeedVisualStatus.EMPTY_FOLLOWING -> {
                                if (questions) questions = false else following = false
                                resetFiltersPage()
                            }
                            FeedVisualStatus.LOADING, FeedVisualStatus.EMPTY -> Unit
                        }
                    })
                }
            }
            if (state.canLoadMore) item {
                OutlinedButton(onClick = { visibleCount += 20 },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Carregar mais") }
            }
        }
    }
}
