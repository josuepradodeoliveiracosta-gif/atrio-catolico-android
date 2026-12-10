package br.com.atriocatolico

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContactSupport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Componentes de apresentação exclusivos do feed. Sem consultas, estado de sessão
// ou ações sociais inventadas. Identidade e contraste vêm do tema litúrgico atual.
// Marcador não anunciado, para confirmar o bootstrap no ensaio QA.
internal val MuralAlertReadyKey = SemanticsPropertyKey<Boolean>("MuralAlertReady")

@Composable
internal fun FeedVisualHeader(
    onPublish: () -> Unit,
    onMural: () -> Unit,
    muralUnread: Boolean = false,
    muralMotionProgress: () -> Float = { 1f },
    muralAlertReady: Boolean = false,
    onSaintOfDay: (() -> Unit)? = null,
    onDailyLiturgy: (() -> Unit)? = null,
    liturgyFocus: FocusRequester? = null,
    saintFocus: FocusRequester? = null,
    dailyMotionProgress: () -> Float = { 1f },
    editorial: Boolean = false,
) {
    if (editorial) {
        Surface(Modifier.fillMaxWidth().testTag("atrio-feed-header"),
            shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (onDailyLiturgy != null) FeedEditorialShortcut(
                    "Liturgia", "Abrir Liturgia do Dia", onDailyLiturgy,
                    Modifier.weight(1f).testTag("atrio-feed-liturgy")
                        .then(liturgyFocus?.let { Modifier.focusRequester(it) } ?: Modifier),
                ) {
                    Box(Modifier.size(26.dp).feedShortcutMotion(dailyMotionProgress),
                        contentAlignment = Alignment.Center) { DailyLiturgyBookIcon() }
                }
                if (onSaintOfDay != null) FeedEditorialShortcut(
                    "Santo do Dia", "Abrir Santo do Dia", onSaintOfDay,
                    Modifier.weight(1.15f).testTag("atrio-feed-saint")
                        .then(saintFocus?.let { Modifier.focusRequester(it) } ?: Modifier),
                ) {
                    Box(Modifier.size(26.dp).feedShortcutMotion(dailyMotionProgress),
                        contentAlignment = Alignment.Center) { SaintHaloIcon() }
                }
                FeedEditorialShortcut(
                    "Mural", "Abrir Mural de perguntas", onMural,
                    Modifier.weight(1f).testTag("atrio-feed-mural").semantics {
                        this[MuralAlertReadyKey] = muralAlertReady
                        if (muralUnread) {
                            stateDescription = "Nova pergunta no Mural"
                            liveRegion = LiveRegionMode.Polite
                        }
                    },
                ) {
                    Box(Modifier.size(26.dp).feedShortcutMotion(muralMotionProgress),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                        if (muralUnread) Box(Modifier.align(Alignment.TopEnd).size(8.dp)
                            .background(MaterialTheme.colorScheme.error, CircleShape)
                            .testTag("atrio-mural-unread"))
                    }
                }
            }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().testTag("atrio-feed-header"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FeedTitleAndMural(onMural, muralUnread, muralMotionProgress, muralAlertReady,
            onSaintOfDay, onDailyLiturgy, liturgyFocus, saintFocus, dailyMotionProgress)
        AtrioPreviewPublishButton(onPublish, Modifier.fillMaxWidth())
    }
}

private fun Modifier.feedShortcutMotion(progress: () -> Float): Modifier = graphicsLayer {
    val fraction = progress()
    translationX = muralAlertOffsetDp(fraction).dp.toPx()
    rotationZ = muralAlertAngle(fraction)
}

@Composable
private fun FeedTitleAndMural(
    onMural: () -> Unit,
    muralUnread: Boolean,
    motionProgress: () -> Float,
    muralAlertReady: Boolean,
    onSaintOfDay: (() -> Unit)?,
    onDailyLiturgy: (() -> Unit)?,
    liturgyFocus: FocusRequester?,
    saintFocus: FocusRequester?,
    dailyMotionProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle("Início", Modifier.weight(1f).testTag("atrio-feed-heading"))
        if (onDailyLiturgy != null) IconButton(
            onClick = onDailyLiturgy,
            modifier = Modifier.size(48.dp).testTag("atrio-feed-liturgy")
                .then(liturgyFocus?.let { Modifier.focusRequester(it) } ?: Modifier)
                .semantics { contentDescription = "Abrir Liturgia do Dia" },
        ) {
            Box(Modifier.size(36.dp).feedShortcutMotion(dailyMotionProgress)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center) { DailyLiturgyBookIcon() }
        }
        if (onSaintOfDay != null) IconButton(
            onClick = onSaintOfDay,
            modifier = Modifier.size(48.dp).testTag("atrio-feed-saint")
                .then(saintFocus?.let { Modifier.focusRequester(it) } ?: Modifier)
                .semantics { contentDescription = "Abrir Santo do Dia" },
        ) {
            Box(Modifier.size(36.dp).feedShortcutMotion(dailyMotionProgress)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center) { SaintHaloIcon() }
        }
        IconButton(
            onClick = onMural,
            modifier = Modifier.size(48.dp).testTag("atrio-feed-mural").semantics {
                this[MuralAlertReadyKey] = muralAlertReady
                if (muralUnread) {
                    stateDescription = "Nova pergunta no Mural"
                    liveRegion = LiveRegionMode.Polite
                }
            },
        ) {
            // O botão conserva a geometria e o foco; só o desenho interno vibra.
            Box(
                Modifier.size(36.dp).feedShortcutMotion(motionProgress).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ContactSupport, contentDescription = "Abrir Mural de perguntas",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer)
                if (muralUnread) Box(
                    Modifier.align(Alignment.TopEnd).size(10.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape)
                        .testTag("atrio-mural-unread"),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedVisualFilters(
    following: Boolean,
    onRecent: () -> Unit,
    onFollowing: () -> Unit,
    editorial: Boolean = false,
) {
    if (editorial) {
        val accent = atrioSemanticColors.interaction
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.fillMaxWidth().testTag("atrio-feed-filters")) {
            TabRow(selectedTabIndex = if (following) 1 else 0,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = accent,
                modifier = Modifier.testTag("atrio-feed-source").semantics { isTraversalGroup = true },
            ) {
                Tab(selected = !following, onClick = onRecent,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-recentes")
                        .semantics { traversalIndex = 0f },
                    selectedContentColor = accent, unselectedContentColor = muted,
                    text = { Text("Recentes") })
                Tab(selected = following, onClick = onFollowing,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-seguindo")
                        .semantics { traversalIndex = 1f },
                    selectedContentColor = accent, unselectedContentColor = muted,
                    text = { Text("Seguindo") })
            }
        }
        return
    }
    Box(Modifier.fillMaxWidth().testTag("atrio-feed-filters")) {
        SingleChoiceSegmentedButtonRow(
            Modifier.fillMaxWidth().testTag("atrio-feed-source").semantics { isTraversalGroup = true },
        ) {
            SegmentedButton(
                selected = !following,
                onClick = onRecent,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-recentes")
                    .semantics { traversalIndex = 0f },
                icon = {},
                label = { Text("Recentes", style = MaterialTheme.typography.labelLarge) },
            )
            SegmentedButton(
                selected = following,
                onClick = onFollowing,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-seguindo")
                    .semantics { traversalIndex = 1f },
                icon = {},
                label = { Text("Seguindo", style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun FeedVisualCard(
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
    editorial: Boolean = false,
    actionBar: @Composable () -> Unit = {},
    media: @Composable () -> Unit = {},
    ownerOptions: @Composable () -> Unit = {},
    depthAction: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag("atrio-feed-card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
        border = BorderStroke(1.dp, if (editorial) scheme.surface else scheme.outlineVariant),
    ) {
        Column(Modifier.padding(if (editorial) 6.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                // Monograma decorativo, não uma fotografia nem um selo de identidade.
                Box(
                    Modifier.padding(top = 8.dp).size(32.dp).background(scheme.primaryContainer, CircleShape)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(author.trim().take(1).uppercase().ifBlank { "A" },
                        style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer)
                }
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (authorEnabled) {
                        Row(
                            Modifier.heightIn(min = 48.dp)
                                .atrioOpenProfile(author, onAuthor)
                                .testTag("atrio-feed-author").padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(author, Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                color = atrioProfileNameColor(true))
                            if (editorial) Icon(Icons.Filled.ChevronRight, contentDescription = null,
                                modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                        }
                    } else {
                        Text(author, Modifier.testTag("atrio-feed-author"),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            color = atrioProfileNameColor(false))
                    }
                    if (dateLabel != null) Text(
                        dateLabel,
                        modifier = Modifier.testTag("atrio-feed-date"),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                ownerOptions()
            }
            if (channelName != null) Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = "Abrir canal", onClick = onChannel)
                    .testTag("atrio-feed-channel").padding(vertical = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    if (channelName.isBlank()) "Abrir canal" else "Canal: $channelName",
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = TextDecoration.Underline,
                    color = scheme.primary,
                )
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(onClickLabel = "Abrir publicação", role = Role.Button, onClick = onOpen)
                    .testTag("atrio-feed-open").padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (question) Surface(
                    color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        "Pergunta",
                        modifier = Modifier.testTag("atrio-feed-question").padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (editorial) media()
                if (title.isNotBlank()) Text(title,
                    style = if (editorial) MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif)
                        else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("atrio-feed-title").semantics { heading() })
                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("atrio-feed-body"),
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (!editorial) media()
                if (title.isBlank() && body.isBlank()) {
                    Text("Abrir publicação", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                }
            }
            depthAction()
            actionBar()
            if (editorial) HorizontalDivider(color = scheme.outlineVariant)
        }
    }
}

@Composable
internal fun FeedVisualState(
    status: FeedVisualStatus, onRetry: (() -> Unit)? = null, onAction: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val message = when (status) {
        FeedVisualStatus.LOADING -> "Carregando publicações…"
        FeedVisualStatus.EMPTY -> "Nenhuma publicação encontrada."
        FeedVisualStatus.EMPTY_FOLLOWING -> "Ainda não há publicações de canais que você segue."
        FeedVisualStatus.ERROR -> "Não foi possível carregar todas as publicações."
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag("atrio-feed-state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.bodyLarge,
                color = if (status == FeedVisualStatus.ERROR) scheme.error else scheme.onSurface,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (status == FeedVisualStatus.ERROR && onRetry != null) AtrioRetryButton(onRetry)
            if (status == FeedVisualStatus.LOADING) {
                // Estrutura estática: nenhuma animação infinita ou conteúdo fictício anunciado.
                Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (fraction in listOf(.55f, 1f, .78f)) Box(
                        Modifier.fillMaxWidth(fraction).height(12.dp)
                            .background(scheme.surfaceVariant, RoundedCornerShape(6.dp)))
                }
            }
            val action = when (status) {
                FeedVisualStatus.EMPTY_FOLLOWING -> "Explorar publicações"
                else -> null
            }
            if (action != null) TextButton(onClick = onAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-feed-state-action")) {
                Text(action)
            }
        }
    }
}
