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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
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
            assertTrue("Alvo mínimo de 48 dp: $tag", node.getUnclippedBoundsInRoot().height >= 48.dp)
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
}
