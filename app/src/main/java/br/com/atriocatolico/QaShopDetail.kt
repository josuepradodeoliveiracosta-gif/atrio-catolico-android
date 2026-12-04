package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QaShopDetailGallery(product: QaShopProduct, variant: QaShopVariant?) {
    // Never mix pictures of different finishes when the selected variant has its own photo.
    val gallery = variant?.photoKey?.let { listOf(it) }
        ?: (product.detailPhotoKeys + listOfNotNull(product.photoKey)).distinct()
    var photoIndex by rememberSaveable(product.id, variant?.id, gallery) { mutableIntStateOf(0) }
    val photo = photoIndex.coerceIn(0, (gallery.size - 1).coerceAtLeast(0))
    val variantName = variant?.label
    val caption = if (gallery.size > 1) "Foto ilustrativa ${photo + 1} de ${gallery.size}" else "Foto ilustrativa"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        QaShopCatalogPhoto(
            gallery.getOrNull(photo),
            Modifier.fillMaxWidth().height(216.dp).testTag("atrio-qa-shop-gallery-image"),
            description = "${product.name}${variantName?.let { " · $it" }.orEmpty()}",
        )
        if (gallery.isNotEmpty()) {
            Text(caption, Modifier.testTag("atrio-qa-shop-gallery-caption")
                .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (gallery.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = { photoIndex = photo - 1 }, enabled = photo > 0,
                    modifier = Modifier.testTag("atrio-qa-shop-gallery-prev")) { Text("Foto anterior") }
                TextButton(onClick = { photoIndex = photo + 1 }, enabled = photo < gallery.lastIndex,
                    modifier = Modifier.testTag("atrio-qa-shop-gallery-next")) { Text("Próxima foto") }
            }
        }
    }
}

@Composable
internal fun QaShopDetailDescription(product: QaShopProduct) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(product.category, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionTitle(product.name)
        Text(product.description, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QaShopVariantOptions(
    variants: List<QaShopVariant>, selected: String?, enabled: Boolean, onChoose: (QaShopVariant) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Escolha uma variante", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (variant in variants) {
                FilterChip(
                    selected = selected == variant.id,
                    enabled = enabled,
                    onClick = { onChoose(variant) },
                    label = {
                        val suffix = when (variant.availability) {
                            QaShopAvailability.IN_STOCK -> ""
                            QaShopAvailability.OUT_OF_STOCK -> " · Esgotado"
                            QaShopAvailability.UNKNOWN -> " · Estoque não confirmado"
                        }
                        Text(variant.label + suffix)
                    },
                    modifier = Modifier.testTag("atrio-qa-shop-variant-${variant.id}"),
                )
            }
        }
    }
}

@Composable
internal fun QaShopDetailOffer(variant: QaShopVariant?, quote: QaShopQuote?) {
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-qa-shop-detail-offer")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Oferta simulada", style = MaterialTheme.typography.titleMedium)
            if (variant == null) {
                Text("Nenhuma variante selecionada. Escolha uma opção disponível.",
                    Modifier.testTag("atrio-qa-shop-stock"))
            } else {
                Text(formatQaShopPrice(variant.unitPriceMinor, variant.currency),
                    Modifier.testTag("atrio-qa-shop-price"), style = MaterialTheme.typography.headlineSmall)
                Text(variant.availability.label, Modifier.testTag("atrio-qa-shop-stock"))
                if (quote == null) {
                    Text("Frete e prazo indisponíveis para esta variante.",
                        Modifier.testTag("atrio-qa-shop-no-delivery"))
                } else {
                    Text("Frete simulado: ${formatQaShopPrice(quote.shippingMinor, quote.currency)}",
                        Modifier.testTag("atrio-qa-shop-shipping"))
                    Text("Prazo estimado: ${quote.deliveryDays} dias úteis",
                        Modifier.testTag("atrio-qa-shop-delivery"))
                    Text("Total simulado: ${formatQaShopPrice(quote.totalMinor, quote.currency)}",
                        Modifier.testTag("atrio-qa-shop-quote-total"))
                }
            }
        }
    }
}

@Composable
internal fun QaShopDetailFeedback(message: String) {
    Text(message, Modifier.testTag("atrio-qa-shop-checkout-message")
        .semantics { liveRegion = LiveRegionMode.Polite })
}
