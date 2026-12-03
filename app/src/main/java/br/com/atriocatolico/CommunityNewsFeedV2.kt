package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    // Mantida acima das saídas para detalhe/canal: a posição sobrevive
    // ao retorno no mesmo feed montado; nunca é persistida entre contas.
    val reading = remember(db, uid) { LazyListState() }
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
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("atrio-community-feed"),
        state = reading,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showWelcome) item { LiturgicalWelcome(memberName) }
        item {
            AtrioPreviewPublishHeader(onPublish)
            if (onLegacyForums != null || onLegacySaved != null) Row {
                if (onLegacyForums != null) TextButton(onClick = onLegacyForums) { Text("Fóruns") }
                if (onLegacySaved != null) TextButton(onClick = onLegacySaved) { Text("Salvos") }
            }
            FeedVisualFilters(following = following, questions = questions,
                onRecent = { following = false; visibleCount = 20; reading.requestScrollToItem(0) },
                onFollowing = { following = true; visibleCount = 20; reading.requestScrollToItem(0) },
                onQuestions = { questions = !questions; visibleCount = 20; reading.requestScrollToItem(0) })
            if (searchOpen) OutlinedTextField(search, onTextSearch, label = { Text("Buscar no feed") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(
                enabled = state.status != FeedVisualStatus.LOADING,
                onClick = { reading.requestScrollToItem(0); retry++ },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-feed-refresh"),
            ) { Text("Atualizar feed") }
        }
        items(state.posts, key = { it.id }) { entry ->
            val authorUid = entry.getString("authorUid").orEmpty()
            val author = feedAuthorName(db, authorUid)
            val isChannel = entry.getString("destination") == "channel"
            val channelName = if (isChannel) feedChannelName(db, authorUid) else null
            val createdAt = entry.getTimestamp("createdAt")?.toDate()
            val dateLabel = remember(createdAt) {
                createdAt?.let {
                    java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                        java.util.Locale.forLanguageTag("pt-BR")
                    ).format(it)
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
                FeedVisualState(status, onAction = {
                    when (status) {
                        FeedVisualStatus.ERROR -> retry++
                        FeedVisualStatus.EMPTY_FOLLOWING -> { following = false; visibleCount = 20; reading.requestScrollToItem(0) }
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
