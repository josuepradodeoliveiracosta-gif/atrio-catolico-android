package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

private data class LegacyFeedPage(val documents: List<DocumentSnapshot>, val loading: Boolean, val failed: Boolean)

@Composable
private fun feedPage(query: Query, retry: Int): LegacyFeedPage {
    var page by remember(query, retry) { mutableStateOf(LegacyFeedPage(emptyList(), true, false)) }
    DisposableEffect(query, retry) {
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val confirmedSnapshot = snapshot?.takeUnless { it.metadata.isFromCache }
            page = LegacyFeedPage(
                documents = confirmedSnapshot?.documents.orEmpty(),
                loading = confirmedSnapshot == null && error == null,
                failed = error != null,
            )
        }
        onDispose { registration.remove() }
    }
    return page
}

@Composable
internal fun CommunityNewsFeed(
    db: FirebaseFirestore,
    uid: String,
    memberName: String,
    blockedMembers: Set<String>,
    searchOpen: Boolean,
    onTextSearch: (String) -> Unit,
    search: String,
    onPublish: () -> Unit,
    onAuthor: (String, String) -> Unit,
    qaShopEnabled: Boolean = false,
    navigationPreview: Boolean = false,
    onLegacyForums: (() -> Unit)? = null,
    onLegacySaved: (() -> Unit)? = null,
) {
    var following by rememberSaveable(uid) { mutableStateOf(false) }
    var questions by rememberSaveable(uid) { mutableStateOf(false) }
    var visibleCount by rememberSaveable(uid) { mutableStateOf(20) }
    var retry by remember(uid) { mutableStateOf(0) }
    var detail by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var channel by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var shopOpen by remember(uid, qaShopEnabled, searchOpen) { mutableStateOf(false) }
    if (qaShopEnabled && shopOpen && !searchOpen) {
        QaShopScreen(onClose = { shopOpen = false })
        return
    }
    val friends = mutableSetOf<String>()
    val pages = mutableListOf<LegacyFeedPage>()
    if (!following || detail != null) {
        val edges = remember(db) { db.collectionGroup("feed_friendship_edges") }
        val outgoing = feedPage(edges.whereEqualTo("senderUid", uid), retry)
        val incoming = feedPage(edges.whereEqualTo("recipientUid", uid), retry)
        pages += outgoing
        pages += incoming
        friends += outgoing.documents.filter { it.getString("status") == "accepted" }
            .mapNotNull { it.getString("recipientUid") }
        friends += incoming.documents.filter { it.getString("status") == "accepted" }
            .mapNotNull { it.getString("senderUid") }
        friends.removeAll(blockedMembers)
    }

    fun posts(destination: String): Query {
        var query = db.collection("feed_posts")
            .whereEqualTo("destination", destination)
            .whereEqualTo("published", true)
        if (!following && questions) query = query.whereEqualTo("format", "question")
        return query.orderBy("createdAt", Query.Direction.DESCENDING).limit(visibleCount.toLong())
    }

    val publications = mutableListOf<LegacyFeedPage>()
    if (following) {
        val follows = feedPage(db.collection("feed_following").document(uid).collection("channels"), retry)
        pages += follows
        for (edge in follows.documents.filterNot { it.id in blockedMembers }) {
            key(edge.id) {
                publications += feedPage(posts("channel").whereEqualTo("authorUid", edge.id), retry)
            }
        }
    } else {
        publications += feedPage(posts("channel"), retry)
        for (friend in friends.sorted()) {
            key(friend) {
                publications += feedPage(posts("timeline").whereEqualTo("authorUid", friend), retry)
            }
        }
    }
    pages += publications
    val displayed = publications.flatMap { it.documents }
        .filterNot { it.getString("authorUid") in blockedMembers }
        .filter { search.isBlank() || !searchOpen || listOf(it.getString("title"), it.getString("body"))
            .any { value -> value?.contains(search.trim(), ignoreCase = true) == true } }
        .distinctBy { it.id }
        .sortedWith(compareByDescending<DocumentSnapshot> { it.getTimestamp("createdAt") }.thenBy { it.id })

    BackHandler(enabled = detail != null || channel != null) {
        if (detail != null) detail = null else channel = null
    }
    if (detail != null) {
        FeedPublicationDetail(db, uid, detail!!, friends, blockedMembers, onBack = { detail = null })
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showWelcome) item { LiturgicalWelcome(memberName) }
        if (qaShopEnabled && !searchOpen) item(key = "qa-shop") {
            OutlinedButton(onClick = { shopOpen = true }, modifier = Modifier.testTag("atrio-qa-shop-open")) {
                Text("Átrio Loja")
            }
        }
        item {
            if (!navigationPreview) Text("Feed de notícias", style = MaterialTheme.typography.headlineSmall)
            if (navigationPreview) {
                AtrioPreviewPublishHeader(onPublish)
                if (onLegacyForums != null || onLegacySaved != null) Row {
                    if (onLegacyForums != null) TextButton(onClick = onLegacyForums) { Text("Fóruns") }
                    if (onLegacySaved != null) TextButton(onClick = onLegacySaved) { Text("Salvos") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !following, onClick = { following = false; visibleCount = 20 },
                    modifier = Modifier.testTag("atrio-feed-recentes"), label = { Text("Recentes") })
                FilterChip(selected = following, onClick = { following = true; visibleCount = 20 },
                    modifier = Modifier.testTag("atrio-feed-seguindo"), label = { Text("Seguindo") })
            }
            if (!following) FilterChip(selected = questions,
                onClick = { questions = !questions; visibleCount = 20 },
                modifier = Modifier.testTag("atrio-feed-perguntas"), label = { Text("Perguntas") })
            if (searchOpen) OutlinedTextField(search, onTextSearch, label = { Text("Buscar no feed") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (!navigationPreview) OutlinedButton(onClick = onPublish) { Text("Publicar") }
        }
        items(displayed.take(visibleCount), key = { it.id }) { entry ->
            val authorUid = entry.getString("authorUid").orEmpty()
            val author = feedAuthorName(db, authorUid)
            val isChannel = entry.getString("destination") == "channel"
            val channelName = if (isChannel) feedChannelName(db, authorUid) else null
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (authorUid.isNotBlank()) {
                        TextButton(onClick = { onAuthor(authorUid, author) },
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                contentColor = atrioProfileNameColor(true))) { Text(author) }
                    } else Text(author, color = atrioProfileNameColor(false))
                    if (isChannel) TextButton(onClick = { channel = authorUid }) {
                        Text(channelName ?: "Canal")
                    } else Text("Linha do tempo", style = MaterialTheme.typography.labelMedium)
                    Column(Modifier.fillMaxWidth().clickable { detail = entry.id }) {
                        FeedPublicationBody(entry, uid)
                    }
                    TextButton(onClick = { detail = entry.id }) { Text("Abrir publicação") }
                }
            }
        }
        if (pages.any { it.failed }) item {
            Text("Não foi possível carregar todas as publicações.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { retry++ }) { Text("Tentar novamente") }
        } else if (displayed.isEmpty()) item {
            when {
                pages.any { it.loading } -> Text("Carregando publicações…")
                following -> {
                    Text("Ainda não há publicações de canais que você segue.")
                    TextButton(onClick = { following = false; visibleCount = 20 }) { Text("Explorar publicações") }
                }
                else -> Text("Nenhuma publicação encontrada.")
            }
        }
        if (displayed.size > visibleCount || publications.any { it.documents.size >= visibleCount }) item {
            TextButton(onClick = { visibleCount += 20 }) { Text("Carregar mais") }
        }
    }
}

