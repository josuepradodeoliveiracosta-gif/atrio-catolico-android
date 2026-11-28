package br.com.atriocatolico

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * Campos de identidade comuns aos editores. Apenas apresentação e limites de
 * entrada; o consumidor continua responsável pelo UID, estado, validação de
 * salvamento, consentimento, permissões e persistência. Não acessa Firebase.
 */
@Composable
internal fun ProfileIdentityFields(
    name: String,
    onNameChange: (String) -> Unit,
    bio: String,
    onBioChange: (String) -> Unit,
    enabled: Boolean,
    nameLabel: String = "Nome público",
    bioLabel: String = "Apresentação (opcional)",
    nameTag: String = "atrio-profile-name",
    bioTag: String = "atrio-profile-bio",
    showCounters: Boolean = true,
    nameError: Boolean = false,
    minBioLines: Int = 3,
    maxBioLines: Int = 5
) {
    val nameCounter: @Composable () -> Unit = {
        Text("${name.trim().length}/35 · mínimo de 2 caracteres")
    }
    val bioCounter: @Composable () -> Unit = { Text("${bio.length}/180 caracteres") }
    OutlinedTextField(
        value = name, onValueChange = { onNameChange(it.take(35)) },
        enabled = enabled, singleLine = true,
        label = { Text(nameLabel) }, isError = nameError,
        modifier = Modifier.fillMaxWidth().testTag(nameTag),
        supportingText = if (showCounters) nameCounter else null
    )
    OutlinedTextField(
        value = bio, onValueChange = { onBioChange(it.take(180)) },
        enabled = enabled, minLines = minBioLines, maxLines = maxBioLines,
        label = { Text(bioLabel) },
        modifier = Modifier.fillMaxWidth().testTag(bioTag),
        supportingText = if (showCounters) bioCounter else null
    )
}
