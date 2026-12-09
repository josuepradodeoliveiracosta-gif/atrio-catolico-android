package br.com.atriocatolico

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

internal val Wine: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val WineSoft: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val Gold = Color(0xFFB49352)
internal val Paper: Color @Composable get() = MaterialTheme.colorScheme.background
internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant

internal data class Reply(
    val author: String,
    val message: String,
    val id: String = "",
    val mine: Boolean = false,
    val ownerUid: String = "",
    val replyToId: String = "",
    val replyToUid: String = "",
    val mentionUid: String = "",
    val createdAtMillis: Long = 0L
)
internal data class Post(
    val id: String,
    val author: String,
    val category: String,
    val age: String,
    val title: String,
    val body: String,
    val likes: Int = 0,
    val liked: Boolean = false,
    val saved: Boolean = false,
    val savePending: Boolean = false,
    val mine: Boolean = false,
    val replies: List<Reply> = emptyList(),
    val remote: Boolean = false,
    val ownerUid: String = ""
)
internal enum class Tab(val label: String) {
    HOME("Início"), COMMUNITIES("Fóruns"), PUBLISH("Publicar"), SAVED("Salvos"), PROFILE("Perfil")
}
internal val categories = listOf(
    "Sagradas Escrituras" to "📖", "Apologética" to "🛡️",
    "Vida espiritual" to "🕊️", "História da Igreja" to "🏛️",
    "Liturgia" to "⛪", "Santos" to "✨",
    "Juventude" to "🌱", "Pedidos de oração" to "🙏"
)
private fun examplePosts() = listOf(
    Post("1", "Clara M.", "Apologética", "há 2 horas",
        "Qual é a diferença entre veneração e adoração?",
        "Gostaria de compreender melhor o ensinamento da Igreja sobre a intercessão dos santos. Como explicar isso com respeito a alguém que tem dúvidas?",86,
        replies = listOf(Reply("Rafael", "A adoração é devida somente a Deus. A veneração é uma forma de honra aos santos, que nos apontam para Cristo."), Reply("Beatriz", "Vale consultar o Catecismo, especialmente os parágrafos sobre comunhão dos santos."))),
    Post("2", "Rafael S.", "Vida espiritual", "há 5 horas", "Como começar a praticar a Lectio Divina?",
        "Estou tentando criar uma rotina de oração com a Palavra. Quais passos vocês recomendam para quem está começando?", 54,
        replies = listOf(Reply("Marina", "Leitura, meditação, oração e contemplação. Comece com um Evangelho curto e sem pressa."))),
    Post("3", "Helena P.", "Sagradas Escrituras", "ontem", "Por qual Evangelho vocês recomendam começar?",
        "Quero ajudar um grupo de jovens a conhecer melhor a vida de Jesus. Qual Evangelho seria uma boa porta de entrada?",42,
        replies = listOf(Reply("João", "O Evangelho de Marcos é conciso e costuma funcionar muito bem para uma primeira leitura."))),
    Post("4", "Bruno L.", "História da Igreja", "ontem", "Qual Padre da Igreja mais marcou seus estudos?",
        "Tenho lido Santo Agostinho e gostaria de conhecer outras obras dos primeiros séculos do cristianismo.",31),
    Post("5", "Ana R.", "Pedidos de oração", "há 2 dias", "Uma oração pelas famílias que enfrentam dificuldades",
        "Deixem aqui suas intenções. Vamos unir nossas orações durante esta semana.",119,
        replies = listOf(Reply("Luís", "Uno minhas orações às de vocês. 🙏")))
)

private fun readPosts(prefs: SharedPreferences): List<Post> = try {
    val stored = prefs.getString("posts", null)
    if (stored == null) examplePosts() else {
        val arr = JSONArray(stored)
        List(arr.length()) { i ->
            val p = arr.getJSONObject(i)
            val rs = p.optJSONArray("replies") ?: JSONArray()
            Post(
                id = p.getString("id"), author = p.getString("author"),
                category = p.getString("category"), age = p.getString("age"),
                title = p.getString("title"), body = p.getString("body"),
                likes = p.optInt("likes"), liked = p.optBoolean("liked"),
                saved = p.optBoolean("saved"), mine = p.optBoolean("mine"),
                replies = List(rs.length()) { j ->
                    val r = rs.getJSONObject(j)
                    Reply(r.getString("author"), r.getString("message"))
                }
            )
        }
    }
} catch (_: Exception) { examplePosts() }

