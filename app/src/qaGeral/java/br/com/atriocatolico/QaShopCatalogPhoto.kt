package br.com.atriocatolico

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage

/** Only packaged, illustrative QA assets. No remote networking module is installed. */
@Composable
internal fun QaShopCatalogPhoto(key: String?, modifier: Modifier, description: String? = null) {
    val model = when (key) {
        "terco" -> R.drawable.qa_shop_terco
        "medalha" -> R.drawable.qa_shop_medalha
        "oratorio" -> R.drawable.qa_shop_oratorio
        "terco-detalhe" -> R.drawable.qa_shop_terco_detalhe
        "medalha-dourada" -> R.drawable.qa_shop_medalha_dourada
        "oratorio-detalhe" -> R.drawable.qa_shop_oratorio_detalhe
        else -> null
    }
    var failed by remember(model) { mutableStateOf(false) }
    var loaded by remember(model) { mutableStateOf(false) }
    if (model == null || failed) {
        QaShopPhotoFallback(modifier)
    } else {
        AsyncImage(
            model = model,
            contentDescription = description, // Catalog keeps redundant images decorative.
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag(if (loaded) "atrio-qa-shop-photo-loaded" else "atrio-qa-shop-photo"),
            contentScale = ContentScale.Fit,
            onSuccess = { loaded = true },
            onError = { failed = true },
        )
    }
}
