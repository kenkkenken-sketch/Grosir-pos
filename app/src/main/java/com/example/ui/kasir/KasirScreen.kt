package com.example.ui.kasir

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CartSummary
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.UiState
import com.example.model.VoucherCategory
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.ProviderPill
import com.example.ui.components.StockBadge
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.FormatUtils
import com.example.viewmodel.PosViewModel

@Composable
fun KasirScreen(
    viewModel: PosViewModel,
    onOpenImport: () -> Unit,
    onOpenLowStockTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val lowStockList by viewModel.lowStockProducts.collectAsStateWithLifecycle()
    val cartSummary by viewModel.cartSummary.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.kasirSearch.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.kasirCategory.collectAsStateWithLifecycle()
    val selectedProvider by viewModel.kasirProvider.collectAsStateWithLifecycle()
    val isCheckingOut by viewModel.isCheckingOut.collectAsStateWithLifecycle()

    var showCostPreview by remember { mutableStateOf(true) }
    var showCheckoutSheet by remember { mutableStateOf(false) }

    val cartQtyMap = remember(cartSummary) {
        cartSummary.items.associate { it.product.id to it.quantity }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.storeName.ifBlank { "GrosirPOS Kasir" },
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Kasir Voucher Grosir & Ecer",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (lowStockList.isNotEmpty()) {
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .clickable { onOpenLowStockTab() }
                                .testTag("kasir_low_stock_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = "Stok menipis",
                                    tint = WarningAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${lowStockList.size} Menipis",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = WarningAmber
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showCostPreview = !showCostPreview },
                        modifier = Modifier.testTag("toggle_cost_visibility")
                    ) {
                        Icon(
                            imageVector = if (showCostPreview) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Tampilkan atau sembunyikan harga modal"
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setKasirSearch,
                placeholder = { Text("Cari voucher, kuota, atau provider...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setKasirSearch("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("kasir_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category chips: Semua | Harian | Mingguan | Bulanan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { viewModel.setKasirCategory(null) },
                    label = { Text("Semua") }
                )
                VoucherCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            viewModel.setKasirCategory(if (selectedCategory == cat) null else cat)
                        },
                        label = { Text(cat.label) }
                    )
                }
            }

            // Product catalog list
            when (val state = productsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                is UiState.Success -> {
                    val providers = remember(state.data) {
                        state.data.map { it.provider }.distinct().sorted()
                    }

                    if (providers.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedProvider == null,
                                onClick = { viewModel.setKasirProvider(null) },
                                label = { Text("Semua Provider") }
                            )
                            providers.forEach { provider ->
                                FilterChip(
                                    selected = selectedProvider == provider,
                                    onClick = {
                                        viewModel.setKasirProvider(
                                            if (selectedProvider == provider) null else provider
                                        )
                                    },
                                    label = { Text(provider) }
                                )
                            }
                        }
                    }

                    val filtered = remember(state.data, searchQuery, selectedCategory, selectedProvider) {
                        state.data.filter { product ->
                            product.active &&
                                (selectedCategory == null || product.categoryEnum == selectedCategory) &&
                                (selectedProvider == null || product.provider.equals(selectedProvider, ignoreCase = true)) &&
                                (searchQuery.isBlank() ||
                                    product.name.contains(searchQuery, ignoreCase = true) ||
                                    product.provider.contains(searchQuery, ignoreCase = true) ||
                                    product.sku.contains(searchQuery, ignoreCase = true))
                        }
                    }

                    if (state.data.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyIllustrationCard(
                                imageRes = R.drawable.img_empty_catalog,
                                title = "Katalog Voucher Masih Kosong",
                                description = "Impor daftar harga voucher dari link web atau salin-tempel daftar supplier, otomatis dikategorikan Harian, Mingguan & Bulanan.",
                                actionLabel = "Impor Produk Sekarang",
                                onActionClick = onOpenImport
                            )
                        }
                    } else if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada voucher yang cocok dengan filter.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (cartSummary.totalQty > 0) 104.dp else 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { product ->
                                val qtyInCart = cartQtyMap[product.id] ?: 0
                                KasirProductCard(
                                    product = product,
                                    qtyInCart = qtyInCart,
                                    showCostPreview = showCostPreview,
                                    onIncrement = { delta -> viewModel.addToCart(product, delta) },
                                    onDecrement = { viewModel.addToCart(product, -1) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Cart Summary Bar with Real-time Profit Preview
        AnimatedVisibility(
            visible = cartSummary.totalQty > 0,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCheckoutSheet = true }
                    .testTag("open_checkout_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${cartSummary.totalQty} Voucher • ${FormatUtils.formatRupiah(cartSummary.totalAmount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primaryContainer
                            )
                            Text(
                                text = "Estimasi Laba: ${FormatUtils.formatRupiah(cartSummary.estimatedProfit)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ShoppingCartCheckout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Checkout",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutSheet) {
        CheckoutBottomSheet(
            viewModel = viewModel,
            cartSummary = cartSummary,
            isCheckingOut = isCheckingOut,
            onDismiss = { showCheckoutSheet = false },
            onConfirmOrder = { paidAmount ->
                viewModel.submitOrder(paidAmount)
                showCheckoutSheet = false
            }
        )
    }
}

@Composable
private fun KasirProductCard(
    product: Product,
    qtyInCart: Int,
    showCostPreview: Boolean,
    onIncrement: (Int) -> Unit,
    onDecrement: () -> Unit
) {
    val activeUnitPrice = if (qtyInCart > 0) product.effectiveUnitPrice(qtyInCart) else product.sellPrice
    val unitProfit = activeUnitPrice - product.costPrice

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (qtyInCart > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = product.stock > 0L) { onIncrement(1) }
            .testTag("kasir_product_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProviderPill(product.provider)
                        CategoryBadge(product.categoryEnum)
                        StockBadge(product.stock, product.lowStockThreshold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatRupiah(activeUnitPrice),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (showCostPreview) {
                        Text(
                            text = "Modal ${FormatUtils.formatRupiah(product.costPrice)} • +${FormatUtils.formatRupiah(unitProfit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unitProfit >= 0) ProfitGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (product.hasWholesaleTier()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Harga Grosir ≥${product.wholesaleMinQty} pcs: ${FormatUtils.formatRupiah(product.wholesalePrice)}/pcs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick wholesale qty buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = { onIncrement(5) },
                        enabled = product.stock > qtyInCart,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { onIncrement(10) },
                        enabled = product.stock > qtyInCart,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("+10", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Stepper
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (qtyInCart > 0) {
                        IconButton(
                            onClick = onDecrement,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi")
                        }
                        Text(
                            text = "$qtyInCart",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = { onIncrement(1) },
                        enabled = product.stock > qtyInCart,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckoutBottomSheet(
    viewModel: PosViewModel,
    cartSummary: CartSummary,
    isCheckingOut: Boolean,
    onDismiss: () -> Unit,
    onConfirmOrder: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val customerName by viewModel.customerName.collectAsStateWithLifecycle()
    val paymentMethod by viewModel.paymentMethod.collectAsStateWithLifecycle()
    val discountAmount by viewModel.discountAmount.collectAsStateWithLifecycle()

    var discountText by remember(discountAmount) {
        mutableStateOf(if (discountAmount > 0L) discountAmount.toString() else "")
    }
    var paidText by remember(cartSummary.totalAmount) {
        mutableStateOf(cartSummary.totalAmount.toString())
    }

    val paidAmount = paidText.toLongOrNull() ?: cartSummary.totalAmount
    val changeAmount = (paidAmount - cartSummary.totalAmount).coerceAtLeast(0L)
    val isPaymentSufficient = paymentMethod != PaymentMethod.TUNAI || paidAmount >= cartSummary.totalAmount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ringkasan Pesanan", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = {
                    viewModel.clearCart()
                    onDismiss()
                }) {
                    Text("Kosongkan", color = MaterialTheme.colorScheme.error)
                }
            }

            // Items inside cart
            cartSummary.items.forEach { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.product.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.quantity} x ${FormatUtils.formatRupiah(item.unitPrice)}" +
                                    if (item.wholesaleApplied) " (Grosir)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Laba item: +${FormatUtils.formatRupiah(item.lineProfit)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ProfitGreen
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.addToCart(item.product, -1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi")
                            }
                            Text(
                                text = "${item.quantity}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { viewModel.addToCart(item.product, 1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah")
                            }
                            IconButton(
                                onClick = { viewModel.removeFromCart(item.product.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Internal Profit Calculation Card (Hidden from Printed Receipt!)
            Surface(
                color = ProfitGreenContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_profit_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Estimasi Laba Bersih",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ProfitGreen
                        )
                        Text(
                            text = "${FormatUtils.formatRupiah(cartSummary.estimatedProfit)} (${String.format("%.1f", cartSummary.marginPercent)}%)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ProfitGreen
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total Modal (HPP)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = FormatUtils.formatRupiah(cartSummary.totalCost),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "* Laba hanya tampil di aplikasi & laporan, tidak tercetak di struk.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            // Customer & Discount
            OutlinedTextField(
                value = customerName,
                onValueChange = viewModel::setCustomerName,
                label = { Text("Nama Konter / Pembeli (Opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = discountText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }
                    discountText = digits
                    viewModel.setDiscountAmount(digits.toLongOrNull() ?: 0L)
                },
                label = { Text("Diskon Pesanan (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Payment Method
            Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { viewModel.setPaymentMethod(method) },
                        label = { Text(method.label) }
                    )
                }
            }

            if (paymentMethod == PaymentMethod.TUNAI) {
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { raw -> paidText = raw.filter { it.isDigit() } },
                    label = { Text("Uang Dibayar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Uang Pas" to cartSummary.totalAmount,
                        "50rb" to 50_000L,
                        "100rb" to 100_000L,
                        "200rb" to 200_000L,
                        "500rb" to 500_000L
                    ).forEach { (label, amount) ->
                        FilledTonalButton(
                            onClick = { paidText = amount.toString() },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total Tagihan", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = FormatUtils.formatRupiah(cartSummary.totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (paymentMethod == PaymentMethod.TUNAI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Kembalian", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = FormatUtils.formatRupiah(changeAmount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPaymentSufficient) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                    )
                }
            }

            Button(
                onClick = {
                    val finalPaid = if (paymentMethod == PaymentMethod.TUNAI) paidAmount else cartSummary.totalAmount
                    onConfirmOrder(finalPaid)
                },
                enabled = cartSummary.items.isNotEmpty() && isPaymentSufficient && !isCheckingOut,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_checkout_button")
            ) {
                if (isCheckingOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Bayar & Cetak Struk", style = MaterialTheme.typography.titleMedium)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