private fun persistPosts(prefs: SharedPreferences, posts: List<Post>) {
    val all = JSONArray()
    posts.forEach { p ->
        val rs = JSONArray()
        p.replies.forEach { r -> rs.put(JSONObject().put("author", r.author).put("message", r.message)) }
        all.put(JSONObject().put("id", p.id).put("author", p.author)
            .put("category", p.category).put("age", p.age).put("title", p.title)
            .put("body", p.body).put("likes", p.likes).put("liked", p.liked)
            .put("saved", p.saved).put("mine", p.mine).put("replies", rs))
    }
    prefs.edit().putString("posts", all.toString()).apply()
}

/**
 * Estado somente em memória: mantém o vídeo concluído ao girar a tela ou
 * retornar do segundo plano, mas exige nova reprodução após fechar/reabrir
 * o app, inclusive se o Android restaurar um processo que foi encerrado.
 */
internal class AtrioStartupStateViewModel : ViewModel() {
    var opening by mutableStateOf(true)
}

class MainActivity : ComponentActivity() {
    private val startupState: AtrioStartupStateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FeedPostLinks.dispatchToLauncher(this)
        QaConversationNotices.openFrom(this, intent)
        val prefs = getSharedPreferences("atrio-demo", Context.MODE_PRIVATE)
        setContent {
            if ((BuildConfig.ATRIO_QA_GERAL_REMOTE || BuildConfig.ATRIO_QA_GERAL_CELULAR_FICTICIO) &&
                !qaGeralRemoteFirebaseReady(this@MainActivity)
            ) {
                AtrioTheme {
                    Text("Configuração Firebase do QA Geral inválida.", modifier = Modifier.padding(24.dp))
                }
            } else if (BuildConfig.ATRIO_QA_GERAL_CELULAR_FICTICIO) {
                val packageInfo = packageManager.getPackageInfo(packageName, 0)
                val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
                AtrioTheme {
                    when (versionCode) {
                        38L, 39L -> QaGeralCelularUpdateScreen(versionCode)
                        else -> Text("Configuração fictícia do QA Geral Celular validada.", modifier = Modifier.padding(24.dp))
                    }
                }
            } else if (OtaQaChannel.active) {
                OtaQaScreen()
            } else if (startupState.opening &&
                !(BuildConfig.ATRIO_QA_CONVERSATION_NOTICE_LAB && QaConversationNotices.enabled(this@MainActivity))
            ) {
                AtrioTheme {
                    AtrioStartupVideo(this@MainActivity) { startupState.opening = false }
                }
            } else if (com.google.firebase.FirebaseApp.getApps(this).isNotEmpty()) {
                OnlineAtrioApp(this@MainActivity)
            } else {
                AtrioDemoApp(prefs)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        FeedPostLinks.dispatchToLauncher(this)
        QaConversationNotices.openFrom(this, intent)
    }
}

@Composable
internal fun AtrioTheme(content: @Composable () -> Unit) {
    LiturgicalTheme(content)
}

@Composable
internal fun AtrioDemoApp(prefs: SharedPreferences) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by remember { mutableStateOf(prefs.getString("name", "").orEmpty()) }
    val posts = remember { mutableStateListOf<Post>().apply { addAll(readPosts(prefs)) } }
    var tab by remember { mutableStateOf(Tab.HOME) }
    var filter by remember { mutableStateOf("Todos") }
    var detailId by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var renameOpen by remember { mutableStateOf(false) }

    fun replacePost(id: String, f: (Post) -> Post) {
        val index = posts.indexOfFirst { it.id == id }
        if (index >= 0) {
            posts[index] = f(posts[index])
            persistPosts(prefs, posts)
        }
    }
    fun visit(t: Tab) { tab = t; detailId = null; filter = "Todos"; search = ""; searchOpen = false }

