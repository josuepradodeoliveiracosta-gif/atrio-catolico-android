package br.com.atriocatolico

import androidx.compose.material.icons.outlined.StarBorder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class ProfileSection {
    Identity,
    Timeline,
    Channel,
    Participation,
    Publication,
    Badges,
    Preferences,
    Notifications,
    Support,
    Account,
    Help,
    Footer,
    Journey
}

@Composable
internal fun OnlineProfileScreen(
    db: FirebaseFirestore, uid: String, name: String, email: String, biography: String,
    profileSettingsMenuOpen: Boolean = false,
    onCloseProfileSettingsMenu: () -> Unit = {},
    onSignOut: () -> Unit, onModeration: (() -> Unit)?, onClergyReview: (() -> Unit)?,
    onOpen: (String) -> Unit, onNotifications: () -> Unit, onReviews: () -> Unit,
    followedRevision: Int = 0,
    followedRemoteEnabled: Boolean = false, followedRemoteIds: Set<String> = emptySet(),
    followedRemoteLoading: Boolean = false, followedRemoteFailed: Boolean = false,
    onPhotoChanged: () -> Unit = {},
    otaStatus: OtaCheckStatus = OtaCheckStatus.Idle,
    onRefreshUpdates: () -> Unit = {},
    otaDownload: OtaDownloadState = OtaDownloadState.Idle,
    otaInstallMessage: String = "",
    onDownloadUpdate: (OtaApkOffer) -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onConversations: (() -> Unit)? = null,
    forumRetired: Boolean = false,
    feedEnabled: Boolean = false
) {
    val profileV5 = ProfileV5ThemePolicy.enabled(
        BuildConfig.BUILD_TYPE, BuildConfig.DEBUG, BuildConfig.ATRIO_QA_PROFILE_V5,
        BuildConfig.ATRIO_QA_GERAL_CELULAR_PILOT, BuildConfig.ATRIO_QA_GERAL_REMOTE,
        BuildConfig.ATRIO_QA_GERAL_PUSH, BuildConfig.ATRIO_QA_PROFILE_V5_FUNCTIONAL
    )
    val profileV6 = profileV5 && BuildConfig.ATRIO_QA_PROFILE_V6 &&
        !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.ATRIO_QA_GERAL_CELULAR_PILOT
    val profileListState = rememberLazyListState()
    var settingsPage by rememberSaveable(uid) { mutableStateOf<ProfileSection?>(null) }
    val openSettingsPage = settingsPage.takeIf { profileV6 }
    val settingsListState = key(openSettingsPage) { rememberLazyListState() }
    val sections = when {
        openSettingsPage != null -> listOf(openSettingsPage)
        profileV6 -> listOf(ProfileSection.Identity, ProfileSection.Journey,
            ProfileSection.Participation, ProfileSection.Timeline, ProfileSection.Channel, ProfileSection.Footer)
        else -> ProfileSection.entries.filterNot { it == ProfileSection.Journey }
    }
    val scope = rememberCoroutineScope()
    var contributionsOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var badgesOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var discussionsOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var followedOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var profilePreviewOpen by rememberSaveable(uid) { mutableStateOf(false) }
    var accountExpanded by rememberSaveable(uid) { mutableStateOf(false) }
    var helpExpanded by rememberSaveable(uid) { mutableStateOf(false) }
    BackHandler(enabled = contributionsOpen) { contributionsOpen = false }
    BackHandler(enabled = badgesOpen) { badgesOpen = false }
    BackHandler(enabled = discussionsOpen) { discussionsOpen = false }
    BackHandler(enabled = followedOpen) { followedOpen = false }
    BackHandler(enabled = profilePreviewOpen) { profilePreviewOpen = false }
    BackHandler(enabled = openSettingsPage != null && !profileSettingsMenuOpen) { settingsPage = null }
    BackHandler(enabled = profileSettingsMenuOpen, onBack = onCloseProfileSettingsMenu)

    if (followedOpen && !forumRetired) {
        FollowedDiscussionsScreen(db, uid, followedRevision,
            onBack = { followedOpen = false }, onOpen = onOpen,
            remoteEnabled = followedRemoteEnabled, remoteIds = followedRemoteIds,
            remoteLoading = followedRemoteLoading, remoteFailed = followedRemoteFailed)
    } else if (contributionsOpen) {
        ContributionProgressScreen(db, uid, onBack = { contributionsOpen = false }, feedEnabled = feedEnabled)
    } else if (discussionsOpen && !forumRetired) {
        ProfileDiscussionHistory(db, uid, onBack = { discussionsOpen = false }, onOpen = onOpen)
    } else if (badgesOpen) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                TextButton(onClick = { badgesOpen = false }) { Text("Voltar ao perfil") }
                SectionTitle("Gerenciar selos")
                Text("Sua identificação na comunidade", color = Muted, fontSize = AtrioType.secondary)
            }
            item { MemberBadgeRow(uid, Modifier.fillMaxWidth(), centered = true) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { BadgeSettings(uid) }
            }
        }
    } else if (profilePreviewOpen) {
        ProfileV3Preview(db, uid, name, biography, onClose = { profilePreviewOpen = false })
    } else {
        val founderCanBroadcast = onModeration != null && onClergyReview != null &&
            LocalFounderUid.current.isNotBlank() && LocalFounderUid.current == uid
        LazyColumn(
            state = if (openSettingsPage == null) profileListState else settingsListState,
            modifier = Modifier.fillMaxSize().background(Paper).testTag("atrio-profile-list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (openSettingsPage != null) {
                item(key = "v6-settings-back") {
                    Column {
                        TextButton(onClick = { settingsPage = null },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-profile-v6-back")) {
                            Text("Voltar ao perfil")
                        }
                        if (openSettingsPage == ProfileSection.Publication ||
                            openSettingsPage == ProfileSection.Notifications ||
                            openSettingsPage == ProfileSection.Support) {
                            ProfileSectionTitle(when (openSettingsPage) {
                                ProfileSection.Publication -> "Visibilidade do perfil"
                                ProfileSection.Notifications -> "Notificações"
                                else -> "Apoio ao desenvolvimento"
                            }, accessibleColors = true)
                        }
                    }
                }
            }
            items(sections, key = { it.name }) { section ->
                when (section) {
                    ProfileSection.Identity -> {
                        ProfileSectionTitle("Meu perfil", accessibleColors = profileV6)
                        if (profileV5) {
                            ProfileV5Header(Modifier.padding(top = 4.dp, bottom = 12.dp))
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(AtrioDimensions.CardRadius), border = BorderStroke(1.dp, Line)) {
                            Column(Modifier.fillMaxWidth()) {
                                if (!profileV5) ProfileIdentityCover()
                                Column(Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MemberAvatar(name, uid, Modifier.size(80.dp).testTag("atrio-profile-avatar"))
                                    if (LocalFounderUid.current.isNotBlank() && LocalFounderUid.current == uid) {
                                        FounderBadgeArt(Modifier.size(58.dp), compact = true)
                                    }
                                    Text(name, fontFamily = FontFamily.Serif,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("atrio-profile-identity-name"))
                                    MemberBadgeRow(uid, Modifier.fillMaxWidth(), centered = true)
                                    ContributionPublicBadge(db, uid, Modifier.fillMaxWidth())
                                    Text(biography.ifBlank { "Conte um pouco sobre sua caminhada na fé." },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = AtrioType.reading, lineHeight = AtrioType.readingLine,
                                        textAlign = TextAlign.Center)
                                    ProfileV3Editor(db, uid, ProfileIdentity(name, biography),
                                        onPhotoChanged = onPhotoChanged,
                                        editButtonModifier = if (profileV5) Modifier.heightIn(min = 48.dp) else Modifier)
                                    if (profileV6) {
                                        TextButton(onClick = { profilePreviewOpen = true },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                .testTag("atrio-profile-v3-preview")) {
                                            Text("Prévia do perfil público")
                                        }
                                    } else ProfileV3PreviewButton { profilePreviewOpen = true }
                                }
                            }
                        }
                        if (profileV5 && !profileV6) {
                            ProfileV5ContributionSummary(
                                db, uid, onOpen = { contributionsOpen = true },
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                        ProfileV3Summary(db, uid, modifier = Modifier.padding(top = 16.dp))
                    }
                    ProfileSection.Journey -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProfileV5ContributionSummary(db, uid, onOpen = { contributionsOpen = true })
                            ProfileCard {
                                ProfileAction("Meus selos", "Veja sua identificação na comunidade.",
                                    Icons.Outlined.VerifiedUser, tag = "atrio-profile-badges") { badgesOpen = true }
                            }
                        }
                    }
                    ProfileSection.Timeline -> if (feedEnabled) ProfileTimeline(db, ownerUid = uid, viewerUid = uid) else Unit
                    ProfileSection.Channel -> if (feedEnabled) ProfileChannel(db, ownerUid = uid, viewerUid = uid, ownerName = name) else Unit
                    ProfileSection.Participation -> {
                        ProfileSectionTitle(if (profileV6) "Minha atividade" else "Minha participação", accessibleColors = profileV6)
                        Column(
                            Modifier.fillMaxWidth().testTag("atrio-profile-participation"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (onConversations != null || !forumRetired) {
                                ProfileParticipationCard("Conversas e atividades") {
                                    if (onConversations != null) {
                                        ProfileAction(
                                            if (BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW) "Chat" else "Conversas",
                                            "Mensagens privadas, solicitações e privacidade.",
                                            Icons.Outlined.Forum,
                                            tag = "atrio-profile-participation-chat",
                                            onClick = onConversations
                                        )
                                    }
                                    if (!forumRetired) {
                                        if (onConversations != null) HorizontalDivider()
                                        ProfileAction(
                                            "Minhas discussões",
                                            "Veja as discussões mais recentes e carregue outras quando desejar.",
                                            Icons.Outlined.Forum, tag = "atrio-profile-participation-history"
                                        ) { discussionsOpen = true }
                                        HorizontalDivider()
                                        ProfileAction(
                                            "Discussões acompanhadas",
                                            if (followedRemoteEnabled) "Lista sincronizada na sua conta."
                                            else "Sua lista pessoal neste aparelho.",
                                            Icons.Outlined.BookmarkBorder,
                                            tag = "atrio-profile-participation-followed"
                                        ) { followedOpen = true }
                                    }
                                }
                            }
                            ProfileParticipationCard(if (profileV6) "Revisões" else "Contribuição e revisões") {
                                if (!profileV6) {
                                    ProfileAction(
                                        "Insígnias de contribuição",
                                        "Acompanhe as três trilhas e escolha uma para destacar no perfil.",
                                        Icons.Outlined.StarBorder, tag = "atrio-profile-participation-contribution"
                                    ) { contributionsOpen = true }
                                    HorizontalDivider()
                                }
                                ProfileAction(
                                    "Minhas revisões", "Acompanhe suas revisões no Átrio Guardião.",
                                    Icons.Outlined.VerifiedUser, tag = "atrio-profile-participation-reviews",
                                    onClick = onReviews
                                )
                            }
                        }
                    }
                    ProfileSection.Publication -> {
                        ProfileCard(Modifier.testTag("atrio-profile-publication-card")) {
                            Column(Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PublicProfilePublicationSettings(db = db, uid = uid)
                            }
                        }
                    }
                    ProfileSection.Badges -> {
                        ProfileCard {
                            ProfileAction(
                                "Meus selos",
                                "Escolha sua identificação e acompanhe verificações.",
                                Icons.Outlined.VerifiedUser, tag = "atrio-profile-badges"
                            ) { badgesOpen = true }
                        }
                    }
                    ProfileSection.Preferences -> {
                        ProfileSectionTitle("Preferências", accessibleColors = profileV6)
                        AppearanceSettings(uid)
                    }
                    ProfileSection.Notifications -> { PushSettings(uid, db, onNotifications = onNotifications) }
                    ProfileSection.Support -> { DeveloperSupportPanel(db, uid, founderAdmin = founderCanBroadcast) }
                    ProfileSection.Account -> {
                        ProfileSectionTitle("Conta e privacidade", accessibleColors = profileV6)
                        ProfileCard {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(onClick = { accountExpanded = !accountExpanded },
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth().testTag("atrio-account-toggle")) {
                                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ProfileActionIcon(Icons.Outlined.PersonOutline)
                                        Text("Gerenciar conta", modifier = Modifier.weight(1f),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.titleMedium)
                                        Icon(if (accountExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = if (accountExpanded) "Recolher conta" else "Expandir conta",
                                            tint = Wine)
                                    }
                                }
                                if (accountExpanded) {
                                    HorizontalDivider(color = Line)
                                Text(email.ifBlank { "Conta autenticada" }, style = MaterialTheme.typography.bodyLarge)
                                Text("Seu e-mail é privado. Sua apresentação só fica pública após sua autorização.",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                EmailVerificationPanel(uid)
                                Text("Personalização opcional", color = Wine,
                                    style = MaterialTheme.typography.titleMedium)
                                RegistrationOptionalPreferences(db = db, uid = uid, firstAccess = false)
                                OutlinedButton(onClick = onSignOut,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .testTag("atrio-profile-signout")) {
                                    Text("Sair da conta")
                                }
                                HorizontalDivider()
                                AccountDeletionRequestPanel(db, uid)
                                }
                            }
                        }
                    }
                    ProfileSection.Help -> {
                        ProfileSectionTitle("Ajuda e suporte", accessibleColors = profileV6)
                        ProfileCard {
                            Column(Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Átrio Católico · ${BuildConfig.ATRIO_VISIBLE_VERSION}",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Encontre atualizações, orientações e recursos para resolver dificuldades.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = { helpExpanded = !helpExpanded },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .testTag("atrio-help-toggle")) {
                                    Text(if (helpExpanded) "Recolher ajuda e ferramentas" else "Ver ajuda e ferramentas",
                                        modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    Icon(if (helpExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = if (helpExpanded) "Recolher ajuda" else "Expandir ajuda",
                                        tint = Wine)
                                }
                                if (helpExpanded) {
                                    HorizontalDivider(color = Line)
                                    Text("Atualizações e instalação",
                                        color = Wine, style = MaterialTheme.typography.titleMedium)
                                    OtaUpdatesSection(otaStatus, onRefreshUpdates, otaDownload, otaInstallMessage,
                                        onDownloadUpdate, onCancelUpdateDownload, onInstallUpdate)
                                    HorizontalDivider(color = Line)
                                    PushSettings(uid, db, advancedOnly = true)
                                    if (onModeration != null || onClergyReview != null) {
                                        HorizontalDivider(color = Line)
                                        Text("Administração", fontWeight = FontWeight.Bold, color = Wine)
                                        onModeration?.let { action ->
                                            OutlinedButton(onClick = action, modifier = Modifier.fillMaxWidth()) {
                                                Text("Moderação de conteúdo e fotos")
                                            }
                                        }
                                        onClergyReview?.let { action ->
                                            OutlinedButton(onClick = action, modifier = Modifier.fillMaxWidth()) {
                                                Text("Solicitações de selos")
                                            }
                                        }
                                    }
                                    if (founderCanBroadcast) AdminBroadcastPanel()
                                }
                            }
                        }
                    }
                    ProfileSection.Footer -> { ProfileBasilicaFooter() }
                }
            }
        }
    }
    if (profileSettingsMenuOpen) {
        fun closeAndScroll(section: ProfileSection, beforeScroll: () -> Unit = {}) {
            onCloseProfileSettingsMenu()
            beforeScroll()
            if (profileV6) settingsPage = section
            else scope.launch {
                val index = sections.indexOf(section)
                if (index >= 0) profileListState.animateScrollToItem(index)
            }
        }
        AlertDialog(
            onDismissRequest = onCloseProfileSettingsMenu,
            title = { Text("Configurações") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { closeAndScroll(ProfileSection.Preferences) },
                        modifier = if (profileV6) Modifier.fillMaxWidth().heightIn(min = 48.dp) else Modifier) {
                        Text("Aparência")
                    }
                    Text("Meu perfil", style = MaterialTheme.typography.titleSmall, color = Wine)
                    TextButton(
                        onClick = { closeAndScroll(ProfileSection.Publication) },
                        modifier = Modifier.fillMaxWidth().then(if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier)
                            .testTag("atrio-profile-settings-public")
                    ) { Text(if (profileV6) "Visibilidade do perfil" else "Perfil público") }
                    if (!profileV6) TextButton(
                        onClick = { onCloseProfileSettingsMenu(); badgesOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("atrio-profile-settings-badges")
                    ) { Text("Gerenciar selos") }
                    HorizontalDivider()
                    Text("Conta e preferências", style = MaterialTheme.typography.titleSmall, color = Wine)
                    TextButton(
                        onClick = { closeAndScroll(ProfileSection.Account) { accountExpanded = true } },
                        modifier = Modifier.fillMaxWidth().then(if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier)
                            .testTag("atrio-profile-settings-account")
                    ) { Text("Conta e privacidade") }
                    TextButton(
                        onClick = {
                            if (profileV6) closeAndScroll(ProfileSection.Notifications)
                            else { onCloseProfileSettingsMenu(); onNotifications() }
                        },
                        modifier = Modifier.fillMaxWidth().then(if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier)
                            .testTag("atrio-profile-settings-notifications")
                    ) { Text("Notificações") }
                    HorizontalDivider()
                    Text("Ajuda e apoio", style = MaterialTheme.typography.titleSmall, color = Wine)
                    TextButton(
                        onClick = { closeAndScroll(ProfileSection.Help) { helpExpanded = true } },
                        modifier = Modifier.fillMaxWidth().then(if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier)
                            .testTag("atrio-profile-settings-help")
                    ) { Text("Ajuda e suporte") }
                    if (!profileV6) TextButton(
                        onClick = { closeAndScroll(ProfileSection.Help) { helpExpanded = true } },
                        modifier = Modifier.fillMaxWidth().testTag("atrio-profile-settings-updates")
                    ) { Text("Atualizações e instalação") }
                    TextButton(
                        onClick = { closeAndScroll(ProfileSection.Support) },
                        modifier = Modifier.fillMaxWidth().then(if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier)
                            .testTag("atrio-profile-settings-support")
                    ) { Text("Apoio ao desenvolvimento") }
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseProfileSettingsMenu,
                    modifier = if (profileV6) Modifier.heightIn(min = 48.dp) else Modifier) { Text("Fechar") }
            }
        )
    }
}

