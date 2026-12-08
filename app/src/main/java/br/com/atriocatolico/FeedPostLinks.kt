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

    fun receive(context: Context, intent: Intent?) {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        if (link.scheme != context.packageName || link.encodedAuthority != "publicacao" ||
            link.encodedQuery != null || link.encodedFragment != null) return
        val id = link.pathSegments.singleOrNull()?.takeIf(validId::matches) ?: return
        pending.value = Request(id)
    }

    fun consume(request: Request) {
        pending.update { if (it === request) null else it }
    }
}