    AtrioTheme {
        if (name.isBlank()) {
            WelcomeScreen { newName ->
                name = newName.trim()
                prefs.edit().putString("name", name).apply()
            }
        } else {
            BackHandler(enabled = detailId != null || (tab == Tab.HOME && searchOpen)) {
                if (detailId != null) detailId = null else searchOpen = false
            }
            Scaffold(
                containerColor = Paper,
                topBar = {
                    AtrioTopBar(
                        details = detailId != null,
                        onBack = { detailId = null },
                        onSearch = { val shouldOpen = !searchOpen; visit(Tab.HOME); searchOpen = shouldOpen },
                        onNotification = { Toast.makeText(context, "Nenhuma notificação nova", Toast.LENGTH_SHORT).show() },
                        profileMode = tab == Tab.PROFILE
                    )
                },
                bottomBar = { AtrioBottomBar(selected = tab, onSelect = ::visit) }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    val details = posts.find { it.id == detailId }
                    if (details != null) {
                        DetailScreen(
                            post = details, name = name,
                            onLike = { replacePost(details.id) { it.copy(liked = !it.liked, likes = it.likes + if (it.liked) -1 else 1) } },
                            onSave = { replacePost(details.id) { it.copy(saved = !it.saved) } },
                            onReply = { reply, done ->
                                replacePost(details.id) { it.copy(replies = it.replies + Reply(name, reply)) }
                                done(true)
                                Toast.makeText(context, "Resposta publicada!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else when (tab) {
                        Tab.HOME -> HomeScreen(
                            name = name, posts = posts, filter = filter,
                            search = search, searchOpen = searchOpen,
                            onSearch = { search = it }, onFilter = { filter = it },
                            onCreate = { visit(Tab.PUBLISH) },
                            onForums = { visit(Tab.COMMUNITIES) },
                            onOpen = { detailId = it },
                            onLike = { id -> replacePost(id) { it.copy(liked = !it.liked, likes = it.likes + if (it.liked) -1 else 1) } },
                            onSave = { id -> replacePost(id) { it.copy(saved = !it.saved) } }
                        )
                        Tab.COMMUNITIES -> CommunityScreen(posts) { cat -> visit(Tab.HOME); filter = cat }
                        Tab.PUBLISH -> PublishScreen { title, body, category ->
                            posts.add(0, Post(System.currentTimeMillis().toString(), name, category, "agora", title, body, mine = true))
                            persistPosts(prefs, posts)
                            visit(Tab.HOME)
                            Toast.makeText(context, "Sua discussão foi publicada!", Toast.LENGTH_SHORT).show()
                        }
                        Tab.SAVED -> SavedScreen(
                            posts.filter { it.saved }, onDiscover = { visit(Tab.HOME) },
                            onOpen = { detailId = it },
                            onLike = { id -> replacePost(id) { it.copy(liked = !it.liked, likes = it.likes + if (it.liked) -1 else 1) } },
                            onSave = { id -> replacePost(id) { it.copy(saved = !it.saved) } }
                        )
                        Tab.PROFILE -> ProfileScreen(
                            name = name, posts = posts, onRename = { renameOpen = true },
                            onCreate = { visit(Tab.PUBLISH) }, onOpen = { detailId = it },
                            onLike = { id -> replacePost(id) { it.copy(liked = !it.liked, likes = it.likes + if (it.liked) -1 else 1) } },
                            onSave = { id -> replacePost(id) { it.copy(saved = !it.saved) } },
                            onReset = {
                                prefs.edit().clear().apply()
                                posts.clear(); posts.addAll(examplePosts()); name = ""; visit(Tab.HOME)
                            }
                        )
                    }
                }
            }
            if (renameOpen) {
                var edit by remember { mutableStateOf(name) }
                AlertDialog(
                    onDismissRequest = { renameOpen = false }, title = { Text("Editar nome") },
                    text = { OutlinedTextField(value = edit, onValueChange = { if (it.length <= 35) edit = it }, label = { Text("Nome") }, modifier = Modifier.testTag("atrio-profile-name-input")) },
                    confirmButton = { TextButton(enabled = edit.trim().length >= 2, onClick = {
                        val old = name
                        name = edit.trim()
                        prefs.edit().putString("name", name).apply()
                        posts.indices.filter { posts[it].mine && posts[it].author == old }
                            .forEach { i -> posts[i] = posts[i].copy(author = name) }
                        persistPosts(prefs, posts)
                        renameOpen = false
                    }) { Text("Salvar") } },
                    dismissButton = { TextButton(onClick = { renameOpen = false }) { Text("Cancelar") } }
                )
            }
        }
    }
}

@Composable
private fun WelcomeScreen(onEnter: (String) -> Unit) {
    var nickname by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissKeyboard = { focus.clearFocus(); keyboard?.hide(); Unit }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Wine).statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        val viewportHeight = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
                .padding(horizontal = 26.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Box(Modifier.size(65.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                    Text("✝", fontSize = 40.sp, color = Gold, fontFamily = FontFamily.Serif)
                }
                Spacer(Modifier.height(36.dp))
                Text("BEM-VINDO AO ÁTRIO CATÓLICO", color = MaterialTheme.colorScheme.onPrimary, fontSize = AtrioType.compact, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(14.dp))
                Text("Uma comunidade.\nUma só fé.", color = MaterialTheme.colorScheme.onPrimary, fontSize = 39.sp, lineHeight = 45.sp, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(20.dp))
                Text("Converse sobre a fé católica, encontre novos amigos e aprofunde seus conhecimentos.", color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, lineHeight = 24.sp)
                Spacer(Modifier.height(28.dp))
                Text("“Onde dois ou três estiverem reunidos em meu nome, aí estou eu no meio deles.”\n— Mateus 18,20",
                    color = MaterialTheme.colorScheme.onPrimary, fontFamily = FontFamily.Serif, lineHeight = 24.sp)
            }
            Spacer(Modifier.height(24.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Paper), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Vamos começar?", fontFamily = FontFamily.Serif, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(7.dp))
                    Text("Escolha um nome para a demonstração. Não é necessário criar conta.", fontSize = AtrioType.secondary, color = Muted, lineHeight = AtrioType.secondaryLine)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(nickname, { if (it.length <= 35) nickname = it },
                        modifier = Modifier.fillMaxWidth().testTag("atrio-welcome-name"),
                        label = { Text("Seu nome") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }))
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { dismissKeyboard(); onEnter(nickname) }, enabled = nickname.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth().testTag("atrio-welcome-enter"), shape = RoundedCornerShape(12.dp)) { Text("Entrar na comunidade  →") }
                    Spacer(Modifier.height(5.dp))
                    Text("Demonstração local · Sem cadastro real", fontSize = 10.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
internal fun AtrioTopBar(
    details: Boolean, onBack: () -> Unit, onSearch: () -> Unit, onNotification: () -> Unit,
    unreadCount: Int = 0, detailsTitle: String = "Discussão", profileMode: Boolean = false,
    onProfileSettings: (() -> Unit)? = null
) {
    val wineHeader = profileMode && !details
    val textTint = if (wineHeader) MaterialTheme.colorScheme.onPrimary else Wine
    Surface(color = if (wineHeader) Wine else Paper, modifier = Modifier.statusBarsPadding()) {
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = if (wineHeader) 82.dp else 68.dp)
                .padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                if (details) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar", tint = Wine)
                    }
                    Text(detailsTitle, fontSize = 23.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif, color = Wine)
                } else {
                    Box(Modifier.size(if (wineHeader) 46.dp else 39.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (wineHeader) Gold else Wine),
                        contentAlignment = Alignment.Center) {
                        Text("✝", fontSize = 25.sp, fontFamily = FontFamily.Serif,
                            color = if (wineHeader) Color(0xFF641F32) else MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (wineHeader) {
                        Column {
                            Text("Átrio", fontSize = 28.sp, fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                            Text("CATÓLICO", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold,
                                letterSpacing = 2.sp, fontSize = 10.sp)
                        }
                    } else Text("Átrio", fontSize = 26.sp, fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold, color = Wine)
                }
                Spacer(Modifier.weight(1f))
                if (profileMode && !details) onProfileSettings?.let { openSettings ->
                    IconButton(
                        onClick = openSettings,
                        modifier = Modifier.testTag("atrio-profile-settings")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações do perfil",
                            tint = textTint)
                    }
                }
                IconButton(onClick = onSearch, modifier = Modifier.testTag("atrio-top-search")) {
                    Icon(Icons.Outlined.Search, contentDescription = "Buscar", tint = textTint)
                }
                IconButton(onClick = onNotification, modifier = Modifier.testTag("atrio-top-notifications")) {
                    BadgedBox(badge = {
                        if (unreadCount > 0) Badge {
                            Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                        }
                    }) {
                        Icon(Icons.Outlined.NotificationsNone, contentDescription = "Notificações",
                            tint = textTint)
                    }
                }
            }
            if (wineHeader) HorizontalDivider(color = Gold, thickness = 2.dp)
        }
    }
}

