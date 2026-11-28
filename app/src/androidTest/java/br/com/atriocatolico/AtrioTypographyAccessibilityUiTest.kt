package br.com.atriocatolico

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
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
}
