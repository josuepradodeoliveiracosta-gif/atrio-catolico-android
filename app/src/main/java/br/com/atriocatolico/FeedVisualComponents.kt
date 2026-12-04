package br.com.atriocatolico

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Componentes de apresentação exclusivos do feed. Sem consultas, estado de sessão
// ou ações sociais inventadas. Identidade e contraste vêm do tema litúrgico atual.
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeedVisualFilters(
    following: Boolean,
    questions: Boolean,
    onRecent: () -> Unit,
    onFollowing: () -> Unit,
    onQuestions: () -> Unit,
    onRefresh: () -> Unit,
    refreshEnabled: Boolean,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(selected = !following, onClick = onRecent,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-recentes"),
            label = { Text("Recentes", style = MaterialTheme.typography.labelLarge) })
        FilterChip(selected = following, onClick = onFollowing,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-seguindo"),
            label = { Text("Seguindo", style = MaterialTheme.typography.labelLarge) })
        FilterChip(selected = questions, onClick = onQuestions,
            modifier = Modifier.heightIn(min = 48.dp).testTag("atrio-feed-perguntas"),
            label = { Text("Só perguntas", style = MaterialTheme.typography.labelLarge) })
        IconButton(enabled = refreshEnabled, onClick = onRefresh,
            modifier = Modifier.size(48.dp).testTag("atrio-feed-refresh")) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar feed")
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Monograma decorativo, não uma fotografia nem um selo de identidade.
                Box(
                    Modifier.size(32.dp).background(scheme.primaryContainer, CircleShape)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(author.trim().take(1).uppercase().ifBlank { "A" },
                        style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer)
                }
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.heightIn(min = 48.dp)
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
                    Text("Pergunta", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
                if (title.isNotBlank()) Text(title,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() })
                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyLarge,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                media()
                if (title.isBlank() && body.isBlank()) {
                    Text("Abrir publicação", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun FeedVisualState(
    status: FeedVisualStatus, onlyQuestions: Boolean = false, onAction: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val message = when (status) {
        FeedVisualStatus.LOADING -> "Carregando publicações…"
        FeedVisualStatus.EMPTY -> if (onlyQuestions) "Nenhuma pergunta encontrada." else "Nenhuma publicação encontrada."
        FeedVisualStatus.EMPTY_FOLLOWING -> if (onlyQuestions) "Nenhuma pergunta dos canais que você segue."
            else "Ainda não há publicações de canais que você segue."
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
            if (status == FeedVisualStatus.LOADING) {
                // Estrutura estática: nenhuma animação infinita ou conteúdo fictício anunciado.
                Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (fraction in listOf(.55f, 1f, .78f)) Box(
                        Modifier.fillMaxWidth(fraction).height(12.dp)
                            .background(scheme.surfaceVariant, RoundedCornerShape(6.dp)))
                }
            }
            val action = when (status) {
                FeedVisualStatus.ERROR -> "Tentar novamente"
                FeedVisualStatus.EMPTY_FOLLOWING -> if (onlyQuestions) "Ver outros formatos" else "Explorar publicações"
                else -> null
            }
            if (action != null) TextButton(onClick = onAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atrio-feed-state-action")) {
                Text(action)
            }
        }
    }
}
