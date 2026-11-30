package br.com.atriocatolico

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Regressões do Perfil V4 independentes da suíte V3 já auditada pela moderação. */
class ProfileV3SessionEmulatorUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val sessions = mutableListOf<FirebaseAuth>()
    private lateinit var owner: FirebaseFirestore
    private lateinit var visitor: FirebaseFirestore
    private lateinit var uid: String
    private lateinit var visitorUid: String
    private val saint = "Santa Teresinha"
    private val presentation = "Apresentação fictícia"
    private val devotion get() = "Santo de devoção · $saint"

    @Before fun setUp() {
        check(BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral" &&
            BuildConfig.DEBUG && !BuildConfig.ATRIO_QA_GERAL_REMOTE &&
            !BuildConfig.ATRIO_QA_GERAL_PUSH && BuildConfig.PUSH_RELAY_URL.isBlank())
        val (ownerDb, ownerId) = session("owner")
        owner = ownerDb
        uid = ownerId
        val (visitorDb, visitorId) = session("visitor")
        visitor = visitorDb
        visitorUid = visitorId
        val legacy = owner.document("profiles/$uid")
        await(legacy.set(mapOf("displayName" to "Pessoa de teste", "createdAt" to FieldValue.serverTimestamp())))
        await(legacy.update("bio", presentation))
        await(owner.document("users/$uid/private/profile_v3").set(mapOf(
            "saint" to saint, "devotionPhrase" to "", "ageBand" to "", "maritalStatus" to "",
            "visibleFields" to listOf("saint"), "publicInterests" to emptyList<String>(),
            "consentVersion" to ProfileV3Policy.CONSENT_VERSION,
            "consentAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
        )))
        await(owner.document("public_profiles/$uid").set(mapOf(
            "displayName" to "Pessoa de teste", "bio" to presentation,
            "joinedAt" to requireNotNull(await(legacy.get(Source.SERVER)).getTimestamp("createdAt")),
            "updatedAt" to FieldValue.serverTimestamp(), "saint" to saint
        )))
    }

    @After fun cleanSessions() {
        sessions.forEach { it.signOut() }
    }

    @Test fun discussionListIsClearedWhenViewerSessionNoLongerMatches() {
        val post = owner.collection("posts").document()
        await(post.set(mapOf(
            "uid" to uid, "title" to "Discussão da sessão inicial",
            "body" to "Conteúdo fictício para o QA.", "authorName" to "Pessoa de teste",
            "category" to "Pedidos de oração", "createdAt" to FieldValue.serverTimestamp()
        )))
        val activeViewer = mutableStateOf(visitorUid)
        compose.setContent {
            AtrioTheme {
                PublicMemberProfileScreen(visitor, PublicMemberTarget(uid, "Pessoa de teste"),
                    onBack = {}, onOpenDiscussion = {}, viewerUid = activeViewer.value)
            }
        }
        val list = compose.onNodeWithTag("atrio-public-profile")
        val count = "1 discussões carregadas · lista paginada"
        val postTag = "atrio-public-post-${post.id}"
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasText(count)) }.isSuccess
        }
        list.performScrollToNode(hasTestTag(postTag))
        compose.onNodeWithTag(postTag).assertExists()
        // Intervalo entre mudança do UID apresentado e confirmação da sessão.
        compose.runOnIdle { activeViewer.value = "outra-sessao-qa" }
        compose.waitForIdle()
        compose.onNodeWithTag(postTag).assertDoesNotExist()
        compose.onNodeWithText(count).assertDoesNotExist()
        compose.onNodeWithTag("atrio-member-report").assertDoesNotExist()
        compose.runOnIdle { activeViewer.value = visitorUid }
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(postTag)) }.isSuccess
        }
        compose.onNodeWithTag(postTag).assertExists()
    }

    @Test fun publicLayBadgeAndExplanationDisappearWhenConfirmationIsLost() {
        val badge = owner.document("badges/$uid")
        await(badge.set(mapOf("lay" to "leiga")))
        try {
            compose.setContent {
                AtrioTheme {
                    MemberBadgeRow(uid, firestore = visitor)
                }
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Leiga").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Leiga").performClick()
            compose.onNodeWithText("Identificação opcional declarada pelo próprio membro.").assertExists()
            await(visitor.disableNetwork())
            await(badge.update("lay", ""))
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Leiga").fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodesWithText("Entendi").fetchSemanticsNodes().isEmpty()
            }
            assertTrue(await(visitor.document(badge.path).get(Source.CACHE)).metadata.isFromCache)
            await(badge.update("lay", "leigo"))
            await(visitor.enableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Leigo").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Leiga").assertDoesNotExist()
            compose.onNodeWithText("Entendi").assertDoesNotExist()
            compose.onNodeWithText("Leigo").performClick()
            compose.onNodeWithText("Entendi").assertExists()
            FirebaseAuth.getInstance(visitor.app).signOut()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Leigo").fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodesWithText("Entendi").fetchSemanticsNodes().isEmpty()
            }
        } finally {
            await(visitor.enableNetwork())
            await(badge.update("lay", ""))
        }
    }

    @Test fun badgeSettingsRequireConfirmedOwnerAndDoNotOfferStaleRequests() {
        val badge = owner.document("badges/$uid")
        await(badge.set(mapOf("lay" to "leiga")))
        val displayedUid = mutableStateOf(uid)
        try {
            compose.setContent {
                AtrioTheme { androidx.compose.foundation.layout.Column { BadgeSettings(displayedUid.value, firestore = owner) } }
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("atrio-badge-lay-leiga").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("atrio-badge-lay-leiga").assertIsSelected()
            compose.onNodeWithText("Solicitar verificação").performClick()
            compose.onNodeWithText("Enviar solicitação").assertExists()
            await(owner.disableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("atrio-badge-unconfirmed").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Enviar solicitação").assertDoesNotExist()
            compose.onNodeWithTag("atrio-badge-lay-leiga").assertDoesNotExist()
            await(owner.enableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag("atrio-badge-lay-leiga").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Enviar solicitação").assertDoesNotExist()
            compose.runOnIdle { displayedUid.value = visitorUid }
            compose.onNodeWithTag("atrio-badge-unconfirmed").assertExists()
            compose.onNodeWithTag("atrio-badge-lay-leiga").assertDoesNotExist()
            compose.onNodeWithText("Solicitar verificação").assertDoesNotExist()
            assertFalse(await(owner.document("badge_requests/$uid").get(Source.SERVER)).exists())
        } finally {
            await(owner.enableNetwork())
            await(badge.update("lay", ""))
        }
    }

    @Test fun optionalFieldsStayHiddenWhenServerConfirmationIsLost() {
        compose.setContent {
            AtrioTheme {
                PublicMemberProfileScreen(visitor, PublicMemberTarget(uid, "Pessoa de teste"),
                    onBack = {}, onOpenDiscussion = {}, viewerUid = visitorUid)
            }
        }
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasText(devotion)).fetchSemanticsNodes().isNotEmpty()
        }
        val remote = visitor.document("public_profiles/$uid")
        assertTrue(await(remote.get(Source.SERVER)).contains("saint"))
        await(visitor.disableNetwork())
        try {
            val batch = owner.batch()
            batch.delete(owner.document("users/$uid/private/profile_v3"))
            batch.update(owner.document(remote.path), mapOf(
                "saint" to FieldValue.delete(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            await(batch.commit())
            assertTrue(await(remote.get(Source.CACHE)).metadata.isFromCache)
            compose.waitUntil(15_000) {
                compose.onAllNodes(hasText(devotion)).fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("atrio-public-profile-unconfirmed").assertExists()
            compose.onNodeWithText(presentation).assertDoesNotExist()
        } finally {
            await(visitor.enableNetwork())
        }
        assertFalse(await(remote.get(Source.SERVER)).contains("saint"))
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(presentation).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(devotion).assertDoesNotExist()
    }

    @Test fun unpublishedBiographyNeverReappearsFromOfflineCache() {
        val remote = visitor.document("public_profiles/$uid")
        val unavailable = "atrio-public-profile-unconfirmed"
        val absent = "Este participante não publicou uma apresentação."
        compose.setContent {
            AtrioTheme {
                PublicMemberProfileScreen(visitor, PublicMemberTarget(uid, "Pessoa de teste"),
                    onBack = {}, onOpenDiscussion = {}, viewerUid = visitorUid)
            }
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(presentation).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(await(remote.get(Source.SERVER)).getString("bio") == presentation)
        await(visitor.disableNetwork())
        try {
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(unavailable).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(presentation).assertDoesNotExist()
            compose.onNodeWithText(absent).assertDoesNotExist()
            await(owner.document(remote.path).delete())
            val cached = await(remote.get(Source.CACHE))
            assertTrue(cached.metadata.isFromCache && cached.getString("bio") == presentation)
            compose.onNodeWithText(presentation).assertDoesNotExist()
        } finally {
            await(visitor.enableNetwork())
        }
        assertFalse(await(remote.get(Source.SERVER)).exists())
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(absent).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(unavailable).assertDoesNotExist()
        compose.onNodeWithText(presentation).assertDoesNotExist()
        assertTrue(await(owner.document("profiles/$uid").get(Source.SERVER)).getString("bio") == presentation)
    }

    @Test fun timelineAndChannelDisappearOnRevocationOrSessionLoss() {
        val config = owner.document("app_config/community_feed")
        val original = await(config.get(Source.SERVER))
        val edge = owner.document("feed_friendships/$uid/feed_friendship_edges/$visitorUid")
        val channel = owner.document("feed_channels/$uid")
        val post = owner.collection("feed_posts").document()
        val title = "Linha do tempo privada de QA"
        val channelName = "Canal de QA da conta original"
        val shownViewer = mutableStateOf(visitorUid)
        val showChannel = mutableStateOf(false)
        fun visible(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        try {
            seedQaFeedConfig(true, deleteDocument = false)
            await(channel.set(mapOf("name" to channelName, "updatedAt" to FieldValue.serverTimestamp())))
            await(post.set(mapOf("authorUid" to uid, "destination" to "timeline", "format" to "post",
                "title" to title, "body" to "Conteúdo fictício de QA.", "published" to true,
                "createdAt" to FieldValue.serverTimestamp())))
            await(edge.set(mapOf("status" to "pending", "senderUid" to uid, "recipientUid" to visitorUid,
                "createdAt" to FieldValue.serverTimestamp())))
            await(visitor.document(edge.path).update("status", "accepted"))
            compose.setContent {
                AtrioTheme {
                    if (showChannel.value) ProfileChannel(visitor, uid, shownViewer.value, "Pessoa de teste")
                    else ProfileTimeline(visitor, uid, shownViewer.value)
                }
            }
            compose.waitUntil(15_000) { visible(title) }
            compose.onNodeWithTag("atrio-profile-feed-post-${post.id}").performClick()
            compose.onNodeWithText("Voltar às publicações").assertExists()
            await(visitor.disableNetwork())
            compose.waitUntil(15_000) { !visible(title) }
            compose.onNodeWithText("Voltar às publicações").assertDoesNotExist()
            await(edge.delete())
            await(visitor.enableNetwork())
            compose.waitUntil(15_000) { visible("Adicionar amigo") }
            compose.onNodeWithText(title).assertDoesNotExist()
            compose.runOnIdle { showChannel.value = true }
            compose.waitUntil(15_000) { visible(channelName) && visible("Seguir canal") }
            await(visitor.disableNetwork())
            compose.waitUntil(15_000) { !visible(channelName) }
            compose.onNodeWithText("Seguir canal").assertDoesNotExist()
            await(visitor.enableNetwork())
            compose.waitUntil(15_000) { visible(channelName) }
            compose.runOnIdle { shownViewer.value = uid }
            compose.onNodeWithText(channelName).assertDoesNotExist()
            compose.runOnIdle { shownViewer.value = visitorUid }
            compose.waitUntil(15_000) { visible(channelName) }
            FirebaseAuth.getInstance(visitor.app).signOut()
            compose.waitUntil(15_000) { !visible(channelName) }
            compose.onNodeWithText("Seguir canal").assertDoesNotExist()
        } finally {
            await(visitor.enableNetwork())
            seedQaFeedConfig(original.getBoolean("enabled"), deleteDocument = !original.exists())
        }
    }

    private fun seedQaFeedConfig(enabled: Boolean?, deleteDocument: Boolean) {
        val json = if (deleteDocument) null else if (enabled == null) """{"fields":{}}"""
            else """{"fields":{"enabled":{"booleanValue":$enabled}}}"""
        seedQaFixture("app_config/community_feed", json,
            if (deleteDocument) "" else "?updateMask.fieldPaths=enabled")
    }

    @Test fun publicProfileInteractionsRequireConfirmedBlockState() {
        val post = owner.collection("posts").document()
        await(post.set(mapOf(
            "uid" to uid, "title" to "Discussão para bloqueio de QA",
            "body" to "Conteúdo fictício.", "authorName" to "Pessoa de teste",
            "category" to "Pedidos de oração", "createdAt" to FieldValue.serverTimestamp()
        )))
        val block = visitor.document("users/$visitorUid/blockedMembers/$uid")
        val list = compose.onNodeWithTag("atrio-public-profile")
        val converse = "atrio-public-profile-converse"
        val postTag = "atrio-public-post-${post.id}"
        fun waitVisible(tag: String) = compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
        try {
            compose.setContent {
                AtrioTheme {
                    PublicMemberProfileScreen(visitor, PublicMemberTarget(uid, "Pessoa de teste"),
                        onBack = {}, onOpenDiscussion = {}, viewerUid = visitorUid,
                        onConverse = {})
                }
            }
            waitVisible(converse)
            waitVisible(postTag)
            await(visitor.disableNetwork())
            waitVisible("atrio-member-block-unconfirmed")
            compose.onNodeWithTag("atrio-member-block").assertIsNotEnabled()
            compose.onNodeWithTag(converse).assertDoesNotExist()
            compose.onNodeWithTag(postTag).assertDoesNotExist()
            await(visitor.enableNetwork())
            waitVisible(converse)
            await(block.set(mapOf("createdAt" to FieldValue.serverTimestamp())))
            compose.waitUntil(15_000) {
                runCatching {
                    list.performScrollToNode(hasTestTag("atrio-member-block"))
                    compose.onNodeWithTag("atrio-member-block")
                        .assertTextContains("Desbloquear participante")
                }.isSuccess
            }
            compose.onNodeWithTag(converse).assertDoesNotExist()
            compose.onNodeWithTag(postTag).assertDoesNotExist()
            await(block.delete())
            waitVisible(converse)
            waitVisible(postTag)
        } finally {
            await(visitor.enableNetwork())
            await(block.delete())
        }
    }

    @Test fun privateHistoryNeverLoadsAnotherOwnersPosts() {
        val post = owner.collection("posts").document()
        await(post.set(mapOf(
            "uid" to uid, "title" to "Histórico da conta proprietária",
            "body" to "Conteúdo fictício.", "authorName" to "Pessoa de teste",
            "category" to "Pedidos de oração", "createdAt" to FieldValue.serverTimestamp()
        )))
        val displayedUid = mutableStateOf(uid)
        val tag = "atrio-history-item-${post.id}"
        compose.setContent {
            AtrioTheme { ProfileDiscussionHistory(owner, displayedUid.value, onBack = {}, onOpen = {}) }
        }
        val list = compose.onNodeWithTag("atrio-profile-history")
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
        compose.runOnIdle { displayedUid.value = visitorUid }
        compose.onNodeWithTag("atrio-history-retry").assertExists()
        compose.onNodeWithTag(tag).assertDoesNotExist()
        compose.runOnIdle { displayedUid.value = uid }
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
        FirebaseAuth.getInstance(owner.app).signOut()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("atrio-history-retry").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assertDoesNotExist()
    }

    @Test fun followedDiscussionsAreClearedWhenSessionNoLongerMatches() {
        val post = owner.collection("posts").document()
        await(post.set(mapOf(
            "uid" to uid, "title" to "Acompanhada da conta original",
            "body" to "Conteúdo fictício para o QA.", "authorName" to "Pessoa de teste",
            "category" to "Pedidos de oração", "createdAt" to FieldValue.serverTimestamp()
        )))
        val displayedUid = mutableStateOf(visitorUid)
        var opened = false
        compose.setContent {
            AtrioTheme {
                FollowedDiscussionsScreen(visitor, displayedUid.value, revision = 0,
                    onBack = {}, onOpen = { opened = true },
                    remoteEnabled = true, remoteIds = setOf(post.id))
            }
        }
        val tag = "atrio-followed-item-${post.id}"
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assertExists()
        compose.runOnIdle { displayedUid.value = uid }
        compose.onNodeWithTag("atrio-followed-session-unavailable").assertExists()
        compose.onNodeWithTag(tag).assertDoesNotExist()
        compose.runOnIdle { assertFalse(opened); displayedUid.value = visitorUid }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        FirebaseAuth.getInstance(visitor.app).signOut()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("atrio-followed-session-unavailable").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assertDoesNotExist()
    }

    @Test fun sharedDevotionDisappearsWhenVisitorWithdrawsItsPresentation() {
        val visitorLegacy = visitor.document("profiles/$visitorUid")
        await(visitorLegacy.set(mapOf("displayName" to "Pessoa visitante",
            "createdAt" to FieldValue.serverTimestamp())))
        val privateDraft = visitor.document("users/$visitorUid/private/profile_v3")
        await(privateDraft.set(mapOf(
            "saint" to saint, "devotionPhrase" to "", "ageBand" to "", "maritalStatus" to "",
            "visibleFields" to listOf("saint"), "publicInterests" to emptyList<String>(),
            "consentVersion" to ProfileV3Policy.CONSENT_VERSION,
            "consentAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
        )))
        val published = visitor.document("public_profiles/$visitorUid")
        await(published.set(mapOf(
            "displayName" to "Pessoa visitante", "bio" to "",
            "joinedAt" to requireNotNull(await(visitorLegacy.get(Source.SERVER)).getTimestamp("createdAt")),
            "updatedAt" to FieldValue.serverTimestamp(), "saint" to saint
        )))
        compose.setContent {
            AtrioTheme {
                PublicMemberProfileScreen(visitor, PublicMemberTarget(uid, "Pessoa de teste"),
                    onBack = {}, onOpenDiscussion = {}, viewerUid = visitorUid)
            }
        }
        val affinity = "atrio-public-profile-affinity"
        val list = compose.onNodeWithTag("atrio-public-profile")
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(affinity)) }.isSuccess
        }
        compose.onNodeWithTag(affinity).assertExists()
        // Quando a afinidade deixa de ser elegível, descartar a observação do visitante.
        val target = owner.document("public_profiles/$uid")
        val targetData = requireNotNull(await(target.get(Source.SERVER)).data)
        await(target.delete())
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(affinity).fetchSemanticsNodes().isEmpty()
        }
        await(target.set(targetData + ("updatedAt" to FieldValue.serverTimestamp())))
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(affinity)) }.isSuccess
        }
        compose.onNodeWithTag(affinity).assertExists()
        val block = visitor.document("users/$visitorUid/blockedMembers/$uid")
        await(block.set(mapOf("createdAt" to FieldValue.serverTimestamp())))
        compose.waitUntil(15_000) {
            runCatching {
                list.performScrollToNode(hasTestTag("atrio-member-block"))
                compose.onNodeWithTag("atrio-member-block").assertTextContains("Desbloquear participante")
            }.isSuccess
        }
        compose.onNodeWithTag(affinity).assertDoesNotExist()
        await(block.delete())
        compose.waitUntil(15_000) {
            runCatching { list.performScrollToNode(hasTestTag(affinity)) }.isSuccess
        }
        compose.onNodeWithTag(affinity).assertExists()
        await(published.delete())
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(affinity).fetchSemanticsNodes().isEmpty()
        }
        list.performScrollToNode(hasText(devotion))
        compose.onNodeWithText(devotion).assertExists()
    }

    @Test fun contributionBadgeRevocationAndSessionLossClearBadgeAndDialog() {
        val empty = "atrio-contribution-public-empty"
        val unavailable = "atrio-contribution-public-error"
        val badge = "atrio-contribution-public-badge"
        val conversation = "Conversas que acolhem · Nível 1"
        val welcome = "Portas abertas · Nível 2"
        try {
            seedQaContribution("contribution_public",
                """{"fields":{"track":{"stringValue":"conversation"},"level":{"integerValue":"1"}}}""")
            compose.setContent { AtrioTheme { ContributionPublicBadge(visitor, uid) } }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(badge).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(conversation).assertExists()
            compose.onNodeWithTag(badge).performClick()
            compose.onNodeWithText("Entendi").assertExists()
            await(visitor.disableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(unavailable).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(badge).assertDoesNotExist()
            compose.onNodeWithTag(empty).assertDoesNotExist()
            compose.onNodeWithText("Entendi").assertDoesNotExist()
            seedQaContribution("contribution_public", null)
            await(visitor.enableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(empty).fetchSemanticsNodes().isNotEmpty()
            }
            seedQaContribution("contribution_public",
                """{"fields":{"track":{"stringValue":"welcome"},"level":{"integerValue":"2"}}}""")
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText(welcome).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(conversation).assertDoesNotExist()
            compose.onNodeWithText("Entendi").assertDoesNotExist()
            compose.onNodeWithTag(badge).performClick()
            compose.onNodeWithText("Entendi").assertExists()
            FirebaseAuth.getInstance(visitor.app).signOut()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(unavailable).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(badge).assertDoesNotExist()
            compose.onNodeWithText("Entendi").assertDoesNotExist()
        } finally {
            await(visitor.enableNetwork())
            seedQaContribution("contribution_public", null)
        }
    }

    @Test fun contributionHighlightRequiresOwnerAndConfirmedProgress() {
        val shownUid = mutableStateOf(uid)
        val track = "atrio-contribution-track-conversation"
        val highlight = "atrio-contribution-highlight-conversation"
        val error = "atrio-contribution-error"
        try {
            seedQaContribution("contribution_progress",
                """{"fields":{"points":{"mapValue":{"fields":{"conversation":{"integerValue":"15"}}}}}}""")
            compose.setContent {
                AtrioTheme { ContributionProgressScreen(owner, shownUid.value, onBack = {}) }
            }
            val list = compose.onNodeWithTag("atrio-contribution-progress")
            compose.waitUntil(15_000) {
                runCatching {
                    list.performScrollToNode(hasTestTag(track))
                    compose.onNodeWithTag(highlight).assertIsEnabled()
                }.isSuccess
            }
            compose.onNodeWithTag(highlight).performClick()
            compose.waitUntil(15_000) {
                runCatching { compose.onNodeWithTag(highlight).assertIsSelected() }.isSuccess
            }
            val setting = owner.document("contribution_highlight_settings/$uid")
            assertTrue(await(setting.get(Source.SERVER)).getString("track") == "conversation")
            await(owner.disableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(error).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(highlight).assertDoesNotExist()
            await(owner.enableNetwork())
            compose.waitUntil(15_000) {
                runCatching {
                    list.performScrollToNode(hasTestTag(track))
                    compose.onNodeWithTag(highlight).assertIsSelected()
                }.isSuccess
            }
            compose.runOnIdle { shownUid.value = visitorUid }
            compose.onNodeWithTag(error).assertExists()
            compose.onNodeWithTag(highlight).assertDoesNotExist()
        } finally {
            await(owner.enableNetwork())
            await(owner.document("contribution_highlight_settings/$uid").delete())
            seedQaContribution("contribution_progress", null)
        }
    }

    // Fixture administrativa exclusiva do emulador local, nunca usada no app.
    private fun seedQaContribution(collection: String, json: String?) {
        require(collection in setOf("contribution_public", "contribution_progress"))
        require(uid.matches(Regex("^[a-zA-Z0-9_-]{1,128}$")))
        seedQaFixture("$collection/$uid", json)
    }

    private fun seedQaFixture(path: String, json: String?, query: String = "") {
        check(BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral" &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && !BuildConfig.ATRIO_QA_GERAL_PUSH &&
            owner.app.options.projectId == "demo-atrio-v11" &&
            owner.firestoreSettings.host == "127.0.0.1:8089" && !owner.firestoreSettings.isSslEnabled &&
            android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        require(path in setOf("app_config/community_feed", "contribution_public/$uid", "contribution_progress/$uid"))
        require(query.isEmpty() || (path == "app_config/community_feed" && query == "?updateMask.fieldPaths=enabled"))
        val endpoint = "http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/$path$query"
        val connection = java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection
        try {
            connection.requestMethod = if (json == null) "DELETE" else "PATCH"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("Authorization", "Bearer owner")
            if (json != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(json.toByteArray()) }
            }
            check(connection.responseCode in 200..299 || (json == null && connection.responseCode == 404))
        } finally {
            connection.disconnect()
        }
    }

    @Test fun publicationSettingsRequireConfirmedOwnerSession() {
        val displayedUid = mutableStateOf(uid)
        val action = "atrio-public-profile-visibility"
        val unconfirmed = "atrio-public-profile-visibility-unconfirmed"
        try {
            compose.setContent {
                AtrioTheme { PublicProfilePublicationSettings(owner, displayedUid.value) }
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(action).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(action).assertIsEnabled()
            compose.onNodeWithText("Retirar apresentação pública").assertExists()
            await(owner.disableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(unconfirmed).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(action).assertDoesNotExist()
            await(owner.enableNetwork())
            compose.waitUntil(15_000) {
                compose.onAllNodesWithTag(action).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Retirar apresentação pública").assertExists()
            compose.runOnIdle { displayedUid.value = visitorUid }
            compose.onNodeWithTag(unconfirmed).assertExists()
            compose.onNodeWithTag(action).assertDoesNotExist()
            assertTrue(await(owner.document("public_profiles/$uid").get(Source.SERVER)).exists())
        } finally {
            await(owner.enableNetwork())
        }
    }

    @Test fun clearingPublishedSaintAllowsSaveWithoutRepublishingIt() {
        val open = mutableStateOf(true)
        val privateProfile = owner.document("users/$uid/private/profile_v3")
        val publicProfile = owner.document("public_profiles/$uid")
        compose.setContent {
            AtrioTheme {
                if (open.value) ProfileV3EditorDialog(
                    owner, uid, onClose = { open.value = false },
                    onSaved = { open.value = false }, onConsentWithdrawn = { open.value = false },
                    identity = ProfileIdentity("Pessoa de teste", presentation)
                )
            }
        }
        val list = compose.onNodeWithTag("atrio-profile-v3-editor")
        val saintField = compose.onNodeWithTag("atrio-profile-v3-saint")
        compose.waitUntil(15_000) {
            runCatching {
                list.performScrollToNode(hasTestTag("atrio-profile-v3-saint"))
                saintField.assertIsEnabled().assertTextContains(saint)
            }.isSuccess
        }
        saintField.performTextReplacement("")
        list.performScrollToNode(hasTestTag("atrio-profile-v3-show-saint"))
        compose.onNodeWithTag("atrio-profile-v3-show-saint").assertIsOff().assertIsNotEnabled()
        compose.onNodeWithTag("atrio-profile-save").assertIsEnabled().performClick()
        compose.waitUntil(15_000) { !open.value }
        val saved = await(privateProfile.get(Source.SERVER))
        assertTrue(saved.getString("saint").orEmpty().isBlank())
        assertFalse((saved.get("visibleFields") as? List<*>)?.contains("saint") == true)
        val published = await(publicProfile.get(Source.SERVER))
        assertFalse(published.contains("saint"))
        assertTrue(published.getString("bio") == presentation)
        assertTrue(saved.getString("consentVersion") == ProfileV3Policy.CONSENT_VERSION)
    }

    @Test fun editorDraftIsDiscardedWhenAuthenticatedAccountChanges() {
        val auth = FirebaseAuth.getInstance(owner.app)
        val firstEmail = requireNotNull(auth.currentUser?.email)
        val secondEmail = requireNotNull(FirebaseAuth.getInstance(visitor.app).currentUser?.email)
        val secondName = "Outra pessoa de teste"
        val secondBio = "Apresentação da segunda conta"
        val secondProfile = visitor.document("profiles/$visitorUid")
        await(secondProfile.set(mapOf("displayName" to secondName, "createdAt" to FieldValue.serverTimestamp())))
        await(secondProfile.update("bio", secondBio))
        val open = mutableStateOf(true)
        val editingUid = mutableStateOf(uid)
        val identity = mutableStateOf(ProfileIdentity("Pessoa de teste", presentation))
        var saved = false
        compose.setContent {
            AtrioTheme {
                if (open.value) ProfileV3EditorDialog(
                    owner, editingUid.value, onClose = { open.value = false },
                    onSaved = { saved = true; open.value = false },
                    onConsentWithdrawn = { open.value = false }, identity = identity.value
                )
            }
        }
        compose.onNodeWithTag("atrio-profile-bio").performTextReplacement("Rascunho da primeira conta")
        auth.signOut()
        compose.waitUntil(15_000) { !open.value }
        compose.onNodeWithTag("atrio-profile-bio").assertDoesNotExist()
        await(auth.signInWithEmailAndPassword(secondEmail, "PerfilFake-2026!"))
        compose.runOnIdle {
            editingUid.value = visitorUid
            identity.value = ProfileIdentity(secondName, secondBio)
            open.value = true
        }
        compose.onNodeWithTag("atrio-profile-name").assertTextContains(secondName)
        compose.onNodeWithTag("atrio-profile-bio").assertTextContains(secondBio)
        compose.onNodeWithTag("atrio-profile-save").assertIsNotEnabled()
        compose.runOnIdle { assertFalse(saved) }
        auth.signOut()
        compose.waitUntil(15_000) { !open.value }
        await(auth.signInWithEmailAndPassword(firstEmail, "PerfilFake-2026!"))
        assertTrue(await(owner.document("profiles/$uid").get(Source.SERVER)).getString("bio") == presentation)
        assertTrue(await(owner.document("public_profiles/$uid").get(Source.SERVER)).getString("bio") == presentation)
    }

    private fun session(role: String): Pair<FirebaseFirestore, String> {
        val appName = "perfil-v4-session-$role"
        val existing = FirebaseApp.getApps(compose.activity).firstOrNull { it.name == appName }
        val app = existing ?: requireNotNull(FirebaseApp.initializeApp(
            compose.activity, FirebaseOptions.Builder().setProjectId("demo-atrio-v11")
                .setApplicationId("1:123456789012:android:0123456789abcdef")
                .setApiKey("local-emulator-test-$role").build(), appName
        ))
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        if (existing == null) {
            auth.useEmulator("127.0.0.1", 9099)
            db.useEmulator("127.0.0.1", 8089)
        }
        check(app.options.projectId == "demo-atrio-v11" &&
            db.firestoreSettings.host == "127.0.0.1:8089" && !db.firestoreSettings.isSslEnabled)
        sessions += auth
        auth.signOut()
        val account = requireNotNull(await(auth.createUserWithEmailAndPassword(
            "perfil-v4-${UUID.randomUUID()}@qa.invalid", "PerfilFake-2026!"
        )).user)
        return db to account.uid
    }

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 15, TimeUnit.SECONDS)
}
