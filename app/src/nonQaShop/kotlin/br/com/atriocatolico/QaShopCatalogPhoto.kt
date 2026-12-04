package br.com.atriocatolico

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun QaShopCatalogPhoto(key: String?, modifier: Modifier, description: String? = null) {
    QaShopPhotoFallback(modifier)
}
