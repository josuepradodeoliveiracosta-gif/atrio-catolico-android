package br.com.atriocatolico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
internal fun ChatThreadHeader(
    peerName: String,
    onBack: () -> Unit,
    details: @Composable () -> Unit
) {
    val palette = MaterialTheme.colorScheme
    Surface(color = palette.surface, contentColor = palette.onSurface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)
                .testTag("atrio-thread-back")) { Text("Voltar") }
            if (LocalDensity.current.fontScale < 1.5f) {
                Surface(
                    Modifier.size(36.dp).clearAndSetSemantics {},
                    shape = RoundedCornerShape(50),
                    color = palette.secondaryContainer,
                    contentColor = palette.onSecondaryContainer
                ) {
                    val initials = remember(peerName) {
                        peerName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                            .take(2).joinToString("") { it.take(1).uppercase() }.ifBlank { "?" }
                    }
                    Box(contentAlignment = Alignment.Center) {
                        Text(initials, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(peerName, Modifier.semantics { heading() }.testTag("atrio-thread-name"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                details()
            }
        }
    }
}

internal fun atrioChatStartsDay(timestamp: Long, previous: Long?): Boolean {
    if (timestamp <= 0) return false
    if (previous == null || previous <= 0) return true
    val date = Calendar.getInstance().apply { timeInMillis = timestamp }
    val other = Calendar.getInstance().apply { timeInMillis = previous }
    return date.get(Calendar.ERA) != other.get(Calendar.ERA) ||
        date.get(Calendar.YEAR) != other.get(Calendar.YEAR) ||
        date.get(Calendar.DAY_OF_YEAR) != other.get(Calendar.DAY_OF_YEAR)
}

@Composable
internal fun ChatThreadDayLabel(timestamp: Long) {
    val palette = MaterialTheme.colorScheme
    val label = remember(timestamp) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(timestamp)) }
    Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(20.dp), color = palette.surfaceVariant,
            contentColor = palette.onSurfaceVariant) {
            Text(label, Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("atrio-thread-day"), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun ChatThreadQuote(quote: String) {
    Text("Resposta a: $quote", Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag("atrio-thread-quote"), style = MaterialTheme.typography.bodySmall, maxLines = 2,
        overflow = TextOverflow.Ellipsis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatThreadMessageActions(modern: Boolean, content: @Composable () -> Unit) {
    if (modern) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { content() }
    else Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { content() }
}

@Composable
internal fun ChatThreadFeedback(title: String, description: String, warning: Boolean) {
    val palette = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("atrio-direct-send-status").semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
        color = if (warning) palette.errorContainer else palette.surfaceVariant,
        contentColor = if (warning) palette.onErrorContainer else palette.onSurfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            if (title != description) Text(title, style = MaterialTheme.typography.labelLarge)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ChatThreadComposer(
    stackAction: Boolean,
    field: @Composable (Modifier) -> Unit,
    action: @Composable (Modifier) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val colors = MaterialTheme.colorScheme
    val accent = atrioSemanticColors
    // Limita o acento à ação. Campo, conversa e fluxo auditado não mudam.
    val primaryAction: @Composable (Modifier) -> Unit = { modifier ->
        MaterialTheme(colorScheme = colors.copy(primary = accent.interaction, onPrimary = accent.onInteraction)) {
            action(modifier)
        }
    }
    Surface(color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().testTag("atrio-thread-composer-bar")) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            if (!stackAction && maxWidth >= 336.dp && fontScale < 1.35f) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    field(Modifier.weight(1f))
                    primaryAction(Modifier)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    field(Modifier.fillMaxWidth())
                    primaryAction(Modifier.fillMaxWidth())
                }
            }
        }
    }
}
