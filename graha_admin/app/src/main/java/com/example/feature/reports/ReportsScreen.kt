package com.example.feature.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaBorder
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.InfoNoteBanner
import com.example.core.designsystem.PreviewModeBanner
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.AnalyticsSummary
import com.example.core.domain.GrahaConstants
import com.example.core.domain.ReportPeriod
import com.example.core.pdf.AnalyticsPdfGenerator

@Composable
fun ReportsScreen(
    state: GrahaUiState,
    onBack: () -> Unit,
    onComputeAnalytics: (ReportPeriod, Long, Long) -> AnalyticsSummary,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(ReportPeriod.WEEK) }
    val customFrom by remember { mutableLongStateOf(System.currentTimeMillis() - 7 * GrahaConstants.ONE_DAY_MS) }
    val customTo by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val summary = remember(period, customFrom, customTo, state.bookings, state.orders, state.orderItems, state.receipts, state.expenses, state.businessSettings, state.blocks) {
        onComputeAnalytics(period, customFrom, customTo)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Analitik & PDF A4", style = MaterialTheme.typography.headlineSmall)
                    Text("Periode WIB • Surplus tercatat (bukan laba akuntansi)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { PreviewModeBanner(visible = state.isPreviewMode) }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ReportPeriod.TODAY, ReportPeriod.WEEK, ReportPeriod.MONTH).forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // PDF Export buttons
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        runCatching {
                            val file = AnalyticsPdfGenerator.generate(context, summary, state.isPreviewMode)
                            AnalyticsPdfGenerator.sharePdf(context, file)
                        }.onFailure { onMessage("Gagal membuat PDF: ${it.message}") }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_share_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                ) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan PDF A4")
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val file = AnalyticsPdfGenerator.generate(context, summary, state.isPreviewMode)
                            AnalyticsPdfGenerator.printPdf(context, file)
                        }.onFailure { onMessage("Gagal mencetak PDF: ${it.message}") }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_print_button")
                ) {
                    Icon(Icons.Outlined.Print, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cetak A4")
                }
            }
        }

        // Financial Card
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Keuangan Tercatat (${summary.periodLabel})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SummaryRow("Penerimaan Aktual Bruto", Formatters.idr(summary.grossReceipts))
                    SummaryRow("Koreksi Audit", Formatters.idrSigned(summary.correctionsTotal))
                    SummaryRow("Penerimaan Aktual Bersih", Formatters.idr(summary.netReceipts))
                    SummaryRow("Total Pengeluaran", Formatters.idr(summary.expensesTotal), valueColor = StatusRedText)
                    HorizontalDivider()
                    SummaryRow(
                        "Surplus / Defisit Tercatat",
                        Formatters.idr(summary.recordedSurplus),
                        valueColor = if (summary.recordedSurplus >= 0) GrahaGreenDark else StatusRedText,
                        bold = true
                    )
                    Text(
                        "Unpaid terpisah: ${summary.unpaidCount} transaksi (${Formatters.idr(summary.unpaidAmount)}) — tidak dihitung dalam surplus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Utilization actual vs booked
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Utilisasi 6 Lapangan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Aktual Bermain", style = MaterialTheme.typography.bodySmall)
                            Text("${"%.1f".format(summary.actualUtilizationPercent)}%", style = MaterialTheme.typography.labelLarge, color = GrahaGreenDark)
                        }
                        LinearProgressIndicator(
                            progress = { (summary.actualUtilizationPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                            color = GrahaGreen
                        )
                        Text("${summary.actualPlayingMinutes} / ${summary.availableCourtMinutes} menit tersedia", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Dipesan (Booked)", style = MaterialTheme.typography.bodySmall)
                            Text("${"%.1f".format(summary.bookedUtilizationPercent)}%", style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(
                            progress = { (summary.bookedUtilizationPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        )
                        Text("${summary.bookedMinutes} menit terjadwal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Busy Hours Chart (Compose Canvas)
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Jam Ramai (Booking per Jam WIB)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val maxCount = (summary.busyHours.maxOfOrNull { it.bookedCount } ?: 1).coerceAtLeast(1)
                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        val count = summary.busyHours.size.coerceAtLeast(1)
                        val barSlot = size.width / count.toFloat()
                        val barW = (barSlot * 0.62f).coerceAtLeast(4f)
                        drawLine(
                            color = GrahaBorder,
                            start = Offset(0f, size.height - 2f),
                            end = Offset(size.width, size.height - 2f),
                            strokeWidth = 2f
                        )
                        summary.busyHours.forEachIndexed { idx, bucket ->
                            val ratio = bucket.bookedCount.toFloat() / maxCount.toFloat()
                            val h = (ratio * (size.height - 16f)).coerceAtLeast(if (bucket.bookedCount > 0) 6f else 0f)
                            val x = idx * barSlot + (barSlot - barW) / 2f
                            if (h > 0f) {
                                drawRoundRect(
                                    color = GrahaGreen,
                                    topLeft = Offset(x, size.height - h - 2f),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${String.format("%02d", state.businessSettings.openingHour)}:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("15:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${String.format("%02d", state.businessSettings.closingHour)}:00 WIB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Booking outcomes
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Statistik Booking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SummaryRow("Total Booking", "${summary.totalBookings}")
                    SummaryRow("Disetujui / Aktif", "${summary.approvedBookings}")
                    SummaryRow("Selesai Bermain", "${summary.completedBookings}")
                    SummaryRow("Dibatalkan", "${summary.cancelledBookings}")
                    SummaryRow("No-Show", "${summary.noShowBookings}")
                }
            }
        }

        // Best sellers
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Produk Terlaris", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (summary.bestSellers.isEmpty()) {
                        Text("Belum ada penjualan produk pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        summary.bestSellers.forEachIndexed { idx, prod ->
                            SummaryRow("${idx + 1}. ${prod.productName} (${prod.qtySold}×)", Formatters.idr(prod.totalRevenue))
                        }
                    }
                }
            }
        }

        item {
            InfoNoteBanner("Surplus tercatat dihitung dari penerimaan aktual bersih setelah koreksi dikurangi pengeluaran. Ini adalah ringkasan operasional, bukan laporan laba rugi akuntansi.")
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
