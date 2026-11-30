package br.com.atriocatolico

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.firestore.Source
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class AtrioNavigationPreviewEmulatorUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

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

    private fun capture(name: String) {
        require(name.matches(Regex("[a-z0-9-]+")))
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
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

    private fun setFeedEnabled(enabled: Boolean = true) {
        val endpoint = "http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/app_config/community_feed"
        val conn = URL(endpoint).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = "PATCH"
            conn.connectTimeout = 5_000
            conn.readTimeout = 5_000
            conn.setRequestProperty("Authorization", "Bearer owner")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use {
                it.write("""{"fields":{"enabled":{"booleanValue":$enabled},"forumRetired":{"booleanValue":false}}}""".toByteArray())
            }
            check(conn.responseCode in 200..299) { "Configuração fictícia de feed recusada: HTTP " + conn.responseCode }
        } finally { conn.disconnect() }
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
        val nonce = System.currentTimeMillis()
        val user = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(
            "navigation.$nonce@qa.invalid", "QaEmulator2026!"), 25, TimeUnit.SECONDS).user)
        Tasks.await(db.collection("profiles").document(user.uid).set(mapOf(
            "displayName" to "Navegação QA", "createdAt" to FieldValue.serverTimestamp())), 25, TimeUnit.SECONDS)
        try {
            compose.setContent { OnlineAtrioApp(compose.activity) }
            waitFor("atrio-navigation-channels")
            select("home")
            waitFor("atrio-community-feed")
            capture("01-inicio")
            select("chat")
            waitFor("atrio-chats-screen")
            select("chat")
            capture("02-chat")
            select("shop")
            waitFor("atrio-qa-shop-catalog")
            select("shop")
            capture("03-loja")
            select("channels")
            waitFor("atrio-channels")
            capture("04-canais")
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
                compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
                    .performScrollToNode(hasTestTag("atrio-home-publish"))
                compose.onNodeWithTag("atrio-home-publish").performClick()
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
            // Rascunhos locais não sobrevivem à troca da sessão autenticada.
            val firstDraft = "Rascunho privado A $nonce"
            compose.onNodeWithTag("atrio-feed-composer-body").performScrollTo().performTextInput(firstDraft)
            compose.onNodeWithTag("atrio-feed-composer-body").assertTextContains(firstDraft, substring = true)
            auth.signOut()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("atrio-navigation-home").fetchSemanticsNodes().isEmpty()
            }
            val secondUser = requireNotNull(Tasks.await(auth.createUserWithEmailAndPassword(
                "navigation.second.$nonce@qa.invalid", "QaEmulator2026!"), 25, TimeUnit.SECONDS).user)
            check(secondUser.uid != user.uid)
            Tasks.await(db.collection("profiles").document(secondUser.uid).set(mapOf(
                "displayName" to "Segunda conta QA", "createdAt" to FieldValue.serverTimestamp())), 25, TimeUnit.SECONDS)
            waitFor("atrio-navigation-home")
            select("home")
            waitFor("atrio-community-feed")
            openEditor()
            compose.onNodeWithTag("atrio-feed-composer-body").assert(
                SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,
                    androidx.compose.ui.text.AnnotatedString("")))
            val secondDraft = "Rascunho privado B $nonce"
            compose.onNodeWithTag("atrio-feed-composer-body").performScrollTo().performTextInput(secondDraft)
            compose.onNodeWithTag("atrio-feed-composer-body").assertTextContains(secondDraft, substring = true)
            auth.signOut()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag("atrio-navigation-home").fetchSemanticsNodes().isEmpty()
            }
            val restoredUser = requireNotNull(Tasks.await(auth.signInWithEmailAndPassword(
                "navigation.$nonce@qa.invalid", "QaEmulator2026!"), 25, TimeUnit.SECONDS).user)
            assertEquals(user.uid, restoredUser.uid)
            waitFor("atrio-navigation-home")
            select("home")
            waitFor("atrio-community-feed")
            openEditor()
            compose.onNodeWithTag("atrio-feed-composer-body").assert(
                SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,
                    androidx.compose.ui.text.AnnotatedString("")))
            android.util.Log.i("AtrioQaDraft", "UID_SWITCH_DRAFT_ISOLATION_PASS")
        } finally { auth.signOut() }
    }
}