@Composable
internal fun AtrioBottomBar(selected: Tab, onSelect: (Tab) -> Unit, forumRetired: Boolean = false) {
    val reduceMotion = AtrioMotion.reduced()
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        Tab.entries.filterNot { forumRetired && it in listOf(Tab.COMMUNITIES, Tab.SAVED) }.forEach { tab ->
            val opacity by animateFloatAsState(
                targetValue = if (selected == tab) 1f else 0.8f,
                animationSpec = if (reduceMotion) snap() else tween(AtrioMotion.TAB_MS),
                label = "Navegação ${tab.label}"
            )
            val icon = when (tab) {
                Tab.HOME -> Icons.Outlined.Home
                Tab.COMMUNITIES -> Icons.Outlined.Groups
                Tab.PUBLISH -> Icons.Outlined.Add
                Tab.SAVED -> Icons.Outlined.BookmarkBorder
                Tab.PROFILE -> Icons.Outlined.AccountCircle
            }
            NavigationBarItem(
                selected = selected == tab, onClick = { onSelect(tab) },
                modifier = Modifier.testTag("atrio-tab-${tab.name.lowercase()}"),
                icon = { Icon(icon, contentDescription = null, modifier = Modifier.graphicsLayer { alpha = opacity }) }, label = { Text(tab.label, fontSize = AtrioType.compact) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = if (tab == Tab.PROFILE) MaterialTheme.colorScheme.onPrimary else Wine,
                    selectedTextColor = Wine,
                    indicatorColor = if (tab == Tab.PROFILE) Wine else WineSoft
                )
            )
        }
    }
}

