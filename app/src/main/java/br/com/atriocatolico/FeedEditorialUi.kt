package br.com.atriocatolico

import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow

/** Paleta editorial somente no Início V2; os painéis e as demais abas mantêm o tema. */
@Composable
internal fun FeedEditorialTheme(content: @Composable () -> Unit) {
    val original = MaterialTheme.colorScheme
    val colors = if (isSystemInDarkTheme()) original.copy(
        background = Color(0xFF19141E),
        onBackground = Color(0xFFFFF1E4),
        surface = Color(0xFF19141E),
        onSurface = Color(0xFFFFF1E4),
        surfaceVariant = Color(0xFF302537),
        onSurfaceVariant = Color(0xFFDDCBDD),
        primary = Color(0xFFE9C47D),
        onPrimary = Color(0xFF281901),
        secondaryContainer = Color(0xFF302537),
        onSecondaryContainer = Color(0xFFFFF1E4),
        outlineVariant = Color(0xFF55425C),
    ) else original.copy(
        background = Color(0xFFFCF7F0),
        onBackground = Color(0xFF241A26),
        surface = Color(0xFFFCF7F0),
        onSurface = Color(0xFF241A26),
        surfaceVariant = Color(0xFFF0E6EE),
        onSurfaceVariant = Color(0xFF554357),
        primary = Color(0xFF735013),
        onPrimary = Color.White,
        secondaryContainer = Color(0xFFF0E6EE),
        onSecondaryContainer = Color(0xFF39283B),
        outlineVariant = Color(0xFFD8C8DA),
    )
    MaterialTheme(colorScheme = colors, typography = MaterialTheme.typography, content = content)
}

@Composable
internal fun FeedEditorialTopBar(
    unread: Int, onSearch: () -> Unit, onNotifications: () -> Unit, onPublish: () -> Unit,
) = FeedEditorialTheme {
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().testTag("atrio-editorial-top")) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            val stacked = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.3f
            val publish: @Composable () -> Unit = {
                Button(onClick = onPublish,
                    modifier = (if (stacked) Modifier.fillMaxWidth() else Modifier)
                        .heightIn(min = 48.dp).testTag("atrio-home-publish"),
                    shape = RoundedCornerShape(12.dp)) { Text("Publicar") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val ink = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.size(24.dp)) {
                        val edge = Path().apply {
                            moveTo(size.width * .14f, size.height * .9f)
                            lineTo(size.width * .14f, size.height * .5f)
                            quadraticBezierTo(size.width * .14f, size.height * .23f, size.width * .5f, size.height * .08f)
                            quadraticBezierTo(size.width * .86f, size.height * .23f, size.width * .86f, size.height * .5f)
                            lineTo(size.width * .86f, size.height * .9f)
                            close()
                        }
                        drawPath(edge, ink, style = Stroke(width = 1.5.dp.toPx()))
                        drawLine(ink, Offset(size.width * .5f, size.height * .32f),
                            Offset(size.width * .5f, size.height * .73f), 1.5.dp.toPx())
                        drawLine(ink, Offset(size.width * .33f, size.height * .48f),
                            Offset(size.width * .67f, size.height * .48f), 1.5.dp.toPx())
                    }
                    Text("Átrio", Modifier.weight(1f).padding(start = 6.dp),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold))
                    IconButton(onClick = onSearch, modifier = Modifier.size(48.dp).testTag("atrio-top-search")) {
                        Icon(Icons.Outlined.Search, contentDescription = "Buscar")
                    }
                    IconButton(onClick = onNotifications,
                        modifier = Modifier.size(48.dp).testTag("atrio-top-notifications").semantics {
                            if (unread > 0) stateDescription = "$unread avisos não lidos"
                        }) {
                        BadgedBox(badge = { if (unread > 0) Badge() }) {
                            Icon(Icons.Outlined.NotificationsNone, contentDescription = "Notificações")
                        }
                    }
                    if (!stacked) publish()
                }
                if (stacked) publish()
            }
        }
    }
}

@Composable
internal fun FeedEditorialShortcut(
    label: String, description: String, onPress: () -> Unit,
    modifier: Modifier = Modifier, glyph: @Composable () -> Unit,
) {
    Column(
        modifier.heightIn(min = 56.dp)
            .then(Modifier.semantics { contentDescription = description })
            .clickable(role = Role.Button, onClick = onPress),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        glyph()
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun FeedEditorialActionBar(
    state: FeedPostFlags?,
    busy: Boolean,
    onLike: (() -> Unit)?,
    onComment: (() -> Unit)?,
    onSave: (() -> Unit)?,
    likeCount: Long? = null,
    onShare: (() -> Unit)? = null,
) {
    if (onLike == null && onComment == null && onSave == null) return
    Row(Modifier.fillMaxWidth().testTag("atrio-feed-actions"), verticalAlignment = Alignment.CenterVertically) {
        if (onLike != null) {
            val liked = state?.liked == true
            val countLabel = likeCount?.let { if (it == 1L) "1 curtida" else "$it curtidas" }
                ?: "Contagem indisponível"
            Row(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 2.dp)
                    .testTag("atrio-feed-like")
                    .clickable(enabled = state != null && !busy, role = Role.Button,
                        onClickLabel = if (liked) "Desfazer curtida" else "Curtir", onClick = onLike)
                    .semantics(mergeDescendants = true) {
                        contentDescription = countLabel
                        stateDescription = if (liked) "Curtida" else "Não curtida"
                    }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (liked) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                Text(likeCount?.let { java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("pt-BR")).format(it) } ?: "—",
                    Modifier.clearAndSetSemantics {}.widthIn(max = 140.dp).testTag("atrio-feed-like-count"),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onComment != null) IconButton(onClick = onComment, modifier = Modifier.size(48.dp).testTag("atrio-feed-comment")) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Abrir comentários")
        }
        Spacer(Modifier.weight(1f))
        if (onShare != null) IconButton(onClick = onShare, modifier = Modifier.size(48.dp).testTag("atrio-feed-share")) {
            Icon(Icons.Outlined.Share, contentDescription = "Compartilhar publicação")
        }
        if (onSave != null) IconButton(onClick = onSave, enabled = state != null && !busy,
            modifier = Modifier.size(48.dp).testTag("atrio-feed-save").semantics {
                state?.let { stateDescription = if (it.saved) "Salva" else "Não salva" }
            }) {
            Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Salvar publicação",
                tint = if (state?.saved == true) MaterialTheme.colorScheme.primary else LocalContentColor.current)
        }
    }
}
