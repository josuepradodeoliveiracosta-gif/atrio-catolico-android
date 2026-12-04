package br.com.atriocatolico

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class ProfileV5TrailsConnectivityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var uid: String
    private val listTag = "atrio-profile-list"
    private val ctaTag = "atrio-profile-v5-open-trails"
    private val trailTag = "atrio-contribution-progress"
    private val trailBack = "atrio-contribution-back"

    @Before fun setup() {
        check(BuildConfig.DEBUG && BuildConfig.ATRIO_QA_PROFILE_V5 &&
            BuildConfig.ATRIO_QA_GERAL_CELULAR_PILOT && !BuildConfig.ATRIO_QA_GERAL_REMOTE &&
            !BuildConfig.ATRIO_QA_GERAL_PUSH)
        val app = FirebaseApp.getInstance()
        check(app.options.projectId == "demo-atrio-v11")
        auth = FirebaseAuth.getInstance(app)
        db = FirebaseFirestore.getInstance(app)
        auth.signOut()
        val email = "qa-perfil-v5-" + UUID.randomUUID() + "@qa.invalid"
        uid = Tasks.await(auth.createUserWithEmailAndPassword(email, "SomenteEmuladorV5!"),
            20, TimeUnit.SECONDS).user!!.uid
        patch("profiles/$uid", """{"displayName":{"stringValue":"Pessoa fictícia"},"createdAt":{"timestampValue":"2026-01-01T00:00:00Z"}}""")
        patch("contribution_highlight_settings/$uid", """{"track":{"stringValue":"welcome"}}""")
        setPoints(15)
        compose.setContent {
            AtrioTheme {
                OnlineProfileScreen(db, uid, "Pessoa fictícia", email, "Perfil local de teste",
                    onSignOut = {}, onModeration = null, onClergyReview = null, onOpen = {},
                    onNotifications = {}, onReviews = {})
            }
        }
        compose.onNodeWithTag("atrio-profile-v5-art", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(listTag).performScrollToNode(hasTestTag(ctaTag))
        awaitText("15 de 30 pontos para o próximo nível")
    }

    @After fun teardown() {
        if (::db.isInitialized) Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
        if (::auth.isInitialized) auth.signOut()
    }

    @Test fun physicalTapOnVisibleCtaOpensTrailsAndReturnsToProfile() {
        val target = compose.onNodeWithTag(ctaTag)
        val outer = compose.onNodeWithTag(listTag).fetchSemanticsNode().boundsInRoot
        val before = target.fetchSemanticsNode().boundsInRoot
        Log.i("PerfilV5Check", "CTA depois de localizar: $before; viewport: $outer")
        // Localizar um nó de um item alto da LazyColumn não garante sua área inteira na tela.
        target.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val centered = target.fetchSemanticsNode().boundsInRoot
        Log.i("PerfilV5Check", "CTA depois de rolar até o botão: $centered")
        assertTrue("Centro do botão precisa estar dentro do perfil", outer.contains(centered.center))
        target.performTouchInput { click(center) }
        try {
            awaitVisible(trailBack)
        } catch (failure: Throwable) {
            Log.e("PerfilV5Check", "Após o toque físico: perfil=" + exists(listTag)
                + ", tela de trilhas=" + exists(trailTag) + ", Voltar=" + exists(trailBack))
            throw failure
        }
        compose.onNodeWithTag(trailTag).assertIsDisplayed()
        compose.onNodeWithText("Insígnias de contribuição").assertIsDisplayed()
        compose.onNodeWithTag(trailBack).performTouchInput { click(center) }
        awaitVisible(listTag)
        Log.i("PerfilV5Check", "Toque físico abriu trilhas e Voltar restaurou o perfil.")
    }

    @Test fun connectionLossHidesCachedProgressAndReconnectDisplaysFreshServerValue() {
        Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
        awaitText("Não foi possível confirmar o progresso das trilhas.")
        compose.onNodeWithText("15 de 30 pontos para o próximo nível").assertDoesNotExist()
        // Altera a fixture no servidor emulado enquanto este cliente está offline.
        setPoints(35)
        Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
        awaitText("35 de 65 pontos para o próximo nível")
        compose.onNodeWithText("15 de 30 pontos para o próximo nível").assertDoesNotExist()
        compose.onNodeWithText("Não foi possível confirmar o progresso das trilhas.").assertDoesNotExist()
        Log.i("PerfilV5Check", "Offline ocultou 15/30; reconexão confirmou o valor novo 35/65.")
    }

    private fun exists(tag: String) =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun awaitVisible(tag: String) {
        compose.waitUntil(18_000) { compose.onNodeWithTag(tag).isDisplayed() }
    }

    private fun awaitText(value: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun setPoints(n: Int) = patch("contribution_progress/$uid",
        """{"points":{"mapValue":{"fields":{"welcome":{"integerValue":"$n"}}}}}""")

    private fun patch(path: String, fields: String) {
        val endpoint = "http://127.0.0.1:8089/v1/projects/demo-atrio-v11/databases/(default)/documents/$path"
        val http = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = "PATCH"
            connectTimeout = 5_000
            readTimeout = 25_000
            setRequestProperty("Authorization", "Bearer owner")
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
        }
        try {
            http.outputStream.use { it.write("""{"fields":$fields}""".toByteArray()) }
            check(http.responseCode in 200..299) { "Fixture local recusada: " + http.responseCode }
        } finally { http.disconnect() }
    }
}
