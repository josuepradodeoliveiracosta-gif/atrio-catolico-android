package br.com.atriocatolico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Selos públicos não são permissões de moderação.
 * Apenas a autodeclaração leiga pode ser modificada pelo cliente.
 */
internal val LocalFounderUid = compositionLocalOf { "" }

private data class PublicBadges(
    val lay: String = "",
    val clergy: String = "",
    val moderator: Boolean = false
)

private fun DocumentSnapshot?.asPublicBadges() = PublicBadges(
    lay = this?.getString("lay").orEmpty(),
    clergy = this?.getString("clergy").orEmpty(),
    moderator = this?.getBoolean("moderator") == true
)

private data class BadgeDescription(
    val kind: String,
    val name: String,
    val details: String,
    val tint: Color
)

internal fun verifiedBadgeLabel(kind: String): String = when (kind) {
    "padre" -> "Padre"
    "diacono" -> "Diácono"
    "religioso" -> "Religioso"
    "religiosa" -> "Religiosa"
    else -> "Identificação religiosa"
}

private fun listBadges(value: PublicBadges, founder: Boolean, muted: Color): List<BadgeDescription> = buildList {
    // Somente um selo de identidade principal; o cargo Moderador é adicional.
    if (founder) {
        add(BadgeDescription("fundador", "Fundador", "Conta oficial do criador do Átrio Católico.",
            Color(0xFF710E22)))
    } else if (value.clergy in listOf("padre", "diacono", "religioso", "religiosa")) {
        add(BadgeDescription(value.clergy, verifiedBadgeLabel(value.clergy),
            "Identidade verificada pela administração do Átrio Católico.", Color(0xFF710E22)))
    } else if (value.lay in listOf("leigo", "leiga")) {
        add(BadgeDescription(value.lay, if (value.lay == "leiga") "Leiga" else "Leigo",
            "Identificação opcional declarada pelo próprio membro.", muted))
    }
    if (value.moderator) {
        add(BadgeDescription("moderador", "Moderador",
            "Função de moderação designada pela administração da comunidade.",
            Color(0xFF710E22)))
    }
}

internal fun publicBadgeSnapshotConfirmed(exists: Boolean, fromCache: Boolean, pendingWrites: Boolean): Boolean =
    exists && !fromCache && !pendingWrites

@Composable
internal fun MemberBadgeRow(
    uid: String, modifier: Modifier = Modifier, centered: Boolean = false,
    firestore: FirebaseFirestore? = null
) {
    if (uid.isBlank()) return
    val db = firestore ?: LocalAvatarFirestore.current ?: remember { FirebaseFirestore.getInstance() }
    val auth = remember(db) { FirebaseAuth.getInstance(db.app) }
    var session by remember(auth) { mutableStateOf(auth.currentUser, referentialEqualityPolicy()) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { session = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val actor = session?.takeIf { auth.currentUser === it }
    val founderUid = LocalFounderUid.current
    var badges by remember(db, uid, actor) { mutableStateOf(PublicBadges()) }
    var selectedKind by remember(db, uid, actor) { mutableStateOf<String?>(null) }

    DisposableEffect(db, uid, actor) {
        var active = true
        val registration = if (actor == null) null else db.collection("badges").document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                if (!active || auth.currentUser !== actor) return@addSnapshotListener
                badges = if (failure == null && snapshot != null && publicBadgeSnapshotConfirmed(
                        snapshot.exists(), snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites()
                    )) snapshot.asPublicBadges() else PublicBadges()
                // Um diálogo de selo revogado não pode reaparecer quando a rede voltar.
                if (selectedKind != null && selectedKind != "fundador" &&
                    selectedKind !in listBadges(badges, false, Color.Unspecified).map { it.kind }) selectedKind = null
            }
        onDispose { active = false; registration?.remove() }
    }
    val visible = listBadges(badges, founderUid.isNotBlank() && founderUid == uid, Muted)
    val info = visible.firstOrNull { it.kind == selectedKind }
    LaunchedEffect(selectedKind, info) {
        if (selectedKind != null && info == null) selectedKind = null
    }
    if (visible.isNotEmpty()) {
        LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start)) {
            items(visible, key = { it.name }) { badge ->
                AssistChip(
                    onClick = { selectedKind = badge.kind },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            MinimalBadgeIcon(badge.kind, Modifier.size(22.dp))
                            Text(badge.name, color = if (androidx.compose.foundation.isSystemInDarkTheme()) Ink else badge.tint, fontSize = AtrioType.compact)
                        }
                    }
                )
            }
        }
    }
    info?.let { badge ->
        AlertDialog(
            onDismissRequest = { selectedKind = null },
            title = { Text(badge.name) },
            text = { Text(badge.details) },
            confirmButton = { TextButton(onClick = { selectedKind = null }) { Text("Entendi") } }
        )
    }
}

