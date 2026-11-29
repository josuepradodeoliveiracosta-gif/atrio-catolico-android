package br.com.atriocatolico

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.ParcelFileDescriptor
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.Text
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test

/** Fotos de QA são sintéticas e nunca são enviadas ao projeto Firebase de produção. */
class ProfilePhotoUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun galleryDecoderAcceptsValidPhotosAndRejectsCorruptOnes() {
        check(FirebaseApp.getInstance().options.projectId == "demo-atrio-v11")
        val original = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(99, 45, 57))
        }
        try {
            listOf(
                Bitmap.CompressFormat.JPEG to "image/jpeg",
                Bitmap.CompressFormat.PNG to "image/png",
                Bitmap.CompressFormat.WEBP_LOSSY to "image/webp"
            ).forEach { (format, mime) ->
                val bytes = ByteArrayOutputStream().use { stream ->
                    assertTrue(original.compress(format, 90, stream))
                    stream.toByteArray()
                }
                val decoded = ProfilePhotoStore.decodeImage(mime, bytes.size.toLong()) {
                    ByteArrayInputStream(bytes)
                }
                assertEquals(300, decoded.width)
                assertEquals(200, decoded.height)
                decoded.recycle()
            }
            try {
                ProfilePhotoStore.decodeImage("image/png", 3) {
                    ByteArrayInputStream(byteArrayOf(1, 2, 3))
                }
                fail("Imagem corrompida deveria ser recusada")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("Imagem inválida"))
            }
        } finally {
            original.recycle()
        }
    }

    @Test fun oversizedAndUnsupportedInputIsRejectedBeforeOpeningStream() {
        var opened = false
        for ((mime, length) in listOf("image/jpeg" to (5L * 1024 * 1024 + 1),
            "image/gif" to 100L, "image/png" to -2L)) {
            val failure = runCatching {
                ProfilePhotoStore.decodeImage(mime, length) {
                    opened = true
                    ByteArrayInputStream(byteArrayOf())
                }
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        }
        assertFalse(opened)
        // GIF de 1x1, informado indevidamente pelo provedor como PNG.
        val gif = android.util.Base64.decode(
            "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7",
            android.util.Base64.DEFAULT
        )
        val failure = runCatching {
            ProfilePhotoStore.decodeImage("image/png", gif.size.toLong()) {
                ByteArrayInputStream(gif)
            }
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test fun changingOrRemovingAvatarUrlHidesPreviousBitmapImmediately() {
        val first = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).asImageBitmap()
        val second = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).asImageBitmap()
        val url = mutableStateOf("first")
        val releaseSecond = CompletableDeferred<Unit>()
        compose.setContent {
            val image = rememberLoadedAvatar(null, "qa-avatar", url.value) { requested ->
                if (requested == "first") first
                else {
                    releaseSecond.await()
                    second
                }
            }
            Text(when {
                image === first -> "Foto anterior"
                image === second -> "Foto nova"
                else -> "Sem foto"
            })
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Foto anterior").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { url.value = "second" }
        compose.onNodeWithText("Sem foto").assertExists()
        compose.onNodeWithText("Foto anterior").assertDoesNotExist()
        releaseSecond.complete(Unit)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Foto nova").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { url.value = "" }
        compose.onNodeWithText("Sem foto").assertExists()
        compose.onNodeWithText("Foto nova").assertDoesNotExist()
    }

    @Test fun avatarReplyIsBoundedInBytesBeforeJsonParsing() {
        val exact = "á".repeat(2048)
        assertEquals(exact, readAvatarReply(ByteArrayInputStream(exact.toByteArray()), 4096))
        assertTrue(runCatching {
            readAvatarReply(ByteArrayInputStream((exact + "x").toByteArray()), 4096)
        }.isFailure)
        assertEquals("", readAvatarReply(ByteArrayInputStream(byteArrayOf()), 4096))
    }

    @Test fun pendingPickerResultCannotOpenEditorForAnotherAccount() {
        val account = mutableStateOf("qa-photo-first")
        val session = mutableStateOf(ProfileEditorSession())
        var launchedCode = -1
        var changes = 0
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                input: I, options: ActivityOptionsCompat?) {
                launchedCode = requestCode
            }
        }
        val registryOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                AtrioTheme {
                    val current = session.value
                    ProfilePhotoManager(account.value, { changes++ }, current) { current.active }
                }
            }
        }
        compose.onNodeWithTag("atrio-profile-photo-manage").performClick()
        compose.onNodeWithTag("atrio-profile-photo-picker").performClick()
        val oldCode = compose.runOnIdle { check(launchedCode >= 0); launchedCode }
        compose.runOnIdle {
            session.value.active = false
            account.value = "qa-photo-second"
            session.value = ProfileEditorSession()
        }
        compose.onNodeWithText("Foto de perfil").assertDoesNotExist()
        compose.runOnIdle {
            registry.dispatchResult(oldCode, Uri.parse("content://qa.invalid/old-selection"))
        }
        compose.onNodeWithText("Foto de perfil").assertDoesNotExist()
        compose.onNodeWithTag("atrio-profile-photo-manage").performClick()
        compose.onNodeWithTag("atrio-profile-photo-picker").performClick()
        val newCode = compose.runOnIdle { launchedCode }
        assertNotEquals(oldCode, newCode)
        compose.runOnIdle { registry.dispatchResult<Uri?>(newCode, null) }
        compose.onNodeWithTag("atrio-profile-photo-picker").assertIsEnabled()
        compose.onNodeWithTag("atrio-profile-photo-preview").assertDoesNotExist()
        compose.onNodeWithTag("atrio-profile-photo-upload-error").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, changes) }
    }

    @Test fun photoIsPrivatePerUidAndCanBeRemoved() {
        check(FirebaseApp.getInstance().options.projectId == "demo-atrio-v11")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = "qa-photo-user-a"
        val second = "qa-photo-user-b"
        ProfilePhotoStore.remove(context, first)
        ProfilePhotoStore.remove(context, second)
        val image = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(99, 45, 57))
        }
        try {
            val crop = ProfilePhotoStore.crop(image, 1.5f, 0f, 0f)
            assertEquals(400, crop.width)
            assertEquals(400, crop.height)
            ProfilePhotoStore.save(context, first, crop)
            assertNotNull(ProfilePhotoStore.load(context, first))
            assertNull(ProfilePhotoStore.load(context, second))
            assertTrue(ProfilePhotoStore.remove(context, first))
            assertNull(ProfilePhotoStore.load(context, first))
        } finally {
            ProfilePhotoStore.remove(context, first)
            ProfilePhotoStore.remove(context, second)
        }
    }

    @Test fun photoPreviewAndPrivacyNoticeAppearInRealProfile() {
        check(FirebaseApp.getInstance().options.projectId == "demo-atrio-v11")
        val auth = FirebaseAuth.getInstance()
        auth.signOut()
        val uid = requireNotNull(Tasks.await(auth.signInAnonymously(), 15, TimeUnit.SECONDS).user).uid
        try {
            val photo = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(99, 45, 57))
            }
            compose.setContent {
                CompositionLocalProvider(
                    LocalProfileAvatar provides LocalAvatarState(uid, photo.asImageBitmap())
                ) {
                    AtrioTheme {
                        OnlineProfileScreen(
                            db = FirebaseFirestore.getInstance(), uid = uid,
                            name = "Maria da Comunidade", email = "maria@example.test",
                            biography = "Minha fé e minha comunidade",
                            onSignOut = {}, onModeration = null, onClergyReview = null,
                            onOpen = {}, onNotifications = {}, onReviews = {}
                        )
                    }
                }
            }
            compose.onNodeWithTag("atrio-profile-avatar").assertExists()
            capture("06-foto-perfil-sintetica")
            compose.onNodeWithTag("atrio-profile-edit").performClick()
            compose.onNodeWithTag("atrio-profile-v3-editor")
                .performScrollToNode(hasTestTag("atrio-profile-photo-manage"))
            compose.onNodeWithTag("atrio-profile-photo-manage").performClick()
            compose.onNodeWithText("Escolher foto da galeria").assertIsDisplayed()
            compose.onNodeWithText("Remover foto deste aparelho").assertIsDisplayed()
            // O APK de QA sem ATRIO_AVATAR_WORKER_URL mantém as fotos somente locais.
            assertFalse(CloudinaryAvatarClient.enabled)
            compose.onNodeWithText(
                "A foto fica apenas neste aparelho. O serviço de fotos públicas ainda não está configurado."
            ).assertExists()
            capture("07-gerenciar-foto")
            compose.onNodeWithText("Fechar").performClick()
        } finally {
            auth.signOut()
        }
    }

    private fun capture(name: String) {
        if (Build.VERSION.SDK_INT < 31) return
        require(name.matches(Regex("[a-z0-9-]+")))
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand("mkdir -p /data/local/tmp/atrio-profile-preview")
        ).use { it.readBytes() }
        val screenshot = automation.takeScreenshot() ?: error("Falha ao capturar tela")
        val streams = automation.executeShellCommandRw(
            "dd of=/data/local/tmp/atrio-profile-preview/$name.png"
        )
        ParcelFileDescriptor.AutoCloseInputStream(streams[0]).use { output ->
            ParcelFileDescriptor.AutoCloseOutputStream(streams[1]).use { input ->
                check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, input))
            }
            output.readBytes()
        }
    }
}
