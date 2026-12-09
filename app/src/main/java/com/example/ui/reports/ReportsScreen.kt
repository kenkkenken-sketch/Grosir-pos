package com.example.ui.reports

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.OrderRecord
import com.example.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.util.FormatUtils
import com.example.viewmodel.ChartBarPoint
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.ReportMetrics
import com.example.viewmodel.ReportPeriod

@Composable
fun ReportsScreen(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val metrics by viewModel.reportMetrics.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.reportPeriod.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()

    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Export Summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Laporan Keuntungan", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Rekap laba bersih harian & bulanan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (metrics.orderCount > 0) {
                FilledTonalButton(
                    onClick = {
                        val summary = buildString {
                            appendLine("LAPORAN KEUNTUNGAN ${settings.storeName.uppercase()}")
                            appendLine("Periode (${metrics.period.label}): ${metrics.periodLabel}")
                            appendLine("--------------------------------")
                            appendLine("Transaksi: ${metrics.orderCount} (${metrics.itemsSoldCount} voucher)")
                            appendLine("Total Omzet: ${FormatUtils.formatRupiah(metrics.totalRevenue)}")
                            appendLine("Total Modal: ${FormatUtils.formatRupiah(metrics.totalCost)}")
                            appendLine("Laba Bersih: ${FormatUtils.formatRupiah(metrics.totalProfit)} (${String.format("%.1f", metrics.marginPercent)}%)")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan Laba"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan")
                }
            }
        }

        // Harian / Bulanan Toggle
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            ReportPeriod.entries.forEachIndexed { index, period ->
                SegmentedButton(
                    selected = selectedPeriod == period,
                    onClick = { viewModel.setReportPeriod(period) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ReportPeriod.entries.size),
                    modifier = Modifier.testTag("report_period_${period.name.lowercase()}")
                ) {
                    Text(period.label)
                }
            }
        }

        // Date / Month Switcher Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (selectedPeriod == ReportPeriod.HARIAN) viewModel.shiftSelectedDay(-1)
                    else viewModel.shiftSelectedMonth(-1)
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Sebelumnya")
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = metrics.periodLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = viewModel::resetReportToCurrent,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text(
                        text = if (selectedPeriod == ReportPeriod.HARIAN) "Hari Ini" else "Bulan Ini",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            IconButton(
                onClick = {
                    if (selectedPeriod == ReportPeriod.HARIAN) viewModel.shiftSelectedDay(1)
                    else viewModel.shiftSelectedMonth(1)
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Berikutnya")
            }
        }

        when (val state = ordersState) {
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ProfitSummaryHeroCard(metrics = metrics)
                    }

                    if (metrics.orders.isEmpty()) {
                        item {
                            EmptyIllustrationCard(
                                imageRes = R.drawable.img_empty_reports,
                                title = "Belum Ada Transaksi di Periode Ini",
                                description = "Transaksi yang selesai di Kasir akan otomatis menghitung omzet, modal, dan laba bersih harian maupun bulanan."
                            )
                        }
                    } else {
                        item {
                            ProfitBarChartCard(
                                title = if (selectedPeriod == ReportPeriod.HARIAN) {
                                    "Grafik Laba per Jam (${metrics.periodLabel})"
                                } else {
                                    "Grafik Laba Harian (${metrics.periodLabel})"
                                },
                                bars = metrics.chartBars
                            )
                        }

                        item {
                            CategoryBreakdownCard(metrics = metrics)
                        }

                        if (metrics.topVouchers.isNotEmpty()) {
                            item {
                                TopVouchersCard(metrics = metrics)
                            }
                        }

                        item {
                            Text(
                                text = "Riwayat Transaksi (${metrics.orders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        items(metrics.orders, key = { it.id }) { order ->
                            OrderHistoryCard(
                                order = order,
                                onViewReceipt = { viewModel.openReceipt(order) },
                                onDelete = { deletingOrder = order }
                            )
                        }
                    }
                }
            }
        }
    }

    deletingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { deletingOrder = null },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Hapus catatan transaksi ${order.receiptNumber} dari laporan?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteOrder(order)
                        deletingOrder = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingOrder = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ProfitSummaryHeroCard(metrics: ReportMetrics) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_profit_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Laba Bersih (${metrics.period.label})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Text(
                            text = FormatUtils.formatRupiah(metrics.totalProfit),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${String.format("%.1f", metrics.marginPercent)}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HeroMetricItem(
                        label = "Omzet",
                        value = FormatUtils.formatRupiah(metrics.totalRevenue),
                        textColor = MaterialTheme.colorScheme.onPrimary
                    )
                    HeroMetricItem(
                        label = "Modal (HPP)",
                        value = FormatUtils.formatRupiah(metrics.totalCost),
                        textColor = MaterialTheme.colorScheme.onPrimary
                    )
                    HeroMetricItem(
                        label = "Terjual",
                        value = "${metrics.itemsSoldCount} pcs (${metrics.orderCount}x)",
                        textColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(label: String, value: String, textColor: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor.copy(alpha = 0.78f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun ProfitBarChartCard(
    title: String,
    bars: List<ChartBarPoint>
) {
    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val maxProfit = remember(bars) { bars.maxOfOrNull { it.profit.coerceAtLeast(0L) } ?: 0L }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Puncak: ${FormatUtils.formatRupiah(maxProfit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ProfitGreen
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val step = size.width / count
                val barW = (step * 0.56f).coerceIn(4f, 44f)
                val safeMax = maxProfit.coerceAtLeast(1L).toFloat()

                // Horizontal reference lines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = size.height * (1f - frac)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5f
                    )
                }

                bars.forEachIndexed { idx, point ->
                    val ratio = (point.profit.coerceAtLeast(0L).toFloat() / safeMax).coerceIn(0f, 1f)
                    val barH = if (point.profit > 0L) (size.height * ratio).coerceAtLeast(8f) else 4f
                    val left = idx * step + (step - barW) / 2f
                    val top = size.height - barH
                    drawRoundRect(
                        color = if (point.profit > 0L) barColor else gridColor,
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }

            if (bars.size <= 8) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    bars.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tgl 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Tgl 15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Tgl ${bars.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(metrics: ReportMetrics) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Keuntungan per Kategori Voucher",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            metrics.categoryStats.forEach { stat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(stat.category)
                        Text(
                            text = "${stat.qtySold} pcs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "+${FormatUtils.formatRupiah(stat.profit)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ProfitGreen
                        )
                        Text(
                            text = "Omzet ${FormatUtils.formatRupiah(stat.revenue)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopVouchersCard(metrics: ReportMetrics) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Voucher Terlaris & Laba Tertinggi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            metrics.topVouchers.forEachIndexed { idx, v ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${v.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${v.provider} • ${v.qtySold} pcs terjual",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "+${FormatUtils.formatRupiah(v.profit)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ProfitGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryCard(
    order: OrderRecord,
    onViewReceipt: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.receiptNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${FormatUtils.formatReceiptDateTime(order.createdAt)} • ${order.paymentMethodEnum.label}" +
                            if (order.customerName.isNotBlank()) " • ${order.customerName}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus transaksi",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Omzet: ${FormatUtils.formatRupiah(order.totalAmount)} (${order.totalItemsCount} pcs)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = ProfitGreenContainer,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "Laba Internal: +${FormatUtils.formatRupiah(order.totalProfit)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ProfitGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onViewReceipt,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Struk", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
