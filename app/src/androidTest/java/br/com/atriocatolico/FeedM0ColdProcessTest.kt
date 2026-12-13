package br.com.atriocatolico

import android.content.Context
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Invocada individualmente pelo host, após force-stop do pacote QA.
 * Mede processo novo instrumentado, incluindo runner/autenticação, e a montagem
 * do feed em separado. Não mede o cold start da MainActivity de produção.
 */
class FeedM0ColdProcessTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun coldFeed() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Somente pelo executor focal", args.getString("feedM0Cold") == "1")
        check(BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "br.com.atriocatolico.qageral")
        check(!BuildConfig.ATRIO_QA_GERAL_REMOTE && !BuildConfig.ATRIO_QA_GERAL_PUSH && BuildConfig.PUSH_RELAY_URL.isBlank())
        val app = FirebaseApp.getInstance()
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        check(app.options.projectId == "demo-atrio-v11" && db.firestoreSettings.host == "127.0.0.1:8089" && !db.firestoreSettings.isSslEnabled)
        val email = requireNotNull(args.getString("feedEmail"))
        val uid = requireNotNull(args.getString("feedUid"))
        val n = requireNotNull(args.getString("feedN")).toInt()
        val following = args.getString("feedMode") == "following"
        val rep = requireNotNull(args.getString("feedRep")).toInt()
        check(n in listOf(0, 1, 5, 20) && rep in 0..4 && email.endsWith("@qa.invalid"))
        val blocked = requireNotNull(args.getString("feedBlocked"))
        val processStart = Process.getStartElapsedRealtime()
        auth.signOut()
        val user = requireNotNull(Tasks.await(auth.signInWithEmailAndPassword(email, "FeedQaLocalOnly2026!"), 20, TimeUnit.SECONDS).user)
        check(user.uid == uid)
        val prefs = compose.activity.getSharedPreferences("atrio.appearance", Context.MODE_PRIVATE)
        val welcomeKey = "account.$uid.welcome"
        check(prefs.edit().putBoolean(welcomeKey, false).commit())
        try {
            val start = SystemClock.elapsedRealtimeNanos()
            compose.setContent {
                LiturgicalTheme {
                    CommunityNewsFeed(db, uid, "Leitor QA", setOf(blocked),
                        false, {}, "", {}, { _, _ -> })
                }
            }
            if (following) compose.onNodeWithTag("atrio-feed-seguindo").performClick()
            val expected = if (following && n == 0) "Ainda não há publicações de canais que você segue."
                else if (following || n == 0) "QA M0 cold channel 0 0" else "QA M0 cold timeline 0 0"
            compose.waitUntil(30_000) {
                try {
                    compose.onNodeWithTag("atrio-community-feed", useUnmergedTree = true)
                        .performScrollToNode(hasText(expected))
                    compose.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
                } catch (_: AssertionError) { false }
            }
            compose.onNodeWithText(expected).assertIsDisplayed()
            val end = SystemClock.elapsedRealtimeNanos()
            val record = JSONObject().put("n", n).put("mode", if (following) "following" else "recent")
                .put("rep", rep).put("pid", Process.myPid()).put("processStartElapsedMs", processStart)
                .put("processToVisibleMs", end / 1_000_000.0 - processStart)
                .put("mountToVisibleMs", (end - start) / 1_000_000.0)
                .put("sdk", android.os.Build.VERSION.SDK_INT)
            InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
                putString("stream", "\nFEED_M0_COLD $record\n")
            })
        } finally {
            prefs.edit().remove(welcomeKey).commit()
            auth.signOut()
        }
    }
}
