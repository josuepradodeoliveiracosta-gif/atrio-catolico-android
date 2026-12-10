package br.com.atriocatolico

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Cabeçalho comum. A página escolhe as ações, sem alterar os controles já disponíveis. */
@Composable
internal fun AtrioAppHeader(
    unread: Int,
    onSearch: (() -> Unit)? = null,
    onNotifications: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    onPublish: (() -> Unit)? = null,
    applyStatusBarInsets: Boolean = true,
    fullWidthPublish: Boolean = false,
) {
    val palette = MaterialTheme.colorScheme
    val accent = atrioSemanticColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.surface,
        contentColor = palette.onSurface,
    ) {
        val insets = if (applyStatusBarInsets) Modifier.statusBarsPadding() else Modifier
        BoxWithConstraints(insets.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            val stackPublish = fullWidthPublish || maxWidth < 340.dp || LocalDensity.current.fontScale > 1.3f
            val hasActions = onSearch != null || onNotifications != null || onSettings != null
            val actionsBelow = hasActions && title != null && (maxWidth < 340.dp || LocalDensity.current.fontScale >= 1.5f)
            val actions: @Composable () -> Unit = {
                onSettings?.let { settings ->
                    IconButton(onClick = settings, modifier = Modifier.testTag("atrio-profile-settings")) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações do perfil")
                    }
                }
                onSearch?.let { search ->
                    IconButton(onClick = search, modifier = Modifier.testTag("atrio-top-search")) {
                        Icon(Icons.Outlined.Search, contentDescription = "Buscar")
                    }
                }
                onNotifications?.let { notifications ->
                    IconButton(onClick = notifications,
                        modifier = Modifier.testTag("atrio-top-notifications").semantics {
                            if (unread > 0) stateDescription =
                                if (unread == 1) "1 aviso não lido" else "$unread avisos não lidos"
                        }) {
                        BadgedBox(badge = { if (unread > 0) Badge() }) {
                            Icon(Icons.Outlined.NotificationsNone, contentDescription = "Notificações")
                        }
                    }
                }
            }
            val publish: @Composable () -> Unit = {
                onPublish?.let { publishAction ->
                    Button(
                        onClick = publishAction,
                        modifier = (if (stackPublish) Modifier.fillMaxWidth() else Modifier)
                            .heightIn(min = AtrioDimensions.TouchTarget).testTag("atrio-home-publish"),
                        shape = RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = accent.interaction, contentColor = accent.onInteraction),
                    ) { Text("Publicar") }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                        }
                    } else {
                        Surface(shape = RoundedCornerShape(8.dp), color = palette.primary,
                            contentColor = palette.onPrimary, modifier = Modifier.size(28.dp)) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Canvas(Modifier.size(16.dp)) {
                                    val x = size.width / 2
                                    val stroke = 1.6.dp.toPx()
                                    drawLine(palette.onPrimary, Offset(x, size.height * .08f),
                                        Offset(x, size.height * .92f), stroke, StrokeCap.Round)
                                    drawLine(palette.onPrimary, Offset(size.width * .2f, size.height * .37f),
                                        Offset(size.width * .8f, size.height * .37f), stroke, StrokeCap.Round)
                                }
                            }
                        }
                    }
                    Text(
                        title ?: "Átrio",
                        Modifier.weight(1f).padding(start = 6.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
                    )
                    if (!actionsBelow) actions()
                    if (!stackPublish) publish()
                }
                if (actionsBelow) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actions() }
                if (stackPublish) publish()
            }
        }
    }
}

@Composable
internal fun AtrioShellNavigationBar(content: @Composable RowScope.() -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, content = content)
}

@Composable
internal fun atrioNavigationItemColors() = with(atrioSemanticColors) {
    NavigationBarItemDefaults.colors(
        selectedIconColor = onInteractionContainer,
        selectedTextColor = interaction,
        indicatorColor = interactionContainer,
    )
}

@Composable
internal fun AtrioRetryButton(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onRetry, modifier = modifier.heightIn(min = AtrioDimensions.TouchTarget)) {
        Text("Tentar novamente")
    }
}

@Composable
internal fun AtrioLoadError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        AtrioRetryButton(onRetry)
    }
}
