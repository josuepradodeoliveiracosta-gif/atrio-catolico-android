package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
    onSelect: (AtrioNavigationDestination) -> Unit,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                label = { Text(destination.label, fontSize = AtrioType.compact) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Wine, selectedTextColor = Wine, indicatorColor = WineSoft
                )
            )
        }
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

/** Lista apenas os canais seguidos pelo próprio usuário; as Rules proíbem listagem global. */
@Composable
internal fun AtrioChannelsDestination(
    db: FirebaseFirestore, uid: String, name: String, blocked: Set<String>,
) {
    var selected by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var followed by remember(db, uid) { mutableStateOf<List<String>>(emptyList()) }
    var failed by remember(db, uid) { mutableStateOf(false) }
    var loading by remember(db, uid) { mutableStateOf(true) }
    var retry by remember(db, uid) { mutableIntStateOf(0) }
    DisposableEffect(db, uid, retry) {
        loading = true
        failed = false
        val listener = db.collection("feed_following").document(uid).collection("channels")
            .limit(50).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    failed = true
                    loading = false
                    followed = emptyList()
                } else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    followed = snapshot.documents.map { it.id }
                    failed = false
                    loading = false
                }
            }
        onDispose { listener.remove() }
    }
    val allowed = followed.filterNot { it in blocked || it == uid }
    LaunchedEffect(selected, allowed, loading) {
        if (!loading && selected != null && selected != uid && selected !in allowed) selected = null
    }
    BackHandler(enabled = selected != null) { selected = null }
    LazyColumn(Modifier.fillMaxSize().testTag("atrio-channels"), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionTitle("Canais") }
        val owner = selected
        if (owner != null && (owner == uid || owner in allowed)) {
            item {
                TextButton(onClick = { selected = null }) { Text("Voltar aos canais") }
                ProfileChannel(db, owner, uid, if (owner == uid) name else "")
            }
        } else {
            item { Button(onClick = { selected = uid }) { Text("Meu canal") } }
            item { Text("Canais seguidos") }
            if (failed) item { TextButton(onClick = { retry++ }) { Text("Tentar novamente") } }
            else if (loading) item { CircularProgressIndicator() }
            else if (allowed.isEmpty()) item { Text("Nenhum canal seguido.") }
            items(allowed, key = { it }) { ownerUid ->
                val channel = feedDocument(db, "feed_channels", ownerUid)
                if (channel?.exists() == true) {
                    OutlinedButton(onClick = { selected = ownerUid }, modifier = Modifier.fillMaxWidth()) {
                        Text(channel.getString("name").orEmpty().ifBlank { "Canal" })
                    }
                }
            }
            if (followed.size == 50) item { Text("Exibindo até 50 canais seguidos.") }
        }
    }
}
