package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.delay
import com.google.firebase.firestore.FirebaseFirestore

internal enum class AtrioNavigationDestination(val label: String) {
    HOME("Início"), CHAT("Chat"), SHOP("Loja"), CHANNELS("Canais"), PROFILE("Perfil")
}

internal fun atrioNavigationPreviewAllowed(optIn: Boolean, buildType: String, remote: Boolean, emulator: Boolean) =
    optIn && buildType == "qaGeral" && !remote && emulator

/** A identidade da rodada é validada pelo chamador (pacote, Firebase e TLS). */
internal fun atrioCelularNavigationAllowed(
    optIn: Boolean, buildType: String, debug: Boolean, remote: Boolean, roundIdentity: Boolean
): Boolean = optIn && buildType == "qaGeral" && debug && remote && roundIdentity

internal fun atrioNavigationShopAvailable(localPreview: Boolean, cellularPreview: Boolean, qaShopEnabled: Boolean) =
    localPreview || (cellularPreview && qaShopEnabled)

internal fun atrioNavigationDestinations(chat: Boolean, shop: Boolean, channels: Boolean) =
    AtrioNavigationDestination.entries.filter { destination ->
        when (destination) {
            AtrioNavigationDestination.CHAT -> chat
            AtrioNavigationDestination.SHOP -> shop
            AtrioNavigationDestination.CHANNELS -> channels
            else -> true
        }
    }

/** A seleção efetiva nunca aponta para um destino retirado, mesmo antes de limpar o estado salvo. */
internal fun atrioActiveExtraDestination(
    preview: Boolean, requested: AtrioNavigationDestination?, available: List<AtrioNavigationDestination>
): AtrioNavigationDestination? = requested?.takeIf {
    preview && it in available && (it == AtrioNavigationDestination.SHOP || it == AtrioNavigationDestination.CHANNELS)
}

internal fun atrioSelectedDestination(
    showChat: Boolean, extra: AtrioNavigationDestination?, profile: Boolean
): AtrioNavigationDestination = when {
    showChat -> AtrioNavigationDestination.CHAT
    extra != null -> extra
    profile -> AtrioNavigationDestination.PROFILE
    else -> AtrioNavigationDestination.HOME
}

internal fun atrioCanOpenConversationNotice(
    conversationsAvailable: Boolean, visible: Boolean, navigationLocked: Boolean
): Boolean = conversationsAvailable && visible && !navigationLocked

@Composable
internal fun AtrioNavigationPreviewBar(
    destinations: List<AtrioNavigationDestination>,
    selected: AtrioNavigationDestination,
    enabled: Boolean = true,
    floating: Boolean = false,
    includeSystemInsets: Boolean = true,
    onSelect: (AtrioNavigationDestination) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val items: @Composable () -> Unit = {
        NavigationBar(
            containerColor = if (floating) Color.Transparent else colors.surface,
            windowInsets = if (includeSystemInsets) NavigationBarDefaults.windowInsets else WindowInsets(0, 0, 0, 0),
        ) {
            destinations.forEach { destination ->
                val icon = when (destination) {
                    AtrioNavigationDestination.HOME -> Icons.Outlined.Home
                    AtrioNavigationDestination.CHAT -> Icons.Outlined.ChatBubbleOutline
                    AtrioNavigationDestination.SHOP -> Icons.Outlined.ShoppingBag
                    AtrioNavigationDestination.CHANNELS -> Icons.Outlined.Podcasts
                    AtrioNavigationDestination.PROFILE -> Icons.Outlined.AccountCircle
                }
                NavigationBarItem(
                    selected = selected == destination,
                    enabled = enabled,
                    onClick = { onSelect(destination) },
                    modifier = Modifier.testTag("atrio-navigation-" + destination.name.lowercase()),
                    icon = { Icon(icon, contentDescription = null) },
                    label = {
                        if (floating) Text(
                            destination.label, fontSize = AtrioType.compact,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        ) else Text(destination.label, fontSize = AtrioType.compact)
                    },
                    colors = if (floating) NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary, selectedTextColor = colors.primary,
                        unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant,
                        indicatorColor = colors.secondaryContainer,
                    ) else NavigationBarItemDefaults.colors(
                        selectedIconColor = Wine, selectedTextColor = Wine, indicatorColor = WineSoft,
                    )
                )
            }
        }
    }
    if (floating) {
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("atrio-floating-navigation"),
            color = colors.surface,
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, colors.outlineVariant),
            shadowElevation = 6.dp,
            content = items,
        )
    } else items()
}

