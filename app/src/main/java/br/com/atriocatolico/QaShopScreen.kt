package br.com.atriocatolico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal enum class QaShopAvailability(val label: String) {
    IN_STOCK("Em estoque"),
    OUT_OF_STOCK("Esgotado"),
    UNKNOWN("Estoque não confirmado")
}

internal data class QaShopVariant(
    val id: String,
    val sku: String,
    val label: String,
    val unitPriceMinor: Long,
    val availability: QaShopAvailability,
    val currency: String = "BRL",
    val shippingMinor: Long = 890,
    val deliveryDays: Int = 5,
    val photoKey: String? = null,
    val availableQuantity: Int = QA_CART_MAX_QUANTITY,
)

internal data class QaShopProduct(
    val id: String,
    val categoryId: String,
    val category: String,
    val name: String,
    val description: String,
    val variants: List<QaShopVariant>,
    val photoKey: String? = null,
    val detailPhotoKeys: List<String> = emptyList(),
)

private object SimulatedQaShopSupplier {
    fun load(revisedOffer: Boolean): List<QaShopProduct> = listOf(
        QaShopProduct("terco", "tercos", "Terços", "Terço de madeira", "Contas de madeira com crucifixo.", listOf(
            QaShopVariant("terco-natural", "TRC-NAT", "Madeira natural", 2990, QaShopAvailability.OUT_OF_STOCK)
        ), photoKey = "terco", detailPhotoKeys = listOf("terco", "terco-detalhe")),
        QaShopProduct("medalha", "medalhas", "Medalhas", "Medalha de São Bento", "Medalha devocional em metal.", listOf(
            QaShopVariant("medalha-prateada", "MED-PRA", "Prateada",
                if (revisedOffer) 2490 else 1990, QaShopAvailability.IN_STOCK, photoKey = "medalha"),
            QaShopVariant("medalha-dourada", "MED-DOU", "Dourada", 2290,
                if (revisedOffer) QaShopAvailability.OUT_OF_STOCK else QaShopAvailability.IN_STOCK,
                shippingMinor = 1190, deliveryDays = 7, photoKey = "medalha-dourada")
        ), photoKey = "medalha"),
        QaShopProduct("oratorio", "lar", "Artigos para o lar", "Oratório de mesa", "Oratório pequeno para uso doméstico.", listOf(
            QaShopVariant("oratorio-natural", "ORA-NAT", "Madeira natural", 4990, QaShopAvailability.UNKNOWN)
        ), photoKey = "oratorio", detailPhotoKeys = listOf("oratorio", "oratorio-detalhe"))
    )
}

internal data class QaShopQuote(
    val unitPriceMinor: Long,
    val shippingMinor: Long,
    val currency: String,
    val deliveryDays: Int
) : java.io.Serializable {
    val totalMinor: Long get() = unitPriceMinor + shippingMinor
}

internal fun formatQaShopPrice(amountMinor: Long, currencyCode: String): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).apply {
        currency = java.util.Currency.getInstance(currencyCode)
    }.format(BigDecimal.valueOf(amountMinor, 2))

internal fun QaShopVariant.testQuote(): QaShopQuote? =
    if (availability == QaShopAvailability.IN_STOCK && availableQuantity > 0 && currency == "BRL") {
        QaShopQuote(unitPriceMinor, shippingMinor, currency, deliveryDays)
    } else null

private enum class QaShopOrderStage(val label: String) {
    PENDING("Aguardando pagamento"),
    REFUSED("Pagamento recusado"),
    SUBMITTED("Pagamento aprovado · enviado ao fornecedor"),
    SHIPPED("Em transporte"),
    DELIVERED("Entregue"),
    CANCELLED("Cancelado · pagamento estornado"),
    RETURN_REQUESTED("Devolução solicitada"),
    REFUNDED("Devolução concluída · pagamento estornado");

