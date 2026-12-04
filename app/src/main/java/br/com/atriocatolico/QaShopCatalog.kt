package br.com.atriocatolico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth().testTag("atrio-qa-shop-search"),
            label = { Text("Buscar produto") },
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
                    label = { Text(option.category) },
                    modifier = Modifier.testTag("atrio-qa-shop-filter-${option.categoryId}"))
            }
        }
    }
}

@Composable
internal fun QaShopCatalogCard(product: QaShopProduct, onOpen: () -> Unit) {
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
    OutlinedCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
            .testTag("atrio-qa-shop-product-${product.id}"),
    ) {
        QaShopCatalogPhoto(product.photoKey, Modifier.fillMaxWidth().height(172.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(product.category, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(product.name, style = MaterialTheme.typography.titleMedium)
            val price = lowest?.let { formatQaShopPrice(it.unitPriceMinor, it.currency) }
            Text(when {
                price == null -> "Preço não informado"
                comparable.any { it.unitPriceMinor != lowest?.unitPriceMinor } -> "A partir de $price"
                else -> price
            }, style = MaterialTheme.typography.bodyLarge)
            Text(status.label, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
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
