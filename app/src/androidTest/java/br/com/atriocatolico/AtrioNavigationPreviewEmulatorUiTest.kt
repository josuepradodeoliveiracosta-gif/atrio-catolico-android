package br.com.atriocatolico

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.firestore.Source
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class AtrioNavigationPreviewEmulatorUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun muralEditorialTabsSelectAndStackWithLargeText() {
        val selected = mutableStateOf(MuralFilter.RECENT)
        val large = mutableStateOf(false)
        compose.setContent {
            val config = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current)
            val night = if (large.value) android.content.res.Configuration.UI_MODE_NIGHT_YES
                else android.content.res.Configuration.UI_MODE_NIGHT_NO
            config.uiMode = (config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalConfiguration provides config,
                LocalDensity provides Density(density, if (large.value) 2f else 1f),
            ) {
                AtrioTheme {
                    Box(Modifier.width(360.dp)) {
                        MuralFilterRow(selected.value) { selected.value = it }
                    }
                }
            }
        }
        fun tab(filter: MuralFilter) =
            compose.onNodeWithTag("atrio-mural-filter-${filter.name}")

        tab(MuralFilter.RECENT).assertIsSelected()
        for (filter in MuralFilter.entries) tab(filter).assertIsDisplayed().assertTextEquals(filter.label)
        val recent = tab(MuralFilter.RECENT).fetchSemanticsNode().boundsInRoot
        val answered = tab(MuralFilter.ANSWERED).fetchSemanticsNode().boundsInRoot
        val unanswered = tab(MuralFilter.UNANSWERED).fetchSemanticsNode().boundsInRoot
        assertTrue(recent.right <= answered.left && answered.right <= unanswered.left)
        tab(MuralFilter.UNANSWERED).performClick().assertIsSelected()

        compose.runOnIdle { large.value = true }
        tab(MuralFilter.UNANSWERED).assertIsSelected()
        val stacked = MuralFilter.entries.map { filter ->
            tab(filter).assertIsDisplayed().assertTextEquals(filter.label).fetchSemanticsNode().boundsInRoot
        }
        assertTrue(stacked.zipWithNext().all { (upper, lower) -> upper.bottom <= lower.top })
        tab(MuralFilter.ANSWERED).performClick().assertIsSelected()
        tab(MuralFilter.UNANSWERED).assertIsNotSelected()
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun select(destination: String) {
        val tag = "atrio-navigation-$destination"
        waitFor(tag)
        compose.onNodeWithTag(tag).assertIsDisplayed().performClick().assertIsSelected()
    }

    // O Launcher do sistema pode exibir um ANR por trás do app em runners
    // sobrecarregados. Só fechar a janela desse processo no emulador fictício;
    // ANRs do Átrio continuam visíveis e não são ignorados.
    private fun clearPixelLauncherAnr(automation: UiAutomation) {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank() &&
            Build.HARDWARE in setOf("ranchu", "goldfish"))
        val root = automation.rootInActiveWindow ?: return
        if (root.packageName?.toString() != "android") return
        if (root.findAccessibilityNodeInfosByText("Pixel Launcher isn't responding").isEmpty()) return
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(
            "am force-stop --user 0 com.google.android.apps.nexuslauncher")).use { it.readBytes() }
        compose.waitUntil(5_000) {
            automation.rootInActiveWindow
                ?.findAccessibilityNodeInfosByText("Pixel Launcher isn't responding").orEmpty().isEmpty()
        }
    }

    private fun capture(name: String) {
        require(name.matches(Regex("[a-z0-9-]+")))
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        clearPixelLauncherAnr(automation)
        val dir = "/data/local/tmp/atrio-navigation-preview"
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("mkdir -p $dir")).use { it.readBytes() }
        val bitmap = automation.takeScreenshot() ?: error("Captura do QA indisponível")
        try {
            val fds = automation.executeShellCommandRw("dd of=$dir/$name.png")
            ParcelFileDescriptor.AutoCloseInputStream(fds[0]).use { output ->
                ParcelFileDescriptor.AutoCloseOutputStream(fds[1]).use { input ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, input))
                }
                output.readBytes()
            }
        } finally { bitmap.recycle() }
    }

    private fun setFeedEnabled(enabled: Boolean = true, depth: Boolean = false) {
        patchEmulatorDocument("app_config/community_feed",
            """{"enabled":{"booleanValue":$enabled},"forumRetired":{"booleanValue":false},"depthEnabled":{"booleanValue":$depth}}""")
    }

    // Autenticação fictícia apenas no Emulator. A barreira real de e-mail permanece intacta.
    private fun verifyLocalQaEmail(db: FirebaseFirestore, uid: String) {
        check(db.app.options.projectId == "demo-atrio-v11" && db.firestoreSettings.host == "127.0.0.1:8089")
        val authFixture = URL("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/projects/demo-atrio-v11/accounts:update")
            .openConnection() as HttpURLConnection
        try {
            authFixture.instanceFollowRedirects = false
            authFixture.requestMethod = "POST"
            authFixture.connectTimeout = 5_000
            authFixture.readTimeout = 15_000
            authFixture.setRequestProperty("Authorization", "Bearer owner")
            authFixture.setRequestProperty("Content-Type", "application/json")
            authFixture.doOutput = true
            authFixture.outputStream.use {
                it.write(org.json.JSONObject().put("localId", uid).put("emailVerified", true)
                    .toString().toByteArray())
            }
            check(authFixture.responseCode in 200..299) { "Verificação fictícia recusada." }
        } finally { authFixture.disconnect() }
    }

    private fun patchEmulatorDocument(document: String, fields: String, updateField: String? = null) {
        require(updateField == null || updateField in setOf("published", "likeCountsReady", "sparkLikeWrites", "communityTimelineEnabled"))
        val mask = if (updateField == null) "" else "?updateMask.fieldPaths=$updateField"
        val endpoint = "http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/$document$mask"
        val conn = URL(endpoint).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = "PATCH"
            conn.connectTimeout = 5_000
            // O primeiro acesso local pode compilar o conjunto completo de regras.
            // O limite só se aplica a dados fictícios no loopback do emulador.
            conn.readTimeout = 25_000
            conn.setRequestProperty("Authorization", "Bearer owner")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use {
                it.write("""{"fields":$fields}""".toByteArray())
            }
            check(conn.responseCode in 200..299) { "Fixture fictícia recusada: HTTP " + conn.responseCode }
        } finally { conn.disconnect() }
    }

    @Test fun seasonalControlsChangeColorWithoutResettingNavigationFilterOrDraft() {
        val ordinary = java.time.LocalDate.parse("2027-07-01")
        val date = mutableStateOf(ordinary)
        val dark = mutableStateOf(false)
        compose.setContent {
            // Simula a entrega da nova data pelo relógio, sem alterar o relógio do Android.
            val scheme = liturgicalColors(LiturgicalCalendarBR.day(date.value), dark.value)
            MaterialTheme(colorScheme = scheme) {
                FeedEditorialTheme {
                    var tab by rememberSaveable { mutableStateOf(AtrioNavigationDestination.HOME) }
                    var requests by rememberSaveable { mutableStateOf(false) }
                    var archived by rememberSaveable { mutableStateOf(false) }
                    var draft by rememberSaveable { mutableStateOf("") }
                    val density = LocalDensity.current.density
                    CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                        Column(Modifier.width(320.dp)) {
                            AtrioAppHeader(unread = 0, onPublish = {}, applyStatusBarInsets = false)
                            ChatInboxFilters(requests, archived) { request, archive ->
                                requests = request
                                archived = archive
                            }
                            ChatThreadComposer(stackAction = true, field = { modifier ->
                                androidx.compose.material3.OutlinedTextField(
                                    value = draft, onValueChange = { draft = it },
                                    modifier = modifier.testTag("liturgical-draft"), singleLine = true)
                            }, action = { modifier ->
                                androidx.compose.material3.Button(onClick = {}, modifier = modifier
                                    .height(48.dp).testTag("liturgical-send")) { Text("Enviar") }
                            })
                            AtrioNavigationPreviewBar(
                                listOf(AtrioNavigationDestination.HOME, AtrioNavigationDestination.CHAT),
                                selected = tab, onSelect = { tab = it })
                        }
                    }
                }
            }
        }
        select("chat")
        val selected = compose.onNodeWithTag("atrio-inbox-requests-filter").performClick()
        val draft = compose.onNodeWithTag("liturgical-draft")
        // Define o rascunho sem abrir o teclado, que esconderia a barra nas capturas.
        draft.performSemanticsAction(SemanticsActions.SetText) {
            assertTrue(it(androidx.compose.ui.text.AnnotatedString("Rascunho QA")))
        }
        fun expectFill(tag: String, expected: Color) {
            val node = compose.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            val pixels = node.captureToImage().toPixelMap()
            val y = pixels.height / 2
            assertTrue("Cor de $tag: $expected", (0 until pixels.width).any { pixels[it, y] == expected })
        }
        val samples = listOf("comum" to ordinary, "advento" to java.time.LocalDate.parse("2027-11-28"),
            "pentecostes" to java.time.LocalDate.parse("2027-05-16"))
        for (night in listOf(false, true)) {
            for ((label, day) in samples) {
                compose.runOnIdle { date.value = day; dark.value = night }
                val expected = liturgicalColors(LiturgicalCalendarBR.day(day), night)
                expectFill("liturgical-send", expected.primary)
                expectFill("atrio-home-publish", expected.primary)
                expectFill("atrio-inbox-requests-filter", expected.primaryContainer)
                selected.assertIsSelected()
                compose.onNodeWithTag("atrio-navigation-chat").assertIsSelected()
                draft.assertTextContains("Rascunho QA")
                capture("tema-$label-${if (night) "escuro" else "claro"}")
            }
        }
    }

    @Test fun chatInboxFiltersKeepWholeLabelsOnNarrowScreensAtTwoHundredPercent() {
        val filter = mutableStateOf(false to false)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                    Box(Modifier.width(288.dp).testTag("chat-inbox-compact-fixture")) {
                        ChatInboxFilters(filter.value.first, filter.value.second) { requests, archived ->
                            filter.value = requests to archived
                        }
                    }
                }
            }
        }
        val container = compose.onNodeWithTag("chat-inbox-compact-fixture").fetchSemanticsNode().boundsInRoot
        val filters = listOf("messages" to "Mensagens", "requests" to "Solicitações",
            "archived" to "Arquivadas")
        for ((key, label) in filters) {
            val chip = compose.onNodeWithTag("atrio-inbox-$key-filter").assertIsDisplayed()
            val bounds = chip.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.left >= container.left && bounds.right <= container.right)
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            val last = layout.getBoundingBox(label.lastIndex)
            val pixels = layout.size
            val details = "Rótulo inteiro: $label, linhas=${layout.lineCount}, tamanho=$pixels, " +
                "último glifo=$last, restrições=${layout.layoutInput.constraints}"
            assertEquals(details, 1, layout.lineCount)
            assertEquals(details, label.length, layout.getLineEnd(0, visibleEnd = true))
            assertTrue(details, last.width > 0f && last.right <= pixels.width + 1f &&
                last.bottom <= pixels.height + 1f)
            chip.performClick().assertIsSelected().assertHeightIsAtLeast(48.dp)
            val selectedLayouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(selectedLayouts) }
            assertEquals(androidx.compose.material3.darkColorScheme().onPrimaryContainer,
                selectedLayouts.single().layoutInput.style.color)
        }
        compose.onNodeWithTag("atrio-inbox-messages-filter").assertIsNotSelected()
        compose.onNodeWithTag("atrio-inbox-requests-filter").assertIsNotSelected()
    }

    @Test fun chatInboxAndComposerExposeTalkBackFocusAndActions() {
        val filter = mutableStateOf(false to false)
        val draft = mutableStateOf("")
        var sent = ""
        compose.setContent {
            val pixelsPerDp = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(pixelsPerDp, 2f)) {
                MaterialTheme(colorScheme = androidx.compose.material3.lightColorScheme()) {
                    Column(Modifier.width(288.dp).semantics { testTagsAsResourceId = true }) {
                        ChatInboxFilters(filter.value.first, filter.value.second) { requests, archived ->
                            filter.value = requests to archived
                        }
                        ChatThreadComposer(
                            stackAction = true,
                            field = { modifier ->
                                androidx.compose.material3.OutlinedTextField(draft.value,
                                    { draft.value = it }, modifier.testTag("talkback-chat-field"),
                                    label = { Text("Mensagem") })
                            },
                            action = { modifier ->
                                androidx.compose.material3.Button(onClick = { sent = draft.value },
                                    modifier.testTag("talkback-chat-send")) { Text("Enviar") }
                            }
                        )
                    }
                }
            }
        }
        withTalkBackEnabled { automation, talkBackActive ->
            fun focus(tag: String, label: String, activate: Boolean) {
                fun visible() = automation.rootInActiveWindow
                    ?.takeIf { it.packageName?.toString() == BuildConfig.APPLICATION_ID }?.findVisibleTag(tag)
                compose.waitUntil(15_000) { visible()?.isEnabled == true }
                val node = requireNotNull(visible())
                assertTrue("Nome acessível: $label", node.exposesLabel(label))
                assertTrue(talkBackActive())
                assertTrue(node.isAccessibilityFocused ||
                    node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                compose.waitUntil(15_000) { visible()?.isAccessibilityFocused == true }
                if (activate) assertTrue(requireNotNull(visible()).performAction(AccessibilityNodeInfo.ACTION_CLICK))
            }
            focus("atrio-inbox-archived-filter", "Arquivadas", activate = true)
            compose.onNodeWithTag("atrio-inbox-archived-filter").assertIsSelected()
            focus("talkback-chat-field", "Mensagem", activate = false)
            compose.runOnIdle { draft.value = "Mensagem de teste com TalkBack" }
            focus("talkback-chat-send", "Enviar", activate = true)
            compose.runOnIdle { assertEquals("Mensagem de teste com TalkBack", sent) }
        }
    }

    @Test fun chatInboxRowSeparatesOpeningFromTheOptionsMenu() {
        val actions = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                ChatInboxRow(
                    name = "Participante de teste", preview = "Mensagem fictícia",
                    time = "19:42", unread = 2, pending = false, avatar = { Text("PT") },
                    modifier = Modifier.testTag("chat-inbox-row-fixture"),
                    onOpen = { actions += "abrir" },
                    actions = listOf("Arquivar" to { actions += "arquivar" })
                )
            }
        }
        compose.onNodeWithContentDescription("2 mensagens não lidas", useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onNodeWithTag("atrio-inbox-row-options").performClick()
        compose.onNodeWithText("Arquivar").assertIsDisplayed().performClick()
        compose.onNodeWithTag("chat-inbox-row-fixture").performClick()
        compose.runOnIdle { assertEquals(listOf("arquivar", "abrir"), actions) }
    }

    @Test fun chatThreadComposerKeepsFieldAndActionSeparateAtLargeText() {
        val draft = mutableStateOf("")
        var sent = ""
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                    Box(Modifier.width(288.dp)) {
                        ChatThreadComposer(
                            stackAction = false,
                            field = { modifier ->
                                androidx.compose.material3.OutlinedTextField(draft.value,
                                    { draft.value = it }, modifier.testTag("compact-thread-field"),
                                    label = { Text("Mensagem") })
                            },
                            action = { modifier ->
                                androidx.compose.material3.Button(onClick = { sent = draft.value },
                                    modifier.testTag("compact-thread-send")) { Text("Enviar") }
                            }
                        )
                    }
                }
            }
        }
        val field = compose.onNodeWithTag("compact-thread-field").assertIsDisplayed()
        val send = compose.onNodeWithTag("compact-thread-send").assertIsDisplayed()
        assertTrue(field.fetchSemanticsNode().boundsInRoot.bottom <=
            send.fetchSemanticsNode().boundsInRoot.top)
        field.performTextInput("Rascunho fictício")
        send.performClick()
        compose.runOnIdle { assertEquals("Rascunho fictício", sent) }
    }

    @Test fun chatReadingPositionReturnsWithinSessionOnly() {
        val ids = (0..59).map { "Mensagem de teste $it" }
        val mounted = mutableStateOf(true)
        val reading = mutableStateOf(AtrioChatReadingMemory())
        val room = "conversa-ficticia"
        compose.setContent {
            if (mounted.value) {
                val viewport = rememberAtrioChatReadingState(reading.value, room, ids, false)
                LazyColumn(Modifier.fillMaxSize().testTag("chat-viewport-qa"), state = viewport) {
                    items(ids, key = { it }) { Text(it, Modifier.fillMaxWidth().height(60.dp)) }
                }
            }
        }
        waitFor("chat-viewport-qa")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(ids.last()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("chat-viewport-qa").performScrollToIndex(12)
        compose.waitUntil(10_000) { reading.value.anchor(room)?.messageId == ids[12] }
        compose.runOnIdle { mounted.value = false }
        compose.waitForIdle()
        compose.runOnIdle { mounted.value = true }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(ids[12]).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(ids[12]).assertIsDisplayed()
        compose.runOnIdle { reading.value = AtrioChatReadingMemory() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(ids.last()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(ids.last()).assertIsDisplayed()
    }

    @Test fun compactWelcomeCoversAllSeasonsWithoutClippingAtLargeText() {
        val selected = mutableStateOf(LiturgicalCalendarBR.Season.ADVENT)
        compose.setContent {
            val season = selected.value
            val label = when (season) {
                LiturgicalCalendarBR.Season.TRIDUUM -> "Sábado Santo"
                else -> ""
            }
            val day = LiturgicalCalendarBR.Day(season, label, false,
                if (season == LiturgicalCalendarBR.Season.ADVENT) 4 else 0)
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme(colorScheme = liturgicalColors(day, dark = true)) {
                    Box(Modifier.width(320.dp)) { LiturgicalWelcome("Navegação QA", day, "Boa tarde", compact = true) }
                }
            }
        }
        for (season in LiturgicalCalendarBR.Season.values()) {
            compose.runOnIdle { selected.value = season }
            compose.onNodeWithTag("atrio-inicio-welcome-stacked", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithTag("atrio-inicio-art-${season.name}", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(season.title, substring = true).assertIsDisplayed()
            compose.onNodeWithText(
                if (season == LiturgicalCalendarBR.Season.TRIDUUM) "No silêncio, aguardamos a Ressurreição."
                else season.message).assertIsDisplayed()
        }
    }

    @Test fun directRetryAfterLostAckKeepsDraftAndCommitsExactlyOnce() =
        assertDirectRetryAfterLostAck(removeBeforeRetry = false)

    @Test fun directRetryAfterRemovalDoesNotRestoreMessageOrLockComposer() =
        assertDirectRetryAfterLostAck(removeBeforeRetry = true)

    @Test fun chatHistoryKeepsCursorBoundaryAndUpdatesOldRemoval() =
        assertDirectRetryAfterLostAck(removeBeforeRetry = false, history = true)

    private fun assertDirectRetryAfterLostAck(removeBeforeRetry: Boolean, history: Boolean = false) {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val app = FirebaseApp.initializeApp(compose.activity, FirebaseOptions.Builder()
            .setApplicationId("1:1234567890:android:atrioqa")
            .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build(),
            "chat-send-qa-$removeBeforeRetry-$history")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8089)
        fun <T> await(task: com.google.android.gms.tasks.Task<T>): T =
            Tasks.await(task, 25, TimeUnit.SECONDS)
        try {
            patchEmulatorDocument("app_config/conversations", """{
                "enabled":{"booleanValue":true},
                "minorPolicyApproved":{"booleanValue":true},
                "safetyReviewVersion":{"stringValue":"2026-11-safety-v1"},
                "version":{"stringValue":"${AtrioChatPolicy.VERSION}"},
                "deleteEnabled":{"booleanValue":true},
                "deleteWindowMinutes":{"integerValue":"30"}
            }""")
            val nonce = System.currentTimeMillis()
            val email = "send.$nonce@qa.invalid"
            val password = "QaEmulator2026!"
            val uid = requireNotNull(await(auth.createUserWithEmailAndPassword(email, password)).user).uid
            verifyLocalQaEmail(db, uid)
            auth.signOut()
            val verified = requireNotNull(await(auth.signInWithEmailAndPassword(email, password)).user)
            assertEquals(uid, verified.uid)
            assertEquals(true, await(verified.getIdToken(true)).claims["email_verified"])
            val peer = "send-peer-$nonce"
            val reviewedUntil = java.time.Instant.ofEpochMilli(nonce).plusSeconds(3_600)
            for (participant in listOf(uid, peer)) {
                patchEmulatorDocument("users/$participant/chatAgeEligibility/current", """{
                    "status":{"stringValue":"eligible"},
                    "minimumAge":{"integerValue":"18"},
                    "policyVersion":{"stringValue":"2026-11-18plus-qa-v1"},
                    "reviewExpiresAt":{"timestampValue":"$reviewedUntil"}
                }""")
            }
            val chat = AtrioChatPolicy.id(uid, peer)
            val path = "chats/$chat"
            val whenCreated = java.time.Instant.ofEpochMilli(nonce).toString()
            patchEmulatorDocument(path, """{
                "participants":{"arrayValue":{"values":[{"stringValue":"$uid"},{"stringValue":"$peer"}]}},
                "requesterUid":{"stringValue":"$uid"},"recipientUid":{"stringValue":"$peer"},
                "status":{"stringValue":"accepted"},"initialId":{"stringValue":"initial"},
                "lastMessageId":{"stringValue":"initial"},"lastSenderUid":{"stringValue":"$peer"},
                "lastPreview":{"stringValue":"Mensagem anterior"},
                "unreadRequester":{"integerValue":"0"},"unreadRecipient":{"integerValue":"0"},
                "createdAt":{"timestampValue":"$whenCreated"},"updatedAt":{"timestampValue":"$whenCreated"}
            }""")
            patchEmulatorDocument("users/$uid/chatInboxByPeer/$peer/entries/$chat", """{
                "chatId":{"stringValue":"$chat"},"ownerUid":{"stringValue":"$uid"},
                "peerUid":{"stringValue":"$peer"},"status":{"stringValue":"accepted"},
                "lastPreview":{"stringValue":"Mensagem anterior"},"updatedAt":{"timestampValue":"$whenCreated"}
            }""")
            patchEmulatorDocument("$path/messages/initial", """{
                "uid":{"stringValue":"$peer"},"kind":{"stringValue":"text"},
                "text":{"stringValue":"Mensagem anterior"},"createdAt":{"timestampValue":"$whenCreated"}
            }""")
            val serverIndex = await(db.collection("users/$uid/chatInboxByPeer/$peer/entries")
                .limit(20).get(Source.SERVER))
            assertEquals(listOf(chat), serverIndex.documents.map { it.id })
            if (history) {
                exerciseCursorHistory(db, auth, uid, peer, path, nonce)
                return
            }
            val attempts = mutableListOf<AtrioDirectSend.Attempt>()
            val ack = com.google.android.gms.tasks.TaskCompletionSource<Unit>()
            val reading = AtrioChatReadingMemory()
            val account = auth.currentUser
            val senderState = AtrioDirectSend { account != null && auth.currentUser === account }
            val open = mutableStateOf(true)
            compose.setContent {
                AtrioTheme {
                    if (open.value) AtrioConversationsScreen(db, uid, onBack = {}, initialChatId = chat,
                        chatReading = reading, sessionDirectSend = senderState, directTextSubmit = { room, sender, attempt ->
                            attempts.add(attempt)
                            val submitted = submitAtrioDirectText(room, sender, attempt)
                            if (attempts.size == 1) submitted.continueWithTask { result ->
                                if (result.isSuccessful) ack.task else result
                            } else submitted
                        })
                }
            }
            fun waitEnabled(tag: String) = compose.waitUntil(30_000) {
                compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            fun waitStatus(text: String) = compose.waitUntil(30_000) {
                compose.onAllNodes(hasTestTag("atrio-direct-send-status") and hasText(text, substring = true))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            waitEnabled("atrio-chat-composer")
            compose.onNodeWithTag("atrio-thread-name").assertIsDisplayed()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Mensagem anterior").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("atrio-chat-message-list").performScrollToIndex(0)
            compose.onNodeWithTag("atrio-thread-day").assertIsDisplayed()
            val text = "Mensagem fictícia com confirmação perdida."
            val composer = compose.onNodeWithTag("atrio-chat-composer")
            val sendButton = compose.onNodeWithTag("atrio-chat-send")
            if (!removeBeforeRetry) {
                val ime = android.view.WindowInsets.Type.ime()
                clearPixelLauncherAnr(InstrumentationRegistry.getInstrumentation().uiAutomation)
                composer.performClick()
                compose.runOnUiThread { compose.activity.window.decorView.windowInsetsController?.show(ime) }
                compose.waitUntil(12_000) {
                    compose.activity.window.decorView.rootWindowInsets?.isVisible(ime) == true
                }
                val keyboardTop = compose.runOnIdle {
                    val window = compose.activity.window
                    compose.activity.windowManager.currentWindowMetrics.bounds.height() -
                        window.decorView.rootWindowInsets.getInsets(ime).bottom
                }
                assertTrue("Campo e botão acima do teclado",
                    composer.fetchSemanticsNode().boundsInWindow.bottom <= keyboardTop + 1 &&
                    sendButton.fetchSemanticsNode().boundsInWindow.bottom <= keyboardTop + 1)
            }
            composer.performTextInput(text)
            sendButton.performClick()
            if (!removeBeforeRetry) compose.runOnUiThread {
                compose.activity.window.decorView.windowInsetsController?.hide(android.view.WindowInsets.Type.ime())
            }
            waitStatus("Aguardando confirmação")
            compose.onNodeWithTag("atrio-chat-send").assertIsNotEnabled()
            val room = db.document(path)
            val expires = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
            var written = await(room.get(Source.SERVER))
            while (written.getString("lastMessageId") == "initial" && System.nanoTime() < expires) {
                Thread.sleep(150)
                written = await(room.get(Source.SERVER))
            }
            val id = requireNotNull(written.getString("lastMessageId"))
            assertNotEquals("initial", id)
            assertEquals(text, written.getString("lastPreview"))
            val message = room.collection("messages").document(id)
            if (removeBeforeRetry) {
                val removedText = "[Mensagem removida]"
                // Use o cliente fictício autenticado e as Rules reais da suíte, não a API de fixture.
                await(db.batch()
                    .update(message, mapOf("text" to removedText, "deletedForAll" to true,
                        "deletedAt" to FieldValue.serverTimestamp(), "editedText" to FieldValue.delete(),
                        "reactions" to FieldValue.delete()))
                    .update(room, "lastPreview", removedText)
                    .commit())
                assertEquals(true, await(message.get(Source.SERVER)).getBoolean("deletedForAll"))
            }
            ack.setException(FirebaseFirestoreException("Confirmação perdida na fixture",
                FirebaseFirestoreException.Code.UNAVAILABLE))
            waitStatus("Envio não confirmado")
            compose.runOnIdle { open.value = false }
            compose.waitForIdle()
            compose.runOnIdle { open.value = true }
            waitStatus("Envio não confirmado")
            compose.onNodeWithTag("atrio-chat-composer").assertTextContains(text, substring = true)
            compose.onNodeWithTag("atrio-chat-send").assertTextContains("Tentar novamente")
            compose.onNodeWithTag("atrio-chat-send").performClick()
            waitStatus("Mensagem enviada")
            compose.runOnIdle { assertEquals(listOf(id, id), attempts.map { it.id }) }
            waitEnabled("atrio-chat-composer")
            assertEquals(setOf("initial", id), await(room.collection("messages").get(Source.SERVER))
                .documents.map { it.id }.toSet())
            val persisted = await(message.get(Source.SERVER))
            assertEquals(if (removeBeforeRetry) "[Mensagem removida]" else text,
                persisted.getString("text"))
            if (removeBeforeRetry) assertEquals(true, persisted.getBoolean("deletedForAll"))
            val finalRoom = await(room.get(Source.SERVER))
            assertEquals(if (removeBeforeRetry) "[Mensagem removida]" else text,
                finalRoom.getString("lastPreview"))
            assertEquals(1L, finalRoom.getLong("unreadRecipient"))
            if (!removeBeforeRetry) {
                compose.onNodeWithTag("atrio-thread-back").performClick()
                val roomTag = "atrio-chat-$chat"
                waitFor(roomTag)
                compose.onNodeWithTag("atrio-chats-search").assertIsDisplayed()
                compose.onNodeWithTag("atrio-inbox-archived-filter").performClick().assertIsSelected()
                compose.onNodeWithText("Nenhuma conversa arquivada confirmada para este contato.").assertIsDisplayed()
                compose.onNodeWithTag(roomTag).assertDoesNotExist()
                compose.onNodeWithTag("atrio-inbox-messages-filter").performClick().assertIsSelected()
                compose.onNodeWithTag(roomTag).assertIsDisplayed()
                await(db.disableNetwork())
                try {
                    compose.waitUntil(25_000) {
                        compose.onAllNodesWithText("Não foi possível confirmar suas conversas no servidor.",
                            substring = true).fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithTag(roomTag).assertDoesNotExist()
                    compose.onNodeWithTag("atrio-chats-search").assertDoesNotExist()
                    compose.onNodeWithText("Nenhuma conversa confirmada para este contato.").assertDoesNotExist()
                } finally {
                    await(db.enableNetwork())
                }
                // A primeira confirmação válida pode chegar antes de o botão ser acionado.
                val retry = compose.onAllNodesWithText("Tentar novamente")
                if (retry.fetchSemanticsNodes().size == 1) {
                    runCatching { retry[0].performClick() }.getOrElse {
                        if (compose.onAllNodesWithTag(roomTag).fetchSemanticsNodes().isEmpty()) throw it
                    }
                }
                waitFor(roomTag)
                compose.onNodeWithTag("atrio-chats-search").assertIsDisplayed()
            }
        } finally {
            auth.signOut()
        }
    }

    private fun exerciseCursorHistory(
        db: FirebaseFirestore, auth: FirebaseAuth, uid: String, peer: String, path: String, nonce: Long,
    ) {
        // This fixture uses the same approved loopback-only Auth/Firestore as the other tests.
        fun id(number: Int) = "history-" + number.toString().padStart(3, '0')
        fun seed(number: Int) {
            val timestamp = java.time.Instant.ofEpochMilli(nonce).plusSeconds(1 + number.toLong() / 2)
            val reply = if (number == 60) ""","replyToId":{"stringValue":"${id(41)}"}""" else ""
            patchEmulatorDocument("$path/messages/${id(number)}", """{
                "uid":{"stringValue":"${if (number == 41) uid else peer}"},
                "kind":{"stringValue":"text"},"text":{"stringValue":"Histórico $number"},
                "createdAt":{"timestampValue":"$timestamp"}$reply
            }""")
        }
        for (n in 1..81) seed(n)
        val selected = auth.currentUser
        var reads = 0
        var holdAt = 2
        var held = com.google.android.gms.tasks.TaskCompletionSource<com.google.firebase.firestore.QuerySnapshot>()
        val response = java.util.concurrent.atomic.AtomicReference<com.google.firebase.firestore.QuerySnapshot>()
        val room = db.document(path)
        fun newHistory(anchor: String? = null) = AtrioChatHistory(room.collection("messages"), 1,
            restoreAnchorId = anchor,
            canRead = { selected != null && auth.currentUser === selected },
            onDepth = {}, onDenied = { error("Leitura isolada rejeitada.") },
            readPage = { query ->
                reads++
                val capture = reads == holdAt
                val latch = held
                query.get(Source.SERVER).continueWithTask { task ->
                    if (capture && task.isSuccessful) {
                        response.set(task.result)
                        latch.task
                    } else task
                }
            })
        val feed = newHistory()
        val displayed = mutableStateOf(feed)
        val memory = AtrioChatReadingMemory()
        compose.setContent {
            val current = displayed.value
            val rows = if (current.restoring) emptyList() else current.documents
            val state = rememberAtrioChatReadingState(memory, path, rows.map { it.id }, false)
            LazyColumn(Modifier.fillMaxSize().testTag("chat-cursor-viewport"), state = state) {
                items(rows, key = { it.id }) { row ->
                    Text(atrioChatServerText(row).orEmpty(), Modifier.height(65.dp),
                        style = MaterialTheme.typography.bodyLarge)
                    row.getString("replyToId")?.let { replyId ->
                        Text("Resposta a: " + rows.firstOrNull { it.id == replyId }
                            ?.let(::atrioChatServerText).orEmpty())
                    }
                }
            }
        }
        fun checkRows(first: Int, last: Int) {
            compose.runOnIdle {
                val ids = feed.documents.map { it.id }
                val expected = (first..last).map(::id)
                assertEquals(if (first == 1) listOf("initial") + expected else expected, ids)
            }
        }
        try {
            compose.runOnIdle { feed.start() }
            compose.waitUntil(30_000) { feed.documents.lastOrNull()?.id == id(81) }
            checkRows(42, 81)
            for (n in 82..121) seed(n)
            compose.waitUntil(25_000) { feed.documents.lastOrNull()?.id == id(121) }
            checkRows(82, 121) // A janela não aumenta antes de solicitar histórico.
            val list = compose.onNodeWithTag("chat-cursor-viewport")
            list.performScrollToIndex(10)
            compose.waitUntil(15_000) { memory.anchor(path)?.messageId == id(92) }
            compose.runOnIdle { feed.loadOlderOrRetry() }
            compose.waitUntil(25_000) { response.get() != null }
            seed(122)
            compose.waitUntil(25_000) { feed.documents.lastOrNull()?.id == id(122) }
            held.setResult(requireNotNull(response.getAndSet(null)))
            compose.waitUntil(25_000) { feed.documents.firstOrNull()?.id == id(42) }
            checkRows(42, 122)
            compose.onNodeWithText("Histórico 92").assertIsDisplayed()
            compose.runOnIdle { feed.loadOlderOrRetry() }
            compose.waitUntil(20_000) { feed.documents.firstOrNull()?.id == id(2) }
            checkRows(2, 122)
            compose.runOnIdle { feed.loadOlderOrRetry() }
            compose.waitUntil(20_000) { !feed.hasOlder && !feed.loading }
            checkRows(1, 122)

            list.performScrollToIndex(41)
            compose.onNodeWithText("Histórico 41").assertIsDisplayed()
            list.performScrollToIndex(60)
            compose.onNodeWithText("Resposta a: Histórico 41").assertIsDisplayed()
            // The authenticated owner commits the same batch as "Remover para todos".
            val target = room.collection("messages").document(id(41))
            Tasks.await(target.update(mapOf("text" to "[Mensagem removida]",
                "deletedForAll" to true, "deletedAt" to FieldValue.serverTimestamp())), 25, TimeUnit.SECONDS)
            compose.waitUntil(25_000) {
                compose.onAllNodesWithText("Resposta a: [Mensagem removida]").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Resposta a: Histórico 41").assertDoesNotExist()
            list.performScrollToIndex(41)
            compose.onNodeWithText("[Mensagem removida]").assertIsDisplayed()
            compose.onNodeWithText("Histórico 41").assertDoesNotExist()
            // A failed older page during reentry must not replace the saved anchor.
            val savedAnchor = compose.runOnIdle {
                memory.setAnchor(path, AtrioChatAnchor(id(41), 0))
                requireNotNull(memory.anchor(path))
            }
            // Reentry remembers a single page, but the saved ID is now beyond the first 80 rows.
            val restorer = newHistory(savedAnchor.messageId)
            compose.runOnIdle {
                feed.stop()
                displayed.value = restorer
                holdAt = reads + 2
                held = com.google.android.gms.tasks.TaskCompletionSource()
                restorer.start()
            }
            compose.waitUntil(25_000) { response.get() != null }
            response.set(null)
            held.setException(FirebaseFirestoreException("Falha transitória da fixture",
                FirebaseFirestoreException.Code.UNAVAILABLE))
            compose.waitUntil(25_000) { restorer.error && !restorer.loading }
            compose.runOnIdle {
                assertEquals(true, restorer.restoring)
                assertEquals(savedAnchor, memory.anchor(path))
                holdAt = -1
                restorer.loadOlderOrRetry()
            }
            compose.waitUntil(25_000) { !restorer.restoring && restorer.documents.any { it.id == id(41) } }
            compose.onNodeWithText("[Mensagem removida]").assertIsDisplayed()
            compose.runOnIdle {
                holdAt = reads + 1
                held = com.google.android.gms.tasks.TaskCompletionSource()
                restorer.loadOlderOrRetry()
            }
            compose.waitUntil(25_000) { response.get() != null }
            // A result from the old account/closed screen may not repopulate it.
            compose.runOnIdle { restorer.stop(); auth.signOut() }
            held.setResult(requireNotNull(response.getAndSet(null)))
            compose.waitForIdle()
            assertEquals(emptyList<String>(), restorer.documents.map { it.id })
        } finally { compose.runOnIdle { displayed.value.stop() } }
    }

    @Test fun shopCanRetryWithButtonAndRefreshWithTheSameGestureAsFeed() {
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val variant = QaShopVariant("v1", "V1", "Madeira", 2990, QaShopAvailability.IN_STOCK)
        val product = QaShopProduct("refresh", "tercos", "Terços", "Terço de teste",
            "Catálogo isolado", listOf(variant))
        compose.setContent {
            AtrioTheme {
                QaShopScreen(loadCatalog = {
                    when (calls.incrementAndGet()) {
                        1 -> throw java.io.IOException("Falha sintética")
                        2 -> listOf(product)
                        else -> listOf(product.copy(name = "Terço atualizado"))
                    }
                }, onClose = {})
            }
        }
        compose.onNodeWithText("Tentar novamente").assertIsDisplayed().performClick()
        waitFor("atrio-qa-shop-search")
        compose.onNodeWithText("Terço de teste").assertIsDisplayed()
        compose.onNodeWithTag("atrio-qa-shop-catalog").performTouchInput {
            swipeDown(startY = centerY, endY = bottom - 8f)
        }
        compose.waitUntil(5_000) { calls.get() == 3 }
        compose.onNodeWithText("Terço atualizado").assertIsDisplayed()
    }

    @Test fun sharedHeaderAndRetryKeepActionsReachableAtTwoHundredPercent() {
        val actions = mutableListOf<String>()
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                AtrioTheme {
                    Column(Modifier.width(300.dp).testTag("shared-ui-contract")) {
                        AtrioTopBar(
                            details = true, detailsTitle = "Notificações",
                            onBack = { actions += "voltar" },
                            onSearch = { actions += "buscar" },
                            onNotification = { actions += "notificações" },
                        )
                        FeedVisualState(FeedVisualStatus.ERROR, onRetry = { actions += "tentar novamente" })
                    }
                }
            }
        }
        val heading = compose.onNodeWithText("Notificações").assertIsDisplayed()
        val search = compose.onNodeWithTag("atrio-top-search").assertIsDisplayed()
        assertTrue(heading.fetchSemanticsNode().boundsInRoot.bottom <=
            search.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithContentDescription("Voltar").performClick()
        search.performClick()
        compose.onNodeWithTag("atrio-top-notifications").performClick()
        compose.onNodeWithText("Tentar novamente").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(listOf("voltar", "buscar", "notificações", "tentar novamente"), actions) }
    }

    @Test fun shopDarkNarrowAtTwoHundredPercentKeepsProductAndCartReadable() {
        val variant = QaShopVariant("madeira", "M", "Madeira natural", 2990,
            QaShopAvailability.IN_STOCK)
        val product = QaShopProduct("dark-compact", "tercos", "Terços",
            "Terço de madeira para oração", "Produto fictício de teste.", listOf(variant))
        val palette = liturgicalColors(LiturgicalCalendarBR.Day(
            LiturgicalCalendarBR.Season.ADVENT, "", false, 4), dark = true)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme(colorScheme = palette) {
                    androidx.compose.material3.Surface {
                        Box(Modifier.width(288.dp)) {
                            QaShopScreen(loadCatalog = { listOf(product) }, onClose = {})
                        }
                    }
                }
            }
        }
        fun reveal(screen: String, tag: String): SemanticsNodeInteraction {
            compose.onNodeWithTag(screen).performScrollToNode(hasTestTag(tag))
            return compose.onNodeWithTag(tag).assertIsDisplayed()
        }
        val catalog = "atrio-qa-shop-catalog"
        val detail = "atrio-qa-shop-product"
        val cart = "atrio-qa-shop-cart"
        waitFor("atrio-qa-shop-search")
        reveal(catalog, "atrio-qa-shop-product-dark-compact")
        val price = "atrio-qa-shop-product-price-dark-compact"
        compose.onNodeWithTag(price, useUnmergedTree = true).assertIsDisplayed()
            .assertTextContains(formatQaShopPrice(2990, "BRL"))
        val priceLayouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(price, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(priceLayouts) }
        assertEquals(palette.onSurface, priceLayouts.single().layoutInput.style.color)
        compose.onNodeWithTag("atrio-qa-shop-photo-fallback", useUnmergedTree = true).assertIsDisplayed()
        reveal(catalog, "atrio-qa-shop-product-dark-compact").performClick()
        reveal(detail, "atrio-qa-shop-detail-title").assertTextContains(product.name)
        reveal(detail, "atrio-qa-shop-checkout").assertIsEnabled().performClick()
        reveal(detail, "qa-shop-open-cart").performClick()
        reveal(cart, "qa-cart-plus-0").assertContentDescriptionEquals("Aumentar quantidade de Madeira natural")
            .performClick()
        reveal(cart, "qa-cart-quantity-0").assertTextContains("Quantidade: 2")
        reveal(cart, "qa-cart-total").assertTextContains(formatQaShopPrice(6870, "BRL"), substring = true)
        reveal(cart, "qa-cart-confirm").assertIsEnabled()
    }

    @Test fun shopCatalogSearchFiltersImagesAndReturnsToSamePosition() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val medal = QaShopProduct("needle", "medalhas", "Medalhas", "Medalha de São Bento",
            "Produto de teste", listOf(
                QaShopVariant("v1", "V1", "Prata", 1990, QaShopAvailability.IN_STOCK),
                QaShopVariant("v2", "V2", "Ouro", 2490, QaShopAvailability.IN_STOCK)
            ), photoKey = "medalha")
        val missing = QaShopProduct("demo-missing", "tercos", "Terços", "Terço sem foto",
            "Produto de teste", listOf(QaShopVariant("v3", "V3", "Madeira", 2990,
                QaShopAvailability.OUT_OF_STOCK)))
        val rows = listOf(medal, missing) + (1..7).map { n ->
            medal.copy(id = "tail-$n", name = "Medalha de São Bento $n")
        }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                AtrioTheme { QaShopScreen(loadCatalog = { rows }, onClose = {}) }
            }
        }
        val catalog = compose.onNodeWithTag("atrio-qa-shop-catalog")
        fun scrollTo(key: String) { catalog.performScrollToKey(key) }
        waitFor("atrio-qa-shop-search")
        scrollTo("catalog-product-demo-missing")
        val catalogWidth = catalog.fetchSemanticsNode().boundsInRoot.width
        val singleCard = compose.onNodeWithTag("atrio-qa-shop-product-demo-missing")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width
        assertTrue("Fonte a 200% usa uma coluna", singleCard >= catalogWidth * 0.8f)
        compose.onNodeWithTag("atrio-qa-shop-photo-fallback", useUnmergedTree = true)
            .assertIsDisplayed()
        scrollTo("shop-catalog-controls")
        val search = compose.onNodeWithTag("atrio-qa-shop-search")
        search.performClick().performTextInput("nao-")
        search.assertIsFocused().assertIsDisplayed()
        search.performTextInput("existe")
        search.assertIsFocused().assertTextContains("nao-existe")
        search.performImeAction()
        waitFor("atrio-qa-shop-no-results")
        compose.onNodeWithText("Limpar filtros").performClick()
        scrollTo("shop-catalog-controls")
        search.performClick().performTextInput("sAo  ")
        search.assertIsFocused()
        search.performTextInput("bEnTo")
        search.performImeAction()
        scrollTo("shop-catalog-controls")
        compose.onNodeWithTag("atrio-qa-shop-filter-medalhas").performClick()
        scrollTo("catalog-product-needle")
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("atrio-qa-shop-photo-loaded", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag("atrio-qa-shop-photo-loaded", useUnmergedTree = true)[0]
            .assertIsDisplayed()
        check(compose.onAllNodesWithText("A partir de", substring = true,
            useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        scrollTo("catalog-product-tail-7")
        val last = compose.onNodeWithTag("atrio-qa-shop-product-tail-7")
        last.assertIsDisplayed().performClick()
        waitFor("atrio-qa-shop-product")
        compose.onNodeWithText("Voltar ao catálogo").performClick()
        // Assert before scrolling the restored screen again.
        last.assertIsDisplayed()
        scrollTo("shop-catalog-controls")
        search.assertTextContains("sAo  bEnTo")
        compose.onNodeWithTag("atrio-qa-shop-filter-medalhas").assertIsSelected()
    }

    @Test fun shopDetailSwitchesGalleryQuoteAndAvailabilityForEachVariant() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val standard = QaShopVariant("padrao", "PD", "Madeira", 2990, QaShopAvailability.IN_STOCK)
        val premium = QaShopVariant("outra", "OU", "Especial", 5490, QaShopAvailability.IN_STOCK,
            shippingMinor = 1590, deliveryDays = 8, photoKey = "medalha-dourada")
        val sold = QaShopVariant("esgotada", "ES", "Antiga", 1990, QaShopAvailability.OUT_OF_STOCK)
        val unknown = QaShopVariant("incerta", "IN", "Outra edição", 3190, QaShopAvailability.UNKNOWN)
        val product = QaShopProduct("detail", "tercos", "Terços", "Produto de teste",
            "Descrição do produto de teste.", listOf(standard, premium, sold, unknown),
            photoKey = "terco", detailPhotoKeys = listOf("terco", "terco-detalhe"))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                AtrioTheme { QaShopScreen(loadCatalog = { listOf(product) }, onClose = {}) }
            }
        }
        val catalog = compose.onNodeWithTag("atrio-qa-shop-catalog")
        waitFor("atrio-qa-shop-search")
        catalog.performScrollToKey("catalog-product-detail")
        compose.onNodeWithTag("atrio-qa-shop-product-detail").performClick()
        val detail = compose.onNodeWithTag("atrio-qa-shop-product")
        fun reveal(tag: String): SemanticsNodeInteraction {
            detail.performScrollToNode(hasTestTag(tag))
            return compose.onNodeWithTag(tag)
        }
        reveal("atrio-qa-shop-detail-title").assertTextContains("Produto de teste")
        reveal("atrio-qa-shop-gallery-caption").assertTextContains("Foto ilustrativa 1 de 2")
        reveal("atrio-qa-shop-gallery-prev").assertIsNotEnabled()
        reveal("atrio-qa-shop-gallery-next").performClick()
        reveal("atrio-qa-shop-gallery-caption").assertTextContains("Foto ilustrativa 2 de 2")
        reveal("atrio-qa-shop-gallery-next").assertIsNotEnabled()
        reveal("atrio-qa-shop-gallery-prev").performClick()
        reveal("atrio-qa-shop-gallery-caption").assertTextContains("Foto ilustrativa 1 de 2")

        reveal("atrio-qa-shop-price").assertTextContains(formatQaShopPrice(2990, "BRL"))
        reveal("atrio-qa-shop-delivery").assertTextContains("5 dias úteis", substring = true)
        reveal("atrio-qa-shop-variant-outra").performClick().assertIsSelected()
        reveal("atrio-qa-shop-gallery-caption").assertTextContains("Foto ilustrativa")
        compose.onNodeWithTag("atrio-qa-shop-gallery-next").assertDoesNotExist()
        detail.performScrollToNode(hasTestTag("atrio-qa-shop-gallery-frame"))
        val variantPhoto = hasContentDescription("Produto de teste · Especial") and
            hasTestTag("atrio-qa-shop-photo-loaded")
        compose.waitUntil(15_000) {
            compose.onAllNodes(variantPhoto, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(variantPhoto, useUnmergedTree = true).assertIsDisplayed()
        reveal("atrio-qa-shop-price").assertTextContains(formatQaShopPrice(5490, "BRL"))
        reveal("atrio-qa-shop-shipping").assertTextContains(formatQaShopPrice(1590, "BRL"), substring = true)
        reveal("atrio-qa-shop-delivery").assertTextContains("8 dias úteis", substring = true)
        reveal("atrio-qa-shop-quote-total").assertTextContains(formatQaShopPrice(7080, "BRL"), substring = true)
        reveal("atrio-qa-shop-checkout").assertIsEnabled()
        val offer = hasTestTag("atrio-qa-shop-detail-offer")
        compose.onNode(hasTestTag("atrio-qa-shop-checkout") and hasAnyAncestor(offer),
            useUnmergedTree = true).assertIsDisplayed()

        reveal("atrio-qa-shop-variant-esgotada").performClick().assertIsSelected()
        reveal("atrio-qa-shop-stock").assertTextContains("Esgotado")
        reveal("atrio-qa-shop-no-delivery").assertIsDisplayed()
        reveal("atrio-qa-shop-checkout").assertIsNotEnabled()
        reveal("atrio-qa-shop-variant-incerta").performClick().assertIsSelected()
        reveal("atrio-qa-shop-stock").assertTextContains("Estoque não confirmado")
        reveal("atrio-qa-shop-no-delivery").assertIsDisplayed()
        reveal("atrio-qa-shop-checkout").assertIsNotEnabled()
    }

    @Test fun shopCartRequiresNewConfirmationAndNeverSubstitutesVariant() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val launches = java.util.concurrent.atomic.AtomicInteger()
        val first = QaShopVariant("original", "OR", "Original", 1990, QaShopAvailability.IN_STOCK)
        val backup = QaShopVariant("outra", "OU", "Alternativa", 4290, QaShopAvailability.IN_STOCK)
        val product = QaShopProduct("revision", "medalhas", "Medalhas", "Oferta de teste",
            "Produto para testar atualização de preço e seleção.", listOf(first, backup))
        compose.setContent {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides
                object : androidx.compose.ui.platform.UriHandler {
                    override fun openUri(uri: String) { launches.incrementAndGet() }
                }) {
                AtrioTheme {
                    QaShopScreen(loadCatalog = {
                        val variants = when (calls.incrementAndGet()) {
                            1 -> listOf(first, backup)
                            2 -> listOf(first.copy(unitPriceMinor = 2490), backup)
                            else -> listOf(backup)
                        }
                        listOf(product.copy(variants = variants))
                    }, onClose = {})
                }
            }
        }
        waitFor("atrio-qa-shop-search")
        fun reveal(screen: String, tag: String): SemanticsNodeInteraction {
            compose.onNodeWithTag(screen).performScrollToNode(hasTestTag(tag))
            return compose.onNodeWithTag(tag)
        }
        val catalog = "atrio-qa-shop-catalog"
        val detail = "atrio-qa-shop-product"
        val cart = "atrio-qa-shop-cart"
        reveal(catalog, "atrio-qa-shop-product-revision").performClick()
        reveal(detail, "atrio-qa-shop-checkout").performClick()
        reveal(detail, "qa-shop-open-cart").performClick()
        reveal(cart, "qa-cart-confirm").performClick()
        reveal(cart, "qa-cart-feedback").assertTextContains("A cotação mudou", substring = true)
        reveal(cart, "qa-cart-subtotal").assertTextContains(formatQaShopPrice(2490, "BRL"), substring = true)
        compose.onNodeWithTag("atrio-qa-shop-order").assertDoesNotExist()

        reveal(cart, "qa-cart-confirm").performClick()
        reveal(cart, "qa-cart-confirm").assertIsNotEnabled()
        reveal(cart, "qa-cart-stock-0").assertTextContains("Variante indisponível")
        compose.onNodeWithTag("atrio-qa-shop-order").assertDoesNotExist()
        compose.onNodeWithTag(cart).performScrollToNode(androidx.compose.ui.test.hasText("Voltar à Loja"))
        compose.onNodeWithText("Voltar à Loja").performClick()
        reveal(detail, "atrio-qa-shop-stock").assertTextContains("Nenhuma variante selecionada", substring = true)
        reveal(detail, "atrio-qa-shop-variant-outra").performClick().assertIsSelected()
        reveal(detail, "atrio-qa-shop-checkout").assertIsEnabled()
        assertEquals(0, launches.get())
    }

    @Test fun shopCartSeparatesVariantsAndCalculatesOneShipmentBeforeLocalOrder() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val silver = QaShopVariant("prata", "P", "Prateada", 1990, QaShopAvailability.IN_STOCK,
            availableQuantity = 2)
        val gold = QaShopVariant("ouro", "O", "Dourada", 2490, QaShopAvailability.IN_STOCK,
            shippingMinor = 1190)
        val product = QaShopProduct("cart", "medalhas", "Medalhas", "Medalha de teste",
            "Produto fictício", listOf(silver, gold))
        val calls = java.util.concurrent.atomic.AtomicInteger()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                AtrioTheme { QaShopScreen(loadCatalog = {
                    val newest = if (calls.incrementAndGet() == 1) silver else silver.copy(availableQuantity = 1)
                    listOf(product.copy(variants = listOf(newest, gold)))
                }, onClose = {}) }
            }
        }
        fun reveal(screen: String, tag: String): SemanticsNodeInteraction {
            compose.onNodeWithTag(screen).performScrollToNode(hasTestTag(tag))
            return compose.onNodeWithTag(tag)
        }
        val catalog = "atrio-qa-shop-catalog"
        val detail = "atrio-qa-shop-product"
        val cart = "atrio-qa-shop-cart"
        waitFor(catalog)
        compose.waitUntil(15_000) { calls.get() > 0 }
        compose.waitForIdle()
        reveal(catalog, "atrio-qa-shop-product-cart").performClick()
        reveal(detail, "atrio-qa-shop-checkout").performClick()
        reveal(detail, "atrio-qa-shop-variant-ouro").performClick()
        reveal(detail, "atrio-qa-shop-checkout").performClick()
        reveal(detail, "qa-shop-open-cart").performClick()
        reveal(cart, "qa-cart-plus-0").assertContentDescriptionEquals("Aumentar quantidade de Prateada")
            .performClick()
        reveal(cart, "qa-cart-plus-0").assertIsNotEnabled()
        reveal(cart, "qa-cart-minus-0").assertContentDescriptionEquals("Diminuir quantidade de Prateada")
        reveal(cart, "qa-cart-quantity-0").assertTextContains("Quantidade: 2")
        reveal(cart, "qa-cart-quantity-1").assertTextContains("Quantidade: 1")
        reveal(cart, "qa-cart-subtotal").assertTextContains(formatQaShopPrice(6470, "BRL"), substring = true)
        reveal(cart, "qa-cart-shipping").assertTextContains(formatQaShopPrice(1190, "BRL"), substring = true)
        reveal(cart, "qa-cart-total").assertTextContains(formatQaShopPrice(7660, "BRL"), substring = true)
        val summary = hasTestTag("qa-cart-summary")
        reveal(cart, "qa-cart-confirm").assertIsEnabled()
        compose.onNode(hasTestTag("qa-cart-confirm") and hasAnyAncestor(summary),
            useUnmergedTree = true).assertIsDisplayed().performClick()
        reveal(cart, "qa-cart-stock-0").assertTextContains("Somente 1 un.", substring = true)
        reveal(cart, "qa-cart-confirm").assertIsNotEnabled()
        val unavailableTotal = "O total será exibido quando todos os itens estiverem disponíveis."
        compose.onNodeWithTag(cart).performScrollToNode(hasText(unavailableTotal))
        compose.onNodeWithText(unavailableTotal).assertIsDisplayed()
        reveal(cart, "qa-cart-minus-0").performClick()
        reveal(cart, "qa-cart-remove-1").performClick()
        reveal(cart, "qa-cart-total").assertTextContains(formatQaShopPrice(2880, "BRL"), substring = true)
        reveal(cart, "qa-cart-confirm").performClick()
        waitFor("atrio-qa-shop-order")
        compose.onNodeWithText(formatQaShopPrice(2880, "BRL"), substring = true).assertIsDisplayed()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun shopAt200PercentAllowsActualTalkBackFocusAndActivation() {
        val offer = QaShopVariant("prata", "P", "Prateada", 1990, QaShopAvailability.IN_STOCK)
        val item = QaShopProduct("a11y", "medalhas", "Medalhas", "Medalha de teste",
            "Produto fictício com referência de foto inválida.", listOf(offer),
            photoKey = "referencia-de-foto-qa-invalida")
        compose.setContent {
            val pxPerDp = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(pxPerDp, 2f)) {
                AtrioTheme {
                    Box(Modifier.semantics { testTagsAsResourceId = true }) {
                        QaShopScreen(loadCatalog = { listOf(item) }, onClose = {})
                    }
                }
            }
        }
        waitFor("atrio-qa-shop-search")

        withTalkBackEnabled { automation, talkBackActive ->
            fun focusAndActivate(screen: String, tag: String, label: String) {
                compose.onNodeWithTag(screen).performScrollToNode(hasTestTag(tag))
                fun visible() = automation.rootInActiveWindow
                    ?.takeIf { it.packageName?.toString() == BuildConfig.APPLICATION_ID }?.findVisibleTag(tag)
                compose.waitUntil(15_000) { visible()?.isEnabled == true }
                val node = requireNotNull(visible())
                assertTrue("Nome acessível: $label", node.exposesLabel(label))
                assertTrue(talkBackActive())
                assertTrue(node.isAccessibilityFocused ||
                    node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                compose.waitUntil(15_000) { visible()?.isAccessibilityFocused == true }
                assertTrue(requireNotNull(visible()).performAction(AccessibilityNodeInfo.ACTION_CLICK))
            }
            val catalog = "atrio-qa-shop-catalog"
            val detail = "atrio-qa-shop-product"
            val product = "atrio-qa-shop-product-a11y"
            compose.onNodeWithTag(catalog).performScrollToNode(hasTestTag(product))
            compose.onNodeWithTag("atrio-qa-shop-photo-fallback", useUnmergedTree = true).assertIsDisplayed()
            focusAndActivate(catalog, product, "Medalha de teste")
            focusAndActivate(detail, "atrio-qa-shop-checkout", "Adicionar ao carrinho")
            focusAndActivate(detail, "qa-shop-open-cart", "Ver carrinho")
            focusAndActivate("atrio-qa-shop-cart", "qa-cart-confirm", "Confirmar pedido de teste")
            waitFor("atrio-qa-shop-order")
            compose.onNodeWithText("Pedido simulado").assertIsDisplayed()
            assertTrue(talkBackActive())
            android.util.Log.i("AtrioShopTalkBack", "foco_e_ativacao=ok fonte=200% foto_invalida=ok pedido=simulado")
        }
    }

    private fun withTalkBackEnabled(block: (UiAutomation, () -> Boolean) -> Unit) {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank() &&
            Build.HARDWARE in setOf("ranchu", "goldfish")) { "Somente emulador local de QA" }
        val automation = InstrumentationRegistry.getInstrumentation()
            .getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        clearPixelLauncherAnr(automation)
        fun shell(command: String): String =
            ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
                .bufferedReader().use { it.readText().trim() }
        val manager = compose.activity.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val talkBack = manager.installedAccessibilityServiceList.single {
            it.resolveInfo.serviceInfo.packageName == "com.google.android.marvin.talkback" &&
                it.resolveInfo.serviceInfo.name.endsWith("TalkBackService")
        }
        val service = talkBack.resolveInfo.serviceInfo
        val component = ComponentName(service.packageName, service.name).flattenToShortString()
        val previousServices = shell("settings get secure enabled_accessibility_services")
        val previousEnabled = shell("settings get secure accessibility_enabled")
        val notificationPermission = Manifest.permission.POST_NOTIFICATIONS
        val grant = Build.VERSION.SDK_INT >= 33 &&
            compose.activity.packageManager.checkPermission(notificationPermission, service.packageName) !=
                PackageManager.PERMISSION_GRANTED
        fun restore(name: String, value: String) {
            shell(if (value.isBlank() || value == "null") "settings delete secure $name"
                else "settings put secure $name $value")
        }
        fun talkBackActive() = manager.isTouchExplorationEnabled &&
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN)
                .any { it.id == talkBack.id }
        try {
            if (grant) shell("pm grant ${service.packageName} $notificationPermission")
            val services = (previousServices.takeUnless { it.isBlank() || it == "null" }
                .orEmpty().split(':').filter(String::isNotBlank) + component).distinct().joinToString(":")
            shell("settings put secure enabled_accessibility_services $services")
            shell("settings put secure accessibility_enabled 1")
            compose.waitUntil(15_000) { talkBackActive() }

            block(automation, ::talkBackActive)
        } finally {
            restore("enabled_accessibility_services", previousServices)
            restore("accessibility_enabled", previousEnabled)
            if (grant) shell("pm revoke ${service.packageName} $notificationPermission")
        }
    }

    private fun AccessibilityNodeInfo.findVisibleTag(tag: String): AccessibilityNodeInfo? {
        if (isVisibleToUser && viewIdResourceName == tag) return this
        for (index in 0 until childCount) {
            getChild(index)?.findVisibleTag(tag)?.let { return it }
        }
        return null
    }
    private fun AccessibilityNodeInfo.exposesLabel(label: String): Boolean =
        sequenceOf(text, contentDescription).filterNotNull().any { label in it } ||
            (0 until childCount).any { getChild(it)?.exposesLabel(label) == true }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun feedControlsAndCardExposeOrderedTargetsWithTalkBackAtTwoHundredPercent() {
        val actions = mutableListOf<String>()
        val following = mutableStateOf(false)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                AtrioTheme {
                    Column(
                        Modifier.width(288.dp).semantics { testTagsAsResourceId = true },
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FeedVisualHeader(
                            onPublish = { actions += "Publicar" },
                            onMural = { actions += "Abrir Mural de perguntas" },
                            onSaintOfDay = { actions += "Abrir Santo do Dia" },
                            onDailyLiturgy = { actions += "Abrir Liturgia do Dia" },
                        )
                        FeedVisualFilters(
                            following = following.value,
                            onRecent = { following.value = false },
                            onFollowing = { following.value = true; actions += "Seguindo" },
                        )
                        FeedVisualCard(
                            author = "Alice QA", authorEnabled = true,
                            channelName = "Comunidade de teste", dateLabel = "03/12/2026 às 20:07",
                            title = "Como começar?", body = "Dúvida fictícia.", question = true,
                            onAuthor = { actions += "Alice QA" },
                            onChannel = { actions += "Canal: Comunidade de teste" },
                            onOpen = { actions += "Como começar?" },
                        )
                    }
                }
            }
        }
        withTalkBackEnabled { automation, talkBackActive ->
            val ordered = listOf(
                "atrio-feed-heading" to "Início",
                "atrio-feed-liturgy" to "Abrir Liturgia do Dia",
                "atrio-feed-saint" to "Abrir Santo do Dia",
                "atrio-feed-mural" to "Abrir Mural de perguntas",
                "atrio-home-publish" to "Publicar",
                "atrio-feed-recentes" to "Recentes",
                "atrio-feed-seguindo" to "Seguindo",
                "atrio-feed-author" to "Alice QA",
                "atrio-feed-channel" to "Canal: Comunidade de teste",
                "atrio-feed-open" to "Como começar?",
            )
            val tags = ordered.map { it.first }
            fun root() = automation.rootInActiveWindow
                ?.takeIf { it.packageName?.toString() == BuildConfig.APPLICATION_ID }
            fun observedOrder(): List<String> {
                val result = mutableListOf<String>()
                fun visit(node: AccessibilityNodeInfo) {
                    val tag = node.viewIdResourceName
                    if (node.isVisibleToUser && tag != null && tag in tags) result += tag
                    for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
                }
                root()?.let(::visit)
                return result
            }
            try {
                compose.waitUntil(15_000) { observedOrder().containsAll(tags) }
            } catch (error: ComposeTimeoutException) {
                throw AssertionError("Alvos acessíveis ausentes: ${tags - observedOrder().toSet()}", error)
            }
            assertEquals("Destinos únicos na árvore acessível", tags.size, observedOrder().size)
            // Android may omit the virtual before/after edge in snapshots. Verify the
            // explicit Compose order and the LTR geometry used by the platform fallback;
            // when Android exposes an edge it must not contradict that order.
            fun assertSegmentOrder() {
                val recentTag = "atrio-feed-recentes"
                val followingTag = "atrio-feed-seguindo"
                val native = requireNotNull(root())
                val recent = requireNotNull(native.findVisibleTag(recentTag))
                val followingNode = requireNotNull(native.findVisibleTag(followingTag))
                val group = compose.onNodeWithTag("atrio-feed-source", useUnmergedTree = true)
                group.assert(SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.IsTraversalGroup, true))
                val recentCompose = compose.onNodeWithTag(recentTag, useUnmergedTree = true)
                val followingCompose = compose.onNodeWithTag(followingTag, useUnmergedTree = true)
                recentCompose.assert(SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.TraversalIndex, 0f))
                followingCompose.assert(SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.TraversalIndex, 1f))
                val left = recentCompose.fetchSemanticsNode().boundsInRoot
                val right = followingCompose.fetchSemanticsNode().boundsInRoot
                assertTrue("Fallback Android LTR: Recentes e Seguindo na mesma linha",
                    left.center.x < right.center.x && left.center.y in right.top..right.bottom)
                assertNotEquals("Android não pode inverter a ordem", followingTag,
                    recent.traversalAfter?.viewIdResourceName)
                assertNotEquals("Android não pode inverter a ordem", recentTag,
                    followingNode.traversalBefore?.viewIdResourceName)
            }
            assertSegmentOrder()
            for ((tag, label) in ordered) {
                val node = requireNotNull(root()?.findVisibleTag(tag))
                assertTrue("Nome acessível: $label", node.exposesLabel(label))
                if (tag in setOf("atrio-feed-heading", "atrio-feed-recentes")) continue
                assertTrue(talkBackActive())
                assertTrue(node.isAccessibilityFocused ||
                    node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                compose.waitUntil(15_000) { root()?.findVisibleTag(tag)?.isAccessibilityFocused == true }
                assertTrue(requireNotNull(root()?.findVisibleTag(tag))
                    .performAction(AccessibilityNodeInfo.ACTION_CLICK))
            }
            compose.runOnIdle {
                assertEquals(ordered.filterNot { it.first in setOf("atrio-feed-heading", "atrio-feed-recentes") }
                    .map { it.second }, actions)
            }
            compose.onNodeWithTag("atrio-feed-seguindo").assertIsSelected()
            assertSegmentOrder()
            assertTrue(talkBackActive())
            android.util.Log.i("AtrioFeedTalkBack", "ordem_filtros=ok foco_e_ativacao=ok fonte=200% largura_dp=288")
        }
    }

    @Test fun liturgyShortcutKeepsFeedControlsAndFollowsTheCivilCalendar() {
        val date = mutableStateOf(java.time.LocalDate.of(2026, 12, 6))
        val open = mutableStateOf(false)
        compose.setContent {
            AtrioTheme {
                CompositionLocalProvider(LocalLiturgicalDate provides date.value) {
                    FeedVisualHeader(onPublish = {}, onMural = {}, onSaintOfDay = {},
                        onDailyLiturgy = { open.value = true })
                    if (open.value) DailyLiturgyDialog { open.value = false }
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val book = bounds("atrio-feed-liturgy")
        val halo = bounds("atrio-feed-saint")
        val mural = bounds("atrio-feed-mural")
        val publish = bounds("atrio-home-publish")
        assertTrue(book.right <= halo.left && halo.right <= mural.left)
        assertTrue(book.center.y == halo.center.y && halo.center.y == mural.center.y)
        assertTrue(publish.top > mural.bottom && publish.right == mural.right)
        compose.onNodeWithContentDescription("Abrir Liturgia do Dia").performClick()
        compose.onNodeWithTag("atrio-liturgy-title").assertTextEquals("Domingo II do Advento")
        compose.onNodeWithTag("atrio-liturgy-previous").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("5 de dezembro de 2026")
        compose.onNodeWithTag("atrio-liturgy-next").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("6 de dezembro de 2026")
        compose.onNodeWithTag("atrio-liturgy-today").performScrollTo().performClick()
        for (ash in listOf(java.time.LocalDate.of(2026, 2, 18), java.time.LocalDate.of(2027, 2, 10))) {
            compose.runOnIdle { date.value = ash }
            compose.onNodeWithTag("atrio-liturgy-title").assertTextEquals("Quarta-feira de Cinzas")
            compose.onNodeWithText("Santa Escolástica").assertDoesNotExist()
        }
        compose.runOnIdle { date.value = java.time.LocalDate.of(2028, 2, 28) }
        compose.onNodeWithTag("atrio-liturgy-next").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("29 de fevereiro de 2028")
        compose.onNodeWithTag("atrio-liturgy-thematic").assertExists()
        compose.onNodeWithTag("atrio-liturgy-readings-unavailable").assertExists()
        compose.onNodeWithContentDescription("Voltar para Início").performClick()
        compose.onNodeWithTag("atrio-liturgy-screen").assertDoesNotExist()
        compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed()
    }

    @Test fun dailyShortcutMotionIsClaimedOnlyOncePerCivilDate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "qa-daily-shortcut-motion-${java.util.UUID.randomUUID()}"
        fun prefs() = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val today = java.time.LocalDate.of(2026, 12, 6).toEpochDay()
        try {
            assertTrue(prefs().claimDailyFeedShortcutMotion(today))
            assertTrue("Reabrir o Início no mesmo dia não repete", !prefs().claimDailyFeedShortcutMotion(today))
            assertTrue("O dia seguinte pode animar", prefs().claimDailyFeedShortcutMotion(today + 1))
            assertTrue("Ajustar a data para trás não repete a animação", !prefs().claimDailyFeedShortcutMotion(today))
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun dailyShortcutMotionDoesNotMoveHitTargetsOrAddUnreadIndicators() {
        val progress = mutableStateOf(1f)
        val clicks = mutableListOf<String>()
        compose.setContent {
            AtrioTheme {
                FeedVisualHeader(
                    onPublish = {}, onMural = {},
                    onSaintOfDay = { clicks += "santo" }, onDailyLiturgy = { clicks += "liturgia" },
                    dailyMotionProgress = { progress.value },
                )
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val tags = listOf("atrio-feed-liturgy", "atrio-feed-saint", "atrio-feed-mural", "atrio-home-publish")
        val resting = tags.map(::bounds)
        val shaking = (1..99).map { it / 100f }.maxBy { kotlin.math.abs(muralAlertOffsetDp(it)) }
        assertTrue(kotlin.math.abs(muralAlertOffsetDp(shaking)) > 0f)
        compose.runOnIdle { progress.value = shaking }
        assertEquals(resting, tags.map(::bounds))
        compose.onNodeWithTag("atrio-mural-unread").assertDoesNotExist()
        compose.onNodeWithTag("atrio-feed-liturgy").assertContentDescriptionEquals("Abrir Liturgia do Dia")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)).performClick()
        compose.onNodeWithTag("atrio-feed-saint").assertContentDescriptionEquals("Abrir Santo do Dia")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)).performClick()
        compose.runOnIdle { assertEquals(listOf("liturgia", "santo"), clicks) }
    }

    @Test fun linhaDoTempoPublicaApareceSemAmizadeERecolheAoRestringir() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("atrioCommunityTimeline") == "true")
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val nonce = System.nanoTime().toString()
        val options = FirebaseOptions.Builder().setApplicationId("1:1234567890:android:atrioqa")
            .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build()
        val apps = listOf("author", "viewer").map {
            FirebaseApp.initializeApp(compose.activity.applicationContext, options, "timeline-$it-$nonce")
        }
        fun client(app: FirebaseApp, name: String): Pair<FirebaseFirestore, String> {
            val auth = FirebaseAuth.getInstance(app)
            val db = FirebaseFirestore.getInstance(app)
            auth.useEmulator("127.0.0.1", 9099)
            db.useEmulator("127.0.0.1", 8089)
            val address = "timeline.$name.$nonce@qa.invalid"
            val password = "QaEmulator2026!"
            val user = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(address, password),
                20, TimeUnit.SECONDS).user)
            verifyLocalQaEmail(db, user.uid)
            auth.signOut()
            requireNotNull(Tasks.await(auth.signInWithEmailAndPassword(address, password),
                20, TimeUnit.SECONDS).user)
            return db to user.uid
        }
        val showing = mutableStateOf(true)
        val communityId = "timeline-open-$nonce"
        val privateId = "timeline-friends-$nonce"
        try {
            val (alice, author) = client(apps[0], "author")
            val (bob, viewer) = client(apps[1], "viewer")
            setFeedEnabled()
            patchEmulatorDocument("app_config/community_feed",
                """{"communityTimelineEnabled":{"booleanValue":true}}""", updateField = "communityTimelineEnabled")
            for ((id, audience) in listOf(communityId to true, privateId to false)) {
                val data = mapOf(
                    "authorUid" to author, "destination" to "timeline", "format" to "post",
                    "published" to true, "body" to "Linha do tempo sintética $id",
                    "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                ) + if (audience) mapOf("audience" to "community") else emptyMap()
                Tasks.await(alice.document("feed_posts/$id").set(data), 20, TimeUnit.SECONDS)
            }
            compose.setContent {
                if (showing.value) {
                    val found = observeCommunityFeed(bob, viewer, emptySet(), false, false, 20, 0,
                        false, false, "")
                    Column { for (item in found.posts) Text(item.id, Modifier.testTag("timeline-${item.id}")) }
                }
            }
            compose.waitUntil(35_000) {
                compose.onAllNodesWithTag("timeline-$communityId").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("timeline-$privateId").assertDoesNotExist()
            Tasks.await(alice.document("feed_posts/$communityId")
                .update("audience", com.google.firebase.firestore.FieldValue.delete()), 20, TimeUnit.SECONDS)
            compose.waitUntil(25_000) {
                compose.onAllNodesWithTag("timeline-$communityId").fetchSemanticsNodes().isEmpty()
            }
        } finally {
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
            setFeedEnabled()
            apps.forEach { FirebaseAuth.getInstance(it).signOut() }
        }
    }

    @Test fun lacosDuasSessoesRecebemContagemDoGatilhoLocal() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("atrioLacosTrigger") == "true")
        checkLacosWithTwoClients(spark = false)
    }

    @Test fun lacosSparkDuasSessoesSemCloudFunctions() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("atrioLacosSpark") == "true")
        checkLacosWithTwoClients(spark = true)
    }

    private fun checkLacosWithTwoClients(spark: Boolean) {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val context = compose.activity.applicationContext
        val nonce = System.nanoTime().toString()
        val options = FirebaseOptions.Builder().setApplicationId("1:1234567890:android:atrioqa")
            .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build()
        val aliceApp = FirebaseApp.initializeApp(context, options, "lacos-alice-$nonce")
        val bobApp = FirebaseApp.initializeApp(context, options, "lacos-bob-$nonce")
        fun client(app: FirebaseApp, name: String): Pair<FirebaseFirestore, String> {
            val auth = FirebaseAuth.getInstance(app)
            val db = FirebaseFirestore.getInstance(app)
            auth.useEmulator("127.0.0.1", 9099)
            db.useEmulator("127.0.0.1", 8089)
            val email = "lacos.$name.$nonce@qa.invalid"
            val password = "QaEmulator2026!"
            val account = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(email, password),
                20, TimeUnit.SECONDS).user)
            verifyLocalQaEmail(db, account.uid)
            auth.signOut()
            requireNotNull(Tasks.await(auth.signInWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS).user)
            return db to account.uid
        }
        val show = mutableStateOf(true)
        try {
            val (alice, a) = client(aliceApp, "alice")
            val (bob, b) = client(bobApp, "bob")
            val postId = "lacos-real-$nonce"
            setFeedEnabled()
            patchEmulatorDocument("app_config/community_feed", """{"likeCountsReady":{"booleanValue":true}}""",
                updateField = "likeCountsReady")
            if (spark) patchEmulatorDocument("app_config/community_feed",
                """{"sparkLikeWrites":{"stringValue":"atomic"}}""", updateField = "sparkLikeWrites")
            patchEmulatorDocument("feed_posts/$postId", """{
                "authorUid":{"stringValue":"$b"},
                "destination":{"stringValue":"channel"},"format":{"stringValue":"post"},
                "published":{"booleanValue":true},"body":{"stringValue":"Publicação fictícia"}
            }""")
            compose.setContent {
                FeedEditorialTheme {
                    if (show.value) Column {
                        for ((db, uid) in listOf(alice to a, bob to b)) androidx.compose.runtime.key(uid) {
                            Box(Modifier.testTag(uid)) {
                                val ready = rememberFeedLikeCountsReady(db, uid)
                                val total = rememberFeedLikeCount(db, uid, postId, ready)
                                val actions = rememberFeedPostActions(db, uid, setOf(postId))
                                FeedEditorialActionBar(actions.flags(postId), actions.busy(postId),
                                    { actions.toggle(postId, FeedPostAction.Like) }, null, null, likeCount = total)
                            }
                        }
                    }
                }
            }
            fun node(uid: String) = hasTestTag("atrio-feed-like") and hasAnyAncestor(hasTestTag(uid))
            fun awaitCount(uid: String, count: String) {
                compose.waitUntil(35_000) {
                    compose.onAllNodes(node(uid) and hasContentDescription(count))
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            awaitCount(a, "0 curtidas")
            awaitCount(b, "0 curtidas")
            compose.waitUntil(20_000) {
                runCatching { compose.onNode(node(a)).assertIsEnabled() }.isSuccess
            }
            compose.onNode(node(a)).performClick()
            awaitCount(a, "1 curtida")
            awaitCount(b, "1 curtida")
            compose.runOnIdle { show.value = false }
            compose.waitForIdle()
            compose.runOnIdle { show.value = true }
            awaitCount(a, "1 curtida")
            awaitCount(b, "1 curtida")
            compose.waitUntil(20_000) {
                runCatching { compose.onNode(node(a)).assertIsEnabled() }.isSuccess
            }
            Tasks.await(bob.disableNetwork(), 15, TimeUnit.SECONDS)
            try {
                compose.onNode(node(a)).performClick()
                awaitCount(a, "0 curtidas")
            } finally {
                Tasks.await(bob.enableNetwork(), 15, TimeUnit.SECONDS)
            }
            awaitCount(b, "0 curtidas")
        } finally {
            compose.runOnIdle { show.value = false }
            compose.waitForIdle()
            setFeedEnabled()
            FirebaseAuth.getInstance(aliceApp).signOut()
            FirebaseAuth.getInstance(bobApp).signOut()
            // Aplicativos nomeados preservam o FirebaseApp padrão dos demais testes.
        }
    }

    @Test fun editorialLikeCountAnnouncesConfirmedNumberAndState() {
        val liked = mutableStateOf(false)
        val confirmed = mutableStateOf<Long?>(null)
        compose.setContent {
            FeedEditorialTheme {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, 2f)) {
                    Box(Modifier.width(300.dp)) {
                        FeedEditorialActionBar(FeedPostFlags(liked.value), false,
                            { liked.value = !liked.value }, {}, {}, likeCount = confirmed.value, onShare = {})
                    }
                }
            }
        }
        compose.onNodeWithTag("atrio-feed-share").assertIsDisplayed()
        val heart = compose.onNodeWithTag("atrio-feed-like")
        heart.assertIsDisplayed().assertContentDescriptionEquals("Contagem indisponível")
        compose.runOnIdle { confirmed.value = 0L }
        heart.assertContentDescriptionEquals("0 curtidas").performClick()
        heart.assertContentDescriptionEquals("0 curtidas")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Curtida"))
        compose.runOnIdle { confirmed.value = 1L }
        heart.assertContentDescriptionEquals("1 curtida").performClick()
        compose.runOnIdle { confirmed.value = 0L }
        heart.assertContentDescriptionEquals("0 curtidas")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Não curtida"))
    }

    @Test fun editorialFeedKeepsOneHeaderAndReadableTargetsAtDoubleFontSize() {
        val actions = mutableListOf<String>()
        compose.setContent {
            AtrioTheme {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, 2f)) {
                    Column(Modifier.width(300.dp)) {
                        FeedEditorialTopBar(1, {}, { actions += "notificações" }, { actions += "publicar" })
                        FeedEditorialTheme {
                            FeedVisualHeader(onPublish = {}, onMural = { actions += "mural" },
                                onSaintOfDay = { actions += "santo" }, onDailyLiturgy = { actions += "liturgia" },
                                editorial = true)
                            FeedVisualFilters(false, {}, {}, editorial = true)
                        }
                    }
                }
            }
        }
        val publish = compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed()
        val row = compose.onNodeWithTag("atrio-feed-header").fetchSemanticsNode().boundsInRoot
        assertTrue(publish.fetchSemanticsNode().boundsInRoot.bottom <= row.top)
        compose.onAllNodesWithTag("atrio-home-publish").assertCountEquals(1)
        compose.onNodeWithText("Janelas do Átrio").assertDoesNotExist()
        compose.onNodeWithTag("atrio-feed-recentes").assertIsSelected()
        compose.onNodeWithTag("atrio-feed-liturgy").assertContentDescriptionEquals("Abrir Liturgia do Dia").performClick()
        compose.onNodeWithTag("atrio-feed-saint").assertContentDescriptionEquals("Abrir Santo do Dia").performClick()
        compose.onNodeWithTag("atrio-feed-mural").assertContentDescriptionEquals("Abrir Mural de perguntas").performClick()
        compose.onNodeWithTag("atrio-top-notifications").performClick()
        publish.performClick()
        compose.runOnIdle { assertEquals(listOf("liturgia", "santo", "mural", "notificações", "publicar"), actions) }
    }

    @Test fun dailyShortcutsWithoutPreviewKeepFeedPosition() {
        val date = mutableStateOf(java.time.LocalDate.of(2026, 12, 6))
        val reading = LazyListState(0, 12)
        val dark = mutableStateOf(false)
        val fontScale = mutableStateOf(1f)
        val liturgyParagraph = requireNotNull(DailyHomePreview.liturgyIntro(date.value, "Domingo II do Advento"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val config = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current)
            val night = if (dark.value) android.content.res.Configuration.UI_MODE_NIGHT_YES
                else android.content.res.Configuration.UI_MODE_NIGHT_NO
            config.uiMode = (config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides config) {
                AtrioTheme {
                    val density = LocalDensity.current.density
                    CompositionLocalProvider(LocalLiturgicalDate provides date.value,
                        LocalDensity provides Density(density, fontScale.value)) {
                        var open by rememberSaveable { mutableStateOf(false) }
                        LazyColumn(Modifier.fillMaxSize(), state = reading) {
                            item {
                                FeedVisualHeader(onPublish = {}, onMural = {}, onSaintOfDay = {},
                                    onDailyLiturgy = { open = true },
                                )
                            }
                            items(20) { Text("Publicação de teste $it", Modifier.height(72.dp)) }
                        }
                        // Este cenário verifica o fallback sem lote, mesmo com
                        // o catálogo anual real empacotado para os demais testes.
                        if (open) DailyLiturgyDialog(annualReading = { _, _ -> null }) { open = false }
                    }
                }
            }
        }
        val book = compose.onNodeWithTag("atrio-feed-liturgy")
        val halo = compose.onNodeWithTag("atrio-feed-saint")
        fun assertNoPreviews() {
            compose.onNodeWithTag("atrio-liturgy-preview", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithTag("atrio-saint-preview", useUnmergedTree = true).assertDoesNotExist()
            book.assertContentDescriptionEquals("Abrir Liturgia do Dia")
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
            halo.assertContentDescriptionEquals("Abrir Santo do Dia")
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        }
        assertNoPreviews()
        val headerTop = compose.onNodeWithTag("atrio-feed-header").fetchSemanticsNode().boundsInRoot.top
        assertTrue("O cabeçalho não reserva altura para os balões",
            kotlin.math.abs(headerTop - book.fetchSemanticsNode().boundsInRoot.top) <= 1f)
        val initialPosition = compose.runOnIdle { reading.firstVisibleItemIndex to reading.firstVisibleItemScrollOffset }
        capture("10-inicio-sem-baloes")
        book.performClick()
        compose.onNodeWithTag("atrio-liturgy-introduction").assertTextEquals(liturgyParagraph)
        val panel = compose.onNodeWithTag("atrio-liturgy-screen").fetchSemanticsNode().boundsInWindow
        val windowHeight = compose.activity.window.decorView.height
        assertTrue("O painel é alto, mas deixa parte do feed exposta",
            panel.height > windowHeight * 0.5f && panel.height < windowHeight * 0.94f)
        capture("11-painel-liturgia")
        compose.onNodeWithTag("atrio-liturgy-next").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("7 de dezembro de 2026")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("7 de dezembro de 2026")
        compose.onNodeWithTag("atrio-liturgy-readings-unavailable").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("atrio-liturgy-cnbb").assertExists()
        capture("12-painel-sem-referencias")
        compose.onNodeWithTag("atrio-liturgy-back").performClick()
        assertEquals(initialPosition, compose.runOnIdle { reading.firstVisibleItemIndex to reading.firstVisibleItemScrollOffset })
        book.performClick()
        compose.onNodeWithTag("atrio-liturgy-date").assertTextEquals("6 de dezembro de 2026")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.onNodeWithTag("atrio-liturgy-screen").assertDoesNotExist()
        assertEquals(initialPosition, compose.runOnIdle { reading.firstVisibleItemIndex to reading.firstVisibleItemScrollOffset })
        compose.runOnIdle { date.value = java.time.LocalDate.of(2026, 12, 7) }
        assertNoPreviews()
        book.assertIsDisplayed()
        for ((nightMode, scale) in listOf(false to 2f, true to 1f, true to 2f)) {
            compose.runOnIdle { dark.value = nightMode; fontScale.value = scale }
            assertNoPreviews()
            book.assertIsDisplayed()
            halo.assertIsDisplayed()
            compose.onNodeWithTag("atrio-feed-mural").assertIsDisplayed()
            compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed()
        }
        capture("10b-inicio-escuro-fonte-ampliada")
    }

    @Test fun annualLiturgyAssetRejectsIncompleteYears() {
        val bundle = org.json.JSONObject().put("schema", 2).put("ano", 2026)
        val catalog = mutableMapOf<String, String>()
        val days = org.json.JSONArray()
        bundle.put("dias", days)
        for (index in 1..365) {
            val day = java.time.LocalDate.ofYearDay(2026, index)
            val reading = org.json.JSONObject().put("referencia", "Ref. fictícia")
                .put("recorte", "teste-$index")
            catalog["teste-$index"] = "Texto fictício para o dia $index."
            val form = org.json.JSONObject().put("id", "dia").put("nome", "Missa do dia")
                .put("primeira", reading).put("segunda", org.json.JSONObject.NULL)
            days.put(org.json.JSONObject().put("data", day.toString()).put("celebracao", "Fictícia")
                .put("principal", "dia").put("formularios", org.json.JSONArray().put(form)))
        }
        val parsed = parseAnnualLiturgy(bundle.toString(), 2026, catalog)
        assertEquals(365, parsed.size)
        assertEquals("Texto fictício para o dia 365.", parsed.getValue("2026-12-31").forms.first().first.text)
        days.remove(364)
        assertTrue(runCatching { parseAnnualLiturgy(bundle.toString(), 2026, catalog) }
            .exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun annualLiturgyShowsFullPassagesInTheSamePanelAndSwitchesDates() {
        val date = java.time.LocalDate.of(2026, 12, 6)
        val first = AnnualLiturgyExcerpt("Is 40,1–5.9–11", "Passagem fictícia A. Texto de teste integral.")
        val second = AnnualLiturgyExcerpt("2Pd 3,8–14", "Passagem fictícia B. Texto de teste integral.")
        val weekday = AnnualLiturgyExcerpt("Referência de teste C", "Passagem fictícia em outro dia.")
        compose.setContent {
            AtrioTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalLiturgicalDate provides date,
                    LocalDensity provides Density(density.density, 2f),
                ) {
                    DailyLiturgyDialog(annualReading = { requested, title ->
                        if (title == null) null else AnnualLiturgyDay(
                            title, "dia", listOf(
                                AnnualLiturgyForm("dia", "Missa do dia",
                                    if (requested == date) first else weekday,
                                    if (requested == date) second else null),
                                AnnualLiturgyForm("alternativa", "Missa alternativa", weekday, null),
                            ),
                        )
                    }) { }
                }
            }
        }
        compose.onNodeWithTag("atrio-liturgy-text-first").assertTextEquals(first.text)
        compose.onNodeWithTag("atrio-liturgy-title-first").assertTextEquals("Consolai o meu povo")
        compose.onNodeWithTag("atrio-liturgy-reference-first").assertTextEquals("Isaías 40,1–5.9–11")
        compose.onNodeWithTag("atrio-liturgy-jump-second").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-title-second").assertIsDisplayed()
        compose.onNodeWithTag("atrio-liturgy-text-second").assertTextEquals(second.text)
        compose.onNodeWithTag("atrio-liturgy-jump-first").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-title-first").assertIsDisplayed()
        compose.onNodeWithTag("atrio-liturgy-form-choice").performScrollTo().performClick()
        compose.onNodeWithText("Missa alternativa").performClick()
        compose.onNodeWithTag("atrio-liturgy-text-first").assertTextEquals(weekday.text)
        compose.onNodeWithTag("atrio-liturgy-jump-second").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-title-first").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-edition").assertTextEquals(BPM_LITURGY_EDITION)
        compose.onNodeWithTag("atrio-liturgy-reading-psalm").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-reading-gospel").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-introduction").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-next").performScrollTo().performClick()
        compose.onNodeWithTag("atrio-liturgy-text-first").assertTextEquals(weekday.text)
        compose.onNodeWithTag("atrio-liturgy-reading-second").assertDoesNotExist()
    }

    @Test fun liturgyFullReadingsAndDateLoadInAirplaneMode() {
        val instrument = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val firebase = com.google.firebase.FirebaseApp.getInstance()
        check(BuildConfig.DEBUG && BuildConfig.BUILD_TYPE == "qaGeral" &&
            android.os.Build.HARDWARE in setOf("ranchu", "goldfish") &&
            firebase.options.projectId == "demo-atrio-v11") { "Somente no emulador de QA isolado" }
        val net = instrument.targetContext.getSystemService(android.net.ConnectivityManager::class.java)
            ?: error("ConnectivityManager indisponível")
        fun shell(command: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            instrument.uiAutomation.executeShellCommand(command)
        ).use { it.bufferedReader().readText().trim() }
        val wifi = shell("settings get global wifi_on")
        val mobile = shell("settings get global mobile_data")
        val airplane = shell("settings get global airplane_mode_on")
        check(listOf(wifi, mobile, airplane).all { it in setOf("0", "1") })
        // Durante a troca de Wi-Fi para dados móveis, activeNetwork pode ficar
        // nula por um instante embora a rede celular ainda esteja disponível.
        @Suppress("DEPRECATION") // Verifique também redes que ainda não são a padrão.
        fun isOffline(): Boolean = net.activeNetwork == null && net.allNetworks.none { network ->
            net.getNetworkCapabilities(network)?.run {
                hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                    hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                    hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
            } == true
        }
        try {
            shell("svc data disable")
            shell("svc wifi disable")
            shell("cmd connectivity airplane-mode enable")
            compose.waitUntil(15_000) { isOffline() }
            assertEquals("O modo avião não foi ativado no emulador",
                "1", shell("settings get global airplane_mode_on"))
            compose.setContent {
                AtrioTheme {
                    CompositionLocalProvider(LocalLiturgicalDate provides java.time.LocalDate.of(2026, 12, 6)) {
                        DailyLiturgyDialog {}
                    }
                }
            }
            compose.onNodeWithTag("atrio-liturgy-title").assertTextEquals("Domingo II do Advento")
            waitFor("atrio-liturgy-text-first")
            compose.onNodeWithText("Isaías 40,1–5.9–11").assertExists()
            compose.onNodeWithTag("atrio-liturgy-text-second").assertExists()
            compose.onNodeWithTag("atrio-liturgy-reading-gospel").assertDoesNotExist()
            capture("14-liturgia-ano-primeira-leitura")
            compose.onNodeWithTag("atrio-liturgy-reading-second").performScrollTo().assertIsDisplayed()
            capture("15-liturgia-ano-segunda-leitura")
            assertTrue("A conectividade voltou enquanto a Liturgia era exibida", isOffline())
        } finally {
            shell("cmd connectivity airplane-mode " + if (airplane == "1") "enable" else "disable")
            shell("svc wifi " + if (wifi == "1") "enable" else "disable")
            shell("svc data " + if (mobile == "1") "enable" else "disable")
        }
    }

    @Test fun liturgyReadingsFollowTheSelectedDateWithLargeText() {
        val date = mutableStateOf(java.time.LocalDate.of(2026, 12, 6))
        compose.setContent {
            AtrioTheme {
                val density = LocalDensity.current
                val dark = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current)
                dark.uiMode = (dark.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
                CompositionLocalProvider(LocalLiturgicalDate provides date.value,
                    androidx.compose.ui.platform.LocalConfiguration provides dark,
                    LocalDensity provides Density(density.density, 2f)) {
                    DailyLiturgyDialog {}
                }
            }
        }
        waitFor("atrio-liturgy-text-first")
        compose.onNodeWithTag("atrio-liturgy-jump-second").performScrollTo().assertIsDisplayed()
        capture("16-liturgia-atalho-editorial-escuro")
        compose.onNodeWithTag("atrio-liturgy-text-second").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("atrio-liturgy-reading-psalm").assertDoesNotExist()
        compose.onNodeWithTag("atrio-liturgy-reading-gospel").assertDoesNotExist()
        compose.runOnIdle { date.value = java.time.LocalDate.of(2026, 12, 2) }
        compose.onNodeWithText("Isaías 25,6–10a").assertExists()
        compose.onNodeWithTag("atrio-liturgy-text-first").assertExists()
        compose.onNodeWithTag("atrio-liturgy-reading-second").assertDoesNotExist()
        compose.runOnIdle { date.value = java.time.LocalDate.of(2028, 12, 3) }
        compose.onNodeWithTag("atrio-liturgy-readings-unavailable").assertExists()
        compose.onNodeWithTag("atrio-liturgy-cnbb").assertExists()
        compose.onNodeWithTag("atrio-liturgy-text-first").assertDoesNotExist()
    }

    @Test fun saintShortcutUsesCivilDateAndDoesNotMovePublish() {
        val date = mutableStateOf(java.time.LocalDate.of(2027, 10, 4))
        val open = mutableStateOf(false)
        compose.setContent {
            AtrioTheme {
                CompositionLocalProvider(LocalLiturgicalDate provides date.value) {
                    FeedVisualHeader(onPublish = {}, onMural = {}, onSaintOfDay = { open.value = true })
                    if (open.value) SaintOfDayDialog { open.value = false }
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val shortcut = bounds("atrio-feed-saint")
        val mural = bounds("atrio-feed-mural")
        val publish = bounds("atrio-home-publish")
        assertTrue(shortcut.right <= mural.left && shortcut.center.y == mural.center.y)
        assertTrue(publish.top > mural.bottom && publish.right == mural.right)
        compose.onNodeWithContentDescription("Abrir Santo do Dia").performClick()
        compose.onNodeWithText("São Francisco de Assis, religioso").assertExists()
        waitFor("atrio-saint-art-205-sao-francisco-de-assis")
        compose.onNodeWithTag("atrio-saint-art-205-sao-francisco-de-assis").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Para refletir").assertExists()
        compose.onNodeWithTag("atrio-saint-introduction").performScrollTo().assertIsDisplayed()
            .assertTextEquals("Deixou seus bens para viver o Evangelho na simplicidade. De sua fraternidade nasceu a Ordem dos Frades Menores.")
        capture("13-painel-santo")
        compose.runOnIdle { date.value = java.time.LocalDate.of(2027, 2, 10) }
        compose.onNodeWithText("10 de fevereiro de 2027").assertExists()
        compose.onNodeWithText("Quarta-feira de Cinzas").assertExists()
        compose.onNodeWithText("São Francisco de Assis, religioso").assertDoesNotExist()
        compose.onNodeWithTag("atrio-saint-art-205-sao-francisco-de-assis").assertDoesNotExist()
        waitFor("atrio-saint-devotional")
        compose.onNodeWithTag("atrio-saint-liturgical-title").assertTextEquals("Quarta-feira de Cinzas")
        compose.onNodeWithText("Santa Escolástica").assertExists()

        compose.runOnIdle { date.value = java.time.LocalDate.of(2026, 12, 25) }
        waitFor("atrio-saint-devotional")
        compose.onNodeWithTag("atrio-saint-liturgical-title").assertTextEquals("Natal do Senhor")
        compose.onNodeWithText("Santa Anastásia de Sírmio").assertExists()
        waitFor("atrio-saint-art-167-santa-anastasia-de-sirmio")

        compose.runOnIdle { date.value = java.time.LocalDate.of(2027, 6, 5) }
        waitFor("atrio-saint-art-094-imaculado-coracao-da-bem-aventurada-virgem-maria")
        waitFor("atrio-saint-art-089-sao-bonifacio")
        compose.onNodeWithText("Celebração principal · Dia de semana").assertExists()
        compose.onNodeWithTag("atrio-saint-devotional").assertDoesNotExist()

        compose.runOnIdle { date.value = java.time.LocalDate.of(2027, 7, 29) }
        waitFor("atrio-saint-art-132-santos-marta-maria-e-lazaro")
        compose.onNodeWithTag("atrio-saint-art-135-sao-lazaro").assertDoesNotExist()
        compose.onNodeWithTag("atrio-saint-group").performScrollTo().performClick()
        waitFor("atrio-saint-art-135-sao-lazaro")
        compose.onNodeWithTag("atrio-saint-art-135-sao-lazaro").performScrollTo().assertIsDisplayed()

        compose.runOnIdle { date.value = java.time.LocalDate.of(2028, 2, 29) }
        waitFor("atrio-saint-art-169-santo-augusto-chapdelaine")
        compose.onNodeWithText("Santo Augusto Chapdelaine").assertExists()
        compose.onNodeWithTag("atrio-saint-tempo-liturgico").assertExists()

        compose.runOnIdle { date.value = java.time.LocalDate.of(2028, 3, 1) }
        compose.onNodeWithTag("atrio-saint-celebracao-tematica").assertTextEquals("Quarta-feira de Cinzas")

        compose.runOnIdle { date.value = java.time.LocalDate.of(2028, 10, 4) }
        waitFor("atrio-saint-art-205-sao-francisco-de-assis")
        compose.onNodeWithText("São Francisco de Assis").assertExists()

        compose.onNodeWithTag("atrio-saint-back").performClick()
        compose.onNodeWithTag("atrio-saint-screen").assertDoesNotExist()
        compose.onNodeWithTag("atrio-feed-mural").assertIsDisplayed()
        assertEquals(publish, bounds("atrio-home-publish"))
    }

    @Test fun calendarShowsRecurringHighlightsAfterLastDetailedEdition() {
        compose.setContent {
            AtrioTheme {
                BrazilianLiturgicalCalendarDialog(onClose = {}, today = java.time.LocalDate.of(2028, 2, 29))
            }
        }
        compose.onNodeWithTag("atrio-liturgical-month").assertTextEquals("Fevereiro de 2028")
        val days = compose.onNodeWithTag("atrio-liturgical-days")
        val leapDay = hasTestTag("atrio-liturgical-date-2028-02-29")
        val highlight = hasText("Santo em destaque · Santo Augusto Chapdelaine") and hasAnyAncestor(leapDay)
        // O carregamento do santoral pode aumentar a altura dos cartões e deslocar a
        // última data para fora da lista virtual. Reancore a data até aparecer o conteúdo.
        compose.waitUntil(30_000) {
            days.performScrollToIndex(28)
            compose.onAllNodes(highlight).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(highlight).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Próximo").performClick()
        compose.onNodeWithTag("atrio-liturgical-month").assertTextEquals("Março de 2028")
        compose.onNodeWithText("Quarta-feira de Cinzas").assertExists()
    }

    @Test fun feedControlsStackWithoutOverlapAtTwoHundredPercent() {
        val following = mutableStateOf(false)
        var muralOpened = false
        var published = false
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme {
                    Column(Modifier.width(288.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedVisualHeader(
                            onPublish = { published = true },
                            onMural = { muralOpened = true },
                        )
                        FeedVisualFilters(
                            following = following.value,
                            onRecent = { following.value = false },
                            onFollowing = { following.value = true },
                        )
                    }
                }
            }
        }

        fun bounds(tag: String) =
            compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = bounds("atrio-feed-heading")
        val mural = bounds("atrio-feed-mural")
        val publish = bounds("atrio-home-publish")
        val source = bounds("atrio-feed-source")
        assertTrue("Ícone à direita, no mesmo cabeçalho e separado de Publicar",
            mural.left >= title.right && mural.right == publish.right &&
                mural.center.y in title.top..title.bottom)
        assertTrue("Publicar mantém sua linha sem sobreposição", publish.top > maxOf(title.bottom, mural.bottom))
        assertTrue("Os filtros não encostam no cabeçalho", source.top > publish.bottom)

        compose.onNodeWithContentDescription("Abrir Mural de perguntas", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("atrio-feed-refresh").assertDoesNotExist()
        compose.onNodeWithTag("atrio-feed-perguntas").assertDoesNotExist()
        compose.onNodeWithTag("atrio-feed-mural").performClick()
        compose.runOnIdle { assertTrue(muralOpened && !published) }
        compose.onNodeWithTag("atrio-home-publish").performClick()
        compose.runOnIdle { assertTrue(published) }

        compose.onNodeWithTag("atrio-feed-recentes").assertIsSelected()
        compose.onNodeWithTag("atrio-feed-seguindo").performClick().assertIsSelected()
        compose.onNodeWithTag("atrio-feed-recentes").assertIsNotSelected()
        compose.onNodeWithTag("atrio-feed-recentes").performClick().assertIsSelected()
        compose.onNodeWithTag("atrio-feed-seguindo").assertIsNotSelected()
    }

    @Test fun feedPublishKeepsItsOwnFullWidthRowOnWideScreens() {
        val actions = mutableListOf<String>()
        compose.setContent {
            AtrioTheme {
                Box(Modifier.fillMaxWidth().testTag("atrio-feed-wide-fixture")) {
                    FeedVisualHeader(onPublish = { actions += "Publicar" }, onMural = { actions += "Mural" })
                }
            }
        }
        fun bounds(tag: String) =
            compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val header = bounds("atrio-feed-header")
        val mural = bounds("atrio-feed-mural")
        val publish = bounds("atrio-home-publish")
        assertTrue("Publicar permanece em linha própria", publish.top > mural.bottom)
        assertTrue("Publicar mantém a largura da área de conteúdo",
            publish.left == header.left && publish.right == header.right)
        assertTrue("Mural alinhado à direita sem ocupar a linha de Publicar", mural.right == publish.right)
        compose.onNodeWithTag("atrio-feed-mural").performClick()
        compose.onNodeWithTag("atrio-home-publish").performClick()
        compose.runOnIdle { assertEquals(listOf("Mural", "Publicar"), actions) }
    }

    @Test fun editorialProfileLinkIsGoldOnlyWhenItOpensAProfile() {
        val opensProfile = mutableStateOf(true)
        var opens = 0
        var gold = androidx.compose.ui.graphics.Color.Unspecified
        var plain = androidx.compose.ui.graphics.Color.Unspecified
        compose.setContent {
            FeedEditorialTheme {
                gold = atrioSemanticColors.profileLink
                plain = MaterialTheme.colorScheme.onSurface
                FeedVisualCard(
                    author = "Alice QA", authorEnabled = opensProfile.value,
                    channelName = null, dateLabel = "09/12/2026",
                    title = "Reflexão", body = "", question = false,
                    onAuthor = { opens++ }, onChannel = {}, onOpen = {}, editorial = true,
                )
            }
        }
        fun renderedNameColor(): androidx.compose.ui.graphics.Color {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText("Alice QA", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    assertTrue(it(layouts))
                }
            return layouts.single().layoutInput.style.color
        }
        val author = compose.onNodeWithTag("atrio-feed-author")
        author.assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertEquals("Abrir perfil de Alice QA", author.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        assertEquals(gold, renderedNameColor())
        author.performClick()
        compose.runOnIdle { assertEquals(1, opens); opensProfile.value = false }
        author.assertHasNoClickAction()
        assertEquals(plain, renderedNameColor())
    }

    @Test fun feedCardKeepsReadingOrderAndSeparateTargetsAtTwoHundredPercent() {
        val author = "Maria Aparecida de Nossa Senhora"
        val longChannel = "Comunidade Nossa Senhora da Esperança"
        val channel = mutableStateOf<String?>(longChannel)
        val clicked = mutableListOf<String>()
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                MaterialTheme {
                    Box(Modifier.width(288.dp)) {
                        FeedVisualCard(
                            author = author, authorEnabled = true,
                            channelName = channel.value, dateLabel = "03/12/2026 às 20:07",
                            title = "Como começar?", body = "Uma dúvida sobre o grupo.", question = true,
                            onAuthor = { clicked += "perfil" },
                            onChannel = { clicked += "canal" },
                            onOpen = { clicked += "publicação" },
                        )
                    }
                }
            }
        }
        fun bounds(tag: String) =
            compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        fun assertWrapsWithoutClipping(value: String) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(value, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    assertTrue(it(layouts))
                }
            val layout = layouts.single()
            assertTrue(layout.lineCount > 1 && !layout.hasVisualOverflow)
        }

        assertWrapsWithoutClipping(author)
        assertWrapsWithoutClipping("Canal: $longChannel")
        assertTrue(bounds("atrio-feed-date").top >= bounds("atrio-feed-author").bottom)
        assertTrue(bounds("atrio-feed-channel").top > bounds("atrio-feed-date").bottom)
        assertTrue(bounds("atrio-feed-question").top > bounds("atrio-feed-channel").bottom)
        assertTrue(bounds("atrio-feed-title").top >= bounds("atrio-feed-question").bottom)
        assertTrue(bounds("atrio-feed-body").top >= bounds("atrio-feed-title").bottom)

        compose.onNodeWithTag("atrio-feed-author").performClick()
        compose.onNodeWithTag("atrio-feed-channel").performClick()
        compose.onNodeWithTag("atrio-feed-open").performClick()
        compose.runOnIdle {
            assertEquals(listOf("perfil", "canal", "publicação"), clicked)
            channel.value = ""
        }
        compose.onNodeWithText("Abrir canal").assertIsDisplayed()
        compose.runOnIdle { channel.value = null }
        compose.onNodeWithTag("atrio-feed-channel").assertDoesNotExist()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun channelsDarkAtTwoHundredPercentHasTalkBackAndDoesNotCarryDataAcrossAccounts() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val nonce = System.nanoTime()
        val app = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext<Context>(),
            FirebaseOptions.Builder().setApplicationId("1:1234567890:android:atrioqa")
                .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build(),
            "channels-accessibility-$nonce")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8089)
        check(!db.firestoreSettings.isSslEnabled)
        setFeedEnabled()
        val owner = "channels-a11y-fixture-$nonce"
        val channelTitle = "Canal fictício acessível"
        val viewer = mutableStateOf<String?>(null)
        val palette = liturgicalColors(LiturgicalCalendarBR.Day(
            LiturgicalCalendarBR.Season.ADVENT, "", false, 4), dark = true)
        fun createViewer(label: String): String = requireNotNull(Tasks.await(
            auth.createUserWithEmailAndPassword("channels-$label.$nonce@qa.invalid", "QaEmulator2026!"),
            25, TimeUnit.SECONDS).user).uid
        try {
            val first = createViewer("first")
            patchEmulatorDocument("feed_channels/$owner",
                """{"name":{"stringValue":"$channelTitle"},"description":{"stringValue":"Descrição fictícia"}}""")
            patchEmulatorDocument("feed_following/$first/channels/$owner",
                """{"createdAt":{"timestampValue":"${java.time.Instant.now()}"}}""")
            viewer.value = first
            compose.setContent {
                val scale = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(scale, 2f)) {
                    MaterialTheme(colorScheme = palette) {
                        androidx.compose.material3.Surface {
                            Box(Modifier.width(288.dp).semantics { testTagsAsResourceId = true }) {
                                viewer.value?.let { AtrioChannelsDestination(db, it, "QA fictício", emptySet()) }
                            }
                        }
                    }
                }
            }
            val list = "atrio-channels"
            val card = "atrio-followed-channel-card"
            waitFor(card)
            compose.onNodeWithTag(list).performScrollToNode(hasTestTag(card))
            compose.onNodeWithText(channelTitle).assertIsDisplayed()
            withTalkBackEnabled { automation, talkBackActive ->
                fun focusAndActivate(tag: String, label: String) {
                    compose.onNodeWithTag(list).performScrollToNode(hasTestTag(tag))
                    fun visible() = automation.rootInActiveWindow
                        ?.takeIf { it.packageName?.toString() == BuildConfig.APPLICATION_ID }?.findVisibleTag(tag)
                    compose.waitUntil(15_000) { visible()?.isEnabled == true }
                    val node = requireNotNull(visible())
                    assertTrue(talkBackActive())
                    assertTrue("Nome acessível: $label", node.exposesLabel(label))
                    assertTrue(node.isAccessibilityFocused ||
                        node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                    compose.waitUntil(15_000) { visible()?.isAccessibilityFocused == true }
                    assertTrue(requireNotNull(visible()).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                }
                focusAndActivate(card, channelTitle)
                waitFor("atrio-channel-detail")
                focusAndActivate("atrio-channel-back", "Voltar aos canais")
                waitFor(card)
            }
            capture("08-canais-escuro")
            Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
            compose.waitUntil(20_000) { compose.onAllNodesWithTag(card).fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText(channelTitle).assertDoesNotExist()
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
            waitFor(card)

            compose.runOnIdle { viewer.value = null }
            compose.waitForIdle()
            auth.signOut()
            val second = createViewer("second")
            assertNotEquals(first, second)
            val forbidden = runCatching {
                Tasks.await(db.collection("feed_following").document(first).collection("channels").get(Source.SERVER),
                    15, TimeUnit.SECONDS)
            }.exceptionOrNull()
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                (forbidden?.cause as? FirebaseFirestoreException)?.code)
            compose.runOnIdle { viewer.value = second }
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Você ainda não segue nenhum canal.").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(card).assertDoesNotExist()
            compose.onNodeWithText(channelTitle).assertDoesNotExist()
        } finally {
            compose.runOnIdle { viewer.value = null }
            compose.waitForIdle()
            auth.signOut()
            Tasks.await(db.terminate(), 15, TimeUnit.SECONDS)
        }
    }

    @Test fun channelsStatesStayDistinctAndRetryAtLargeText() {
        val state = mutableStateOf(ChannelsLoadState.Loading)
        var ownOpened = false
        var cardOpened = false
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
                MaterialTheme {
                    LazyColumn(Modifier.width(288.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { ChannelsHeader { ownOpened = true } }
                        item { ChannelsFollowingMessage(state.value) { state.value = ChannelsLoadState.Loading } }
                        if (state.value == ChannelsLoadState.Ready) item {
                            ChannelsFollowingCard("Canal fictício", "Descrição fictícia", null) { cardOpened = true }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("atrio-channels-own").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(ownOpened) }
        compose.onNodeWithText("Carregando canais seguidos…").assertIsDisplayed()
        compose.onAllNodesWithTag("atrio-channel-placeholder").assertCountEquals(2)
        compose.onNodeWithText("Você ainda não segue nenhum canal.").assertDoesNotExist()
        compose.runOnIdle { state.value = ChannelsLoadState.Empty }
        compose.onNodeWithText("Você ainda não segue nenhum canal.").assertIsDisplayed()
        compose.onNodeWithText("Tentar novamente").assertDoesNotExist()
        compose.runOnIdle { state.value = ChannelsLoadState.Error }
        compose.onNodeWithText("Não foi possível carregar os canais seguidos.").assertIsDisplayed()
        compose.onNodeWithText("Tentar novamente").performClick()
        compose.onNodeWithText("Carregando canais seguidos…").assertIsDisplayed()
        compose.runOnIdle { state.value = ChannelsLoadState.Ready }
        compose.onNodeWithText("Canal fictício").assertIsDisplayed()
        compose.onNodeWithText("Descrição fictícia").assertIsDisplayed()
        compose.onNodeWithTag("atrio-channel-cover-fallback", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("atrio-followed-channel-card").performClick()
        compose.runOnIdle { assertTrue(cardOpened) }
    }

    @Test fun channelListDoesNotDropPendingUnfollowButStillHidesRevokedOrBlockedChannels() {
        val owner = "channel-fixture"
        fun visible(state: ChannelsLoadState, pending: Set<String>, blocked: Set<String> = emptySet()) =
            channelsVisibleFollowing(state, emptyList(), pending, blocked, "viewer-fixture")
        assertEquals(listOf(owner), visible(ChannelsLoadState.Ready, setOf(owner)))
        assertTrue(visible(ChannelsLoadState.Ready, setOf(owner), setOf(owner)).isEmpty())
        assertTrue(visible(ChannelsLoadState.Error, setOf(owner)).isEmpty())
        assertTrue(visible(ChannelsLoadState.Loading, setOf(owner)).isEmpty())
        assertTrue(visible(ChannelsLoadState.Ready, emptySet()).isEmpty())
        assertEquals(listOf(owner), channelsVisibleFollowing(ChannelsLoadState.Ready, listOf(owner),
            emptySet(), emptySet(), "viewer-fixture"))
    }

    @Test fun channelFollowKeepsLastConfirmedActionWhilePendingAndAfterFailure() {
        val pending = mutableStateOf(false)
        val failed = mutableStateOf(false)
        val following = mutableStateOf(false)
        var actions = 0
        compose.setContent {
            MaterialTheme {
                ChannelFollowControls(
                    following = following.value,
                    busy = pending.value,
                    unavailable = false,
                    readFailed = false,
                    writeFailed = failed.value,
                    onRetryRead = {},
                    onChange = { actions++; failed.value = false; pending.value = true },
                )
            }
        }
        val button = compose.onNodeWithTag("atrio-channel-follow")
        button.assertTextContains("Seguir canal").assertIsEnabled().performClick()
        button.assertTextContains("Seguir canal").assertIsNotEnabled()
        compose.onNodeWithText("Aguardando confirmação…").assertIsDisplayed()
        compose.runOnIdle { pending.value = false; failed.value = true }
        button.assertTextContains("Seguir canal").assertIsEnabled()
        compose.onNodeWithText("Não foi possível atualizar. Tente novamente.").assertIsDisplayed()
        button.performClick().assertIsNotEnabled()
        compose.runOnIdle { assertEquals(2, actions); pending.value = false; following.value = true }
        button.assertTextContains("Deixar de seguir").assertIsEnabled()
        compose.onNodeWithText("Seguindo", substring = false).assertIsDisplayed()
    }

    @Test fun channelFollowPersistsOnlyConfirmedChangesAndKeepsStateWhenWriteIsRejected() {
        assertEquals("br.com.atriocatolico.qageral", BuildConfig.APPLICATION_ID)
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW && !BuildConfig.ATRIO_QA_GERAL_REMOTE)
        val nonce = System.nanoTime()
        val app = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext<Context>(),
            FirebaseOptions.Builder().setApplicationId("1:1234567890:android:atrioqa")
                .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build(),
            "channels-follow-$nonce")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8089)
        check(!db.firestoreSettings.isSslEnabled)
        setFeedEnabled()
        val owner = "channel-follow-fixture-$nonce"
        val showing = mutableStateOf(true)
        try {
            val viewer = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(
                "channel-follow.$nonce@qa.invalid", "QaEmulator2026!"), 25, TimeUnit.SECONDS).user).uid
            val followedAddress = db.document("feed_following/$viewer/channels/$owner")
            fun confirms(expected: Boolean) {
                val server = Tasks.await(followedAddress.get(Source.SERVER), 20, TimeUnit.SECONDS)
                assertEquals(expected, server.exists())
                assertTrue(!server.metadata.hasPendingWrites())
            }
            compose.setContent { MaterialTheme { if (showing.value) FollowChannel(db, viewer, owner) } }
            waitFor("atrio-channel-follow")
            val control = compose.onNodeWithTag("atrio-channel-follow")
            control.assertTextContains("Seguir canal").performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("Não foi possível atualizar. Tente novamente.")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            control.assertTextContains("Seguir canal").assertIsEnabled()
            confirms(false)
            patchEmulatorDocument("feed_channels/$owner", """{"name":{"stringValue":"Canal de QA fictício"}}""")
            control.performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("Deixar de seguir").fetchSemanticsNodes().isNotEmpty()
            }
            confirms(true)
            control.assertIsEnabled().performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("Seguir canal").fetchSemanticsNodes().isNotEmpty()
            }
            confirms(false)
        } finally {
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
            auth.signOut()
            Tasks.await(db.terminate(), 15, TimeUnit.SECONDS)
            // Auth ainda pode concluir callbacks no processo compartilhado da instrumentação.
            // A instância Firebase nomeada e fictícia dura só até o processo de teste terminar.
        }
    }

    @Test fun depthPreviewKeepsHeadingsAndScrollAtDoubleFontSizeInDarkTheme() {
        val draft = FeedDepthDraft("Uma reflexão mais longa",
            "# Um subtítulo\n" +
                "Primeiro parágrafo sintético para conferir a leitura. ".repeat(24) +
                "\n\nÚltima linha da reflexão.")
        compose.setContent {
            MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    FeedDepthPreview(draft, "Átrio QA") {}
                }
            }
        }
        waitFor("atrio-depth-preview")
        compose.onNodeWithText("Um subtítulo", substring = false).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Última linha da reflexão.", substring = false).performScrollTo().assertIsDisplayed()
    }

    @Test fun dailyLiturgyChaptersAllowFullWidthTargetsAt320DpAndDoubleFont() {
        val excerpt = AnnualLiturgyExcerpt("At 6,8–10; 7,54–59", "Texto sintético de teste")
        val form = AnnualLiturgyForm("p", "Principal", excerpt, excerpt)
        val day = AnnualLiturgyDay("Celebração sintética", "p", listOf(form))
        val selection = mutableStateOf<DailyFeedChapter?>(null)
        compose.setContent {
            MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    val focus = androidx.compose.runtime.remember {
                        DailyFeedChapter.entries.associateWith { androidx.compose.ui.focus.FocusRequester() }
                    }
                    LazyColumn(Modifier.width(320.dp).height(400.dp).testTag("liturgia-compacta")) {
                        item {
                            DailyLiturgyFeedCard(java.time.LocalDate.of(2026, 12, 25), day, form,
                                "Santo de nome longo para testar a quebra", focus::getValue) { selection.value = it }
                        }
                    }
                }
            }
        }
        val list = compose.onNodeWithTag("liturgia-compacta")
        for (kind in DailyFeedChapter.entries) {
            val tag = "atrio-daily-chapter-${kind.key}"
            list.performScrollToNode(hasTestTag(tag))
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(kind.label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    assertTrue(it(layouts))
                }
            assertEquals(Color(0xFFE8C581),
                layouts.single().layoutInput.style.color)
            compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction()
                .assertHeightIsAtLeast(48.dp).performTouchInput { click() }
            compose.runOnIdle { assertEquals(kind, selection.value) }
        }
        capture("12-liturgia-320dp-fonte-dupla")
    }

    @Test fun dailyLiturgyPostShowsFullCatalogOncePerForegroundAndCivilDay() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setApplicationId("1:1234567890:android:atrioqa")
            .setApiKey("local-emulator-daily-liturgy").setProjectId("demo-atrio-v11").build(),
            "daily-liturgy-feed-qa")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8089)
        fun <T> await(task: com.google.android.gms.tasks.Task<T>): T = Tasks.await(task, 25, TimeUnit.SECONDS)
        val date = java.time.LocalDate.of(2026, 12, 6)
        val dateState = mutableStateOf(date)
        val showFeed = mutableStateOf(false)
        val darkDay = mutableStateOf(false)
        val email = "liturgia-feed.${System.currentTimeMillis()}@qa.invalid"
        val password = "QaEmulator2026!"
        try {
            patchEmulatorDocument("app_config/community_feed",
                """{"enabled":{"booleanValue":true},"dailyLiturgyEnabled":{"booleanValue":true}}""")
            val uid = requireNotNull(await(auth.createUserWithEmailAndPassword(email, password)).user).uid
            verifyLocalQaEmail(db, uid)
            auth.signOut()
            assertTrue(requireNotNull(await(auth.signInWithEmailAndPassword(email, password)).user).isEmailVerified)
            val receipt = db.dailyLiturgyReceipt(uid)
            val catalog = context.assets.open("leituras/catalogo.json").bufferedReader().use {
                parseLiturgyCatalog(it.readText())
            }
            val days = context.assets.open("leituras/2026.json").bufferedReader().use {
                parseAnnualLiturgy(it.readText(), 2026, catalog)
            }
            val expected = days.getValue(date.toString()).let { day -> day.forms.single { it.id == day.primary } }
            val weekday = days.getValue(date.plusDays(1).toString()).let { day -> day.forms.single { it.id == day.primary } }
            assertTrue(expected.second != null)
            assertEquals(null, weekday.second)
            compose.setContent {
                AtrioTheme {
                    val density = LocalDensity.current
                    val configuration = android.content.res.Configuration(
                        androidx.compose.ui.platform.LocalConfiguration.current)
                    configuration.uiMode = (configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                        (if (darkDay.value) android.content.res.Configuration.UI_MODE_NIGHT_YES
                        else android.content.res.Configuration.UI_MODE_NIGHT_NO)
                    val session = rememberDailyLiturgyFeedSession(uid)
                    CompositionLocalProvider(LocalLiturgicalDate provides dateState.value,
                        androidx.compose.ui.platform.LocalConfiguration provides configuration,
                        LocalDensity provides Density(density.density, 2f)) {
                        if (showFeed.value) CommunityNewsFeedV2(db, uid, "QA fictício", emptySet(),
                            false, {}, "", {}, { _, _ -> }, dailyReadings = session)
                        else Text("Fora do feed")
                    }
                }
            }
            assertTrue("Não reservar antes de chegar ao feed", !await(receipt.get(Source.SERVER)).exists())
            compose.runOnIdle { showFeed.value = true }
            val feed = compose.onNodeWithTag("atrio-community-feed")
            val post = "atrio-daily-readings-post"
            val open = "atrio-daily-chapter-first"
            val second = "atrio-daily-chapter-second"
            val saint = "atrio-daily-chapter-saint"
            val panel = "atrio-daily-readings-panel"
            val slotOrPost = hasTestTag("atrio-daily-readings-slot") or hasTestTag(post)
            fun scrollToToday() {
                compose.waitUntil(30_000) { runCatching { feed.performScrollToNode(slotOrPost) }.isSuccess }
                waitFor(post)
            }
            scrollToToday()
            assertEquals(date.toEpochDay(), await(receipt.get(Source.SERVER)).getLong("epochDay"))
            val firstTitle = "Consolai o meu povo"
            val firstCardTitle = "atrio-daily-readings-card-title-first"
            fun chapterRow(tag: String): SemanticsNodeInteraction {
                feed.performScrollToNode(hasTestTag(tag))
                return compose.onNodeWithTag(tag).assertIsDisplayed()
            }
            val firstButton = chapterRow(open)
            compose.onNodeWithTag(firstCardTitle, useUnmergedTree = true).assertTextEquals(firstTitle)
            compose.onNodeWithTag("atrio-daily-readings-card-reference-first", useUnmergedTree = true)
                .assertTextEquals("Isaías 40,1–5.9–11")
            assertEquals(null, dailyLiturgyEditorialTitle("Abc 0,1"))
            assertEquals("Atos dos Apóstolos 6,8–10; 7,54–59",
                dailyLiturgyDisplayReference("At 6,8–10; 7,54–59"))
            capture("13-liturgia-tres-capitulos")
            val firstBounds = firstButton.fetchSemanticsNode().boundsInRoot
            firstButton.performTouchInput { click() }
            waitFor(panel)
            val textList = compose.onNodeWithTag("atrio-daily-readings-text-list")
            fun revealReading(key: String) {
                textList.performScrollToNode(hasTestTag("atrio-daily-readings-reading-$key"))
            }
            revealReading("first")
            compose.onNodeWithTag("atrio-daily-readings-title-first").assertTextEquals(firstTitle)
            compose.onNodeWithTag("atrio-daily-readings-text-first").assertTextEquals(expected.first.text)
            compose.onNodeWithTag("atrio-daily-readings-reading-second").assertDoesNotExist()
            compose.onNodeWithTag("atrio-daily-readings-jump-second").assertDoesNotExist()
            textList.performScrollToNode(hasTestTag("atrio-daily-readings-edition"))
            compose.onNodeWithTag("atrio-daily-readings-edition").assertTextEquals(BPM_LITURGY_EDITION)
            compose.onNodeWithTag("atrio-daily-readings-close").performTouchInput { click() }
            compose.onNodeWithTag(panel).assertDoesNotExist()
            assertEquals("Fechar leitura não deve deslocar o cartão", firstBounds,
                firstButton.fetchSemanticsNode().boundsInRoot)

            chapterRow(second).performTouchInput { click() }
            waitFor(panel)
            revealReading("second")
            compose.onNodeWithTag("atrio-daily-readings-text-second")
                .assertTextEquals(requireNotNull(expected.second).text)
            compose.onNodeWithTag("atrio-daily-readings-reading-first").assertDoesNotExist()
            capture("14-liturgia-segunda-leitura")
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitForIdle()
            compose.onNodeWithTag(panel).assertDoesNotExist()

            chapterRow(saint).performTouchInput { click() }
            waitFor("atrio-saint-screen")
            compose.onNodeWithTag("atrio-saint-date").assertIsDisplayed()
            compose.onNodeWithTag("atrio-saint-back").performTouchInput { click() }
            compose.onNodeWithTag("atrio-saint-screen").assertDoesNotExist()
            assertEquals(date.toEpochDay(), await(receipt.get(Source.SERVER)).getLong("epochDay"))

            compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            waitFor("atrio-community-feed")
            compose.onNodeWithTag(post).assertDoesNotExist()
            assertEquals(date.toEpochDay(), await(receipt.get(Source.SERVER)).getLong("epochDay"))

            await(db.disableNetwork())
            try {
                compose.runOnIdle { dateState.value = date.plusDays(1); darkDay.value = true }
                compose.onNodeWithTag(post).assertDoesNotExist()
            } finally { await(db.enableNetwork()) }
            scrollToToday()
            assertEquals(date.plusDays(1).toEpochDay(), await(receipt.get(Source.SERVER)).getLong("epochDay"))
            chapterRow(second).assertHasNoClickAction()
            compose.onNodeWithText("Não há Segunda Leitura nesta celebração").assertIsDisplayed()
            capture("15-liturgia-sem-segunda")
            chapterRow(open).performTouchInput { click() }
            waitFor(panel)
            revealReading("first")
            compose.onNodeWithTag("atrio-daily-readings-text-first").assertTextEquals(weekday.first.text)
            compose.onNodeWithTag("atrio-daily-readings-reading-second").assertDoesNotExist()
            compose.onNodeWithTag("atrio-daily-readings-jump-second").assertDoesNotExist()
            capture("16-liturgia-primeira-leitura")
            compose.onNodeWithTag("atrio-daily-readings-close").performClick()
            compose.runOnIdle { dateState.value = java.time.LocalDate.of(2028, 1, 1) }
            compose.onNodeWithTag(post).assertDoesNotExist()
            assertEquals(date.plusDays(1).toEpochDay(), await(receipt.get(Source.SERVER)).getLong("epochDay"))
        } finally {
            compose.runOnIdle { showFeed.value = false }
            compose.waitForIdle()
            auth.signOut()
            setFeedEnabled()
            // Não invalide o FirebaseApp enquanto o SDK do emulador ainda
            // distribui a troca de Auth para listeners compartilhados da suíte.
        }
    }

    @Test fun fiveTabsAndPublishReturnWithDraftInLocalQa() {
        assertEquals("br.com.atriocatolico.qageral", BuildConfig.APPLICATION_ID)
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_NAVIGATION_PREVIEW &&
            !BuildConfig.ATRIO_QA_GERAL_REMOTE && BuildConfig.PUSH_RELAY_URL.isBlank())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?: requireNotNull(FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                .setApplicationId("1:1234567890:android:atrioqa")
                .setApiKey("local-emulator-test").setProjectId("demo-atrio-v11").build()))
        check(app.options.projectId == "demo-atrio-v11")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        if (db.firestoreSettings.host != "127.0.0.1:8089") {
            check(db.firestoreSettings.host == "firestore.googleapis.com")
            db.useEmulator("127.0.0.1", 8089)
        }
        check(!db.firestoreSettings.isSslEnabled)
        auth.signOut()
        setFeedEnabled()
        // Só o projeto fictício do Firebase Emulator: a aba existe sem a política,
        // mas a caixa de entrada só abre com a configuração aprovada completa.
        patchEmulatorDocument("app_config/conversations", """{
            "enabled":{"booleanValue":true},
            "minorPolicyApproved":{"booleanValue":true},
            "safetyReviewVersion":{"stringValue":"2026-11-safety-v1"},
            "version":{"stringValue":"${AtrioChatPolicy.VERSION}"}
        }""")
        val nonce = System.currentTimeMillis()
        val email = "navigation.$nonce@qa.invalid"
        val password = "QaEmulator2026!"
        val uid = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(email, password),
            25, TimeUnit.SECONDS).user).uid
        // O gate de e-mail precisa ocultar a comunidade de contas não verificadas
        // sem confirmação do servidor. Use uma conta verificada para isolar o teste offline do leitor.
        verifyLocalQaEmail(db, uid)
        auth.signOut()
        val user = requireNotNull(Tasks.await(auth.signInWithEmailAndPassword(email, password),
            25, TimeUnit.SECONDS).user)
        assertEquals(uid, user.uid)
        assertTrue("Conta QA deve continuar elegível offline", user.isEmailVerified)
        val chatPolicy = Tasks.await(db.document("app_config/conversations").get(Source.SERVER),
            15, TimeUnit.SECONDS)
        check(atrioConversationConfigEnabled(chatPolicy)) { "Política fictícia de Conversas não aplicada" }
        Tasks.await(db.collection("profiles").document(user.uid).set(mapOf(
            "displayName" to "Navegação QA", "createdAt" to FieldValue.serverTimestamp())), 25, TimeUnit.SECONDS)
        val postTitle = "Pergunta da navegação QA $nonce"
        val publicAuthor = "navigation-channel-$nonce"
        patchEmulatorDocument("feed_channels/$publicAuthor",
            """{"name":{"stringValue":"Canal fictício de navegação"},"description":{"stringValue":"Avisos e vida comunitária fictícia"}}""")
        patchEmulatorDocument("feed_posts/navigation-post-$nonce", """{
            "authorUid":{"stringValue":"$publicAuthor"},
            "destination":{"stringValue":"channel"},
            "format":{"stringValue":"question"},
            "title":{"stringValue":"$postTitle"},
            "body":{"stringValue":"Publicação fictícia para validar o Feed 2.0"},
            "published":{"booleanValue":true},
            "hasImage":{"booleanValue":false},
            "createdAt":{"timestampValue":"${java.time.Instant.ofEpochMilli(nonce)}"}
        }""")
        val otherTitle = "Publicação sem pergunta $nonce"
        patchEmulatorDocument("feed_following/${user.uid}/channels/$publicAuthor",
            """{"createdAt":{"timestampValue":"${java.time.Instant.ofEpochMilli(nonce)}"}}""")
        patchEmulatorDocument("feed_posts/navigation-other-$nonce", """{
            "authorUid":{"stringValue":"$publicAuthor"},
            "destination":{"stringValue":"channel"},
            "format":{"stringValue":"post"},
            "title":{"stringValue":"$otherTitle"},
            "body":{"stringValue":"Outra publicação fictícia"},
            "published":{"booleanValue":true},
            "hasImage":{"booleanValue":false},
            "createdAt":{"timestampValue":"${java.time.Instant.ofEpochMilli(nonce + 1000)}"}
        }""")
        try {
            compose.setContent { OnlineAtrioApp(compose.activity) }
            waitFor("atrio-navigation-channels")
            select("home")
            waitFor("atrio-community-feed")
            val feed = compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
            val searchButton = compose.onNodeWithTag("atrio-top-search")
            fun showSearch() {
                feed.performScrollToNode(hasTestTag("atrio-feed-search-field"))
                compose.onNodeWithTag("atrio-feed-search-field").assertIsDisplayed()
            }
            searchButton.performClick()
            showSearch()
            select("profile")
            searchButton.assertIsDisplayed().performClick()
            waitFor("atrio-community-feed")
            showSearch()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("atrio-community-feed")
            compose.onNodeWithTag("atrio-feed-search-field").assertDoesNotExist()
            feed.performScrollToNode(hasTestTag("atrio-feed-mural"))
            compose.onNodeWithTag("atrio-feed-mural").assertIsDisplayed()
            val feedHeadingBounds = compose.onNodeWithTag("atrio-feed-header", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val publishBounds = compose.onNodeWithTag("atrio-home-publish", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val muralBounds = compose.onNodeWithTag("atrio-feed-mural", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            assertTrue("Publicar fica no cabeçalho fixo, acima da faixa de atalhos",
                publishBounds.bottom <= feedHeadingBounds.top && feedHeadingBounds.top <= muralBounds.top)
            compose.onAllNodesWithTag("atrio-home-publish").assertCountEquals(1)
            compose.onAllNodesWithTag("atrio-top-notifications").assertCountEquals(1)
            val saint = compose.onNodeWithTag("atrio-feed-saint")
            val saintBounds = saint.fetchSemanticsNode().boundsInRoot
            assertTrue(saintBounds.right <= muralBounds.left)
            saint.performClick()
            waitFor("atrio-saint-screen")
            compose.onNodeWithTag("atrio-saint-date").assertIsDisplayed()
            compose.onNodeWithTag("atrio-saint-back").performClick()
            compose.onNodeWithTag("atrio-saint-screen").assertDoesNotExist()
            assertEquals("Voltar do Santo do Dia preserva a ancoragem do feed",
                saintBounds, saint.fetchSemanticsNode().boundsInRoot)
            compose.onNodeWithTag("atrio-feed-mural").assertIsDisplayed()
            compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed()
            compose.onNodeWithTag("atrio-feed-refresh").assertDoesNotExist()
            feed.performScrollToNode(hasTestTag("atrio-feed-seguindo"))
            compose.onNodeWithTag("atrio-feed-seguindo").performClick().assertIsSelected()
            fun cardWith(title: String) = hasTestTag("atrio-feed-card") and hasAnyDescendant(hasText(title))
            fun waitForCard(title: String) {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
                while (true) {
                    try {
                        feed.performScrollToNode(cardWith(title))
                        compose.onNodeWithText(title).assertIsDisplayed()
                        return
                    } catch (notReady: AssertionError) {
                        if (System.nanoTime() >= deadline) {
                            throw AssertionError("Publicação de teste não apareceu no feed: $title", notReady)
                        }
                        Thread.sleep(100)
                    }
                }
            }
            waitForCard(otherTitle)
            fun action(tag: String) = compose.onNode(hasTestTag(tag) and hasAnyAncestor(cardWith(otherTitle)))
            compose.waitUntil(30_000) {
                runCatching { action("atrio-feed-like").assertIsEnabled() }.isSuccess
            }
            action("atrio-feed-like").performScrollTo().performClick()
            val markers = db.document("feed_post_actions/${user.uid}/items/navigation-other-$nonce")
            fun markerConfirmed(field: String) = runCatching {
                val record = Tasks.await(markers.get(Source.SERVER), 4, TimeUnit.SECONDS)
                record.getBoolean(field) == true && !record.metadata.hasPendingWrites()
            }.getOrDefault(false)
            compose.waitUntil(30_000) { markerConfirmed("liked") }
            compose.waitUntil(30_000) {
                runCatching { action("atrio-feed-save").assertIsEnabled() }.isSuccess
            }
            action("atrio-feed-save").performScrollTo().performClick()
            compose.waitUntil(30_000) { markerConfirmed("saved") }
            feed.performScrollToNode(hasTestTag("atrio-editorial-open-saved"))
            compose.onNodeWithTag("atrio-editorial-open-saved").performClick()
            waitFor("atrio-editorial-saved")
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText(otherTitle).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(otherTitle).performClick()
            waitFor("atrio-feed-conversation-list")
            compose.onNodeWithText("Voltar ao feed").performClick()
            waitFor("atrio-editorial-saved")
            compose.onNodeWithText("Voltar ao feed").performClick()
            waitForCard(otherTitle)
            val shareUri = android.net.Uri.Builder().scheme(compose.activity.packageName).authority("publicacao")
                .appendPath("navigation-other-$nonce").build()
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, shareUri)
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE).setPackage(compose.activity.packageName)
            val resolved = compose.activity.packageManager.resolveActivity(shareIntent, PackageManager.MATCH_DEFAULT_ONLY)
            assertEquals(FeedPublicationLinkActivity::class.java.name, resolved?.activityInfo?.name)
            compose.runOnIdle {
                assertTrue(FeedPostLinks.stage(compose.activity, shareIntent))
                // O destino não fica visível para a janela antiga antes da entrega.
                assertEquals(null, FeedPostLinks.destination.value)
                FeedPostLinks.dispatchToLauncher(compose.activity)
                assertTrue(requireNotNull(FeedPostLinks.destination.value).belongsTo(compose.activity))
                assertTrue(!requireNotNull(FeedPostLinks.destination.value).belongsTo(
                    compose.activity.applicationContext))
            }
            waitFor("atrio-feed-conversation-list")
            compose.onNodeWithText("Voltar ao feed").assertExists()
            compose.waitUntil(30_000) {
                compose.onAllNodes(hasTestTag("atrio-feed-save") and SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription, "Salva")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("atrio-feed-like").assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Curtida"))
            val conversationList = compose.onNodeWithTag("atrio-feed-conversation-list")
            val fixedComposer = compose.onNodeWithTag("atrio-feed-fixed-composer")
            val sendComment = compose.onNodeWithTag("atrio-feed-answer-submit")
            fixedComposer.assertIsDisplayed()
            sendComment.assertIsNotEnabled()
            fun waitForConversationNode(matcher: SemanticsMatcher) {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
                while (true) {
                    try {
                        conversationList.performScrollToNode(matcher)
                        compose.onNode(matcher).assertIsDisplayed()
                        return
                    } catch (notReady: AssertionError) {
                        if (System.nanoTime() >= deadline) throw notReady
                        Thread.sleep(100)
                    }
                }
            }
            waitForConversationNode(hasText("Ainda não há comentários", substring = true))
            patchEmulatorDocument("public_profiles/${user.uid}",
                """{"displayName":{"stringValue":"Navegação QA"}}""")
            val rootId = "root-$nonce"
            val replyId = "reply-$nonce"
            val commentsPath = "feed_posts/navigation-other-$nonce/comments"
            fun seedComment(id: String, parent: String, commentBody: String, delta: Long) {
                patchEmulatorDocument("$commentsPath/$id", """{
                    "authorUid":{"stringValue":"${user.uid}"},
                    "parentId":{"stringValue":"$parent"},
                    "body":{"stringValue":"$commentBody"},
                    "createdAt":{"timestampValue":"${java.time.Instant.ofEpochMilli(nonce + delta)}"}
                }""")
            }
            val nested = "Resposta agrupada da conversa $nonce"
            seedComment(rootId, "", "Comentário principal da conversa $nonce", 2000)
            seedComment(replyId, rootId, nested, 3000)
            val threadTag = "atrio-feed-thread-$rootId"
            val threadButton = compose.onNodeWithTag(threadTag)
            waitForConversationNode(hasTestTag(threadTag))
            compose.onNodeWithText(nested).assertDoesNotExist()
            threadButton.performClick()
            conversationList.performScrollToNode(hasText(nested))
            compose.onNodeWithText(nested).assertIsDisplayed()
            conversationList.performScrollToNode(hasTestTag(threadTag))
            threadButton.performClick()
            compose.onNodeWithText(nested).assertDoesNotExist()
            val replyTag = "atrio-feed-reply-$rootId"
            conversationList.performScrollToNode(hasTestTag(replyTag))
            compose.onNodeWithTag(replyTag).performClick()
            fixedComposer.assertIsDisplayed()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Respondendo a Navegação QA").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Respondendo a Navegação QA").assertIsDisplayed()
            capture("12-conversa-editorial")
            val replyDraft = "Obrigado por compartilhar essa reflexão."
            compose.onNodeWithTag("atrio-feed-answer-body").performTextInput(replyDraft)
            sendComment.assertIsEnabled().performClick()
            compose.waitUntil(30_000) {
                runCatching {
                    Tasks.await(db.collection(commentsPath).get(Source.SERVER), 5, TimeUnit.SECONDS)
                        .documents.any { it.getString("parentId") == rootId && it.getString("body") == replyDraft }
                }.getOrDefault(false)
            }
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Respondendo a Navegação QA").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText("Voltar ao feed").performClick()
            waitForCard(otherTitle)
            action("atrio-feed-share").performScrollTo().assertIsDisplayed()
            fun assertQuestionNotInFeed() {
                val absent = runCatching { feed.performScrollToNode(cardWith(postTitle)) }.exceptionOrNull()
                check(absent is AssertionError) { "Uma pergunta apareceu no feed comum." }
            }
            assertQuestionNotInFeed()
            feed.performScrollToNode(hasTestTag("atrio-feed-recentes"))
            compose.onNodeWithTag("atrio-feed-recentes").performClick().assertIsSelected()
            waitForCard(otherTitle)
            feed.performScrollToIndex(0)
            feed.performTouchInput { swipeDown() }
            waitForCard(otherTitle)
            assertQuestionNotInFeed()
            feed.performScrollToNode(hasTestTag("atrio-feed-mural"))
            val unread = compose.onNodeWithTag("atrio-mural-unread", useUnmergedTree = true)
            compose.waitUntil(30_000) {
                compose.onAllNodes(hasTestTag("atrio-feed-mural") and
                    SemanticsMatcher.expectValue(MuralAlertReadyKey, true)).fetchSemanticsNodes().isNotEmpty()
            }
            unread.assertDoesNotExist()
            val alertQuestionTitle = "Nova pergunta fictícia de outro autor $nonce?"
            patchEmulatorDocument("feed_posts/navigation-mural-alert-$nonce", """{
                "authorUid":{"stringValue":"$publicAuthor"},
                "destination":{"stringValue":"channel"},
                "format":{"stringValue":"question"},
                "title":{"stringValue":"$alertQuestionTitle"},
                "body":{"stringValue":"Pergunta criada para o alerta visual no QA"},
                "published":{"booleanValue":true},
                "hasImage":{"booleanValue":false},
                "createdAt":{"timestampValue":"${java.time.Instant.now()}"}
            }""")
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("atrio-mural-unread", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("atrio-feed-mural").assert(
                SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                    "Nova pergunta no Mural"))
            capture("08-mural-alerta")
            compose.onNodeWithTag("atrio-feed-mural").performClick()
            waitFor("atrio-mural")
            val mural = compose.onNodeWithTag("atrio-mural")
            fun showMuralNode(tag: String) = mural.performScrollToNode(hasTestTag(tag))
            fun waitForText(label: String) = compose.waitUntil(30_000) {
                compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
            }
            waitForText(postTitle)
            compose.onNodeWithText(otherTitle).assertDoesNotExist()
            showMuralNode("atrio-mural-filter-UNANSWERED")
            compose.onNodeWithTag("atrio-mural-filter-UNANSWERED").performClick().assertIsSelected()
            waitForText(postTitle)
            mural.performScrollToNode(hasText(postTitle))
            compose.onNodeWithText(postTitle).performClick()
            waitForText("Escreva uma resposta")
            val answer = "Resposta fictícia do mural $nonce"
            compose.onNodeWithTag("atrio-feed-answer-body").performScrollTo().performTextInput(answer)
            compose.onNodeWithTag("atrio-feed-answer-submit").performScrollTo().performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodes(hasText(answer) and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Voltar ao Mural").performScrollTo().performClick()
            waitFor("atrio-mural")
            showMuralNode("atrio-mural-filter-UNANSWERED")
            compose.onNodeWithTag("atrio-mural-filter-UNANSWERED").assertIsSelected()
            showMuralNode("atrio-mural-filter-ANSWERED")
            compose.onNodeWithTag("atrio-mural-filter-ANSWERED").performClick().assertIsSelected()
            waitForText(postTitle)
            mural.performScrollToNode(hasText(postTitle))
            compose.onNodeWithText(postTitle).assertIsDisplayed()
            showMuralNode("atrio-mural-ask")
            compose.onNodeWithTag("atrio-mural-ask").performClick()
            waitFor("atrio-mural-editor")
            val newQuestion = "Pergunta feita no Mural $nonce?"
            compose.onNodeWithTag("atrio-feed-composer-title").performScrollTo().performTextInput(newQuestion)
            compose.onNodeWithTag("atrio-feed-composer-submit").performScrollTo().performClick()
            waitFor("atrio-mural")
            showMuralNode("atrio-mural-filter-RECENT")
            compose.onNodeWithTag("atrio-mural-filter-RECENT").performClick()
            waitForText(newQuestion)
            val qRef = Tasks.await(db.collection("feed_posts").whereEqualTo("destination", "timeline")
                .whereEqualTo("published", true).whereEqualTo("authorUid", user.uid).get(Source.SERVER),
                15, TimeUnit.SECONDS).documents.single { it.getString("title") == newQuestion }.reference
            fun newQuestionShows(label: String) =
                compose.onAllNodes(hasTestTag("atrio-mural-question") and hasText(newQuestion) and hasText(label))
                    .fetchSemanticsNodes().isNotEmpty()
            compose.waitUntil(30_000) { newQuestionShows("Sem respostas") }
            patchEmulatorDocument("${qRef.path}/comments/live-$nonce", """{
                "authorUid":{"stringValue":"qa-other-$nonce"},
                "parentId":{"stringValue":""},
                "body":{"stringValue":"Resposta externa fictícia"},
                "createdAt":{"timestampValue":"${java.time.Instant.now()}"}
            }""")
            compose.waitUntil(30_000) { newQuestionShows("1 resposta") }
            mural.performScrollToIndex(0)
            capture("07-mural")
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("atrio-community-feed")
            feed.performScrollToNode(hasTestTag("atrio-feed-mural"))
            unread.assertDoesNotExist()

            val discoveryAuthor = "navigation-discovery-channel-$nonce"
            val discoveryPost = "navigation-discovery-post-$nonce"
            val discoveryTitle = "Publicação de canal não seguido $nonce"
            patchEmulatorDocument("feed_channels/$discoveryAuthor",
                """{"name":{"stringValue":"Canal de descoberta fictício"}}""")
            patchEmulatorDocument("feed_posts/$discoveryPost", """{
                "authorUid":{"stringValue":"$discoveryAuthor"},
                "destination":{"stringValue":"channel"},
                "format":{"stringValue":"post"},
                "title":{"stringValue":"$discoveryTitle"},
                "body":{"stringValue":"Publicação pública fictícia para abrir o canal"},
                "published":{"booleanValue":true},
                "hasImage":{"booleanValue":false},
                "createdAt":{"timestampValue":"${java.time.Instant.ofEpochMilli(nonce + 2000)}"}
            }""")
            waitForCard(discoveryTitle)
            compose.onNode(hasTestTag("atrio-feed-channel") and hasAnyAncestor(cardWith(discoveryTitle)),
                useUnmergedTree = true).performClick()
            waitFor("atrio-feed-channel-route")
            waitFor("atrio-channel-follow")
            compose.onNodeWithText("Canal de descoberta fictício").assertIsDisplayed()
            compose.onNodeWithTag("atrio-channel-follow").assertTextContains("Seguir canal")
            // Preserva os campos da publicação e retira apenas a permissão de leitura do conteúdo.
            patchEmulatorDocument("feed_posts/$discoveryPost",
                """{"published":{"booleanValue":false}}""", updateField = "published")
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Canal indisponível por esta publicação.")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("atrio-channel-follow").assertDoesNotExist()
            compose.onNodeWithText("Canal de descoberta fictício").assertDoesNotExist()
            compose.onNodeWithText("Voltar ao feed").performClick()
            waitFor("atrio-community-feed")
            feed.performScrollToIndex(0)
            capture("01-inicio")
            compose.onNodeWithTag("atrio-feed-liturgy").assertIsDisplayed().performClick()
            waitFor("atrio-liturgy-screen")
            compose.onNodeWithTag("atrio-liturgy-title").assertIsDisplayed()
            capture("09-liturgia-do-dia")
            compose.onNodeWithTag("atrio-liturgy-back").performClick()
            waitFor("atrio-community-feed")
            select("chat")
            waitFor("atrio-chats-screen")
            waitFor("atrio-chat-v2-inbox")
            compose.onNodeWithTag("atrio-chat-v2-inbox").assertIsDisplayed()
            compose.onNodeWithTag("atrio-open-groups").assertIsDisplayed()
            compose.onNodeWithTag("atrio-peer-discovery-unavailable").assertIsDisplayed()
            compose.onNodeWithTag("atrio-chats-search").assertDoesNotExist()
            compose.onNodeWithTag("atrio-chat-privacy").assertIsDisplayed()
            select("chat")
            capture("02-chat")
            select("shop")
            waitFor("atrio-qa-shop-catalog")
            waitFor("atrio-qa-shop-product-terco")
            val shopGrid = compose.onNodeWithTag("atrio-qa-shop-catalog").fetchSemanticsNode().boundsInRoot
            fun shopBounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val rosary = shopBounds("atrio-qa-shop-product-terco")
            val medal = shopBounds("atrio-qa-shop-product-medalha")
            assertTrue("Dois produtos lado a lado sem rolar", rosary.right <= medal.left &&
                kotlin.math.abs(rosary.top - medal.top) <= 1.0f)
            shopBounds("atrio-qa-shop-product-name-terco")
            assertTrue("Preço e estoque visíveis antes de rolar",
                shopBounds("atrio-qa-shop-product-price-terco").bottom <= shopGrid.bottom &&
                shopBounds("atrio-qa-shop-product-status-terco").bottom <= shopGrid.bottom &&
                shopBounds("atrio-qa-shop-product-price-medalha").bottom <= shopGrid.bottom)
            compose.waitUntil(15_000) {
                compose.onAllNodes(hasTestTag("atrio-qa-shop-photo-loaded") and
                    hasAnyAncestor(hasTestTag("atrio-qa-shop-product-terco")), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Catálogo simulado").assertIsDisplayed()
            compose.onNodeWithText("Voltar ao Início").assertDoesNotExist()
            compose.onNodeWithTag("qa-shop-open-cart").assertIsDisplayed()
            capture("03-loja")
            select("channels")
            waitFor("atrio-followed-channel-card")
            compose.onNodeWithTag("atrio-channels-own").assertIsDisplayed()
            compose.onNodeWithText("Canal fictício de navegação").assertIsDisplayed()
            compose.onNodeWithText("Avisos e vida comunitária fictícia").assertIsDisplayed()
            compose.onNodeWithTag("atrio-channel-cover-fallback", useUnmergedTree = true).assertIsDisplayed()
            capture("04-canais")
            compose.onNodeWithTag("atrio-followed-channel-card").performClick()
            compose.onNodeWithText("Voltar aos canais").assertIsDisplayed().performClick()
            waitFor("atrio-followed-channel-card")
            compose.onNodeWithTag("atrio-followed-channel-card").performClick()
            waitFor("atrio-channel-follow")
            compose.onNodeWithTag("atrio-channel-follow")
                .assertTextContains("Deixar de seguir").assertIsEnabled()
            compose.onNodeWithText("Publicações do canal").assertIsDisplayed()
            capture("07-canal-detalhe")
            compose.onNodeWithTag("atrio-channel-follow").performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Você ainda não segue nenhum canal.").fetchSemanticsNodes().isNotEmpty()
            }
            val confirmedUnfollow = Tasks.await(
                db.document("feed_following/${user.uid}/channels/$publicAuthor").get(Source.SERVER),
                15, TimeUnit.SECONDS)
            assertTrue(!confirmedUnfollow.exists() && !confirmedUnfollow.metadata.hasPendingWrites())
            // A retirada do acesso deve fechar o destino e a barra voltar ao Início.
            try {
                setFeedEnabled(false)
                compose.waitUntil(30_000) {
                    compose.onAllNodesWithTag("atrio-navigation-channels").fetchSemanticsNodes().isEmpty() &&
                        compose.onAllNodesWithTag("atrio-channels").fetchSemanticsNodes().isEmpty()
                }
                compose.onNodeWithTag("atrio-navigation-home").assertIsSelected()
            } finally {
                setFeedEnabled()
            }
            waitFor("atrio-navigation-channels")
            compose.onNodeWithTag("atrio-navigation-home").assertIsSelected()
            compose.onNodeWithTag("atrio-channels").assertDoesNotExist()
            select("profile")
            capture("05-perfil")
            select("home")
            waitFor("atrio-community-feed")
            fun openEditor() {
                compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed().performClick()
                waitFor("atrio-feed-composer-body")
                compose.onNodeWithTag("atrio-navigation-home").assertIsSelected()
            }
            openEditor()
            val body = "Reflexão fictícia para teste de navegação $nonce"
            compose.onNodeWithTag("atrio-feed-composer-body").performScrollTo().performTextInput(body)
            compose.onNodeWithTag("atrio-feed-composer-close").performScrollTo().performClick()
            waitFor("atrio-community-feed")
            openEditor()
            compose.onNodeWithTag("atrio-feed-composer-body").assertTextContains(body, substring = true)
            capture("06-publicar")
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("atrio-community-feed")
            openEditor()
            compose.onNodeWithTag("atrio-feed-composer-body").assertTextContains(body, substring = true)
            compose.onNodeWithTag("atrio-feed-composer-submit").performScrollTo().performClick()
            waitFor("atrio-community-feed")
            compose.onNodeWithTag("atrio-navigation-home").assertIsSelected()
            val posts = Tasks.await(db.collection("feed_posts").whereEqualTo("destination", "timeline")
                .whereEqualTo("published", true).whereEqualTo("authorUid", user.uid)
                .get(Source.SERVER), 15, TimeUnit.SECONDS)
            assertEquals("A tentativa deve gerar exatamente uma publicação confirmada", 1,
                posts.documents.count { it.getString("body") == body })
            openEditor()
            compose.onNodeWithText(body).assertDoesNotExist()
            compose.onNodeWithTag("atrio-depth-composer-add").assertDoesNotExist()
            setFeedEnabled(depth = true)
            waitFor("atrio-depth-composer-add")
            val shortTitle = "A oração no cotidiano"
            val depthTitle = "Como rezar quando faltam palavras"
            val depthBody = "Comece com um minuto de silêncio e respire sem pressa."
            compose.onNodeWithTag("atrio-feed-composer-title").performScrollTo().performTextInput(shortTitle)
            compose.onNodeWithTag("atrio-feed-composer-body").performScrollTo().performTextInput("A oração pode começar em silêncio.")
            compose.onNodeWithTag("atrio-depth-composer-add").performScrollTo().performClick()
            compose.onNodeWithTag("atrio-depth-title-field").performScrollTo().performTextInput(depthTitle)
            compose.onNodeWithTag("atrio-depth-body-field").performScrollTo().performTextInput(depthBody)
            compose.onNodeWithText("Prévia").performScrollTo().performClick()
            waitFor("atrio-depth-preview")
            compose.onNodeWithTag("atrio-depth-title").assertTextEquals(depthTitle)
            compose.onNodeWithTag("atrio-depth-preview-close").performClick()
            compose.onNodeWithTag("atrio-feed-composer-submit").performScrollTo().performClick()
            waitFor("atrio-community-feed")
            val saved = Tasks.await(db.collection("feed_posts").whereEqualTo("destination", "timeline")
                .whereEqualTo("published", true).whereEqualTo("authorUid", user.uid).get(Source.SERVER),
                15, TimeUnit.SECONDS).documents.filter { it.getString("title") == shortTitle }
            assertEquals("Publicação deve existir no servidor antes de validar o cartão", 1, saved.size)
            val savedPost = saved.single()
            val reference = savedPost.reference
            assertEquals(null, savedPost.get("depthBody"))
            assertEquals(1L, savedPost.getLong("depthMinutes"))
            assertEquals(depthBody, Tasks.await(reference.feedDepthReference().get(Source.SERVER),
                15, TimeUnit.SECONDS).getString("body"))
            feed.performScrollToNode(hasTestTag("atrio-feed-recentes"))
            compose.onNodeWithTag("atrio-feed-recentes").assertIsSelected()
            waitForCard(shortTitle)
            fun inShortPost(tag: String) =
                hasTestTag(tag) and hasAnyAncestor(cardWith(shortTitle))
            val openDepth = inShortPost("atrio-depth-open")
            feed.performScrollToNode(openDepth)
            val button = compose.onNode(openDepth, useUnmergedTree = true)
            compose.onNodeWithText(depthTitle).assertDoesNotExist()
            capture("14-aprofundar-feed")
            // A captura consulta a janela do sistema. Meça depois dela, no
            // quadro imediatamente anterior à abertura, usando um toque real.
            compose.waitForIdle()
            val at = button.fetchSemanticsNode().boundsInRoot
            button.performTouchInput { click() }
            waitFor("atrio-depth-title")
            compose.onNodeWithText(depthBody).assertIsDisplayed()
            capture("15-aprofundar-painel")
            compose.onNodeWithTag("atrio-depth-close").performTouchInput { click() }
            compose.onNodeWithTag("atrio-depth-panel").assertDoesNotExist()
            compose.waitForIdle()
            assertEquals("Fechar Aprofundar não desloca o botão no Feed", at,
                button.fetchSemanticsNode().boundsInRoot)
            button.performClick()
            waitFor("atrio-depth-title")
            Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
            try {
                assertTrue("A leitura direta também deve falhar sem rede",
                    runCatching { Tasks.await(reference.feedDepthReference().get(Source.SERVER),
                        10, TimeUnit.SECONDS) }.isFailure)
                try {
                    waitFor("atrio-depth-retry")
                } catch (error: androidx.compose.ui.test.ComposeTimeoutException) {
                    val panel = compose.onAllNodesWithTag("atrio-depth-panel").fetchSemanticsNodes().size
                    val title = compose.onAllNodesWithTag("atrio-depth-title").fetchSemanticsNodes().size
                    throw AssertionError("Painel sem mostrar tentativa após perda de rede (painel=$panel, título=$title)", error)
                }
                compose.onNodeWithTag("atrio-depth-title").assertDoesNotExist()
            } finally {
                Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
            }
            waitFor("atrio-depth-title")
            compose.onNodeWithTag("atrio-depth-close").performClick()
            val ownerMenu = inShortPost("atrio-depth-owner-menu")
            fun editDepth() {
                feed.performScrollToNode(ownerMenu)
                compose.onNode(ownerMenu, useUnmergedTree = true).performClick()
                compose.onNodeWithText("Editar aprofundamento").performClick()
                waitFor("atrio-depth-title-field")
            }
            editDepth()
            val newTitle = "O silêncio como oração"
            compose.onNodeWithTag("atrio-depth-title-field").performTextReplacement(newTitle)
            compose.onNodeWithTag("atrio-depth-save").performScrollTo().performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("atrio-depth-panel").fetchSemanticsNodes().isEmpty()
            }
            feed.performScrollToNode(openDepth)
            button.performClick()
            waitFor("atrio-depth-title")
            compose.onNodeWithTag("atrio-depth-title").assertTextEquals(newTitle)
            compose.onNodeWithTag("atrio-depth-close").performClick()
            editDepth()
            compose.onNodeWithText("Remover aprofundamento").performScrollTo().performClick()
            compose.onNodeWithText("Remover", substring = false).performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("atrio-depth-panel").fetchSemanticsNodes().isEmpty()
            }
            waitForCard(shortTitle)
            compose.onNode(openDepth, useUnmergedTree = true).assertDoesNotExist()
            assertEquals(null, Tasks.await(reference.get(Source.SERVER),
                15, TimeUnit.SECONDS).getString("depthRevision"))
            // O shell faz um VIEW real como chamador externo; nenhuma Activity
            // é indicada por nome e nenhum dado da publicação vem no intent.
            val instrument = InstrumentationRegistry.getInstrumentation()
            val openedPost = "atrio-feed-conversation-post-navigation-other-$nonce"
            compose.onNodeWithTag(openedPost, useUnmergedTree = true).assertDoesNotExist()
            // UiAutomation passes quotes literally; the synthetic URI is one validated token.
            val argument = shareUri.toString()
            check(argument.matches(Regex("[a-zA-Z0-9.]+://publicacao/[a-zA-Z0-9_-]+")))
            val launch = instrument.uiAutomation.executeShellCommand(
                "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE " +
                    "-d $argument -p ${BuildConfig.APPLICATION_ID}"
            )
            val output = ParcelFileDescriptor.AutoCloseInputStream(launch).bufferedReader().use { it.readText() }
            assertTrue("Android deve entregar o link: $output", output.contains("Status: ok"))
            try {
                compose.waitUntil(45_000) {
                    compose.onAllNodesWithTag(openedPost, useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode(hasText(otherTitle) and hasAnyAncestor(hasTestTag(openedPost)),
                    useUnmergedTree = true).assertIsDisplayed()
            } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
                compose.onAllNodes(androidx.compose.ui.test.isRoot(), useUnmergedTree = true)
                    .fetchSemanticsNodes().forEach { node ->
                        android.util.Log.i("AtrioLacosQa", "External link root: ${node.config}")
                    }
                throw timeout
            } finally {
                instrument.runOnMainSync {
                    val lifecycle = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                    lifecycle.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                        .filterIsInstance<MainActivity>().forEach { it.finish() }
                }
            }
        } finally { auth.signOut() }
    }
}