    val isClosed: Boolean
        get() = this in setOf(REFUSED, CANCELLED, REFUNDED)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QaShopScreen(
    loadCatalog: (suspend () -> List<QaShopProduct>)? = null,
    showCatalogBack: Boolean = false,
    onClose: () -> Unit
) {
    var orderId by rememberSaveable { mutableStateOf<String?>(null) }
    var orderSummary by rememberSaveable { mutableStateOf("") }
    var supplierSubmission by rememberSaveable { mutableStateOf<String?>(null) }
    var orderStage by rememberSaveable { mutableStateOf(QaShopOrderStage.PENDING) }
    var showOrder by rememberSaveable { mutableStateOf(false) }
    var checkoutMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var addedMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showCart by rememberSaveable { mutableStateOf(false) }
    var cart by rememberSaveable { mutableStateOf(arrayListOf<QaCartLine>()) }
    val checkoutScope = rememberCoroutineScope()
    var confirmation by remember { mutableStateOf<Job?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var attempt by rememberSaveable { mutableStateOf(0) }
    val readCatalog: suspend () -> List<QaShopProduct> = loadCatalog ?: { SimulatedQaShopSupplier.load(revisedOffer = attempt > 0) }
    var refreshedProducts by remember(attempt) { mutableStateOf<List<QaShopProduct>?>(null) }
    val catalog by produceState<Result<List<QaShopProduct>>?>(null, attempt) {
        value = null
        value = try {
            Result.success(readCatalog())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val products = refreshedProducts ?: catalog?.getOrNull().orEmpty()
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var productId by rememberSaveable { mutableStateOf<String?>(null) }
    val product = products.firstOrNull { it.id == productId }
    var selectedVariantId by rememberSaveable(productId) { mutableStateOf<String?>(null) }
    val selectedVariant = product?.variants?.let { variants ->
        if (selectedVariantId == null) variants.firstOrNull()
        else variants.firstOrNull { it.id == selectedVariantId }
    }
    val quote = selectedVariant?.testQuote()
    val catalogState = rememberLazyGridState()
    val goBack: () -> Unit = {
        confirmation?.cancel()
        checkoutMessage = null
        addedMessage = null
        if (showCart) showCart = false
        else if (productId == null) onClose() else productId = null
    }

    val currentOrderId = orderId
    if (showOrder && currentOrderId != null) {
        val closeOrder = { showOrder = false }
        BackHandler(onBack = closeOrder)
        QaShopOrderScreen(orderSummary, orderStage, supplierSubmission, closeOrder) { expected, next ->
            if (orderId == currentOrderId && orderStage == expected) {
                if (next == QaShopOrderStage.SUBMITTED && supplierSubmission == null) {
                    supplierSubmission = "QA-$currentOrderId"
                }
                orderStage = next
            }
        }
        return
    }

    BackHandler(onBack = goBack)
    val openCart = {
        checkoutMessage = null
        showCart = true
    }
    if (showCart) {
        val activeOrder = currentOrderId != null && !orderStage.isClosed
        fun checkCart(accept: Boolean) {
            if (confirming || cart.isEmpty() || (accept && (activeOrder || qaCartTotals(cart) == null))) return
            val snapshot = cart.toList()
            confirming = true
            checkoutMessage = null
            confirmation = checkoutScope.launch {
                try {
                    val latest = readCatalog()
                    // Cancelling on Back must prevent a delayed response creating an order.
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val fresh = qaCartRefresh(snapshot, latest)
                    refreshedProducts = latest
                    cart = fresh
                    val totals = qaCartTotals(fresh)
                    when {
                        totals == null -> checkoutMessage =
                            "Um item ficou indisponível ou não tem estoque suficiente. Ajuste ou remova o item."
                        qaCartQuoteChanged(snapshot, fresh) -> checkoutMessage =
                            "A cotação mudou. Confira os valores e confirme novamente."
                        !accept -> checkoutMessage = "Preço e estoque conferidos."
                        else -> {
                            orderId = java.util.UUID.randomUUID().toString()
                            orderStage = QaShopOrderStage.PENDING
                            supplierSubmission = null
                            val count = fresh.sumOf { it.quantity }
                            orderSummary = "$count un. · Total simulado: ${formatQaShopPrice(totals.total, "BRL")}"
                            cart = arrayListOf()
                            showCart = false
                            showOrder = true
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    checkoutMessage = "Não foi possível conferir o carrinho. Seus itens foram mantidos."
                } finally {
                    confirming = false
                }
            }
        }
        val displayedCart = cart
        QaShopCart(displayedCart, confirming, activeOrder, checkoutMessage, goBack,
            onQuantity = { line, quantity ->
                if (!confirming && quantity >= 0 &&
                    (quantity < line.quantity || quantity <= line.availableQuantity)) {
                    cart = cart.mapNotNullTo(ArrayList()) {
                        if (it == line) {
                            if (quantity == 0) null else it.copy(quantity = quantity)
                        } else it
                    }
                }
            },
            onConfirm = {
                // Reject a queued click from a rendering made before a quote changed.
                if (cart == displayedCart) checkCart(accept = true)
            },
            onRefresh = { checkCart(accept = false) },
            onViewOrder = { showOrder = true },
        )
        return
    }
    if (productId != null && product == null) {
        LazyColumn(
            Modifier.fillMaxSize().testTag("atrio-qa-shop-product"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { TextButton(onClick = goBack) { Text("Voltar ao catálogo") } }
            val result = catalog
            when {
                result == null -> item { CircularProgressIndicator(); Text("Carregando produto") }
                result.isFailure -> item {
                    AtrioLoadError("Não foi possível carregar o produto.", onRetry = { attempt++ })
                }
                else -> item {
                    Text("Este produto não está mais disponível.",
                        Modifier.testTag("atrio-qa-shop-missing-product"))
                }
            }
        }
        return
    }
    if (product != null) {
        LazyColumn(
            Modifier.fillMaxSize().testTag("atrio-qa-shop-product"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "product-header") {
                QaShopDetailHeader(product, goBack) {
                    QaShopCartLink(cart.sumOf { it.quantity }, openCart)
                }
            }
            item(key = "product-gallery") {
                QaShopDetailGallery(product, selectedVariant)
            }
            item(key = "product-description") { QaShopDetailDescription(product) }
            if (product.variants.isNotEmpty()) {
                item(key = "product-variants") {
                    QaShopVariantOptions(product.variants, selectedVariant?.id, !confirming) { variant ->
                        selectedVariantId = variant.id
                        addedMessage = null
                    }
                }
            }
            item(key = "product-offer") {
                QaShopDetailOffer(selectedVariant, quote) {
                    val existing = cart.firstOrNull { it.productId == product.id && it.variantId == selectedVariant?.id }
                    val limit = if (quote != null && selectedVariant != null) {
                        selectedVariant.availableQuantity.coerceIn(0, QA_CART_MAX_QUANTITY)
                    } else 0
                    Button(
                        enabled = limit > (existing?.quantity ?: 0),
                        colors = atrioInteractionButtonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .testTag("atrio-qa-shop-checkout"),
                        onClick = {
                            val variant = selectedVariant ?: return@Button
                            val line = cart.firstOrNull { it.productId == product.id && it.variantId == variant.id }
                            val currentOffer = qaCartOffer(product, variant, 1)
                            if ((line?.quantity ?: 0) >= currentOffer.availableQuantity) return@Button
                            selectedVariantId = variant.id
                            cart = if (line == null) ArrayList(cart + currentOffer)
                            else cart.mapTo(ArrayList()) { if (it == line) it.copy(quantity = it.quantity + 1) else it }
                            addedMessage = "Adicionado ao carrinho."
                        }
                    ) { Text("Adicionar ao carrinho") }
                    if (limit > 0 && (existing?.quantity ?: 0) >= limit) Text("Limite disponível no carrinho.")
                    addedMessage?.let { QaShopDetailFeedback(it) }
                }
            }
            if (currentOrderId != null) item {
                TextButton(onClick = { showOrder = true }) { Text("Ver pedido simulado") }
            }
        }
    } else {
        val refreshCatalog: () -> Unit = {
            if (catalog != null) attempt++
        }
        PullToRefreshBox(
            isRefreshing = attempt > 0 && catalog == null,
            onRefresh = refreshCatalog,
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val twoColumns = maxWidth >= 344.dp && LocalDensity.current.fontScale < 1.35f
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (twoColumns) 2 else 1),
                    modifier = Modifier.fillMaxSize().testTag("atrio-qa-shop-catalog"),
                    state = catalogState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val currentCatalog = catalog
                    // A rota avulsa do demo não tem a barra de navegação.
                    if (showCatalogBack) item(key = "shop-catalog-back", span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = goBack) { Text("Voltar ao Início") }
                    }
                    item(key = "shop-catalog-header", span = { GridItemSpan(maxLineSpan) }) {
                        QaShopCatalogHeader(cart.sumOf { it.quantity }, openCart,
                            onRefresh = if (currentCatalog?.isSuccess == true && products.isNotEmpty()) {
                                refreshCatalog
                            } else null)
                    }
                    if (currentOrderId != null) item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = { showOrder = true }) { Text("Ver pedido simulado") }
                    }
                    when {
                        currentCatalog == null -> item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                CircularProgressIndicator(Modifier.testTag("atrio-qa-shop-loading"))
                                Text("Carregando catálogo")
                            }
                        }
                        currentCatalog.isFailure -> item(span = { GridItemSpan(maxLineSpan) }) {
                            AtrioLoadError("Não foi possível carregar o catálogo.", refreshCatalog)
                        }
                        products.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                            Text("Nenhum produto disponível.")
                        }
                        else -> {
                            val categories = products.distinctBy { it.categoryId }
                            val selectedCategory = category?.takeIf { id -> categories.any { it.categoryId == id } }
                            val matches = qaShopCatalogMatches(products, search, selectedCategory)
                            item(key = "shop-catalog-controls", span = { GridItemSpan(maxLineSpan) }) {
                                QaShopCatalogControls(search, selectedCategory, categories,
                                    // Não deslocar o campo enquanto o teclado está aberto.
                                    onSearchChange = { updated -> search = updated },
                                    onCategoryChange = { updated ->
                                        category = updated
                                        catalogState.requestScrollToItem(0)
                                    })
                            }
                            if (matches.isEmpty()) {
                                item(key = "shop-catalog-no-results", span = { GridItemSpan(maxLineSpan) }) {
                                    Column {
                                        Text("Nenhum produto encontrado.", Modifier.testTag("atrio-qa-shop-no-results"))
                                        TextButton(onClick = {
                                            search = ""
                                            category = null
                                            catalogState.requestScrollToItem(0)
                                        }) { Text("Limpar filtros") }
                                    }
                                }
                            }
                            gridItems(matches, key = { "catalog-product-${it.id}" }) { item ->
                                QaShopCatalogCard(item, twoColumns, onOpen = { productId = item.id })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QaShopCartLink(count: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.testTag("qa-shop-open-cart")) {
        Text("Ver carrinho ($count)")
    }
}

@Composable
private fun QaShopOrderScreen(
    summary: String,
    stage: QaShopOrderStage,
    supplierSubmission: String?,
    onClose: () -> Unit,
    onStageChange: (QaShopOrderStage, QaShopOrderStage) -> Unit
) {
    val actions = when (stage) {
        QaShopOrderStage.PENDING -> listOf(
            "Simular pagamento aprovado" to QaShopOrderStage.SUBMITTED,
            "Simular pagamento recusado" to QaShopOrderStage.REFUSED
        )
        QaShopOrderStage.SUBMITTED -> listOf(
            "Simular despacho" to QaShopOrderStage.SHIPPED,
            "Simular cancelamento com estorno" to QaShopOrderStage.CANCELLED
        )
        QaShopOrderStage.SHIPPED -> listOf("Simular entrega" to QaShopOrderStage.DELIVERED)
        QaShopOrderStage.DELIVERED -> listOf("Solicitar devolução de teste" to QaShopOrderStage.RETURN_REQUESTED)
        QaShopOrderStage.RETURN_REQUESTED -> listOf("Concluir devolução com estorno" to QaShopOrderStage.REFUNDED)
        QaShopOrderStage.REFUSED, QaShopOrderStage.CANCELLED, QaShopOrderStage.REFUNDED -> emptyList()
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("atrio-qa-shop-order"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TextButton(onClick = onClose) { Text("Voltar à Loja") } }
        item { SectionTitle("Pedido simulado") }
        item { Text(summary) }
        item { Text(stage.label, Modifier.testTag("atrio-qa-shop-order-status")) }
        item {
            Text(
                if (supplierSubmission == null) "Envios simulados: 0" else "Envios simulados: 1",
                Modifier.testTag("atrio-qa-shop-submission-count")
            )
        }
        if (supplierSubmission != null && stage == QaShopOrderStage.SUBMITTED) {
            item {
                TextButton(onClick = {
                    onStageChange(QaShopOrderStage.PENDING, QaShopOrderStage.SUBMITTED)
                }) { Text("Repetir confirmação de pagamento") }
            }
        }
        if (stage in setOf(QaShopOrderStage.SHIPPED, QaShopOrderStage.DELIVERED,
                QaShopOrderStage.RETURN_REQUESTED, QaShopOrderStage.REFUNDED)) {
            supplierSubmission?.let { reference -> item { Text("Rastreio fictício: $reference") } }
        }
        items(actions, key = { it.first }) { (label, next) ->
            TextButton(onClick = { onStageChange(stage, next) }) { Text(label) }
        }
    }
}