@Composable
internal fun ProfileEditorDialog(
    uid: String, name: String, biography: String,
    onClose: () -> Unit,
    onSave: (String, String, (Boolean) -> Unit) -> Unit,
    onSaved: () -> Unit = onClose
) {
    var draftName by rememberSaveable(uid) { mutableStateOf(name) }
    var draftBio by rememberSaveable(uid) { mutableStateOf(biography) }
    var busy by remember(uid) { mutableStateOf(false) }
    var failure by remember(uid) { mutableStateOf("") }
    var discardOpen by rememberSaveable(uid) { mutableStateOf(false) }
    val session = remember(uid) { ProfileEditorSession() }
    DisposableEffect(session) { onDispose { session.active = false } }
    val validName = draftName.trim().length in 2..35
    val changed = draftName.trim() != name || draftBio.trim() != biography
    fun closeEditor() {
        if (!busy) {
            if (changed) discardOpen = true else onClose()
        }
    }
    AlertDialog(
        onDismissRequest = ::closeEditor,
        title = { Text("Editar perfil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileIdentityFields(
                    name = draftName, onNameChange = { draftName = it },
                    bio = draftBio, onBioChange = { draftBio = it },
                    enabled = !busy, nameError = !validName
                )
                Text("O nome será usado nas próximas publicações. Sua apresentação só é pública com sua autorização.",
                    color = Muted, fontSize = AtrioType.secondary)
                if (failure.isNotBlank()) Text(failure, color = MaterialTheme.colorScheme.error, fontSize = 14.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.testTag("atrio-profile-save"), enabled = !busy && validName && changed, onClick = {
                busy = true
                failure = ""
                onSave(draftName.trim(), draftBio.trim()) { successful ->
                    if (session.active) {
                        busy = false
                        if (successful) onSaved()
                        else failure = "Não foi possível salvar. Confira a conexão e tente novamente."
                    }
                }
            }) { Text(if (busy) "Salvando..." else "Salvar alterações") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = ::closeEditor) { Text("Cancelar") } }
    )
    if (discardOpen) AlertDialog(
        onDismissRequest = { discardOpen = false },
        title = { Text("Descartar alterações?") },
        text = { Text("As alterações ainda não foram salvas.") },
        confirmButton = { TextButton(onClick = onClose) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { discardOpen = false }) { Text("Continuar editando") } }
    )
}