@Composable
internal fun feedAuthorName(db: FirebaseFirestore, uid: String): String =
    feedDocument(db, "public_profiles", uid)?.getString("displayName")?.takeIf { it.isNotBlank() }
        ?: "Participante do Átrio"

@Composable
internal fun feedChannelName(db: FirebaseFirestore, uid: String): String? =
    feedDocument(db, "feed_channels", uid)?.getString("name")

@Composable
internal fun feedDocument(db: FirebaseFirestore, collection: String, id: String): DocumentSnapshot? {
    var document by remember(db, collection, id) { mutableStateOf<DocumentSnapshot?>(null) }
    DisposableEffect(db, collection, id) {
        if (id.isBlank()) onDispose {}
        else {
            val registration = db.collection(collection).document(id)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    document = snapshot?.takeIf { error == null && !it.metadata.isFromCache && it.exists() }
                }
            onDispose { registration.remove() }
        }
    }
    return document
}

@Composable
internal fun FeedPublicationDetail(
    db: FirebaseFirestore,
    uid: String,
    id: String,
    friends: Set<String>,
    blockedMembers: Set<String>,
    onBack: () -> Unit,
    v2Image: Boolean = false,
    fromMural: Boolean = false,
    extraActions: @Composable () -> Unit = {},
) {
    val post = feedDocument(db, "feed_posts", id)
    val authorUid = post?.getString("authorUid")
    val visible = post != null && (!fromMural || post.getString("format") == "question") &&
        authorUid != null && authorUid !in blockedMembers &&
        (post.getString("destination") == "channel" || authorUid == uid || authorUid in friends ||
            (!fromMural && post.getString("destination") == "timeline" &&
                post.getString("format") == "post" && post.getString("audience") == "community" &&
                !post.metadata.hasPendingWrites()))
    if (v2Image && !fromMural && post != null && visible) {
        FeedEditorialTheme {
            FeedConversation(db, post, uid,
                editorialBack = {
                    TextButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp)) {
                        Text("Voltar ao feed")
                    }
                },
                editorialHeader = {
                    FeedConversationPostCard(db, post, uid, extraActions)
                })
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item { TextButton(onClick = onBack) { Text(if (fromMural) "Voltar ao Mural" else "Voltar ao feed") } }
        item {
            if (post != null && visible) {
                FeedPublicationBody(post, uid, v2Image)
                RestrictTimelineAudience(post, uid)
                extraActions()
                FeedConversation(db, post, uid, questionMode = fromMural)
            } else Text("Publicação indisponível.")
        }
    }
}

