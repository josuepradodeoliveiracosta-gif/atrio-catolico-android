package br.com.atriocatolico

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Papéis da interface: interação temática e dourado editorial reservado. */
internal data class AtrioSemanticPalette(
    val profileLink: Color,
    val editorialAction: Color,
    val interaction: Color,
    val onInteraction: Color,
    val interactionContainer: Color,
    val onInteractionContainer: Color,
)

internal fun atrioSemanticPalette(scheme: ColorScheme): AtrioSemanticPalette {
    val gold = if (scheme.surface.luminance() < .35f) Color(0xFFE8C581) else Color(0xFF735013)
    return AtrioSemanticPalette(
        profileLink = gold,
        editorialAction = gold,
        interaction = scheme.primary,
        onInteraction = scheme.onPrimary,
        interactionContainer = scheme.primaryContainer,
        onInteractionContainer = scheme.onPrimaryContainer,
    )
}

internal val atrioSemanticColors: AtrioSemanticPalette
    @Composable get() = atrioSemanticPalette(MaterialTheme.colorScheme)

@Composable
internal fun atrioInteractionButtonColors() = with(atrioSemanticColors) {
    ButtonDefaults.buttonColors(containerColor = interaction, contentColor = onInteraction)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AtrioInteractionFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val accent = atrioSemanticColors
    FilterChip(
        selected = selected, onClick = onClick, label = label, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.interactionContainer,
            selectedLabelColor = accent.onInteractionContainer,
            selectedLeadingIconColor = accent.onInteractionContainer,
        ),
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null,
    )
}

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
