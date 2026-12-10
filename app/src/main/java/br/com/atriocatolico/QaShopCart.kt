package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.Serializable

internal const val QA_CART_MAX_QUANTITY = 9

internal data class QaCartLine(
    val productId: String,
    val variantId: String,
    val productName: String,
    val variantName: String,
    val quantity: Int,
    val quote: QaShopQuote?,
    val availableQuantity: Int,
    val stockLabel: String,
) : Serializable

private fun QaShopVariant.availableForQaCart(): Int =
    if (availability == QaShopAvailability.IN_STOCK && currency == "BRL") {
        availableQuantity.coerceIn(0, QA_CART_MAX_QUANTITY)
    } else 0

internal fun qaCartOffer(product: QaShopProduct, variant: QaShopVariant, quantity: Int): QaCartLine {
    val available = variant.availableForQaCart()
    return QaCartLine(
        product.id, variant.id, product.name, variant.label, quantity,
        variant.testQuote().takeIf { available > 0 },
        available, if (available > 0) variant.availability.label else when (variant.availability) {
            QaShopAvailability.IN_STOCK -> "Indisponível no QA"
            else -> variant.availability.label
        }
    )
}

internal fun qaCartRefresh(lines: List<QaCartLine>, catalog: List<QaShopProduct>): ArrayList<QaCartLine> =
    lines.mapTo(ArrayList()) { line ->
        val product = catalog.firstOrNull { it.id == line.productId }
        val variant = product?.variants?.firstOrNull { it.id == line.variantId }
        if (product != null && variant != null) qaCartOffer(product, variant, line.quantity)
        else line.copy(quote = null, availableQuantity = 0, stockLabel = "Variante indisponível")
    }

internal data class QaCartTotals(val subtotal: Long, val shipping: Long, val deliveryDays: Int) {
    val total: Long get() = subtotal + shipping
}

internal fun qaCartTotals(lines: List<QaCartLine>): QaCartTotals? {
    if (lines.isEmpty() || lines.any { it.quote == null || it.quantity !in 1..it.availableQuantity }) return null
    val offers = lines.map { requireNotNull(it.quote) }
    return QaCartTotals(
        lines.zip(offers).sumOf { (line, offer) -> line.quantity * offer.unitPriceMinor },
        offers.maxOf { it.shippingMinor },
        offers.maxOf { it.deliveryDays },
    )
}

// Stock changes that still cover the requested quantity do not change the agreed offer.
internal fun qaCartQuoteChanged(before: List<QaCartLine>, after: List<QaCartLine>): Boolean =
    before.map { it.quote } != after.map { it.quote }

@Composable
internal fun QaShopCart(
    lines: List<QaCartLine>,
    checking: Boolean,
    activeOrder: Boolean,
    feedback: String?,
    onBack: () -> Unit,
    onQuantity: (QaCartLine, Int) -> Unit,
    onConfirm: () -> Unit,
    onRefresh: () -> Unit,
    onViewOrder: () -> Unit,
) {
    val totals = qaCartTotals(lines)
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        Modifier.fillMaxSize().testTag("atrio-qa-shop-cart"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "cart-header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Voltar à Loja")
                }
                Text("Carrinho simulado", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold)
                Text("Somente QA. Nenhum pagamento ou pedido real.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (activeOrder) item(key = "cart-active-order") {
            Surface(shape = RoundedCornerShape(16.dp), color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("Já existe um pedido em andamento.")
                    TextButton(onClick = onViewOrder) { Text("Ver pedido simulado") }
                }
            }
        }
        if (lines.isEmpty()) item(key = "cart-empty") {
            OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Seu carrinho está vazio.", style = MaterialTheme.typography.titleMedium)
                    Text("Escolha um produto na Loja para simular um pedido.",
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        itemsIndexed(lines, key = { _, line -> "line:${line.productId.length}:${line.productId}${line.variantId}" }) { index, line ->
            QaShopCartProduct(line, index, checking, onQuantity)
        }
        if (lines.isNotEmpty()) item(key = "cart-summary") {
            QaShopCartSummary(totals, checking, activeOrder, feedback, onRefresh, onConfirm)
        } else if (feedback != null) item(key = "cart-feedback") {
            QaShopCartFeedback(feedback)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QaShopCartProduct(
    line: QaCartLine, index: Int, checking: Boolean, onQuantity: (QaCartLine, Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth().testTag("qa-cart-line-$index"), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(line.productName, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Text("Variante: ${line.variantName}", style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant)
            line.quote?.let {
                Text("${formatQaShopPrice(it.unitPriceMinor, it.currency)} por unidade",
                    style = MaterialTheme.typography.bodyMedium)
            }
            val stockWarning = when {
                line.quote == null -> line.stockLabel
                line.quantity > line.availableQuantity ->
                    "Somente ${line.availableQuantity} un. em estoque. Reduza a quantidade."
                else -> null
            }
            if (stockWarning != null) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                    color = colors.errorContainer, contentColor = colors.onErrorContainer) {
                    Text(stockWarning, Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("qa-cart-stock-$index"), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Quantidade: ${line.quantity}", Modifier.testTag("qa-cart-quantity-$index")
                .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QaShopQuantityButton("−", "Diminuir quantidade de ${line.variantName}",
                    "qa-cart-minus-$index", !checking && line.quantity > 1) {
                    onQuantity(line, line.quantity - 1)
                }
                QaShopQuantityButton("+", "Aumentar quantidade de ${line.variantName}",
                    "qa-cart-plus-$index", !checking && line.quantity < line.availableQuantity) {
                    onQuantity(line, line.quantity + 1)
                }
                TextButton(onClick = { onQuantity(line, 0) }, enabled = !checking,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("qa-cart-remove-$index")) {
                    Text("Remover")
                }
            }
        }
    }
}

@Composable
private fun QaShopQuantityButton(
    symbol: String, label: String, tag: String, enabled: Boolean, onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag(tag)
            .semantics { contentDescription = label }) {
        Text(symbol, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun QaShopCartSummary(
    totals: QaCartTotals?, checking: Boolean, activeOrder: Boolean, feedback: String?,
    onRefresh: () -> Unit, onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth().testTag("qa-cart-summary"), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Resumo do pedido", Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            if (totals == null) {
                Text("O total será exibido quando todos os itens estiverem disponíveis.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                Text("Subtotal: ${formatQaShopPrice(totals.subtotal, "BRL")}",
                    Modifier.testTag("qa-cart-subtotal"))
                Text("Frete simulado: ${formatQaShopPrice(totals.shipping, "BRL")}",
                    Modifier.testTag("qa-cart-shipping"))
                Text("Uma entrega, pelo maior frete dos itens. Até ${totals.deliveryDays} dias úteis.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                HorizontalDivider(color = colors.outlineVariant)
                Text("Total simulado: ${formatQaShopPrice(totals.total, "BRL")}",
                    Modifier.testTag("qa-cart-total"), style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface, fontWeight = FontWeight.Bold)
            }
            if (feedback != null) QaShopCartFeedback(feedback)
            TextButton(onClick = onRefresh, enabled = !checking) { Text("Atualizar preço e estoque") }
            Button(onClick = onConfirm, enabled = totals != null && !checking && !activeOrder,
                colors = atrioInteractionButtonColors(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("qa-cart-confirm")) {
                Text(if (checking) "Conferindo preço e estoque…" else "Confirmar pedido de teste")
            }
        }
    }
}

@Composable
private fun QaShopCartFeedback(feedback: String) {
    Text(feedback, Modifier.testTag("qa-cart-feedback").semantics { liveRegion = LiveRegionMode.Polite })
}
