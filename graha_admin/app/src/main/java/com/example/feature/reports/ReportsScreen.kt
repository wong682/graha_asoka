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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import com.example.GrahaAdminViewModel
import com.example.GrahaUiState
import com.example.core.data.ReportScope
import com.example.core.data.reportRange
import com.example.core.domain.BusinessRules
import com.example.core.domain.DomainResult
import com.example.core.designsystem.GrahaChoiceChip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: GrahaUiState,
    onBack: () -> Unit,
    viewModel: GrahaAdminViewModel,
    onOpenBooking: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenReceipts: () -> Unit,
    onOpenExpenses: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(ReportPeriod.WEEK) }
    var customFrom by remember { mutableLongStateOf(BusinessRules.startOfWibDay(System.currentTimeMillis()) - 6 * GrahaConstants.ONE_DAY_MS) }
    var customTo by remember { mutableLongStateOf(BusinessRules.startOfWibDay(System.currentTimeMillis())) }
    var scope by remember { mutableStateOf(ReportScope.OPERATIONAL) }
    var manage by remember { mutableStateOf(false) }
    var resetHistory by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    val data=state.reportData
    if(data==null) { Column(Modifier.padding(16.dp)) { Text("Data laporan belum dimuat."); TextButton(onClick=onBack){Text("Kembali")} }; return }
    val range = remember(period,customFrom,customTo,data) { reportRange(period,customFrom,customTo) }
    if(manage) {
        AnalyticsDataScreen(state,viewModel,range,{manage=false},onOpenBooking,onOpenOrders,onOpenReceipts,onOpenExpenses,onMessage)
        return
    }
    if(resetHistory) { BookingHistoryResetDialog(range,viewModel,{resetHistory=false},onMessage) }
    val summary = remember(range,scope,data) { data.summary(range,scope) }
    fun export(print:Boolean) {
        if(exporting || scope!=ReportScope.OPERATIONAL) return
        exporting=true
        viewModel.prepareOfficialReport(period,customFrom,customTo) { result ->
            exporting=false
            when(result) {
                is DomainResult.Error -> onMessage(result.message)
                is DomainResult.Success -> runCatching {
                    val file=AnalyticsPdfGenerator.generate(context,result.data,false)
                    if(print) AnalyticsPdfGenerator.printPdf(context,file) else AnalyticsPdfGenerator.sharePdf(context,file)
                }.onFailure { onMessage("Gagal membuat PDF: ${it.message}") }.let { Unit }
            }
        }
    }
    if(picker!=0) {
        val pickerState=rememberDatePickerState(initialSelectedDateMillis=BusinessRules.wibDayStartToDatePickerUtc(if(picker==1) customFrom else customTo))
        DatePickerDialog(onDismissRequest={picker=0},confirmButton={TextButton(onClick={
            val picked=pickerState.selectedDateMillis?.let(BusinessRules::datePickerUtcToWibDayStart)
            if(picked!=null) {
                val f=if(picker==1) picked else customFrom
                val t=if(picker==2) picked else customTo
                if(t<f || t-f>=366*GrahaConstants.ONE_DAY_MS) onMessage("Rentang tanggal harus berurutan dan maksimal 366 hari.")
                else {customFrom=f;customTo=t;picker=0}
            }
        },enabled=pickerState.selectedDateMillis!=null){Text("Pilih")}},dismissButton={TextButton(onClick={picker=0}){Text("Batal")}}) { DatePicker(state=pickerState) }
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
                ReportPeriod.entries.forEach { p ->
                    GrahaChoiceChip(
                        selected = period == p,
                        onClick = { period = p },
                        enabled = !exporting,
                        label = { Text(p.label) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        if(period==ReportPeriod.CUSTOM) item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick={picker=1},enabled=!exporting,modifier=Modifier.weight(1f)) { Text("Dari ${Formatters.wibIsoDate(customFrom)}") }
                OutlinedButton(onClick={picker=2},enabled=!exporting,modifier=Modifier.weight(1f)) { Text("Sampai ${Formatters.wibIsoDate(customTo)}") }
            }
        }
        item {
            Text("Jenis data",style=MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                ReportScope.entries.forEach { f -> GrahaChoiceChip(selected=scope==f,onClick={scope=f},label={Text(f.label)},enabled=!exporting) }
            }
            OutlinedButton(onClick={manage=true},modifier=Modifier.fillMaxWidth(),enabled=!exporting) { Text("Kelola Data Analitik") }
            OutlinedButton(onClick={resetHistory=true},modifier=Modifier.fillMaxWidth(),enabled=!exporting) { Text("Reset Riwayat Booking (Periode)",color=MaterialTheme.colorScheme.error) }
            Text("Pilih periode dahulu, termasuk Custom untuk tanggal/bulan/tahun tertentu.",style=MaterialTheme.typography.labelSmall)
            Text("${Formatters.wibIsoDate(range.from)} — ${Formatters.wibIsoDate(range.toExclusive-1)} • ${scope.label}",style=MaterialTheme.typography.bodySmall)
            if(scope!=ReportScope.OPERATIONAL) InfoNoteBanner("Pratinjau data pengujian. Pilih Operasional untuk mengekspor PDF resmi.")
            else InfoNoteBanner("Data dummy tidak termasuk dalam analitik dan PDF resmi. Data akan dimuat ulang sebelum ekspor.")
        }
        // PDF Export buttons — only official data, refreshed from Supabase on request.
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick={export(false)},enabled=!exporting && scope==ReportScope.OPERATIONAL,
                    modifier=Modifier.weight(1f).height(48.dp).testTag("export_pdf_share_button"),colors=ButtonDefaults.buttonColors(containerColor=GrahaGreen)) {
                    Icon(Icons.Outlined.Share,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(exporting) "Memuat…" else "Bagikan PDF A4")
                }
                OutlinedButton(onClick={export(true)},enabled=!exporting && scope==ReportScope.OPERATIONAL,
                    modifier=Modifier.weight(1f).height(48.dp).testTag("export_pdf_print_button")) {
                    Icon(Icons.Outlined.Print,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text("Cetak A4")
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