@Composable
internal fun Avatar(name: String, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clip(CircleShape).background(WineSoft), contentAlignment = Alignment.Center) {
        Text(name.firstOrNull()?.uppercase() ?: "A", fontSize = 18.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Wine)
    }
}

@Composable
internal fun DiscussionCard(post: Post, onOpen: (String) -> Unit, onLike: (String) -> Unit, onSave: (String) -> Unit, fullText: Boolean = false,
    onOpenProfile: (String, String) -> Unit = { _, _ -> }) {
    val reduceMotion = AtrioMotion.reduced()
    val savePulse = remember(post.id) { Animatable(1f) }
    var lastConfirmedSaved by remember(post.id) { mutableStateOf(post.saved) }
    LaunchedEffect(post.saved, post.savePending, reduceMotion) {
        if (!post.savePending && post.saved != lastConfirmedSaved) {
            lastConfirmedSaved = post.saved
            if (post.saved && !reduceMotion) {
                savePulse.animateTo(1.08f, tween(AtrioMotion.SAVE_MS / 2))
                savePulse.animateTo(1f, tween(AtrioMotion.SAVE_MS / 2))
            }
        }
    }
    Card(
        onClick = { onOpen(post.id) },
        modifier = Modifier.fillMaxWidth().testTag("atrio-post-${post.id}"),
        shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(enabled = post.ownerUid.isNotBlank()) {
                    onOpenProfile(post.ownerUid, post.author)
                }.testTag("atrio-open-author-${post.id}")) {
                MemberAvatar(post.author, post.ownerUid)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.author, fontSize = AtrioType.author, fontWeight = FontWeight.Bold)
                    MemberBadgeRow(post.ownerUid)
                    Text("${post.category} · ${post.age}", fontSize = AtrioType.compact, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(post.title, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(post.body, color = Muted, fontSize = AtrioType.reading, lineHeight = AtrioType.readingLine, maxLines = if (fullText) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Surface(color = WineSoft, shape = RoundedCornerShape(7.dp)) { Text(post.category, color = Wine, fontSize = AtrioType.compact, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) }
            Spacer(Modifier.height(13.dp))
            HorizontalDivider(color = Line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onLike(post.id) }, modifier = Modifier.testTag("atrio-like-${post.id}")) {
                    Icon(if (post.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Curtir", tint = if (post.liked) Wine else Muted, modifier = Modifier.size(20.dp))
                }
                Text(if (post.remote) "Curtir" else post.likes.toString(), color = if (post.liked) Wine else Muted, fontSize = AtrioType.secondary)
                if (!fullText) {
                    IconButton(onClick = { onOpen(post.id) }) {
                        Icon(Icons.Outlined.ChatBubbleOutline, "Respostas", tint = Muted, modifier = Modifier.size(20.dp))
                    }
                    Text(if (post.remote) "Ver respostas" else "${post.replies.size} respostas",
                        color = Muted, fontSize = AtrioType.secondary)
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { onSave(post.id) },
                        modifier = Modifier.testTag("atrio-save-${post.id}")
                    ) {
                        Icon(
                            if (post.saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (post.savePending) "Salvamento pendente"
                                else if (post.saved) "Remover dos salvos" else "Salvar discussão",
                            tint = if (post.saved) Wine else Muted,
                            modifier = Modifier.size(21.dp).graphicsLayer {
                                scaleX = savePulse.value
                                scaleY = savePulse.value
                            }
                        )
                    }
                    Text(
                        when {
                            post.savePending -> "Salvando…"
                            post.saved -> "Salvo"
                            else -> "Salvar"
                        },
                        color = if (post.saved) Wine else Muted,
                        fontSize = AtrioType.compact,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeScreen(name: String, posts: List<Post>, filter: String, search: String, searchOpen: Boolean,
    onSearch: (String) -> Unit, onFilter: (String) -> Unit, onCreate: () -> Unit,
    onForums: () -> Unit, onOpen: (String) -> Unit, onLike: (String) -> Unit, onSave: (String) -> Unit,
    footer: @Composable () -> Unit = {},
    onOpenProfile: (String, String) -> Unit = { _, _ -> },
    loading: Boolean = false, loadError: Boolean = false, onRetry: () -> Unit = {},
    welcomeUid: String = "",
    listState: LazyListState = rememberLazyListState(),
    navigationPreview: Boolean = false,
    onLegacySaved: (() -> Unit)? = null,
) {
    var shopOpen by rememberSaveable { mutableStateOf(false) }
    if (BuildConfig.BUILD_TYPE == "qaGeral" && !BuildConfig.ATRIO_QA_GERAL_REMOTE && shopOpen) {
        QaShopScreen(showCatalogBack = true, onClose = { shopOpen = false })
        return
    }
    val activeSearch = search.takeIf { searchOpen }.orEmpty()
    val shown = posts.filter { (filter == "Todos" || it.category == filter) &&
        (activeSearch.isBlank() || listOf(it.title, it.body, it.category, it.author)
            .any { value -> value.contains(activeSearch, ignoreCase = true) }) }
    val showWelcome by welcomePreference(welcomeUid)
    LazyColumn(Modifier.fillMaxSize().testTag("atrio-home-feed"), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showWelcome) item(key = "liturgical-welcome") { LiturgicalWelcome(name) }
        if (!navigationPreview && BuildConfig.BUILD_TYPE == "qaGeral" && !BuildConfig.ATRIO_QA_GERAL_REMOTE && !searchOpen) {
            item(key = "qa-shop") {
                OutlinedButton(onClick = { shopOpen = true }, modifier = Modifier.testTag("atrio-qa-shop-open")) {
                    Text("Loja")
                }
            }
        }
        if (navigationPreview) item(key = "navigation-preview-publish") {
            AtrioPreviewPublishHeader(onCreate)
            if (onLegacySaved != null) TextButton(onClick = onLegacySaved) { Text("Salvos") }
        }
        if (!navigationPreview) item {
            Surface(onClick = onCreate, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Line)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name); Spacer(Modifier.width(12.dp))
                    Text("O que você gostaria de compartilhar?", color = Muted, fontSize = AtrioType.secondary, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.Add, null, tint = Wine)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                SectionTitle("Em conversa", Modifier.weight(1f))
                TextButton(onClick = onForums) { Text("Ver fóruns →", color = Wine, fontSize = AtrioType.secondary) }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = filter == "Todos", onClick = { onFilter("Todos") }, label = { Text("Todos") }) }
                items(categories) { (cat, _) -> FilterChip(selected = filter == cat, onClick = { onFilter(cat) }, label = { Text(cat) }) }
            }
        }
        if (searchOpen) item {
            OutlinedTextField(value = search, onValueChange = onSearch, label = { Text("Buscar discussões") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, modifier = Modifier.fillMaxWidth().testTag("atrio-search-field"), singleLine = true)
        }
        if (shown.isEmpty()) item {
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                loadError -> EmptyState("⚠️", "Não foi possível carregar as discussões",
                    "Confira sua conexão e tente novamente.", "Tentar novamente", onRetry)
                activeSearch.isNotBlank() -> EmptyState("🔎", "Nenhum resultado encontrado",
                    "Tente outros termos ou limpe a busca.", "Limpar busca", { onSearch("") })
                filter != "Todos" -> EmptyState("🕊️", "Ainda não há discussões nesta categoria.",
                    "Seja o primeiro a iniciar uma conversa.", "Criar publicação", onCreate)
                else -> EmptyState("🕊️", "Nenhuma discussão",
                    "Comece uma conversa com a comunidade.", "Criar publicação", onCreate)
            }
        }
        items(shown, key = { it.id }) { p -> DiscussionCard(p, onOpen, onLike, onSave,
            onOpenProfile = onOpenProfile) }
        item { footer() }
    }
}

@Composable
internal fun SectionTitle(label: String, modifier: Modifier = Modifier) {
    Text(label, fontFamily = FontFamily.Serif, fontSize = 22.sp,
        fontWeight = FontWeight.Bold, modifier = modifier.semantics { heading() })
}

/** Categorias oficiais do Átrio: o texto sempre identifica o destino, não a cor. */
private fun forumIcon(category: String): ImageVector = when (category) {
    "Sagradas Escrituras" -> Icons.Outlined.MenuBook
    "Apologética" -> Icons.Outlined.Shield
    "Vida espiritual" -> Icons.Outlined.FavoriteBorder
    "História da Igreja" -> Icons.Outlined.AccountBalance
    "Liturgia" -> Icons.Outlined.Home
    "Santos" -> Icons.Outlined.AccountCircle
    "Juventude" -> Icons.Outlined.Groups
    else -> Icons.Outlined.ChatBubbleOutline
}

@Composable
internal fun CommunityScreen(posts: List<Post>, onChoose: (String) -> Unit) {
    val reduceMotion = AtrioMotion.reduced()
    Column(Modifier.fillMaxSize().padding(horizontal = AtrioDimensions.ScreenMargin)) {
        Spacer(Modifier.height(14.dp))
        SectionTitle("Fóruns da comunidade")
        Spacer(Modifier.height(7.dp))
        Text("Encontre uma conversa sobre a fé.", fontSize = 14.sp, color = Muted)
        Spacer(Modifier.height(18.dp))
        // A grade passa a uma coluna quando a largura ou a fonte não comportar duas.
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 25.dp)
        ) {
            gridItems(categories, key = { it.first }) { (cat, _) ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.98f else 1f,
                    animationSpec = if (reduceMotion) snap() else tween(AtrioMotion.FORUM_MS),
                    label = "Pressão no fórum"
                )
                Card(
                    onClick = { onChoose(cat) },
                    interactionSource = interaction,
                    modifier = Modifier.fillMaxWidth().graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }.testTag("atrio-forum-${categories.indexOfFirst { it.first == cat }}"),
                    shape = RoundedCornerShape(AtrioDimensions.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Line)
                ) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 125.dp).padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(forumIcon(cat), contentDescription = null, tint = Gold,
                            modifier = Modifier.size(32.dp))
                        Text(cat, color = Ink, fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        val count = posts.count { it.category == cat }
                        Text(
                            "$count " + if (count == 1) "discussão" else "discussões",
                            color = Muted, fontSize = AtrioType.compact, textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PublishScreen(publishing: Boolean = false, onPublish: (String, String, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(categories[0].first) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(17.dp)) {
        SectionTitle("Nova discussão")
        Spacer(Modifier.height(7.dp))
        Text("Uma boa pergunta pode abrir uma grande conversa.", fontSize = AtrioType.secondary, color = Muted)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 120) title = it },
            modifier = Modifier.fillMaxWidth().testTag("atrio-publish-title"), label = { Text("Título da publicação") }, placeholder = { Text("Sobre o que deseja conversar?") })
        Spacer(Modifier.height(16.dp))
        Text("Escolha um assunto", fontSize = AtrioType.secondary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        categories.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (cat, _) ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = AtrioType.compact) })
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(value = body, onValueChange = { if (it.length <= 1200) body = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).testTag("atrio-publish-body"),
            label = { Text("Sua reflexão ou pergunta") },
            placeholder = { Text("Compartilhe sua dúvida ou experiência com respeito...") }, minLines = 5)
        Text("${body.length}/1200", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End, color = Muted, fontSize = AtrioType.compact)
        Spacer(Modifier.height(13.dp))
        Text("🕊️ Seja cordial, evite dados pessoais sensíveis e respeite as regras da comunidade.", color = Muted, fontSize = AtrioType.secondary, lineHeight = AtrioType.secondaryLine)
        Spacer(Modifier.height(18.dp))
        // A confirmação pode ser adiada pelo Guardião ou falhar na rede.
        // O envio bem-sucedido sai desta tela e descarta o rascunho.
        Button(onClick = { onPublish(title.trim(), body.trim(), category) },
            enabled = !publishing && title.trim().length >= 5 && body.trim().length >= 5,
            modifier = Modifier.fillMaxWidth().heightIn(min = AtrioDimensions.TouchTarget).testTag("atrio-publish-submit"), shape = RoundedCornerShape(12.dp)) {
            if (publishing) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            Text(if (publishing) "Publicando…" else "Publicar discussão")
        }
    }
}

