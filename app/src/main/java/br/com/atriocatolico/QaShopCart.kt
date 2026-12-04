package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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

@OptIn(ExperimentalLayoutApi::class)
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
    LazyColumn(
        Modifier.fillMaxSize().testTag("atrio-qa-shop-cart"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TextButton(onClick = onBack) { Text("Voltar à Loja") } }
        item { SectionTitle("Carrinho simulado") }
        item { Text("Somente QA. Nenhum pagamento ou pedido real.") }
        if (activeOrder) item {
            Text("Já existe um pedido em andamento.")
            TextButton(onClick = onViewOrder) { Text("Ver pedido simulado") }
        }
        if (lines.isEmpty()) item { Text("Seu carrinho está vazio.") }
        itemsIndexed(lines, key = { _, line -> "${line.productId.length}:${line.productId}${line.variantId}" }) { index, line ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(line.productName, style = MaterialTheme.typography.titleMedium)
                    Text(line.variantName)
                    Text("Quantidade: ${line.quantity}", Modifier.testTag("qa-cart-quantity-$index"))
                    line.quote?.let { Text("${formatQaShopPrice(it.unitPriceMinor, it.currency)} por unidade") }
                    if (line.quote == null) Text(line.stockLabel, Modifier.testTag("qa-cart-stock-$index"))
                    else if (line.quantity > line.availableQuantity) {
                        Text("Somente ${line.availableQuantity} un. em estoque. Reduza a quantidade.",
                            Modifier.testTag("qa-cart-stock-$index"))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { onQuantity(line, line.quantity - 1) },
                            enabled = !checking && line.quantity > 1,
                            modifier = Modifier.testTag("qa-cart-minus-$index")) { Text("Diminuir") }
                        TextButton(onClick = { onQuantity(line, line.quantity + 1) },
                            enabled = !checking && line.quantity < line.availableQuantity,
                            modifier = Modifier.testTag("qa-cart-plus-$index")) { Text("Aumentar") }
                        TextButton(onClick = { onQuantity(line, 0) }, enabled = !checking,
                            modifier = Modifier.testTag("qa-cart-remove-$index")) { Text("Remover") }
                    }
                }
            }
        }
        if (totals != null) item {
            Text("Subtotal: ${formatQaShopPrice(totals.subtotal, "BRL")}", Modifier.testTag("qa-cart-subtotal"))
            Text("Frete simulado: ${formatQaShopPrice(totals.shipping, "BRL")}",
                Modifier.testTag("qa-cart-shipping"))
            Text("Uma entrega, pelo maior frete dos itens. Até ${totals.deliveryDays} dias úteis.")
            Text("Total simulado: ${formatQaShopPrice(totals.total, "BRL")}",
                Modifier.testTag("qa-cart-total"), style = MaterialTheme.typography.titleLarge)
        }
        if (feedback != null) item {
            Text(feedback, Modifier.testTag("qa-cart-feedback").semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (lines.isNotEmpty()) item {
            TextButton(onClick = onRefresh, enabled = !checking) { Text("Atualizar preço e estoque") }
            Button(onClick = onConfirm, enabled = totals != null && !checking && !activeOrder,
                modifier = Modifier.fillMaxWidth().testTag("qa-cart-confirm")) {
                Text(if (checking) "Conferindo preço e estoque…" else "Confirmar pedido de teste")
            }
        }
    }
}