internal class ProfileEditorSession(var active: Boolean = true)

@Composable
private fun ProfileSectionTitle(title: String, accessibleColors: Boolean = false) {
    val titleColor = if (accessibleColors) MaterialTheme.colorScheme.onSurface else Wine
    val accentColor = if (accessibleColors) MaterialTheme.colorScheme.primary else Gold
    val icon = when (title) {
        "Minha participação", "Minha atividade" -> Icons.Outlined.Groups
        "Preferências" -> Icons.Outlined.Settings
        "Conta e privacidade" -> Icons.Outlined.VerifiedUser
        "Ajuda e suporte" -> Icons.Outlined.Settings
        "Minhas publicações" -> Icons.Outlined.Forum
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            Text(title, fontFamily = FontFamily.Serif, color = titleColor, fontWeight = FontWeight.Bold,
                fontSize = 22.sp, modifier = Modifier.weight(1f).semantics { heading() })
        }
        HorizontalDivider(Modifier.fillMaxWidth(), color = accentColor, thickness = 1.dp)
    }
}

@Composable
private fun ProfileCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, Line),
        shape = RoundedCornerShape(AtrioDimensions.CardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        content = content
    )
}

@Composable
private fun ProfileParticipationCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    ProfileCard {
        Text(
            title, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                .semantics { heading() }
        )
        content()
    }
}

@Composable
private fun ProfileAction(
    title: String, description: String, icon: ImageVector, tag: String, onClick: () -> Unit
) {
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileActionIcon(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                // Informação contextual concisa, sem números potencialmente imprecisos.
                if (description.isNotBlank()) Text(description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ProfileActionIcon(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).background(WineSoft, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Wine, modifier = Modifier.size(22.dp))
    }
}
