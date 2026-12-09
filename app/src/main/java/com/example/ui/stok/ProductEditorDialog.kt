package com.example.ui.stok

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.model.VoucherCategory
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.util.FormatUtils

@Composable
fun ProductEditorDialog(
    initialProduct: Product?,
    defaultThreshold: Long,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(initialProduct?.name ?: "") }
    var provider by remember { mutableStateOf(initialProduct?.provider ?: "Telkomsel") }
    var category by remember {
        mutableStateOf(initialProduct?.categoryEnum ?: VoucherCategory.HARIAN)
    }
    var sku by remember { mutableStateOf(initialProduct?.sku ?: "") }
    var costText by remember { mutableStateOf(initialProduct?.costPrice?.toString() ?: "") }
    var sellText by remember { mutableStateOf(initialProduct?.sellPrice?.toString() ?: "") }
    var wholesaleText by remember {
        mutableStateOf(
            if ((initialProduct?.wholesalePrice ?: 0L) > 0L) initialProduct!!.wholesalePrice.toString() else ""
        )
    }
    var minQtyText by remember {
        mutableStateOf((initialProduct?.wholesaleMinQty ?: 10L).toString())
    }
    var stockText by remember { mutableStateOf((initialProduct?.stock ?: 20L).toString()) }
    var thresholdText by remember {
        mutableStateOf((initialProduct?.lowStockThreshold ?: defaultThreshold).toString())
    }

    val costVal = costText.toLongOrNull() ?: 0L
    val sellVal = sellText.toLongOrNull() ?: 0L
    val unitProfit = sellVal - costVal

    val providers = listOf("Telkomsel", "Indosat", "XL", "Axis", "Tri", "Smartfren", "Lainnya")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialProduct == null) "Tambah Voucher Baru" else "Edit Produk Voucher",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Voucher *") },
                    placeholder = { Text("cth: Telkomsel 3GB 3 Hari") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input")
                )

                Text("Kategori Masa Aktif", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VoucherCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Text("Provider", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    providers.forEach { p ->
                        FilterChip(
                            selected = provider.equals(p, ignoreCase = true),
                            onClick = { provider = p },
                            label = { Text(p) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Modal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_cost_input")
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Jual (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_sell_input")
                    )
                }

                Surface(
                    color = ProfitGreenContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Laba Ecer / pcs: ${FormatUtils.formatRupiah(unitProfit)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (unitProfit >= 0L) ProfitGreen else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wholesaleText,
                        onValueChange = { wholesaleText = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Grosir") },
                        placeholder = { Text("Opsional") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minQtyText,
                        onValueChange = { minQtyText = it.filter { c -> c.isDigit() } },
                        label = { Text("Min Qty Grosir") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                        label = { Text("Stok Saat Ini") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it.filter { c -> c.isDigit() } },
                        label = { Text("Batas Alert Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("Kode SKU (Opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val product = Product(
                        id = initialProduct?.id ?: "",
                        userId = initialProduct?.userId ?: "",
                        name = name.trim(),
                        provider = provider.ifBlank { "Lainnya" },
                        category = category.name,
                        sku = sku.trim(),
                        costPrice = costVal,
                        sellPrice = sellVal,
                        wholesalePrice = wholesaleText.toLongOrNull() ?: 0L,
                        wholesaleMinQty = (minQtyText.toLongOrNull() ?: 10L).coerceAtLeast(1L),
                        stock = stockText.toLongOrNull() ?: 0L,
                        lowStockThreshold = thresholdText.toLongOrNull() ?: defaultThreshold,
                        active = true
                    )
                    onSave(product)
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
