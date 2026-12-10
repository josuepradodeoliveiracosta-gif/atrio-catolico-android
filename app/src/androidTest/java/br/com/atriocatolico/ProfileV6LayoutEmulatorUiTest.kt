package br.com.atriocatolico

import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ProfileV6LayoutEmulatorUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun ownerProfileHasOneJourneyEntryAndPrivateSettingsAtTwoHundredPercent() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_PROFILE_V6 &&
            BuildConfig.ATRIO_QA_GERAL_CELULAR_PILOT && !BuildConfig.ATRIO_QA_GERAL_REMOTE)
        check(FirebaseApp.getInstance().options.projectId == "demo-atrio-v11")
        val auth = FirebaseAuth.getInstance()
        val db = FirebaseFirestore.getInstance()
        auth.signOut()
        val uid = requireNotNull(Tasks.await(auth.signInAnonymously(), 20, TimeUnit.SECONDS).user).uid
        val menu = mutableStateOf(false)
        val email = "perfil-v6-privado@example.test"
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    MaterialTheme(
                        colorScheme = liturgicalColors(LiturgicalCalendarBR.day(LocalDate.of(2027, 11, 28)), true),
                        typography = AtrioMaterialTypography
                    ) {
                        Box(Modifier.width(320.dp)) {
                            OnlineProfileScreen(db, uid, "Pessoa de QA", email, "",
                                profileSettingsMenuOpen = menu.value,
                                onCloseProfileSettingsMenu = { menu.value = false },
                                onSignOut = {}, onModeration = null, onClergyReview = null,
                                onOpen = {}, onNotifications = {}, onReviews = {}, forumRetired = true)
                        }
                    }
                }
            }

            val list = compose.onNodeWithTag("atrio-profile-list")
            val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            compose.onNode(hasText("Meu perfil") and heading).assertIsDisplayed()
            compose.onNodeWithTag("atrio-profile-v5-header", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithTag("atrio-profile-avatar").assertIsDisplayed()
            list.performScrollToNode(hasTestTag("atrio-profile-edit"))
            compose.onNodeWithTag("atrio-profile-edit").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            list.performScrollToNode(hasText("Prévia do perfil público"))
            compose.onNodeWithText("Prévia do perfil público").assertHeightIsAtLeast(48.dp)
            list.performScrollToNode(hasTestTag("atrio-profile-v5-open-trails"))
            compose.onAllNodesWithTag("atrio-profile-v5-open-trails").assertCountEquals(1)
            compose.onNodeWithTag("atrio-profile-v5-open-trails").assertHeightIsAtLeast(48.dp).performClick()
            compose.onNodeWithText("Voltar ao perfil").performClick()
            list.performScrollToNode(hasText("Minha atividade"))
            compose.onNode(hasText("Minha atividade") and heading).assertExists()
            compose.onNodeWithTag("atrio-profile-participation-contribution").assertDoesNotExist()
            compose.onNodeWithText(email).assertDoesNotExist()

            compose.runOnIdle { menu.value = true }
            val index = compose.onNodeWithTag("atrio-profile-settings-index")
            index.assertIsDisplayed()
            compose.onNode(hasText("Configurações") and heading).assertIsDisplayed()
            for (group in listOf("Conta e privacidade", "Preferências", "Ajuda e apoio")) {
                compose.onNode(hasText(group) and heading).assertExists()
            }
            compose.onNodeWithTag("atrio-profile-settings-badges").assertDoesNotExist()
            compose.onNodeWithText(email).assertDoesNotExist()
            for (tag in listOf("public", "account", "appearance", "notifications", "help", "updates", "support")) {
                compose.onAllNodesWithTag("atrio-profile-settings-$tag").assertCountEquals(1)
                compose.onNodeWithTag("atrio-profile-settings-$tag").assertHasClickAction()
            }
            compose.onNodeWithTag("atrio-profile-settings-account").performScrollTo()
                .assertHeightIsAtLeast(48.dp).performClick()
            list.performScrollToNode(hasText(email))
            compose.onNodeWithText(email).assertIsDisplayed()
            val back = compose.onNodeWithTag("atrio-profile-v6-back")
            back.assertHeightIsAtLeast(48.dp).performClick()

            index.assertIsDisplayed()
            compose.onNodeWithTag("atrio-profile-settings-public").performScrollTo().performClick()
            list.performScrollToNode(hasText("Apresentação pública"))
            compose.onNodeWithText("Apresentação pública").assertIsDisplayed()
            compose.onNodeWithText(email).assertDoesNotExist()
            back.performClick()

            compose.onNodeWithTag("atrio-profile-settings-notifications").performScrollTo().performClick()
            compose.onNode(hasText("Notificações") and heading).assertIsDisplayed()
            compose.onAllNodesWithTag("atrio-notification-settings-panel").assertCountEquals(1)
            compose.onNodeWithText("Abrir central de notificações").assertExists()
            compose.onNodeWithText("Verificação em segundo plano").assertExists()
            compose.onNodeWithText("Diagnóstico avançado").assertDoesNotExist()
            compose.onNodeWithText("Copiar token para teste no Firebase").assertDoesNotExist()
            compose.onNodeWithText("franquia Firestore", substring = true).assertDoesNotExist()
            back.performClick()

            compose.onNodeWithTag("atrio-profile-settings-help").performScrollTo().performClick()
            compose.onNode(hasText("Ajuda e suporte") and heading).assertIsDisplayed()
            compose.onNodeWithText("Administração").assertDoesNotExist()
            compose.onNodeWithText("Atualizações e instalação").assertDoesNotExist()
            back.performClick()
            val updates = compose.onNodeWithTag("atrio-profile-settings-updates")
            updates.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            compose.onNode(hasText("Atualizações do app") and heading).assertIsDisplayed()
            compose.onNodeWithText("Versão instalada:", substring = true).assertExists()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            compose.waitForIdle()
            index.assertIsDisplayed()
            updates.assertIsDisplayed()
            compose.onNodeWithTag("atrio-profile-settings-close").performClick()
            index.assertDoesNotExist()
            compose.onNode(hasText("Minha atividade") and heading).assertIsDisplayed()
            assertFalse(Tasks.await(db.document("public_profiles/$uid").get(Source.SERVER),
                20, TimeUnit.SECONDS).exists())
        } finally {
            auth.signOut()
        }
    }
}
