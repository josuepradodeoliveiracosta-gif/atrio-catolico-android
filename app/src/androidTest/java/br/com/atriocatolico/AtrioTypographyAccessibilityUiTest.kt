package br.com.atriocatolico

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.google.firebase.firestore.Blob
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import java.time.LocalDate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Testes isolados e determinísticos: nenhum Firebase nem dados reais.
 * A inspeção visual com fontes grandes permanece obrigatória após o build.
 */
class AtrioTypographyAccessibilityUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun campoDeRespostaContinuaAcessivelComFonteDuzentosPorCento() {
        val post = Post(
            id = "qa-tipografia-detalhe", author = "Participante de teste",
            category = "Vida espiritual", age = "hoje",
            title = "Diálogo na comunidade",
            body = "Uma reflexão sobre a fé para ler com conforto.",
            replies = listOf(Reply("Outra participante",
                "Esta resposta deve ficar legível sem perder as ações.", id = "qa-tipografia-reply"))
        )
        var sent = ""
        compose.setContent {
            val systemDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(systemDensity.density, 2.0f)) {
                AtrioTheme {
                    DetailScreen(
                        post = post, name = "Participante de teste",
                        onLike = {}, onSave = {},
                        onReply = { body, complete -> sent = body; complete(true) }
                    )
                }
            }
        }
        compose.onNodeWithTag("atrio-open-reply-composer").assertIsDisplayed().performClick()
        compose.onNodeWithTag("atrio-reply-input").assertIsDisplayed()
            .performTextInput("Resposta com letras ampliadas")
        compose.onNodeWithTag("atrio-reply-submit").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("Resposta com letras ampliadas", sent) }
    }

    @Test fun novaBarraMantemSelecaoERotulosComFonteAmpliada() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                AtrioTheme {
                    var selected by remember { mutableStateOf(AtrioNavigationDestination.HOME) }
                    AtrioNavigationPreviewBar(atrioNavigationDestinations(true, true, true), selected) { selected = it }
                }
            }
        }
        listOf("home", "chat", "shop", "channels", "profile").forEach { destination ->
            compose.onNodeWithTag("atrio-navigation-$destination").assertExists().performClick().assertIsSelected()
        }
    }

    @Test fun novoCabecalhoPublicarContinuaAcionavelComFonteAmpliada() {
        var clicks = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                AtrioTheme {
                    Column { AtrioPreviewPublishHeader { clicks++ } }
                }
            }
        }
        compose.onNodeWithTag("atrio-home-publish").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun anexoCompactadoSobreviveRestauracaoMasNaoTrocaDeConta() {
        val restoration = StateRestorationTester(compose)
        var owner by mutableStateOf("qa-owner-a")
        lateinit var state: MutableState<Blob?>
        val bitmap = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
        val bytes = try { ProfilePhotoStore.encodeUpload(bitmap) } finally { bitmap.recycle() }
        restoration.setContent {
            state = rememberAtrioPreviewAttachment(owner)
        }
        compose.runOnIdle { state.value = Blob.fromBytes(bytes) }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertArrayEquals(bytes, state.value?.toBytes()) }
        compose.runOnIdle { owner = "qa-owner-b" }
        compose.runOnIdle { assertNull(state.value) }
        compose.runOnIdle { owner = "qa-owner-a" }
        compose.runOnIdle { assertNull(state.value) }
    }

    @Test fun barraBloqueadaDuranteEnvioNaoDisparaNavegacao() {
        var clicks = 0
        compose.setContent {
            AtrioTheme {
                AtrioNavigationPreviewBar(atrioNavigationDestinations(true, true, true),
                    AtrioNavigationDestination.HOME, enabled = false) { clicks++ }
            }
        }
        compose.onNodeWithTag("atrio-navigation-chat").assertIsNotEnabled()
        compose.onNodeWithTag("atrio-navigation-home").assertIsSelected()
        compose.runOnIdle { assertEquals(0, clicks) }
    }

    @Test fun navegacaoMantemTodosOsDestinosComFonteCentoESessentaPorCento() {
        compose.setContent {
            val systemDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(systemDensity.density, 1.6f)) {
                AtrioTheme {
                    AtrioBottomBar(selected = Tab.HOME, onSelect = {})
                }
            }
        }
        listOf("home", "communities", "publish", "saved", "profile").forEach { destination ->
            compose.onNodeWithTag("atrio-tab-${destination}").assertExists()
        }
    }

    @Test fun feedM1FiltrosECartaoComFonteDuzentosPorCento() {
        var authorClicks = 0
        var channelClicks = 0
        var openClicks = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = liturgicalColors(LiturgicalCalendarBR.day(LocalDate.of(2026, 12, 1)), false),
                    typography = AtrioMaterialTypography) {
                    var following by remember { mutableStateOf(false) }
                    var questions by remember { mutableStateOf(false) }
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        FeedVisualFilters(following, questions, { following = false }, { following = true },
                            { questions = !questions })
                        FeedVisualCard("Participante com nome comprido de teste", true, "Canal de formação",
                            "01/12/2026 10:00", "Título de uma publicação", "Texto completo para leitura.", true,
                            { authorClicks++ }, { channelClicks++ }, { openClicks++ })
                    }
                }
            }
        }
        fun control(tag: String): SemanticsNodeInteraction {
            val node = compose.onNodeWithTag(tag)
            node.performScrollTo().assertIsDisplayed().assertHasClickAction()
            node.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            return node
        }
        control("atrio-feed-recentes").assertIsSelected()
        control("atrio-feed-perguntas").performClick().assertIsSelected()
        control("atrio-feed-seguindo").performClick().assertIsSelected()
        compose.onNodeWithTag("atrio-feed-perguntas").assertDoesNotExist()
        control("atrio-feed-recentes").performClick().assertIsSelected()
        control("atrio-feed-perguntas").assertIsSelected()
        control("atrio-feed-author").performClick()
        control("atrio-feed-channel").performClick()
        compose.onNodeWithText("Pergunta", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Título de uma publicação", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        control("atrio-feed-content").performClick()
        control("atrio-feed-open").performClick()
        compose.runOnIdle {
            assertEquals(1, authorClicks)
            assertEquals(1, channelClicks)
            assertEquals(2, openClicks)
        }
    }

    @Test fun feedM1EstadosTemMensagensEAcoesSemConteudoFicticio() {
        var status by mutableStateOf(FeedVisualStatus.LOADING)
        var clicks = 0
        compose.setContent {
            MaterialTheme(colorScheme = liturgicalColors(LiturgicalCalendarBR.day(LocalDate.of(2026, 12, 1)), true),
                typography = AtrioMaterialTypography) {
                FeedVisualState(status) { clicks++ }
            }
        }
        compose.onNodeWithText("Carregando publicações…").assertIsDisplayed()
        compose.onNodeWithTag("atrio-feed-state-action").assertDoesNotExist()
        compose.runOnIdle { status = FeedVisualStatus.EMPTY }
        compose.onNodeWithText("Nenhuma publicação encontrada.").assertIsDisplayed()
        compose.onNodeWithTag("atrio-feed-state-action").assertDoesNotExist()
        compose.runOnIdle { status = FeedVisualStatus.EMPTY_FOLLOWING }
        compose.onNodeWithText("Ainda não há publicações de canais que você segue.").assertIsDisplayed()
        compose.onNodeWithText("Explorar publicações").assertHasClickAction().performClick()
        compose.runOnIdle { status = FeedVisualStatus.ERROR }
        compose.onNodeWithText("Não foi possível carregar todas as publicações.").assertIsDisplayed()
        compose.onNodeWithText("Tentar novamente").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(2, clicks) }
    }

    @Test fun feedM1ContrasteDosTokensLiturgicosDeLeitura() {
        // Datas cobrem os principais tempos litúrgicos sem modificar o calendário.
        val dates = listOf("2026-12-01", "2026-12-25", "2026-06-15", "2026-03-03",
            "2026-04-03", "2026-04-05")
        for (date in dates) for (dark in listOf(false, true)) {
            val c = liturgicalColors(LiturgicalCalendarBR.day(LocalDate.parse(date)), dark)
            val pairs = listOf(c.onSurface to c.surface, c.onSurfaceVariant to c.surface,
                c.primary to c.surface, c.onPrimaryContainer to c.primaryContainer,
                c.error to c.surface)
            for ((fg, bg) in pairs) {
                val a = fg.luminance().toDouble()
                val b = bg.luminance().toDouble()
                val ratio = (maxOf(a, b) + .05) / (minOf(a, b) + .05)
                assertTrue("Contraste $date dark=$dark: $ratio", ratio >= 4.5)
            }
        }
    }

    private fun requireFeedPreviewQa() {
        assumeTrue("Capturas e TalkBack somente no QA Geral",
            BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral" &&
                Build.VERSION.SDK_INT >= 31 && Build.HARDWARE in setOf("ranchu", "goldfish"))
        check(!BuildConfig.ATRIO_QA_GERAL_REMOTE && !BuildConfig.ATRIO_QA_GERAL_PUSH &&
            BuildConfig.PUSH_RELAY_URL.isBlank())
    }

    private fun feedScreenshot(name: String, composableBitmap: Bitmap? = null) {
        require(name.matches(Regex("[a-z0-9-]+")))
        val automation = InstrumentationRegistry.getInstrumentation().getUiAutomation(
            UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        automation.feedShell("mkdir -p /data/local/tmp/atrio-feed-m1-preview")
        val bitmap = composableBitmap ?: requireNotNull(automation.takeScreenshot()) { "Captura QA indisponível" }
        try {
            val pipes = automation.executeShellCommandRw("dd of=/data/local/tmp/atrio-feed-m1-preview/$name.png")
            ParcelFileDescriptor.AutoCloseInputStream(pipes[0]).use { output ->
                ParcelFileDescriptor.AutoCloseOutputStream(pipes[1]).use { input ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, input))
                }
                output.readBytes()
            }
        } finally { bitmap.recycle() }
    }

    @Test fun feedM1CapturasClarasEscurasEAmpliadas() {
        requireFeedPreviewQa()
        var dark by mutableStateOf(false)
        var scale by mutableStateOf(1f)
        var status by mutableStateOf<FeedVisualStatus?>(null)
        val day = LiturgicalCalendarBR.day(LocalDate.of(2026, 12, 1))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                MaterialTheme(colorScheme = liturgicalColors(day, dark),
                    typography = AtrioMaterialTypography) {
                    Surface(color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize().testTag("atrio-feed-preview-root")) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Column(Modifier.width(320.dp).padding(12.dp).verticalScroll(rememberScrollState())) {
                                val current = status
                                FeedVisualFilters(current == FeedVisualStatus.EMPTY_FOLLOWING, false, {}, {}, {})
                                if (current == null) FeedVisualCard("Participante de teste", true, "Canal de formação",
                                    "01/12/2026 10:00", "Como cultivar a esperança?",
                                    "Uma pergunta de exemplo para revisar a leitura no feed.", true, {}, {}, {})
                                else FeedVisualState(current) {}
                            }
                        }
                    }
                }
            }
        }
        // Capturar o componente real e aguardar a cor do novo frame, não apenas
        // o estado Compose: a captura anterior de 02-escuro foi feita cedo demais.
        fun capture(name: String, expectedDark: Boolean) {
            val expectedColor = liturgicalColors(day, expectedDark).background.toArgb()
            var captured: Bitmap? = null
            compose.waitUntil(10_000) {
                val shot = compose.onNodeWithTag("atrio-feed-preview-root", useUnmergedTree = true)
                    .captureToImage().asAndroidBitmap()
                // Margem externa reservada ao fundo da Surface de QA.
                val matches = shot.width > 4 && shot.height > 4 &&
                    shot.getPixel(2, shot.height - 3) == expectedColor
                if (matches) captured = shot else shot.recycle()
                matches
            }
            feedScreenshot(name, requireNotNull(captured))
        }
        compose.onNodeWithTag("atrio-feed-card").assertIsDisplayed()
        capture("01-claro", false)
        compose.runOnIdle { dark = true }
        capture("02-escuro", true)
        compose.runOnIdle { scale = 2f }
        compose.onNodeWithTag("atrio-feed-recentes").performScrollTo().assertIsDisplayed()
        capture("03-escuro-fonte-200-inicio", true)
        compose.onNodeWithTag("atrio-feed-open").performScrollTo().assertIsDisplayed()
        capture("03-escuro-fonte-200-acao", true)
        compose.runOnIdle { scale = 1f; status = FeedVisualStatus.LOADING }
        compose.onNodeWithText("Carregando publicações…").performScrollTo().assertIsDisplayed()
        capture("04-carregando", true)
        compose.runOnIdle { status = FeedVisualStatus.EMPTY_FOLLOWING }
        compose.onNodeWithText("Explorar publicações").performScrollTo().assertIsDisplayed()
        capture("05-vazio", true)
        compose.runOnIdle { status = FeedVisualStatus.ERROR }
        compose.onNodeWithText("Tentar novamente").performScrollTo().assertIsDisplayed()
        capture("06-erro", true)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun feedM1TalkBackFocalizaControlesReais() {
        requireFeedPreviewQa()
        compose.setContent {
            MaterialTheme(colorScheme = liturgicalColors(LiturgicalCalendarBR.day(LocalDate.of(2026, 12, 1)), false),
                typography = AtrioMaterialTypography) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        FeedVisualFilters(false, false, {}, {}, {})
                        FeedVisualCard("Participante de teste", true, "Canal de formação",
                            "01/12/2026 10:00", "Pergunta de teste", "Conteúdo sintético.", true, {}, {}, {})
                    }
                }
            }
        }
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val context = instrumentation.targetContext
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val talkBack = requireNotNull(manager.installedAccessibilityServiceList.firstOrNull {
            it.resolveInfo.serviceInfo.name.endsWith("TalkBackService")
        }) { "TalkBack não instalado no AVD; aceite manual permanece pendente" }
        val service = talkBack.resolveInfo.serviceInfo
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        val grant = Build.VERSION.SDK_INT >= 33 &&
            context.packageManager.checkPermission(permission, service.packageName) != PackageManager.PERMISSION_GRANTED
        val component = android.content.ComponentName(service.packageName, service.name).flattenToShortString()
        val oldServices = automation.feedShell("settings get secure enabled_accessibility_services")
        val oldEnabled = automation.feedShell("settings get secure accessibility_enabled")
        val enabled = listOfNotNull(oldServices.takeUnless { it == "null" || it.isBlank() }, component)
            .distinct().joinToString(":")
        fun active() = manager.isTouchExplorationEnabled &&
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN).any { it.id == talkBack.id }
        try {
            if (grant) automation.feedShell("pm grant ${service.packageName} $permission")
            automation.feedShell("settings put secure enabled_accessibility_services $enabled")
            automation.feedShell("settings put secure accessibility_enabled 1")
            compose.waitUntil(15_000) { active() }
            val tags = listOf("atrio-feed-recentes", "atrio-feed-seguindo", "atrio-feed-perguntas",
                "atrio-feed-author", "atrio-feed-channel", "atrio-feed-open")
            for (tag in tags) {
                compose.onNodeWithTag(tag).performScrollTo()
                fun node() = automation.rootInActiveWindow
                    ?.takeIf { it.packageName?.toString() == BuildConfig.APPLICATION_ID }
                    ?.findFeedNode(tag)
                try {
                    compose.waitUntil(15_000) { node()?.isEnabled == true }
                    val item = requireNotNull(node())
                    assertTrue("Controle focalizável: $tag", item.isAccessibilityFocused ||
                        item.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                    compose.waitUntil(15_000) { node()?.isAccessibilityFocused == true }
                    assertTrue(active())
                } catch (failure: Throwable) {
                    runCatching {
                        val root = automation.rootInActiveWindow
                        val qaRoot = root?.packageName?.toString() == BuildConfig.APPLICATION_ID
                        val item = if (qaRoot) root?.findFeedNode(tag) else null
                        val qaFocus = automation.feedShell("dumpsys window displays")
                            .lineSequence().any { line ->
                                line.trimStart().startsWith("mCurrentFocus=") &&
                                    " ${BuildConfig.APPLICATION_ID}/" in line
                            }
                        android.util.Log.i("AtrioFeedM1",
                            "focus_failure tag=$tag active=${active()} root_present=${root != null} " +
                                "qa_root=$qaRoot qa_window_focus=$qaFocus node_present=${item != null} " +
                                "node_enabled=${item?.isEnabled == true} node_focused=${item?.isAccessibilityFocused == true}")
                    }.onFailure { android.util.Log.w("AtrioFeedM1", "focus_diagnostic_unavailable") }
                    throw failure
                }
                android.util.Log.i("AtrioFeedM1", "talkback_focus=$tag active=true")
            }
            feedScreenshot("07-talkback-foco")
        } finally {
            automation.restoreFeedSetting("enabled_accessibility_services", oldServices)
            automation.restoreFeedSetting("accessibility_enabled", oldEnabled)
            if (grant) automation.feedShell("pm revoke ${service.packageName} $permission")
        }
    }

    private fun AccessibilityNodeInfo.findFeedNode(tag: String): AccessibilityNodeInfo? {
        if (isVisibleToUser && viewIdResourceName == tag) return this
        for (index in 0 until childCount) getChild(index)?.findFeedNode(tag)?.let { return it }
        return null
    }

    private fun UiAutomation.feedShell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(executeShellCommand(command))
            .bufferedReader().use { it.readText().trim() }

    private fun UiAutomation.restoreFeedSetting(name: String, value: String) {
        feedShell(if (value == "null" || value.isBlank()) "settings delete secure $name"
            else "settings put secure $name $value")
    }
}
