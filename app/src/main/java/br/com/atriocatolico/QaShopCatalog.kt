package br.com.atriocatolico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale

private val catalogMarks = Regex("\\p{M}+")
private val catalogSpaces = Regex("\\s+")

private fun shopSearchKey(value: String): String =
    catalogMarks.replace(Normalizer.normalize(value, Normalizer.Form.NFD), "")
        .lowercase(Locale.ROOT).trim()

internal fun qaShopCatalogMatches(
    products: List<QaShopProduct>, search: String, category: String?,
): List<QaShopProduct> {
    val words = shopSearchKey(search).split(catalogSpaces).filter(String::isNotEmpty)
    return products.filter { product ->
        (category == null || product.categoryId == category) &&
            shopSearchKey(product.name).let { name -> words.all { it in name } }
    }
}

@Composable
internal fun QaShopCatalogHeader(cartCount: Int, onCart: () -> Unit, onRefresh: (() -> Unit)?) {
    val palette = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("qa-shop-catalog-header"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Loja", Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                color = palette.onSurface)
            if (onRefresh != null) IconButton(onClick = onRefresh,
                modifier = Modifier.testTag("qa-shop-catalog-refresh")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Atualizar catálogo")
            }
            IconButton(onClick = onCart, modifier = Modifier.testTag("qa-shop-open-cart")) {
                BadgedBox(badge = {
                    Badge(Modifier.clearAndSetSemantics {}) {
                        Text(if (cartCount > 99) "99+" else cartCount.toString())
                    }
                }) {
                    val label = if (cartCount == 1) "Ver carrinho, 1 item"
                        else "Ver carrinho, $cartCount itens"
                    Icon(Icons.Filled.ShoppingCart, contentDescription = label)
                }
            }
        }
        Surface(shape = RoundedCornerShape(20.dp),
            color = palette.secondaryContainer, contentColor = palette.onSecondaryContainer) {
            Text("Catálogo simulado", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QaShopCatalogControls(
    search: String,
    category: String?,
    categories: List<QaShopProduct>,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth().testTag("atrio-qa-shop-search"),
            label = { Text("Buscar produto") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            trailingIcon = if (search.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Limpar busca")
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(category == null, { focus.clearFocus(); onCategoryChange(null) },
                label = { Text("Todos") }, modifier = Modifier.testTag("atrio-qa-shop-filter-all"))
            for (option in categories) {
                FilterChip(category == option.categoryId, { focus.clearFocus(); onCategoryChange(option.categoryId) },
                    label = { Text(if (option.categoryId == "lar" && option.category == "Artigos para o lar") "Para o lar" else option.category) },
                    modifier = Modifier.testTag("atrio-qa-shop-filter-${option.categoryId}"))
            }
        }
    }
}

@Composable
internal fun QaShopCatalogCard(product: QaShopProduct, compact: Boolean = false, onOpen: () -> Unit) {
    val available = product.variants.filter { it.availability == QaShopAvailability.IN_STOCK }
    val offers = available.ifEmpty { product.variants }
    val offerCurrency = offers.firstOrNull()?.currency
    val comparable = offers.filter { it.currency == offerCurrency }
    val lowest = comparable.minByOrNull { it.unitPriceMinor }
    val status = when {
        available.isNotEmpty() -> QaShopAvailability.IN_STOCK
        product.variants.isNotEmpty() &&
            product.variants.all { it.availability == QaShopAvailability.OUT_OF_STOCK } ->
            QaShopAvailability.OUT_OF_STOCK
        else -> QaShopAvailability.UNKNOWN
    }
    val palette = MaterialTheme.colorScheme
    OutlinedCard(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
            .testTag("atrio-qa-shop-product-${product.id}"),
    ) {
        val photoSize = if (compact) Modifier.aspectRatio(1.22f) else Modifier.height(148.dp)
        QaShopCatalogPhoto(product.photoKey, Modifier.fillMaxWidth().padding(8.dp)
            .then(photoSize).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(product.name, Modifier.testTag("atrio-qa-shop-product-name-${product.id}"),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val price = lowest?.let { formatQaShopPrice(it.unitPriceMinor, it.currency) }
            Text(when {
                price == null -> "Preço não informado"
                comparable.any { it.unitPriceMinor != lowest?.unitPriceMinor } -> "A partir de $price"
                else -> price
            }, modifier = Modifier.testTag("atrio-qa-shop-product-price-${product.id}"),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = palette.primary)
            val statusColor = when (status) {
                QaShopAvailability.IN_STOCK -> palette.onTertiaryContainer
                QaShopAvailability.OUT_OF_STOCK -> palette.onErrorContainer
                QaShopAvailability.UNKNOWN -> palette.onSurfaceVariant
            }
            Text(status.label, Modifier.testTag("atrio-qa-shop-product-status-${product.id}"),
                style = MaterialTheme.typography.bodySmall, color = statusColor)
        }
    }
}

@Composable
internal fun QaShopPhotoFallback(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)
        .testTag("atrio-qa-shop-photo-fallback"), contentAlignment = Alignment.Center) {
        Text("Imagem indisponível", Modifier.padding(8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
