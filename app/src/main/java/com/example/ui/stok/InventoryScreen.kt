package com.example.ui.stok

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Product
import com.example.model.UiState
import com.example.model.VoucherCategory
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.ProviderPill
import com.example.ui.components.StockBadge
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.FormatUtils
import com.example.util.LowStockNotifier
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.StokFilter

@Composable
fun InventoryScreen(
    viewModel: PosViewModel,
    showImportSheet: Boolean,
    onToggleImportSheet: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val lowStockList by viewModel.lowStockProducts.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.stokSearch.collectAsStateWithLifecycle()
    val stokFilter by viewModel.stokFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.stokCategory.collectAsStateWithLifecycle()

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }
    var hasNotifPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted && lowStockList.isNotEmpty()) {
            LowStockNotifier.notifyLowStock(context, lowStockList)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Primary Action Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Produk & Stok", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Katalog grosir & kontrol stok otomatis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onToggleImportSheet(true) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.testTag("open_import_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Impor")
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.testTag("add_product_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        // Low-stock banner + Notification permission CTA
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Surface(
                color = WarningAmberContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = WarningAmber
                        )
                        Text(
                            text = "Aktifkan izin notifikasi untuk peringatan otomatis stok menipis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    ) {
                        Text("Aktifkan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (lowStockList.isNotEmpty()) {
            Surface(
                color = WarningAmberContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("stok_low_alert_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${lowStockList.size} produk memiliki stok menipis atau habis!",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarningAmber
                        )
                    }
                    TextButton(
                        onClick = { viewModel.setStokFilter(StokFilter.LOW_STOCK) }
                    ) {
                        Text("Lihat", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Search
        OutlinedTextField(
            value = searchQuery,
            onValueChange = viewModel::setStokSearch,
            placeholder = { Text("Cari nama voucher, SKU, atau provider...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setStokSearch("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Stock status & Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StokFilter.entries.forEach { filter ->
                FilterChip(
                    selected = stokFilter == filter,
                    onClick = { viewModel.setStokFilter(filter) },
                    label = { Text(filter.label) }
                )
            }
            VoucherCategory.entries.forEach { cat ->
                FilterChip(
                    selected = categoryFilter == cat,
                    onClick = {
                        viewModel.setStokCategory(if (categoryFilter == cat) null else cat)
                    },
                    label = { Text(cat.label) }
                )
            }
        }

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
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = remember(state.data, searchQuery, stokFilter, categoryFilter) {
                    state.data.filter { product ->
                        val matchesFilter = when (stokFilter) {
                            StokFilter.ALL -> true
                            StokFilter.LOW_STOCK -> product.stock <= product.lowStockThreshold && product.stock > 0L
                            StokFilter.OUT_OF_STOCK -> product.stock <= 0L
                        }
                        val matchesCat = categoryFilter == null || product.categoryEnum == categoryFilter
                        val matchesSearch = searchQuery.isBlank() ||
                            product.name.contains(searchQuery, ignoreCase = true) ||
                            product.provider.contains(searchQuery, ignoreCase = true) ||
                            product.sku.contains(searchQuery, ignoreCase = true)
                        matchesFilter && matchesCat && matchesSearch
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
                            title = "Belum Ada Produk Voucher",
                            description = "Tambahkan produk secara manual atau impor cepat dari URL web / salin-tempel daftar harga supplier.",
                            actionLabel = "Impor Web / Salin-Tempel",
                            onActionClick = { onToggleImportSheet(true) }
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
                            text = "Tidak ada produk pada filter ini.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            InventoryProductCard(
                                product = product,
                                onQuickRestock = { delta -> viewModel.adjustProductStock(product, delta) },
                                onEdit = { editingProduct = product },
                                onDelete = { deletingProduct = product }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ProductEditorDialog(
            initialProduct = null,
            defaultThreshold = settings.defaultLowStockThreshold,
            onDismiss = { showCreateDialog = false },
            onSave = { newProduct ->
                viewModel.saveProduct(null, newProduct) {
                    showCreateDialog = false
                }
            }
        )
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            initialProduct = prod,
            defaultThreshold = settings.defaultLowStockThreshold,
            onDismiss = { editingProduct = null },
            onSave = { updated ->
                viewModel.saveProduct(prod.id, updated) {
                    editingProduct = null
                }
            }
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Hapus Produk?") },
            text = { Text("Yakin ingin menghapus '${prod.name}' dari katalog?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProduct(prod)
                        deletingProduct = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showImportSheet) {
        ImportCatalogSheet(
            viewModel = viewModel,
            onDismiss = { onToggleImportSheet(false) }
        )
    }
}

@Composable
private fun InventoryProductCard(
    product: Product,
    onQuickRestock: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val unitProfit = product.sellPrice - product.costPrice

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    Text(
                        text = "Batas Alert: ${product.lowStockThreshold} pcs" +
                            if (product.sku.isNotBlank()) " • SKU: ${product.sku}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit produk", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus produk",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Modal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FormatUtils.formatRupiah(product.costPrice), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Column {
                    Text("Jual Ecer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FormatUtils.formatRupiah(product.sellPrice), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Grosir", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (product.hasWholesaleTier()) {
                            "${FormatUtils.formatRupiah(product.wholesalePrice)} (≥${product.wholesaleMinQty})"
                        } else "-",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Laba/pcs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FormatUtils.formatRupiah(unitProfit),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (unitProfit >= 0L) ProfitGreen else MaterialTheme.colorScheme.error
                    )
                }
            }

            // Quick restock actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Restok Cepat:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(10L to "+10", 50L to "+50", 100L to "+100").forEach { (delta, label) ->
                    FilledTonalButton(
                        onClick = { onQuickRestock(delta) },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
