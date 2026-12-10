package br.com.atriocatolico

import android.animation.ValueAnimator
import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.delay

// Chamado pelo efeito do Início na thread principal. Guarda só o dia, no aparelho.
internal fun SharedPreferences.claimDailyFeedShortcutMotion(epochDay: Long): Boolean {
    val key = "last_animated_epoch_day"
    if (getLong(key, Long.MIN_VALUE) >= epochDay) return false
    edit().putLong(key, epochDay).apply()
    return true
}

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
    onSearchToggle: () -> Unit = {},
    onNotifications: () -> Unit = {},
    unreadNotifications: Int = 0,
    depthEnabled: Boolean = false,
    dailyReadings: DailyLiturgyFeedSession? = null,
    sharedPost: FeedPostLinks.Request? = null,
) {
    // O SaveableStateProvider do Início é separado por UID: restaura a leitura ao trocar de aba.
    val reading = rememberSaveable(db, uid, saver = LazyListState.Saver) { LazyListState() }
    var following by rememberSaveable(uid) { mutableStateOf(false) }
    var visibleCount by rememberSaveable(uid) { mutableStateOf(20) }
    val muralState = rememberSaveableStateHolder()
    var dailyReader by rememberSaveable(uid) { mutableStateOf<DailyHomeReader?>(null) }
    var returnToDaily by remember(uid) { mutableStateOf<DailyHomeReader?>(null) }
    val liturgyFocus = remember { FocusRequester() }
    val saintFocus = remember { FocusRequester() }
    var muralOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var muralUnread by rememberSaveable(uid) { mutableStateOf(false) }
    var muralSignal by remember(db, uid) { mutableStateOf(0) }
    val muralProgress = remember(db, uid) { Animatable(1f) }
    val muralMotionLatch = remember(db, uid) { MuralMotionLatch() }
    LaunchedEffect(uid, sharedPost) { if (sharedPost != null) muralOpen = false }
    if (muralOpen) {
        muralState.SaveableStateProvider(uid) {
            QuestionsMuralScreen(db, uid, blockedMembers) { muralOpen = false }
        }
        return
    }
    var retry by remember(uid) { mutableStateOf(0) }
    var savedOpen by rememberSaveable(uid) { mutableStateOf(false) }
    val (savedLiturgy, toggleLiturgySave) = rememberSavedLiturgy(uid)
    var detail by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var channelPost by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var channelAuthor by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    fun closeChannel() { channelPost = null; channelAuthor = null }
    LaunchedEffect(uid, sharedPost) {
        if (sharedPost != null) {
            savedOpen = false
            closeChannel()
            detail = sharedPost.id
            FeedPostLinks.consume(sharedPost)
        }
    }
    val state = observeCommunityFeed(
        db = db, uid = uid, blockedMembers = blockedMembers,
        following = following, questions = false, visibleCount = visibleCount,
        retry = retry, detailOpen = detail != null, searchOpen = searchOpen, search = search,
        includeOwnTimeline = depthEnabled,
    )

    var depthSelection by remember(db, uid) { mutableStateOf<DocumentSnapshot?>(null) }
    var depthEdit by remember(db, uid) { mutableStateOf(false) }
    var depthFocus by remember(db, uid) { mutableStateOf<FocusRequester?>(null) }
    var restoreDepthFocus by remember(db, uid) { mutableStateOf<FocusRequester?>(null) }
    fun closeDepth() {
        restoreDepthFocus = depthFocus
        depthFocus = null
        depthSelection = null
    }
    val depthPost = depthSelection?.takeUnless { it.getString("authorUid") in blockedMembers }?.let { selected ->
        // Paginação e perda de rede podem remover temporariamente o cartão.
        // O painel revalida o acesso no servidor e não lê o texto do cache.
        state.posts.firstOrNull { it.id == selected.id } ?: selected
    }
    if (depthEnabled && depthPost != null) {
        key(db, uid, depthPost.id) {
            FeedEditorialTheme {
                FeedDepthDialog(depthPost, uid, feedAuthorName(db, depthPost.getString("authorUid").orEmpty()),
                    depthEdit, ::closeDepth)
            }
        }
    }
    LaunchedEffect(depthEnabled, depthPost?.id) {
        if (depthSelection != null && (!depthEnabled || depthPost == null)) closeDepth()
    }
    LaunchedEffect(restoreDepthFocus) {
        val requester = restoreDepthFocus ?: return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        try { requester.requestFocus() } catch (_: IllegalStateException) { }
        restoreDepthFocus = null
    }

    val actionIds = if (detail != null) setOf(detail!!) else if (channelPost == null && !savedOpen) {
        state.posts.map { it.id }.toSet()
    } else emptySet()
    val postActions = rememberFeedPostActions(db, uid, actionIds)
    val likeCountsReady = rememberFeedLikeCountsReady(db, uid)
    val prayerPilot = feedDocument(db, "app_config", "community_feed")
        ?.takeUnless { it.metadata.hasPendingWrites() }?.getBoolean("lacosPrayerEnabled") == true

    BackHandler(enabled = detail != null || channelPost != null) {
        if (detail != null) detail = null else closeChannel()
    }
    if (detail != null) {
        key(db, uid, detail) {
            val id = detail!!
            FeedPublicationDetail(db, uid, id, state.friends, blockedMembers,
                onBack = { detail = null }, v2Image = true,
                extraActions = {
                    FeedEditorialTheme {
                        FeedEditorialActionBar(postActions.flags(id), postActions.busy(id),
                            { postActions.toggle(id, FeedPostAction.Like) }, null,
                            { postActions.toggle(id, FeedPostAction.Save) },
                            likeCount = rememberFeedLikeCount(db, uid, id, likeCountsReady))
                        postActions.feedback?.let { notice ->
                            Text(notice, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error)
                        }
                    }
                })
        }
        return
    }
    if (savedOpen) {
        FeedEditorialSaved(db, uid, blockedMembers, savedLiturgy, toggleLiturgySave,
            onOpen = { detail = it }, onBack = { savedOpen = false })
        return
    }
    val source = channelPost
    val owner = channelAuthor
    if (source != null && owner != null) {
        key(db, uid, source, owner) {
            FeedChannelFromPublication(db, uid, source, owner, blockedMembers, ::closeChannel)
        }
        return
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var inForeground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            inForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (!inForeground) muralMotionLatch.take(muralSignal)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var muralAlertReady = false
    if (inForeground) {
        val arrivals = observeMuralArrivals(db, uid, blockedMembers)
        val tracker = remember(db, uid) { MuralArrivalTracker(uid) }
        var ready by remember(db, uid) { mutableStateOf(false) }
        LaunchedEffect(tracker, arrivals) {
            if (tracker.observe(arrivals) && !muralUnread) {
                muralUnread = true
                muralSignal++
            }
            ready = arrivals != null
        }
        muralAlertReady = ready
    }
    LaunchedEffect(muralSignal, inForeground) {
        val freshMotion = muralMotionLatch.take(muralSignal)
        muralProgress.snapTo(1f)
        if (freshMotion && inForeground && muralUnread && ValueAnimator.areAnimatorsEnabled()) {
            muralProgress.snapTo(0f)
            muralProgress.animateTo(1f, tween(MURAL_ALERT_MOTION_MS, easing = LinearEasing))
        }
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
        reading.requestScrollToItem(0)
    }
    // Não gaste o balanço com o cabeçalho fora da tela, em segundo plano
    // ou atrás de um painel. A marca local sobrevive à troca de aba e ao reinício.
    val shareContext = LocalContext.current
    val context = shareContext.applicationContext
    val shortcutPrefs = remember(context) {
        context.getSharedPreferences("atrio_daily_shortcut_motion", Context.MODE_PRIVATE)
    }
    val shortcutDay = LocalLiturgicalDate.current.toEpochDay()
    val shortcutsVisible by remember(reading) {
        derivedStateOf { reading.layoutInfo.visibleItemsInfo.any { it.key == "inicio-controls" } }
    }
    val canShowDailyMotion = inForeground && shortcutsVisible && dailyReader == null
    val dailyMotion = remember { Animatable(1f) }
    LaunchedEffect(shortcutPrefs, shortcutDay, canShowDailyMotion) {
        dailyMotion.snapTo(1f)
        if (canShowDailyMotion && ValueAnimator.areAnimatorsEnabled() &&
            shortcutPrefs.claimDailyFeedShortcutMotion(shortcutDay)
        ) {
            dailyMotion.snapTo(0f)
            dailyMotion.animateTo(1f, tween(MURAL_ALERT_MOTION_MS, easing = LinearEasing))
        }
    }

    val feedDate = LocalLiturgicalDate.current
    val feedEpoch = feedDate.toEpochDay()
    // The saved query is inactive after closing the search, including for the daily reading card.
    val readingEligible = dailyReadings != null && !following && !searchOpen
    val readingDay = if (readingEligible) {
        val entry = rememberBrazilCalendarYear(feedDate.year)?.getOrNull(feedDate.dayOfYear - 1)
        rememberAnnualLiturgyDay(feedDate, entry?.primary?.title)
    } else null
    val readingContent = readingDay?.let { day ->
        day.forms.firstOrNull { it.id == day.primary }?.let { form -> day to form }
    }
    val receipt = remember(db, uid) { db.dailyLiturgyReceipt(uid) }
    val sessionGeneration = dailyReadings?.generation ?: 0
    val confirmedUnseen = if (dailyReadings != null && readingContent != null && inForeground)
        rememberDailyLiturgyUnseen(receipt, feedEpoch, sessionGeneration) else false
    val readingPost = readingContent?.takeIf { dailyReadings?.shownDay == feedEpoch }
    val offerReadingSlot = readingContent != null && readingPost == null && dailyReadings?.deniedDay != feedEpoch &&
        (confirmedUnseen || dailyReadings?.claimingDay == feedEpoch)
    val visibleReadingSlot by remember(reading) {
        derivedStateOf {
            val layout = reading.layoutInfo
            val slot = layout.visibleItemsInfo.firstOrNull { it.key == DAILY_LITURGY_FEED_SLOT }
            slot != null && minOf(slot.offset + slot.size, layout.viewportEndOffset) -
                maxOf(slot.offset, layout.viewportStartOffset) >= (slot.size + 1) / 2
        }
    }
    val formId = readingPost?.second?.id
    var readingChapter by remember(uid, feedDate, formId, sessionGeneration, dailyReadings) {
        mutableStateOf<DailyFeedChapter?>(null)
    }
    val readingFocus = remember(uid, feedDate) { DailyFeedChapter.entries.associateWith { FocusRequester() } }
    var restoreReadingFocus by remember(uid, feedDate, sessionGeneration) {
        mutableStateOf<DailyFeedChapter?>(null)
    }
    val saintContent = rememberSaintHomeContent()
    val saintTitle = saintContent.highlight?.title ?: saintContent.day?.primary?.title
    val inputMode = LocalInputModeManager.current
    var chapterOpenedWithKeyboard by remember(uid, feedDate, formId, sessionGeneration) { mutableStateOf(false) }
    val canClaimReading = offerReadingSlot && visibleReadingSlot && inForeground &&
        dailyReader == null && depthPost == null
    LaunchedEffect(receipt, feedEpoch, sessionGeneration, canClaimReading) {
        if (canClaimReading) {
            delay(220) // Não consome a leitura numa passagem rápida durante a rolagem.
            dailyReadings?.reserve(receipt, feedEpoch) {
                lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        }
    }
    val chapter = readingChapter
    if (chapter != null && readingPost != null && dailyReader == null && depthPost == null) {
        val (day, form) = readingPost
        val closeChapter: () -> Unit = {
            restoreReadingFocus = chapter.takeIf { chapterOpenedWithKeyboard }
            chapterOpenedWithKeyboard = false
            readingChapter = null
        }
        if (chapter == DailyFeedChapter.SAINT) {
            SaintOfDayDialog(saintContent, onClose = closeChapter)
        } else {
            DailyLiturgyFeedPanel(feedDate, day, form, chapter, onClose = closeChapter)
        }
    }
    LaunchedEffect(restoreReadingFocus) {
        val target = restoreReadingFocus ?: return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        try { readingFocus.getValue(target).requestFocus() } catch (_: IllegalStateException) { }
        restoreReadingFocus = null
    }

    var restoreDailyKeyboardFocus by rememberSaveable(uid) { mutableStateOf(false) }
    val openDaily = { reader: DailyHomeReader ->
        restoreDailyKeyboardFocus = inputMode.inputMode == InputMode.Keyboard
        dailyReader = reader
    }
    val closeDaily = {
        // A touch did not move keyboard focus. Requesting it now can scroll the feed.
        returnToDaily = dailyReader.takeIf { restoreDailyKeyboardFocus }
        restoreDailyKeyboardFocus = false
        dailyReader = null
    }
    when (dailyReader) {
        DailyHomeReader.LITURGY -> DailyLiturgyDialog(onClose = closeDaily)
        DailyHomeReader.SAINT -> SaintOfDayDialog(saintContent, onClose = closeDaily)
        null -> Unit
    }
    LaunchedEffect(returnToDaily) {
        val target = returnToDaily ?: return@LaunchedEffect
        // Wait for the modal window to detach before restoring keyboard focus.
        repeat(2) { withFrameNanos { } }
        val requester = if (target == DailyHomeReader.LITURGY) liturgyFocus else saintFocus
        // The LazyColumn can remove the header if the underlying feed changed externally.
        try { requester.requestFocus() } catch (_: IllegalStateException) { }
        returnToDaily = null
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FeedEditorialTopBar(unreadNotifications, onSearchToggle, onNotifications, onPublish)
        FeedEditorialTheme {
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = refresh, modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("atrio-community-feed"),
                    state = reading,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "inicio-controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            FeedVisualHeader(
                                onPublish = onPublish,
                                onMural = {
                                    muralUnread = false
                                    muralMotionLatch.take(muralSignal)
                                    muralOpen = true
                                },
                                muralUnread = muralUnread,
                                muralMotionProgress = { muralProgress.value },
                                muralAlertReady = muralAlertReady,
                                onSaintOfDay = { openDaily(DailyHomeReader.SAINT) },
                                onDailyLiturgy = { openDaily(DailyHomeReader.LITURGY) },
                                liturgyFocus = liturgyFocus,
                                saintFocus = saintFocus,
                                dailyMotionProgress = { dailyMotion.value },
                                editorial = true,
                            )
                            if (showWelcome) LiturgicalWelcome(memberName, compact = true)
                            Row {
                                if (onLegacyForums != null) TextButton(onClick = onLegacyForums) { Text("Fóruns") }
                                TextButton(onClick = { savedOpen = true },
                                    modifier = Modifier.testTag("atrio-editorial-open-saved"),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                    Text("Salvos")
                                }
                            }
                            FeedVisualFilters(
                                following = following,
                                onRecent = { if (following) { following = false; resetFiltersPage() } },
                                onFollowing = { if (!following) { following = true; resetFiltersPage() } },
                                editorial = true,
                            )
                            if (searchOpen) OutlinedTextField(
                                search, onTextSearch, label = { Text("Buscar no feed") },
                                singleLine = true, modifier = Modifier.fillMaxWidth().testTag("atrio-feed-search-field"),
                            )
                        }
                    }
                    if (readingPost != null || offerReadingSlot) item(key = DAILY_LITURGY_FEED_SLOT) {
                        if (readingPost != null) {
                            val (day, form) = readingPost
                            Column {
                                DailyLiturgyFeedCard(feedDate, day, form, saintTitle, readingFocus::getValue) { target ->
                                    if (readingChapter == null && dailyReader == null && depthPost == null) {
                                        chapterOpenedWithKeyboard = inputMode.inputMode == InputMode.Keyboard
                                        readingChapter = target
                                    }
                                }
                                TextButton(onClick = { toggleLiturgySave(feedDate) }) {
                                    Text(if (feedDate in savedLiturgy) "Remover dos Salvos" else "Salvar liturgia")
                                }
                            }
                        } else {
                            Spacer(Modifier.height(52.dp).testTag("atrio-daily-readings-slot"))
                        }
                    }
                    postActions.feedback?.let { notice ->
                        item { Text(notice, Modifier.testTag("atrio-feed-action-feedback")) }
                    }
                    items(state.posts, key = { "inicio-post:${it.id}" }) { entry ->
                        val authorUid = entry.getString("authorUid").orEmpty()
                        val author = feedAuthorName(db, authorUid)
                        val isChannel = entry.getString("destination") == "channel" && authorUid.isNotBlank()
                        val channelName = if (isChannel) feedChannelName(db, authorUid) else null
                        val createdAt = entry.getTimestamp("createdAt")?.toDate()
                        val dateLabel = remember(createdAt) {
                            createdAt?.let {
                                java.text.SimpleDateFormat("dd/MM/yyyy 'às' HH:mm",
                                    java.util.Locale.forLanguageTag("pt-BR")).format(it)
                            }
                        }
                        val depthMinutes = if (depthEnabled) entry.feedDepthMinutes() else null
                        val readerFocus = remember(entry.id) { FocusRequester() }
                        FeedVisualCard(
                            author = author, authorEnabled = authorUid.isNotEmpty(),
                            channelName = if (isChannel) channelName.orEmpty() else null,
                            dateLabel = dateLabel,
                            title = entry.getString("title").orEmpty(),
                            body = entry.getString("body").orEmpty(),
                            question = false,
                            onAuthor = { onAuthor(authorUid, author) },
                            onChannel = {
                                if (isChannel && authorUid !in blockedMembers &&
                                    entry.getBoolean("published") == true &&
                                    !entry.metadata.isFromCache && !entry.metadata.hasPendingWrites()) {
                                    channelAuthor = authorUid
                                    channelPost = entry.id
                                }
                            },
                            onOpen = { detail = entry.id },
                            media = { if (entry.getBoolean("hasImage") == true) FeedCardImage(entry, uid, editorial = true) },
                            editorial = true,
                            ownerOptions = {
                                if (depthEnabled && authorUid == uid && entry.getString("format") == "post") {
                                    FeedDepthOwnerMenu(depthMinutes != null) {
                                        depthEdit = true
                                        depthFocus = if (depthMinutes == null) null else readerFocus
                                        depthSelection = entry
                                    }
                                }
                            },
                            depthAction = {
                                if (depthMinutes != null) FeedDepthAction(depthMinutes, readerFocus) {
                                    depthEdit = false
                                    depthFocus = readerFocus
                                    depthSelection = entry
                                }
                            },
                            actionBar = {
                                FeedEditorialActionBar(postActions.flags(entry.id), postActions.busy(entry.id),
                                    { postActions.toggle(entry.id, FeedPostAction.Like) }, { detail = entry.id },
                                    { postActions.toggle(entry.id, FeedPostAction.Save) },
                                    likeCount = rememberFeedLikeCount(db, uid, entry.id, likeCountsReady),
                                    onShare = if (entry.metadata.isFromCache || entry.metadata.hasPendingWrites()) null
                                        else ({ FeedPostLinks.share(shareContext, entry.id) }))
                                if (prayerPilot) FeedPrayerAction(db, uid, entry.id, authorUid)
                            },
                        )
                    }
                    state.status?.let { status ->
                        item {
                            FeedVisualState(status, onRetry = refresh, onAction = {
                                following = false
                                resetFiltersPage()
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
    }
}

private enum class FeedChannelAccess { Checking, Allowed, Unavailable }

/** Revalida pela publicação selecionada; nunca enumera canais ou aceita dados locais pendentes. */
@Composable
private fun FeedChannelFromPublication(
    db: FirebaseFirestore, uid: String, postId: String, owner: String, blockedMembers: Set<String>,
    onBack: () -> Unit,
) {
    val blocked = owner in blockedMembers
    var access by remember(db, uid, postId, owner, blocked) { mutableStateOf(FeedChannelAccess.Checking) }
    var retry by remember(db, uid, postId, owner, blocked) { mutableStateOf(0) }
    DisposableEffect(db, uid, postId, owner, blocked, retry) {
        access = FeedChannelAccess.Checking
        if (blocked) onDispose {}
        else {
            val listener = db.collection("feed_posts").document(postId)
                .addSnapshotListener(MetadataChanges.INCLUDE) { post, error ->
                    when {
                        error != null -> access = FeedChannelAccess.Unavailable
                        post != null && !post.metadata.isFromCache && !post.metadata.hasPendingWrites() -> {
                            access = if (post.exists() && post.getString("authorUid") == owner &&
                                post.getString("destination") == "channel" && post.getBoolean("published") == true
                            ) FeedChannelAccess.Allowed else FeedChannelAccess.Unavailable
                        }
                        access == FeedChannelAccess.Allowed -> access = FeedChannelAccess.Checking
                    }
                }
            onDispose { listener.remove() }
        }
    }
    LaunchedEffect(db, uid, postId, owner, blocked, retry, access) {
        if (!blocked && access == FeedChannelAccess.Checking) {
            delay(10_000)
            if (access == FeedChannelAccess.Checking) access = FeedChannelAccess.Unavailable
        }
    }
    LazyColumn(Modifier.fillMaxSize().testTag("atrio-feed-channel-route"),
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(onClick = onBack) { Text("Voltar ao feed") } }
        if (blocked || access == FeedChannelAccess.Unavailable) item {
            Text("Canal indisponível por esta publicação.")
            if (!blocked) TextButton(onClick = { retry++ }) { Text("Tentar novamente") }
        } else if (access == FeedChannelAccess.Checking) item {
            Text("Verificando acesso ao canal…")
        } else item {
            val name = if (owner == uid) feedAuthorName(db, owner) else ""
            ProfileChannel(db, owner, uid, name, channelTabDetail = owner != uid)
        }
    }
}