/** O espaço reservado é rolável: só o último item precisa subir acima da cápsula. */
@Composable
internal fun EditorialFloatingNavigationLayout(
    navigation: (@Composable () -> Unit)?,
    content: @Composable (Dp) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        var occupiedHeight by remember { mutableIntStateOf(0) }
        val clearance = if (navigation == null) 0.dp else with(LocalDensity.current) { occupiedHeight.toDp() }
        content(clearance)
        if (navigation != null) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { occupiedHeight = it.height }
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            ) { navigation() }
        }
    }
}

@Composable
internal fun EditorialDockedNavigationLayout(
    navigation: (@Composable (Boolean) -> Unit)?,
    content: @Composable () -> Unit,
) {
    if (navigation == null) content()
    else Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
        FeedEditorialTheme { navigation(false) }
    }
}

@Composable
internal fun AtrioPreviewPublishHeader(onPublish: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.3f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Início", Modifier.weight(1f))
                AtrioPreviewPublishButton(onPublish)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Início")
                AtrioPreviewPublishButton(onPublish, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun AtrioPreviewPublishButton(onPublish: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onPublish, modifier = modifier.heightIn(min = AtrioDimensions.TouchTarget)
        .testTag("atrio-home-publish")) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Publicar")
    }
}

internal enum class ChannelsLoadState { Loading, Empty, Error, Ready }

private const val ChannelsLoadTimeoutMillis = 10_000L

internal fun channelsVisibleFollowing(
    load: ChannelsLoadState, followed: List<String>, pendingUnfollows: Set<String>,
    blocked: Set<String>, viewer: String,
): List<String> = if (load != ChannelsLoadState.Ready) emptyList()
else (followed + pendingUnfollows).distinct().filterNot { it in blocked || it == viewer }

/** Lista apenas os canais seguidos pelo próprio usuário; as Rules proíbem listagem global. */
@Composable
internal fun AtrioChannelsDestination(
    db: FirebaseFirestore, uid: String, name: String, blocked: Set<String>,
) {
    var selected by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var retry by remember(db, uid) { mutableIntStateOf(0) }
    var followed by remember(db, uid, retry) { mutableStateOf<List<String>>(emptyList()) }
    var load by remember(db, uid, retry) { mutableStateOf(ChannelsLoadState.Loading) }
    DisposableEffect(db, uid, retry) {
        val listener = db.collection("feed_following").document(uid).collection("channels")
            .limit(50).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> {
                        followed = emptyList()
                        load = ChannelsLoadState.Error
                    }
                    snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites() -> {
                        followed = snapshot.documents.map { it.id }
                        load = ChannelsLoadState.Ready
                    }
                    snapshot?.metadata?.isFromCache == true && load == ChannelsLoadState.Ready -> {
                        followed = emptyList()
                        load = ChannelsLoadState.Loading
                    }
                }
            }
        onDispose { listener.remove() }
    }
    LaunchedEffect(db, uid, retry, load) {
        if (load == ChannelsLoadState.Loading) {
            delay(ChannelsLoadTimeoutMillis)
            if (load == ChannelsLoadState.Loading) load = ChannelsLoadState.Error
        }
    }
    var pendingUnfollows by remember(db, uid) { mutableStateOf<Set<String>>(emptySet()) }
    var unfollowFailed by remember(db, uid) { mutableStateOf(false) }
    val allowed = channelsVisibleFollowing(load, followed, pendingUnfollows, blocked, uid)
    LaunchedEffect(selected, allowed, load) {
        if (load != ChannelsLoadState.Loading && selected != null && selected != uid && selected !in allowed) {
            selected = null
        }
    }
    BackHandler(enabled = selected != null) { selected = null }
    key(db, uid) {
        val listState = rememberLazyListState()
        val owner = selected
        val screen = Modifier.fillMaxSize().testTag("atrio-channels")
        val padding = PaddingValues(16.dp)
        val spacing = Arrangement.spacedBy(12.dp)
        if (owner != null && (owner == uid || owner in allowed)) {
            key(owner) {
                LazyColumn(screen, contentPadding = padding, verticalArrangement = spacing) {
                    item {
                        TextButton(onClick = { selected = null }, modifier = Modifier.testTag("atrio-channel-back")) {
                            Text("Voltar aos canais")
                        }
                    }
                    item {
                        ProfileChannel(db, owner, uid, if (owner == uid) name else "",
                            channelTabDetail = owner != uid,
                            onUnfollowStarted = {
                                pendingUnfollows = pendingUnfollows + owner
                                unfollowFailed = false
                            },
                            onUnfollowFinished = { success ->
                                if (success) followed = followed.filterNot { it == owner }
                                pendingUnfollows = pendingUnfollows - owner
                                unfollowFailed = !success && selected != owner
                            },
                        )
                    }
                }
            }
        } else {
            LazyColumn(screen, state = listState, contentPadding = padding, verticalArrangement = spacing) {
                item { ChannelsHeader(onOpenOwn = { selected = uid }) }
                item {
                    Text("Canais seguidos", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() })
                }
                if (unfollowFailed && load == ChannelsLoadState.Ready) item {
                    Text("Não foi possível deixar de seguir. Abra o canal para tentar novamente.",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                val state = if (load == ChannelsLoadState.Ready && allowed.isEmpty()) ChannelsLoadState.Empty else load
                if (state != ChannelsLoadState.Ready) {
                    item { ChannelsFollowingMessage(state, onRetry = { retry++ }) }
                }
                items(allowed, key = { it }) { ownerUid ->
                    FollowedChannelCard(db, ownerUid) { selected = ownerUid }
                }
                if (followed.size == 50) item { Text("Exibindo até 50 canais seguidos.") }
            }
        }
    }
}

