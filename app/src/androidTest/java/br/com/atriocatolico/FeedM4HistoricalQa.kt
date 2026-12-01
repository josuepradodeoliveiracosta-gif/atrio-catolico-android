package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

// Snapshots históricos exclusivamente androidTest para comparação pareada M4 (#517).
// M0 c530853f6051de3fc16af35636ed2337d95bb9c0 / blob 78ab2aa3a2a860f5da1b5972163a28a1b4ea4be3
// M1 b654a98cc1d227e4606c997890b6ef303e96aa52 / blobs 73651fc48b4f077332b2c92ca0ba7e66291e67e5, 8380184730fc1a1f52fb3e08ff51d58f28072993
// Alterações mecânicas: imports reunidos e símbolos renomeados para coexistência.
// Nunca incorporar estes snapshots ao source set main. Dependências compartilhadas
// são as da base QA corrente; não representam APKs históricos completos.

private data class M4M0FeedPage(val documents: List<DocumentSnapshot>, val loading: Boolean, val failed: Boolean)

@Composable
private fun M4M0feedPage(query: Query, retry: Int): M4M0FeedPage {
    var page by remember(query, retry) { mutableStateOf(M4M0FeedPage(emptyList(), true, false)) }
    DisposableEffect(query, retry) {
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val confirmedSnapshot = snapshot?.takeUnless { it.metadata.isFromCache }
            page = M4M0FeedPage(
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
internal fun M4M0CommunityNewsFeed(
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
    val pages = mutableListOf<M4M0FeedPage>()
    if (!following || detail != null) {
        val edges = remember(db) { db.collectionGroup("feed_friendship_edges") }
        val outgoing = M4M0feedPage(edges.whereEqualTo("senderUid", uid), retry)
        val incoming = M4M0feedPage(edges.whereEqualTo("recipientUid", uid), retry)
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

    val publications = mutableListOf<M4M0FeedPage>()
    if (following) {
        val follows = M4M0feedPage(db.collection("feed_following").document(uid).collection("channels"), retry)
        pages += follows
        for (edge in follows.documents.filterNot { it.id in blockedMembers }) {
            key(edge.id) {
                publications += M4M0feedPage(posts("channel").whereEqualTo("authorUid", edge.id), retry)
            }
        }
    } else {
        publications += M4M0feedPage(posts("channel"), retry)
        for (friend in friends.sorted()) {
            key(friend) {
                publications += M4M0feedPage(posts("timeline").whereEqualTo("authorUid", friend), retry)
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
        M4M0FeedPublicationDetail(db, uid, detail!!, friends, blockedMembers, onBack = { detail = null })
        return
    }
    if (channel != null) {
        val owner = channel!!
        val name = M4M0feedAuthorName(db, owner)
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
            val author = M4M0feedAuthorName(db, authorUid)
            val isChannel = entry.getString("destination") == "channel"
            val channelName = if (isChannel) M4M0feedChannelName(db, authorUid) else null
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAuthor(authorUid, author) }, enabled = authorUid.isNotEmpty()) {
                        Text(author)
                    }
                    if (isChannel) TextButton(onClick = { channel = authorUid }) {
                        Text(channelName ?: "Canal")
                    } else Text("Linha do tempo", style = MaterialTheme.typography.labelMedium)
                    Column(Modifier.fillMaxWidth().clickable { detail = entry.id }) {
                        M4M0FeedPublicationBody(entry, uid)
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
internal fun M4M0feedAuthorName(db: FirebaseFirestore, uid: String): String =
    M4M0feedDocument(db, "public_profiles", uid)?.getString("displayName")?.takeIf { it.isNotBlank() }
        ?: "Participante do Átrio"

@Composable
private fun M4M0feedChannelName(db: FirebaseFirestore, uid: String): String? =
    M4M0feedDocument(db, "feed_channels", uid)?.getString("name")

@Composable
internal fun M4M0feedDocument(db: FirebaseFirestore, collection: String, id: String): DocumentSnapshot? {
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
private fun M4M0FeedPublicationDetail(
    db: FirebaseFirestore,
    uid: String,
    id: String,
    friends: Set<String>,
    blockedMembers: Set<String>,
    onBack: () -> Unit,
) {
    val post = M4M0feedDocument(db, "feed_posts", id)
    val authorUid = post?.getString("authorUid")
    val visible = post != null && authorUid != null && authorUid !in blockedMembers &&
        (post.getString("destination") == "channel" || authorUid == uid || authorUid in friends)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item { TextButton(onClick = onBack) { Text("Voltar ao feed") } }
        item {
            if (post != null && visible) {
                M4M0FeedPublicationBody(post, uid)
                FeedConversation(db, post, uid)
            } else Text("Publicação indisponível.")
        }
    }
}

@Composable
internal fun M4M0FeedPublicationBody(post: DocumentSnapshot, uid: String) {
    if (post.getString("format") == "question") Text("Pergunta",
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    post.getString("title")?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.titleMedium)
    }
    post.getString("body")?.takeIf { it.isNotBlank() }?.let { Text(it) }
    if (post.getBoolean("hasImage") == true) FeedPublicationImage(post, uid)
}

private data class M4M1FeedPage(val documents: List<DocumentSnapshot>, val loading: Boolean, val failed: Boolean)

@Composable
private fun M4M1feedPage(query: Query, retry: Int): M4M1FeedPage {
    var page by remember(query, retry) { mutableStateOf(M4M1FeedPage(emptyList(), true, false)) }
    DisposableEffect(query, retry) {
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val confirmedSnapshot = snapshot?.takeUnless { it.metadata.isFromCache }
            page = M4M1FeedPage(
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
internal fun M4M1CommunityNewsFeed(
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
    val pages = mutableListOf<M4M1FeedPage>()
    if (!following || detail != null) {
        val edges = remember(db) { db.collectionGroup("feed_friendship_edges") }
        val outgoing = M4M1feedPage(edges.whereEqualTo("senderUid", uid), retry)
        val incoming = M4M1feedPage(edges.whereEqualTo("recipientUid", uid), retry)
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

    val publications = mutableListOf<M4M1FeedPage>()
    if (following) {
        val follows = M4M1feedPage(db.collection("feed_following").document(uid).collection("channels"), retry)
        pages += follows
        for (edge in follows.documents.filterNot { it.id in blockedMembers }) {
            key(edge.id) {
                publications += M4M1feedPage(posts("channel").whereEqualTo("authorUid", edge.id), retry)
            }
        }
    } else {
        publications += M4M1feedPage(posts("channel"), retry)
        for (friend in friends.sorted()) {
            key(friend) {
                publications += M4M1feedPage(posts("timeline").whereEqualTo("authorUid", friend), retry)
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
        M4M1FeedPublicationDetail(db, uid, detail!!, friends, blockedMembers, onBack = { detail = null })
        return
    }
    if (channel != null) {
        val owner = channel!!
        val name = M4M1feedAuthorName(db, owner)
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
            if (!navigationPreview) Text("Feed de notícias",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() })
            if (navigationPreview) {
                AtrioPreviewPublishHeader(onPublish)
                if (onLegacyForums != null || onLegacySaved != null) Row {
                    if (onLegacyForums != null) TextButton(onClick = onLegacyForums) { Text("Fóruns") }
                    if (onLegacySaved != null) TextButton(onClick = onLegacySaved) { Text("Salvos") }
                }
            }
            M4M1FeedVisualFilters(following = following, questions = questions,
                onRecent = { following = false; visibleCount = 20 },
                onFollowing = { following = true; visibleCount = 20 },
                onQuestions = { questions = !questions; visibleCount = 20 })
            if (searchOpen) OutlinedTextField(search, onTextSearch, label = { Text("Buscar no feed") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (!navigationPreview) OutlinedButton(onClick = onPublish,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Publicar") }
        }
        items(displayed.take(visibleCount), key = { it.id }) { entry ->
            val authorUid = entry.getString("authorUid").orEmpty()
            val author = M4M1feedAuthorName(db, authorUid)
            val isChannel = entry.getString("destination") == "channel"
            val channelName = if (isChannel) M4M1feedChannelName(db, authorUid) else null
            val createdAt = entry.getTimestamp("createdAt")?.toDate()
            val dateLabel = remember(createdAt) {
                createdAt?.let {
                    java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                        java.util.Locale.forLanguageTag("pt-BR")
                    ).format(it)
                }
            }
            M4M1FeedVisualCard(
                author = author, authorEnabled = authorUid.isNotEmpty(),
                channelName = if (isChannel) channelName ?: "Canal" else null,
                dateLabel = dateLabel,
                title = entry.getString("title").orEmpty(),
                body = entry.getString("body").orEmpty(),
                question = entry.getString("format") == "question",
                onAuthor = { onAuthor(authorUid, author) },
                onChannel = { channel = authorUid },
                onOpen = { detail = entry.id },
                media = { if (entry.getBoolean("hasImage") == true) FeedPublicationImage(entry, uid) },
            )
        }
        if (pages.any { it.failed }) item {
            M4M1FeedVisualState(M4M1FeedVisualStatus.ERROR, onAction = { retry++ })
        } else if (displayed.isEmpty()) item {
            when {
                pages.any { it.loading } -> M4M1FeedVisualState(M4M1FeedVisualStatus.LOADING)
                following -> M4M1FeedVisualState(M4M1FeedVisualStatus.EMPTY_FOLLOWING,
                    onAction = { following = false; visibleCount = 20 })
                else -> M4M1FeedVisualState(M4M1FeedVisualStatus.EMPTY)
            }
        }
        if (displayed.size > visibleCount || publications.any { it.documents.size >= visibleCount }) item {
            OutlinedButton(onClick = { visibleCount += 20 },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Carregar mais") }
        }
    }
}

@Composable
internal fun M4M1feedAuthorName(db: FirebaseFirestore, uid: String): String =
    M4M1feedDocument(db, "public_profiles", uid)?.getString("displayName")?.takeIf { it.isNotBlank() }
        ?: "Participante do Átrio"

@Composable
private fun M4M1feedChannelName(db: FirebaseFirestore, uid: String): String? =
    M4M1feedDocument(db, "feed_channels", uid)?.getString("name")

@Composable
internal fun M4M1feedDocument(db: FirebaseFirestore, collection: String, id: String): DocumentSnapshot? {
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
private fun M4M1FeedPublicationDetail(
    db: FirebaseFirestore,
    uid: String,
    id: String,
    friends: Set<String>,
    blockedMembers: Set<String>,
    onBack: () -> Unit,
) {
    val post = M4M1feedDocument(db, "feed_posts", id)
    val authorUid = post?.getString("authorUid")
    val visible = post != null && authorUid != null && authorUid !in blockedMembers &&
        (post.getString("destination") == "channel" || authorUid == uid || authorUid in friends)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item { TextButton(onClick = onBack) { Text("Voltar ao feed") } }
        item {
            if (post != null && visible) {
                M4M1FeedPublicationBody(post, uid)
                FeedConversation(db, post, uid)
            } else Text("Publicação indisponível.")
        }
    }
}

@Composable
internal fun M4M1FeedPublicationBody(post: DocumentSnapshot, uid: String) {
    if (post.getString("format") == "question") Text("Pergunta",
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    post.getString("title")?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.titleMedium)
    }
    post.getString("body")?.takeIf { it.isNotBlank() }?.let { Text(it) }
    if (post.getBoolean("hasImage") == true) FeedPublicationImage(post, uid)
}

// Componentes de apresentação exclusivos do feed. Sem consultas, estado de sessão
// ou ações sociais inventadas. Identidade e contraste vêm do tema litúrgico atual.
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun M4M1FeedVisualFilters(
    following: Boolean,
    questions: Boolean,
    onRecent: () -> Unit,
    onFollowing: () -> Unit,
    onQuestions: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(selected = !following, onClick = onRecent,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-recentes"),
            label = { Text("Recentes", style = MaterialTheme.typography.labelLarge) })
        FilterChip(selected = following, onClick = onFollowing,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-seguindo"),
            label = { Text("Seguindo", style = MaterialTheme.typography.labelLarge) })
        if (!following) FilterChip(selected = questions, onClick = onQuestions,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-perguntas"),
            label = { Text("Perguntas", style = MaterialTheme.typography.labelLarge) })
    }
}

@Composable
internal fun M4M1FeedVisualCard(
    author: String,
    authorEnabled: Boolean,
    channelName: String?,
    dateLabel: String?,
    title: String,
    body: String,
    question: Boolean,
    onAuthor: () -> Unit,
    onChannel: () -> Unit,
    onOpen: () -> Unit,
    media: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag("atrio-feed-card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                // Monograma decorativo, não uma fotografia nem um selo de identidade.
                Box(
                    Modifier.size(40.dp).background(scheme.primaryContainer, CircleShape)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(author.trim().take(1).uppercase().ifBlank { "A" },
                        style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    // Área retangular com texto multilinha: não recortar glifos
                    // pelo contorno arredondado do TextButton sem padding.
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(enabled = authorEnabled, role = Role.Button,
                                onClickLabel = "Abrir perfil", onClick = onAuthor)
                            .testTag("atrio-feed-author").padding(vertical = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(author, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            color = if (authorEnabled) scheme.primary else scheme.onSurfaceVariant)
                    }
                    if (dateLabel != null) Text(dateLabel,
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            if (channelName != null) Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = "Abrir canal", onClick = onChannel)
                    .testTag("atrio-feed-channel").padding(vertical = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text(channelName, style = MaterialTheme.typography.labelLarge, color = scheme.primary) }
            else Text("Linha do tempo", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

            HorizontalDivider(color = scheme.outlineVariant)
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(onClickLabel = "Abrir publicação", role = Role.Button, onClick = onOpen)
                    .testTag("atrio-feed-content"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (question) Surface(
                    color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Pergunta", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
                if (title.isNotBlank()) Text(title,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() })
                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyLarge)
                media()
            }
            TextButton(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-feed-open"),
            ) { Text("Abrir publicação", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

internal enum class M4M1FeedVisualStatus { LOADING, EMPTY, EMPTY_FOLLOWING, ERROR }

@Composable
internal fun M4M1FeedVisualState(status: M4M1FeedVisualStatus, onAction: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val message = when (status) {
        M4M1FeedVisualStatus.LOADING -> "Carregando publicações…"
        M4M1FeedVisualStatus.EMPTY -> "Nenhuma publicação encontrada."
        M4M1FeedVisualStatus.EMPTY_FOLLOWING -> "Ainda não há publicações de canais que você segue."
        M4M1FeedVisualStatus.ERROR -> "Não foi possível carregar todas as publicações."
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag("atrio-feed-state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.bodyLarge,
                color = if (status == M4M1FeedVisualStatus.ERROR) scheme.error else scheme.onSurface,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (status == M4M1FeedVisualStatus.LOADING) {
                // Estrutura estática: nenhuma animação infinita ou conteúdo fictício anunciado.
                Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (fraction in listOf(.55f, 1f, .78f)) Box(
                        Modifier.fillMaxWidth(fraction).height(12.dp)
                            .background(scheme.surfaceVariant, RoundedCornerShape(6.dp)))
                }
            }
            val action = when (status) {
                M4M1FeedVisualStatus.ERROR -> "Tentar novamente"
                M4M1FeedVisualStatus.EMPTY_FOLLOWING -> "Explorar publicações"
                else -> null
            }
            if (action != null) TextButton(onClick = onAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-feed-state-action")) {
                Text(action)
            }
        }
    }
}
