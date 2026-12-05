package br.com.atriocatolico

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatInboxUnavailable() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("atrio-peer-discovery-unavailable"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Caixa de entrada indisponível", style = MaterialTheme.typography.titleMedium)
            Text("Você ainda pode abrir uma conversa pelo perfil de um participante.",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatInboxFilters(
    requests: Boolean,
    archived: Boolean,
    onSelect: (Boolean, Boolean) -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(!requests && !archived, onClick = { onSelect(false, false) },
            label = { Text("Mensagens") }, modifier = Modifier.heightIn(min = 48.dp)
                .testTag("atrio-inbox-messages-filter"))
        FilterChip(requests, onClick = { onSelect(true, false) },
            label = { Text("Solicitações") }, modifier = Modifier.heightIn(min = 48.dp)
                .testTag("atrio-inbox-requests-filter"))
        FilterChip(archived, onClick = { onSelect(false, true) },
            label = { Text("Arquivadas") }, modifier = Modifier.heightIn(min = 48.dp)
                .testTag("atrio-inbox-archived-filter"))
    }
}

@Composable
internal fun ChatInboxRow(
    name: String,
    preview: String,
    time: String,
    unread: Int,
    pending: Boolean,
    avatar: @Composable () -> Unit,
    modifier: Modifier,
    onOpen: () -> Unit,
    actions: List<Pair<String, () -> Unit>>
) {
    var menu by remember { mutableStateOf(false) }
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Row(modifier.weight(1f).heightIn(min = 64.dp).clickable(onClick = onOpen)
                .padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!largeText) Box(Modifier.clearAndSetSemantics {}) { avatar() }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface)
                    if (preview.isNotBlank()) Text(preview, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = muted)
                    if (pending) Text("Solicitação pendente", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                    if (largeText) ChatInboxRowStatus(time, unread, Alignment.Start)
                }
                if (!largeText) ChatInboxRowStatus(time, unread, Alignment.End)
            }
            Box {
                IconButton(onClick = { menu = true },
                    modifier = Modifier.semantics { contentDescription = "Opções da conversa" }
                        .testTag("atrio-inbox-row-options")) {
                    Text("⋮", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    actions.forEach { (label, run) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; run() })
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ChatInboxRowStatus(time: String, unread: Int, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (unread > 0) {
            val count = if (unread > 99) "99+" else unread.toString()
            val label = when (unread) {
                1 -> "1 mensagem não lida"
                in 2..99 -> "$unread mensagens não lidas"
                else -> "Mais de 99 mensagens não lidas"
            }
            Badge(Modifier.clearAndSetSemantics { contentDescription = label }) { Text(count) }
        }
    }
}