@Composable
internal fun BadgeSettings(uid: String) {
    val db = remember { FirebaseFirestore.getInstance() }
    var badges by remember(uid) { mutableStateOf(PublicBadges()) }
    var requestKind by remember(uid) { mutableStateOf("") }
    var requestStatus by remember(uid) { mutableStateOf("") }
    var busy by remember(uid) { mutableStateOf(false) }
    var choosingKind by remember(uid) { mutableStateOf(false) }
    var selectedKind by remember(uid) { mutableStateOf("padre") }
    var feedback by remember(uid) { mutableStateOf("") }

    DisposableEffect(db, uid) {
        val badgeRegistration = db.collection("badges").document(uid).addSnapshotListener { data, error ->
            if (error == null) badges = data.asPublicBadges()
        }
        val requestRegistration = db.collection("badge_requests").document(uid)
            .addSnapshotListener { data, error ->
                if (error == null) {
                    requestKind = data?.getString("kind").orEmpty()
                    requestStatus = data?.getString("status").orEmpty()
                }
            }
        onDispose { badgeRegistration.remove(); requestRegistration.remove() }
    }

    Text("Selos da comunidade", fontWeight = FontWeight.Bold, color = Wine)
    Text("Leigo e Leiga são identificações opcionais escolhidas pelo próprio usuário.",
        color = Muted, fontSize = AtrioType.secondary)

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((label, value) in listOf("Leigo" to "leigo", "Leiga" to "leiga", "Nenhum" to "")) {
            FilterChip(
                modifier = Modifier.testTag("atrio-badge-lay-$value"),
                selected = badges.lay == value, onClick = {
                    if (!busy && badges.lay != value) {
                        busy = true
                        db.collection("badges").document(uid)
                            .set(mapOf("lay" to value), SetOptions.merge())
                            .addOnCompleteListener { result ->
                                busy = false
                                feedback = if (result.isSuccessful) "Identificação atualizada."
                                    else "Não foi possível atualizar a identificação."
                            }
                    }
                }, label = { Text(label) }, enabled = !busy
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    if (badges.clergy.isNotBlank()) {
        Text("Sua identidade religiosa já está registrada.", color = Wine, fontSize = AtrioType.secondary)
    } else {
        Text("Padre, Diácono, Religioso e Religiosa exigem verificação administrativa.",
            color = Muted, fontSize = AtrioType.secondary)
        when (requestStatus) {
            "pending" -> Text(
                "Solicitação de ${verifiedBadgeLabel(requestKind)} em análise.",
                color = Wine, fontSize = AtrioType.secondary
            )
            "approved" -> Text("Solicitação aprovada pela administração.",
                color = Wine, fontSize = AtrioType.secondary)
            else -> {
                if (requestStatus in listOf("rejected", "dismissed", "revoked")) {
                    Text("Solicitação anterior não aprovada. Você pode enviar uma nova.",
                        color = Muted, fontSize = AtrioType.secondary)
                }
                OutlinedButton(onClick = { choosingKind = true }, enabled = !busy) {
                    Text("Solicitar verificação")
                }
            }
        }
    }
    if (choosingKind) AlertDialog(
        onDismissRequest = { if (!busy) choosingKind = false },
        title = { Text("Solicitar verificação") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Selecione a identificação que deseja verificar. O selo será concedido após análise da administração.",
                    fontSize = AtrioType.secondary, color = Muted)
                for ((label, kind) in listOf("Padre" to "padre", "Diácono" to "diacono",
                    "Religioso" to "religioso", "Religiosa" to "religiosa")) {
                    FilterChip(selected = selectedKind == kind,
                        onClick = { selectedKind = kind }, enabled = !busy,
                        label = { Text(label) })
                }
                if (feedback.isNotBlank()) Text(feedback, fontSize = AtrioType.secondary, color = Wine)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                feedback = ""
                db.collection("badge_requests").document(uid).set(
                    mapOf("kind" to selectedKind, "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp()), SetOptions.merge()
                ).addOnCompleteListener { result ->
                    busy = false
                    if (result.isSuccessful) {
                        InstantPushRelay.badgeRequest()
                        choosingKind = false
                        feedback = "Pedido enviado. Status: em análise."
                    } else feedback = "Não foi possível enviar. Confira a conexão e tente novamente."
                }
            }) { Text(if (busy) "Enviando..." else "Enviar solicitação") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { choosingKind = false }) { Text("Cancelar") } }
    )
    Text("Os selos de Fundador e Moderador são definidos apenas pela administração.",
        color = Muted, fontSize = AtrioType.secondary)
    if (feedback.isNotBlank()) Text(feedback, color = Wine, fontSize = AtrioType.secondary)
}

