package br.com.atriocatolico

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The link conveys only an opaque post ID, never cached text or a permission. */
internal object FeedPostLinks {
    internal class Request(val id: String)
    private val validId = Regex("[A-Za-z0-9_-]{1,128}")
    private val pending = MutableStateFlow<Request?>(null)
    val destination = pending.asStateFlow()

    fun share(context: Context, postId: String) {
        if (!validId.matches(postId)) return
        val url = Uri.Builder().scheme(context.packageName).authority("publicacao").appendPath(postId).build()
        val outgoing = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url.toString())
        context.startActivity(Intent.createChooser(outgoing, "Compartilhar publicação"))
    }

    fun receive(context: Context, intent: Intent?): Boolean {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return false
        if (link.scheme != context.packageName || link.encodedAuthority != "publicacao" ||
            link.encodedQuery != null || link.encodedFragment != null) return false
        val id = link.pathSegments.singleOrNull()?.takeIf(validId::matches) ?: return false
        if (link.encodedPath != "/$id") return false
        pending.value = Request(id)
        return true
    }

    fun consume(request: Request) {
        pending.update { if (it === request) null else it }
    }
}

/** External intents are parsed here; the regular launcher receives no URI, extras or grants. */
class FeedPublicationLinkActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (FeedPostLinks.receive(this, intent)) {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        finish()
    }
}