@Composable
private fun FeedConversationPostCard(
    db: FirebaseFirestore, post: DocumentSnapshot, uid: String, actions: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(post.id, uid) { mutableStateOf(false) }
    val title = post.getString("title").orEmpty().ifBlank { "Publicação" }
    val body = post.getString("body").orEmpty()
    val hasImage = post.getBoolean("hasImage") == true
    Surface(Modifier.fillMaxWidth().testTag("atrio-feed-conversation-post-${post.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Do Feed Editorial", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium)
            Text(title, style = MaterialTheme.typography.titleLarge,
                maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
            if (body.isNotBlank()) Text(body,
                maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
            if (expanded && hasImage) FeedCardImage(post, uid)
            HorizontalDivider()
            RestrictTimelineAudience(post, uid)
            actions()
            TextButton(onClick = { expanded = !expanded },
                modifier = Modifier.testTag("atrio-feed-conversation-post-toggle")) {
                Text(if (expanded) "Recolher post" else "Ver post")
            }
            FeedReportButton(db, uid, post, "post")
        }
    }
}

@Composable
internal fun FeedPublicationBody(post: DocumentSnapshot, uid: String, v2Image: Boolean = false) {
    if (post.getString("format") == "question") Text("Pergunta",
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    post.getString("title")?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.titleMedium)
    }
    post.getString("body")?.takeIf { it.isNotBlank() }?.let { Text(it) }
    if (post.getBoolean("hasImage") == true) {
        if (v2Image) FeedCardImage(post, uid) else FeedPublicationImage(post, uid)
    }
}
