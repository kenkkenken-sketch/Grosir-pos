package com.example.ui.receipt

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OrderRecord
import com.example.model.StoreSettings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.FormatUtils
import com.example.util.ReceiptPrinter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptBottomSheet(
    order: OrderRecord,
    settings: StoreSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Struk Pembelian",
                    style = MaterialTheme.typography.headlineSmall
                )
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }

            // Explicit assurance badge: customer receipt never exposes profit/modal
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Mode Struk Pelanggan: Laba & harga modal tidak ditampilkan pada struk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Crisp Thermal Paper Preview (Strictly customer-facing fields only)
            Surface(
                color = Color.White,
                contentColor = Color(0xFF111827),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_receipt_paper")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = settings.storeName.ifBlank { "Toko Voucher Grosir" },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (settings.storeAddress.isNotBlank()) {
                        Text(
                            text = settings.storeAddress,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (settings.storePhone.isNotBlank()) {
                        Text(
                            text = "Telp/WA: ${settings.storePhone}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    DashedDivider()

                    ReceiptRow("No. Struk", order.receiptNumber)
                    ReceiptRow("Tanggal", FormatUtils.formatReceiptDateTime(order.createdAt))
                    if (order.customerName.isNotBlank()) {
                        ReceiptRow("Pembeli", order.customerName)
                    }
                    ReceiptRow("Bayar", order.paymentMethodEnum.label)

                    DashedDivider()

                    order.items.forEach { item ->
                        Text(
                            text = item.productName,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        ReceiptRow(
                            left = "  ${item.quantity} x ${FormatUtils.formatRupiah(item.unitPrice)}",
                            right = FormatUtils.formatRupiah(item.lineSubtotal)
                        )
                    }

                    DashedDivider()

                    ReceiptRow("Subtotal", FormatUtils.formatRupiah(order.subtotal))
                    if (order.discount > 0L) {
                        ReceiptRow("Diskon", "-${FormatUtils.formatRupiah(order.discount)}")
                    }
                    ReceiptRow(
                        left = "TOTAL",
                        right = FormatUtils.formatRupiah(order.totalAmount),
                        bold = true,
                        fontSize = 14
                    )
                    ReceiptRow("Dibayar", FormatUtils.formatRupiah(order.paidAmount))
                    ReceiptRow("Kembali", FormatUtils.formatRupiah(order.changeAmount))

                    DashedDivider()

                    Text(
                        text = settings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }

            // Print / Share / Copy Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        ReceiptPrinter.printReceiptWithAndroidPrintManager(context, order, settings)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("print_receipt_button")
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cetak / PDF")
                }

                OutlinedButton(
                    onClick = {
                        ReceiptPrinter.shareReceiptText(context, order, settings)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_receipt_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan")
                }
            }

            OutlinedButton(
                onClick = {
                    val text = ReceiptPrinter.formatReceiptPlainText(order, settings)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Struk ${order.receiptNumber}", text))
                    Toast.makeText(context, "Teks struk disalin ke clipboard", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("copy_receipt_button")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Salin Teks Struk (Thermal 58mm)")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ReceiptRow(
    left: String,
    right: String,
    bold: Boolean = false,
    fontSize: Int = 12
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = left,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = fontSize.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = right,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = fontSize.sp
        )
    }
}

@Composable
private fun DashedDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = Color(0xFF9CA3AF),
        modifier = Modifier
            .padding(vertical = 4.dp)
            .background(Color.Transparent)
    )
}
