package br.com.atriocatolico

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Opt-in explicito. Nenhuma permissao e pedida ao abrir o app;
 * sem backend emissor a ativacao prepara recebimento, nao envio automatico.
 */
@Composable
internal fun PushSettings(
    uid: String, db: FirebaseFirestore,
    onNotifications: () -> Unit = {}, advancedOnly: Boolean = false,
    includeAdvanced: Boolean = false
) {
    val context = LocalContext.current
    val available = PushRegistry.available(context, uid)
    var active by remember(uid) { mutableStateOf(PushRegistry.enabled(context, uid)) }
    var busy by remember(uid) { mutableStateOf(false) }
    var feedback by remember(uid) { mutableStateOf("") }
    var backgroundEnabled by remember(uid) { mutableStateOf(BackgroundNoticeScheduler.enabled(context, uid)) }
    var permissionForBackground by remember(uid) { mutableStateOf(false) }

    fun turnOn() {
        busy = true
        feedback = "Registrando este aparelho..."
        PushRegistry.enable(context, uid, db) { ok, issue ->
            busy = false
            active = ok
            feedback = if (ok) {
                "Este aparelho foi cadastrado para receber avisos."
            } else pushRegistrationMessage(issue)
        }
    }

    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (permissionForBackground) {
                BackgroundNoticeScheduler.enable(context, uid)
                backgroundEnabled = BackgroundNoticeScheduler.enabled(context, uid)
                feedback = if (backgroundEnabled) "Verificação em segundo plano ativada."
                    else "Não foi possível ativar a verificação. Confira sua conta."
            } else turnOn()
        } else feedback = "Permissão não concedida. Você pode continuar usando o Átrio normalmente."
        permissionForBackground = false
    }

    Card(modifier = Modifier.fillMaxWidth().testTag("atrio-notification-settings-panel"), shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!advancedOnly) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = Wine,
                    modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text("Notificações", color = Wine, style = MaterialTheme.typography.titleMedium)
                    Text("Receba avisos sobre respostas e atividades",
                        color = Muted, fontSize = AtrioType.secondary)
                }
                Switch(
                    modifier = Modifier.semantics { contentDescription = "Receber avisos neste aparelho" },
                    checked = active, enabled = !busy && available,
                    onCheckedChange = { enabled ->
                        feedback = ""
                        if (enabled) {
                            if (Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                                requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else turnOn()
                        } else {
                            PushRegistry.deactivate(context, uid, db)
                            active = false
                            feedback = "Avisos desativados neste aparelho."
                        }
                    }
                )
            }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (feedback.isNotBlank()) Text(feedback, color = Wine, fontSize = 14.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = onNotifications, modifier = Modifier.fillMaxWidth()) {
                Text("Abrir central de notificações", color = Wine)
            }
            }
            if (advancedOnly || includeAdvanced) {
            Text("Verificação em segundo plano", color = Wine,
                style = MaterialTheme.typography.titleMedium)
            Text("Verifica se há novos avisos mesmo quando o Átrio está fechado. " +
                "O Android pode atrasar essa verificação.",
                fontSize = AtrioType.secondary, color = Muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (backgroundEnabled) "Verificação ativada" else "Desativada", fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(modifier = Modifier.semantics { contentDescription = "Verificação periódica em segundo plano" }, checked = backgroundEnabled, enabled = !BuildConfig.ATRIO_QA_GERAL_REMOTE, onCheckedChange = { newValue ->
                    feedback = ""
                    if (!newValue) {
                        BackgroundNoticeScheduler.disable(context, uid)
                        backgroundEnabled = false
                        feedback = "Verificação em segundo plano desativada."
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                        permissionForBackground = true
                        requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        BackgroundNoticeScheduler.enable(context, uid)
                        backgroundEnabled = BackgroundNoticeScheduler.enabled(context, uid)
                        feedback = if (backgroundEnabled) "Verificação em segundo plano ativada."
                            else "Não foi possível ativar. Confira sua conta."
                    }
                })
            }
            if (advancedOnly && busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (advancedOnly && feedback.isNotBlank()) Text(
                feedback, color = Wine, fontSize = 14.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}
}
