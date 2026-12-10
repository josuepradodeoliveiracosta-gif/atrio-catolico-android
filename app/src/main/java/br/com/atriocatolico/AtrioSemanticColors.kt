package br.com.atriocatolico

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role

/** Intenção da ação, distinta da cor litúrgica e da cor da superfície. */
internal data class AtrioSemanticPalette(
    val profileLink: Color,
    val editorialAction: Color,
    val interaction: Color,
    val onInteraction: Color,
    val interactionContainer: Color,
)

internal fun atrioSemanticPalette(dark: Boolean): AtrioSemanticPalette {
    val gold = if (dark) Color(0xFFE8C581) else Color(0xFF735013)
    return AtrioSemanticPalette(
        profileLink = gold,
        editorialAction = gold,
        interaction = if (dark) Color(0xFFDFC2F0) else Color(0xFF62417A),
        onInteraction = if (dark) Color(0xFF281B30) else Color.White,
        interactionContainer = if (dark) Color(0xFF33263D) else Color(0xFFF0E7F5),
    )
}

internal val atrioSemanticColors: AtrioSemanticPalette
    @Composable get() = atrioSemanticPalette(isSystemInDarkTheme())

@Composable
internal fun atrioEditorialButtonColors() = ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = atrioSemanticColors.editorialAction,
)

@Composable
internal fun atrioProfileNameColor(actionable: Boolean) =
    if (actionable) atrioSemanticColors.profileLink else MaterialTheme.colorScheme.onSurface

internal fun Modifier.atrioOpenProfile(name: String, onOpen: (() -> Unit)?): Modifier =
    if (onOpen == null) this
    else clickable(role = Role.Button, onClickLabel = "Abrir perfil de $name", onClick = onOpen)