@Composable
internal fun SavedScreen(posts: List<Post>, onDiscover: () -> Unit, onOpen: (String) -> Unit, onLike: (String) -> Unit, onSave: (String) -> Unit,
    loading: Boolean = false, footer: @Composable () -> Unit = {},
    onOpenProfile: (String, String) -> Unit = { _, _ -> },
    loadError: Boolean = false, onRetry: () -> Unit = {}) {
    LazyColumn(Modifier.fillMaxSize().testTag("atrio-saved-list"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionTitle("Publicações salvas") }
        if (posts.isEmpty() && !loading) item {
            if (loadError) EmptyState("⚠️", "Não foi possível carregar os salvos",
                "Confira sua conexão e tente novamente.", "Tentar novamente", onRetry)
            else EmptyState("🔖", "Suas discussões salvas aparecerão aqui",
                "Toque no marcador de uma publicação para encontrá-la aqui.", "Explorar discussões", onDiscover)
        }
        items(posts, key = { it.id }) { p -> DiscussionCard(p, onOpen, onLike, onSave,
            onOpenProfile = onOpenProfile) }
        item { footer() }
    }
}

@Composable
private fun ProfileScreen(name: String, posts: List<Post>, onRename: () -> Unit, onCreate: () -> Unit,
    onOpen: (String) -> Unit, onLike: (String) -> Unit, onSave: (String) -> Unit, onReset: () -> Unit) {
    val mine = posts.filter { it.mine }
    var confirmReset by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(name, Modifier.size(78.dp))
                Spacer(Modifier.height(9.dp))
                Text(name, fontFamily = FontFamily.Serif, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Membro da comunidade Átrio", fontSize = AtrioType.secondary, color = Muted)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRename, modifier = Modifier.testTag("atrio-profile-rename")) { Text("Editar nome") }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, Line)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 17.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Statistic("${mine.size}", "Publicações")
                    Statistic("${posts.count { it.saved }}", "Salvos")
                    Statistic("${mine.sumOf { it.likes }}", "Curtidas")
                }
            }
        }
        item { AppearanceSettings("") }
        item { SectionTitle("Minhas publicações") }
        if (mine.isEmpty()) item { EmptyState("✍️", "Sua voz faz diferença", "Compartilhe uma dúvida ou reflexão com a comunidade.", "Escrever agora", onCreate) }
        items(mine, key = { it.id }) { p -> DiscussionCard(p, onOpen, onLike, onSave) }
        item {
            Text("🔐 Esta versão é uma demonstração. Os dados ficam somente neste dispositivo; não existem contas reais nem servidor.", fontSize = AtrioType.secondary, color = Muted, lineHeight = AtrioType.secondaryLine)
            TextButton(onClick = { confirmReset = true }) { Text("Reiniciar demonstração") }
        }
    }
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text("Reiniciar demonstração?") },
        text = { Text("Suas publicações e preferências locais serão apagadas.") },
        confirmButton = { TextButton(onClick = { confirmReset = false; onReset() }) { Text("Reiniciar") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } })
}

@Composable
private fun Statistic(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 19.sp, color = Wine, fontWeight = FontWeight.Bold)
        Text(label, fontSize = AtrioType.compact, color = Muted)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun EmptyState(emoji: String, title: String, description: String, button: String, action: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 46.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 43.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, fontSize = 21.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Wine)
        Spacer(Modifier.height(7.dp))
        Text(description, fontSize = AtrioType.secondary, color = Muted, textAlign = TextAlign.Center, lineHeight = AtrioType.secondaryLine)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = action) { Text(button) }
    }
}
