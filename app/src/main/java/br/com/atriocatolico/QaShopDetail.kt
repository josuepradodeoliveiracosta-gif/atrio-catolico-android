package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("atrio-qa-shop-gallery-frame"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1.45f)
                    .clip(RoundedCornerShape(12.dp)).testTag("atrio-qa-shop-gallery-image")) {
                    QaShopCatalogPhoto(
                        gallery.getOrNull(photo), Modifier.matchParentSize(),
                        description = "${product.name}${variantName?.let { " · $it" }.orEmpty()}",
                    )
                }
            }
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QaShopDetailHeader(product: QaShopProduct, onBack: () -> Unit, cart: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Voltar ao catálogo")
            }
            cart()
        }
        Text(product.category, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(product.name, Modifier.semantics { heading() }.testTag("atrio-qa-shop-detail-title"),
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun QaShopDetailDescription(product: QaShopProduct) {
    Text(product.description, style = MaterialTheme.typography.bodyMedium)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QaShopVariantOptions(
    variants: List<QaShopVariant>, selected: String?, enabled: Boolean, onChoose: (QaShopVariant) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Escolha uma variante", Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium)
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
                    modifier = Modifier.heightIn(min = 48.dp)
                        .testTag("atrio-qa-shop-variant-${variant.id}"),
                )
            }
        }
    }
}

@Composable
internal fun QaShopDetailOffer(
    variant: QaShopVariant?, quote: QaShopQuote?, action: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth().testTag("atrio-qa-shop-detail-offer"),
        shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Oferta simulada", Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            if (variant == null) {
                Text("Nenhuma variante selecionada. Escolha uma opção disponível.",
                    Modifier.testTag("atrio-qa-shop-stock"))
            } else {
                Text(formatQaShopPrice(variant.unitPriceMinor, variant.currency),
                    Modifier.testTag("atrio-qa-shop-price"),
                    style = MaterialTheme.typography.headlineSmall, color = colors.primary,
                    fontWeight = FontWeight.Bold)
                val available = variant.availability == QaShopAvailability.IN_STOCK
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (available) colors.tertiaryContainer else if (
                        variant.availability == QaShopAvailability.OUT_OF_STOCK
                    ) colors.errorContainer else colors.surfaceVariant,
                    contentColor = if (available) colors.onTertiaryContainer else if (
                        variant.availability == QaShopAvailability.OUT_OF_STOCK
                    ) colors.onErrorContainer else colors.onSurfaceVariant,
                ) {
                    Text(variant.availability.label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("atrio-qa-shop-stock"), style = MaterialTheme.typography.labelLarge)
                }
                if (quote == null) {
                    Text("Frete e prazo indisponíveis para esta variante.",
                        Modifier.testTag("atrio-qa-shop-no-delivery"))
                } else {
                    Text("Frete simulado: ${formatQaShopPrice(quote.shippingMinor, quote.currency)}",
                        Modifier.testTag("atrio-qa-shop-shipping"))
                    Text("Prazo estimado: ${quote.deliveryDays} dias úteis",
                        Modifier.testTag("atrio-qa-shop-delivery"))
                    HorizontalDivider(color = colors.outlineVariant)
                    Text("Total simulado: ${formatQaShopPrice(quote.totalMinor, quote.currency)}",
                        Modifier.testTag("atrio-qa-shop-quote-total"),
                        style = MaterialTheme.typography.titleMedium)
                }
            }
            action()
        }
    }
}

@Composable
internal fun QaShopDetailFeedback(message: String) {
    Text(message, Modifier.testTag("atrio-qa-shop-checkout-message")
        .semantics { liveRegion = LiveRegionMode.Polite })
}