@Composable
internal fun ChannelsHeader(onOpenOwn: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.3f
        val title: @Composable (Modifier) -> Unit = {
            SectionTitle("Canais", it.semantics { heading() })
        }
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                title(Modifier.weight(1f))
                OwnChannelButton(onOpenOwn)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                title(Modifier)
                OwnChannelButton(onOpenOwn, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun OwnChannelButton(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onOpen, modifier = modifier.heightIn(min = AtrioDimensions.TouchTarget)
        .testTag("atrio-channels-own")) {
        Icon(Icons.Outlined.Podcasts, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Meu canal")
    }
}

@Composable
internal fun ChannelsFollowingMessage(state: ChannelsLoadState, onRetry: () -> Unit) {
    when (state) {
        ChannelsLoadState.Loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Carregando canais seguidos…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            repeat(2) { ChannelCardPlaceholder() }
        }
        ChannelsLoadState.Empty -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Você ainda não segue nenhum canal.",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text("No Início, toque no nome do canal em uma publicação para conhecê-lo.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ChannelsLoadState.Error -> Column {
            Text("Não foi possível carregar os canais seguidos.",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = AtrioDimensions.TouchTarget)) {
                Text("Tentar novamente")
            }
        }
        ChannelsLoadState.Ready -> Unit
    }
}

@Composable
private fun ChannelCardPlaceholder() {
    Surface(Modifier.fillMaxWidth().testTag("atrio-channel-placeholder"),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(0.55f).height(9.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(0.78f).height(7.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small))
            }
        }
    }
}

@Composable
private fun FollowedChannelCard(db: FirebaseFirestore, ownerUid: String, onOpen: () -> Unit) {
    var retry by remember(db, ownerUid) { mutableIntStateOf(0) }
    var load by remember(db, ownerUid, retry) { mutableStateOf(ChannelsLoadState.Loading) }
    var channel by remember(db, ownerUid, retry) {
        mutableStateOf<com.google.firebase.firestore.DocumentSnapshot?>(null)
    }
    DisposableEffect(db, ownerUid, retry) {
        val listener = db.collection("feed_channels").document(ownerUid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    channel = null
                    load = ChannelsLoadState.Error
                } else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    channel = snapshot.takeIf { it.exists() }
                    load = if (channel == null) ChannelsLoadState.Empty else ChannelsLoadState.Ready
                } else {
                    channel = null
                    if (load == ChannelsLoadState.Ready) load = ChannelsLoadState.Loading
                }
            }
        onDispose { listener.remove() }
    }
    LaunchedEffect(db, ownerUid, retry, load) {
        if (load == ChannelsLoadState.Loading) {
            delay(ChannelsLoadTimeoutMillis)
            if (load == ChannelsLoadState.Loading) load = ChannelsLoadState.Error
        }
    }
    val confirmed = channel
    when {
        confirmed != null && load == ChannelsLoadState.Ready -> ChannelsFollowingCard(
            confirmed.getString("name").orEmpty().ifBlank { "Canal" },
            confirmed.getString("description").orEmpty(),
            confirmed.getBlob("imageJpeg"),
            onOpen,
        )
        load == ChannelsLoadState.Loading -> ChannelCardPlaceholder()
        else -> Column {
            Text("Canal indisponível.", style = MaterialTheme.typography.bodyMedium)
            if (load == ChannelsLoadState.Error) {
                TextButton(onClick = { retry++ }) { Text("Tentar novamente") }
            }
        }
    }
}

@Composable
internal fun ChannelsFollowingCard(title: String, description: String, image: Blob?, onOpen: () -> Unit) {
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = AtrioDimensions.TouchTarget)
        .testTag("atrio-followed-channel-card")) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center) {
                FeedThumbnail(image, Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Podcasts, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("atrio-channel-cover-fallback"))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (description.isNotBlank()) {
                    Text(description, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}
