package br.com.atriocatolico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

internal enum class DailyHomeReader { LITURGY, SAINT }

@Composable
internal fun DailyHomePanel(
    title: String,
    screenTag: String,
    closeTag: String,
    onClose: () -> Unit,
    closeDescription: String = "Voltar para Início",
    bottomAligned: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0.26f) }
        BoxWithConstraints(
            modifier = (if (bottomAligned) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .safeDrawingPadding().padding(horizontal = 12.dp),
            contentAlignment = if (bottomAligned) Alignment.BottomCenter else Alignment.Center,
        ) {
            Surface(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().height(maxHeight * 0.85f).testTag(screenTag),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge)
                        IconButton(onClose, Modifier.testTag(closeTag)) {
                            Icon(Icons.Filled.Close, contentDescription = closeDescription)
                        }
                    }
                    HorizontalDivider()
                    content()
                }
            }
        }
    }
}
