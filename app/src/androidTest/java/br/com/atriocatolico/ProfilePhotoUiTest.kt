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
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import com.google.firebase.firestore.Source
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test

/** Fotos de QA são sintéticas e nunca são enviadas ao projeto Firebase de produção. */
class ProfilePhotoUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun remoteAvatarDecoderBoundsPixelAllocationWithoutReducingNormalPhoto() {
        fun jpeg(width: Int, height: Int): ByteArray {
            val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            return try {
                java.io.ByteArrayOutputStream().use { output ->
                    check(source.compress(Bitmap.CompressFormat.JPEG, 85, output))
                    output.toByteArray()
                }
            } finally {
                source.recycle()
            }
        }
        val normal = requireNotNull(decodeRemoteAvatar(jpeg(400, 400)))
        try {
            assertEquals(400, normal.width)
            assertEquals(400, normal.height)
        } finally { normal.recycle() }
        val large = requireNotNull(decodeRemoteAvatar(jpeg(2000, 2000)))
        try {
            assertEquals(500, large.width)
            assertEquals(500, large.height)
            assertTrue(large.byteCount <= 512 * 512 * 4)
        } finally { large.recycle() }
        assertNull(decodeRemoteAvatar(jpeg(2001, 400)))
        assertNull(decodeRemoteAvatar(ByteArray(2_000_001)))
        assertNull(decodeRemoteAvatar(byteArrayOf(1, 2, 3)))
    }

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

    @Test fun storedPhotoRejectsInvalidDimensionsAndRemoveCleansOrphan() {
        check(FirebaseApp.getInstance().options.projectId == "demo-atrio-v11")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uid = "qa-photo-integrity-" + UUID.randomUUID()
        val other = uid + "-other"
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(it) }
        val dest = File(File(context.filesDir, "private-profile-photos"), "$hash.jpg")
        val temporary = File(dest.parentFile, dest.name + ".tmp")
        val valid = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val invalid = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        try {
            ProfilePhotoStore.save(context, uid, valid)
            ProfilePhotoStore.save(context, other, valid)
            assertNotNull(ProfilePhotoStore.load(context, uid))
            dest.outputStream().use { assertTrue(invalid.compress(Bitmap.CompressFormat.JPEG, 82, it)) }
            assertNull(ProfilePhotoStore.load(context, uid))
            dest.outputStream().use { assertTrue(valid.compress(Bitmap.CompressFormat.PNG, 90, it)) }
            assertNull(ProfilePhotoStore.load(context, uid))
            dest.writeBytes(byteArrayOf(1, 2, 3))
            assertNull(ProfilePhotoStore.load(context, uid))
            temporary.writeBytes(byteArrayOf(4, 5, 6))
            assertTrue(ProfilePhotoStore.remove(context, uid))
            assertFalse(dest.exists())
            assertFalse(temporary.exists())
            temporary.writeBytes(byteArrayOf(7))
            assertTrue(ProfilePhotoStore.remove(context, uid))
            assertFalse(temporary.exists())
            assertNotNull(ProfilePhotoStore.load(context, other))
        } finally {
            ProfilePhotoStore.remove(context, uid)
            ProfilePhotoStore.remove(context, other)
            valid.recycle()
            invalid.recycle()
        }
    }

    @Test fun publicAvatarUrlIsHiddenWhenFirestoreLosesConfirmation() {
        val app = FirebaseApp.getInstance()
        val db = FirebaseFirestore.getInstance(app)
        check(BuildConfig.DEBUG && app.options.projectId == "demo-atrio-v11" &&
            db.firestoreSettings.host == "127.0.0.1:8089" && !db.firestoreSettings.isSslEnabled)
        val auth = FirebaseAuth.getInstance(app)
        auth.signOut()
        val viewer = requireNotNull(Tasks.await(auth.signInAnonymously(), 15, TimeUnit.SECONDS).user).uid
        val target = "qa-avatar-cache-" + UUID.randomUUID()
        val photoUrl = "https://res.cloudinary.com/example/image/upload/v1/qa.jpg"
        val reference = db.collection("profile_photos").document(target)
        fun admin(method: String, body: JSONObject? = null) {
            val connection = (URL("http://127.0.0.1:8089/v1/projects/demo-atrio-v11/" +
                "databases/(default)/documents/profile_photos/$target").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty("Authorization", "Bearer owner")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
            }
            try {
                val code = connection.responseCode
                check(code in 200..299 || (method == "DELETE" && code == 404))
            } finally { connection.disconnect() }
        }
        try {
            admin("PATCH", JSONObject().put("fields", JSONObject().put("photoUrl",
                JSONObject().put("stringValue", photoUrl))))
            compose.setContent {
                val url = rememberConfirmedAvatarUrl(db, target, viewer)
                Text(if (url == photoUrl) "Foto confirmada" else "Sem foto confirmada")
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Foto confirmada").fetchSemanticsNodes().isNotEmpty()
            }
            Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS)
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Sem foto confirmada").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(Tasks.await(reference.get(Source.CACHE), 15, TimeUnit.SECONDS).metadata.isFromCache)
            admin("DELETE")
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
            assertFalse(Tasks.await(reference.get(Source.SERVER), 15, TimeUnit.SECONDS).exists())
            compose.onNodeWithText("Foto confirmada").assertDoesNotExist()
        } finally {
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS)
            admin("DELETE")
            auth.signOut()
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
