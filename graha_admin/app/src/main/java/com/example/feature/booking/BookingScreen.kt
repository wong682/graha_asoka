package com.example.feature.booking

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.core.designsystem.GrahaChoiceChip as FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.core.data.BookingEntity
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.PreviewModeBanner
import com.example.core.designsystem.StatusAmberBg
import com.example.core.designsystem.StatusAmberText
import com.example.core.designsystem.StatusBlueBg
import com.example.core.designsystem.StatusBlueText
import com.example.core.designsystem.StatusEmeraldBg
import com.example.core.designsystem.StatusEmeraldText
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.designsystem.StatusSlateBg
import com.example.core.designsystem.StatusSlateText
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.DomainResult
import com.example.core.domain.GrahaConstants
import com.example.core.domain.PaymentStatus
import com.example.core.domain.SessionStatus

@Composable
fun BookingScreen(
    state: GrahaUiState,
    onSelectDayOffset: (Int) -> Unit,
    onRefresh: () -> Unit,
    onCreateWalkIn: (
        name: String,
        phone: String,
        court: String,
        startHour: Int,
        duration: Int,
        onResult: (DomainResult<BookingEntity>) -> Unit
    ) -> Unit,
    onAddBlock: (
        court: String,
        startDay: Long,
        endDay: Long,
        reason: String,
        onResult: (DomainResult<com.example.core.data.CourtBlockEntity>) -> Unit
    ) -> Unit,
    onRemoveBlock: (String) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit,
    onCancel: (String, String) -> Unit,
    onReschedule: (String, String, Int, (DomainResult<BookingEntity>) -> Unit) -> Unit,
    onStartSession: (String) -> Unit,
    onEndSession: (String) -> Unit,
    onExtendSession: (String, Int) -> Unit,
    onMarkNoShow: (String) -> Unit,
    onConfirmPayment: (String) -> Unit
) {
    var viewTab by remember { mutableIntStateOf(0) } // 0=Daftar, 1=Matriks, 2=Riwayat
    var statusFilter by remember { mutableStateOf("SEMUA") }
    var historyLimit by remember { mutableIntStateOf(20) }
    var showWalkIn by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var rejectTarget by remember { mutableStateOf<BookingEntity?>(null) }
    var cancelTarget by remember { mutableStateOf<BookingEntity?>(null) }
    var rescheduleTarget by remember { mutableStateOf<BookingEntity?>(null) }
    var extendTarget by remember { mutableStateOf<BookingEntity?>(null) }

    val selectedDayStart = BusinessRules.startOfWibDay(System.currentTimeMillis()) +
        state.selectedScheduleDayOffset * GrahaConstants.ONE_DAY_MS
    val selectedDayEnd = selectedDayStart + GrahaConstants.ONE_DAY_MS

   
    val dayBookings = state.bookings.filter {
        it.startAtMillis in selectedDayStart until selectedDayEnd
    }

    val dayBlocks = state.blocks.filter {
        it.active &&
        it.startAtMillis < selectedDayEnd &&
        it.endAtMillis > selectedDayStart
    }


    val filteredBookings = dayBookings.filter { b ->
        when (statusFilter) {
            "PENDING" -> b.status == BookingStatus.PENDING_APPROVAL
            "PLAYING" -> b.sessionStatus == SessionStatus.PLAYING
            "UNPAID" -> b.paymentStatus == PaymentStatus.UNPAID && b.status in setOf(BookingStatus.APPROVED, BookingStatus.COMPLETED)
            else -> true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showWalkIn = true },
                containerColor = GrahaGreen,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_walk_in")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah walk-in")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Booking & Jadwal", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            Formatters.wibDayDate(selectedDayStart),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showBlockDialog = true }, modifier = Modifier.testTag("block_court_button")) {
                        Icon(Icons.Outlined.Block, contentDescription = "Nonaktifkan lapangan")
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh jadwal")
                    }
                }
            }

            item { PreviewModeBanner(visible = state.isPreviewMode) }

            // Day selector strip (Hari ini .. +20 inclusive per v3.2)
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (0..GrahaConstants.DEFAULT_BOOKING_HORIZON_DAYS).forEach { offset ->
                        val dayMs = BusinessRules.startOfWibDay(System.currentTimeMillis()) + offset * GrahaConstants.ONE_DAY_MS
                        val label = when (offset) {
                            0 -> "Hari Ini"
                            1 -> "Besok"
                            else -> Formatters.wibDate(dayMs).substringBeforeLast(" ")
                        }
                        FilterChip(
                            selected = state.selectedScheduleDayOffset == offset,
                            onClick = { onSelectDayOffset(offset) },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Segmented Daftar / Matriks 6 Lapangan / Riwayat
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = viewTab == 0,
                        onClick = { viewTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 3)
                    ) { Text("Daftar (${dayBookings.size})", maxLines = 1) }
                    SegmentedButton(
                        selected = viewTab == 1,
                        onClick = { viewTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 3)
                    ) { Text("Matriks", maxLines = 1) }
                    SegmentedButton(
                        selected = viewTab == 2,
                        onClick = { viewTab = 2 },
                        shape = SegmentedButtonDefaults.itemShape(2, 3)
                    ) { Text("Riwayat", maxLines = 1) }
                }
            }

            if (viewTab == 0) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("SEMUA" to "Semua", "PENDING" to "Menunggu", "PLAYING" to "Bermain", "UNPAID" to "Unpaid").forEach { (k, lbl) ->
                            FilterChip(
                                selected = statusFilter == k,
                                onClick = { statusFilter = k },
                                label = { Text(lbl) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                if (dayBlocks.isNotEmpty()) {
                    items(dayBlocks, key = { "blk-${it.id}" }) { blk ->
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusPill("Nonaktif • Lap ${blk.courtCode}", StatusRedBg, StatusRedText)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${BusinessRules.formatEventDateRangeWib(blk.startAtMillis, blk.endAtMillis)} — ${blk.reason}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { onRemoveBlock(blk.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Aktifkan kembali lapangan", tint = StatusRedText)
                                }
                            }
                        }
                    }
                }

                if (filteredBookings.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum ada booking pada filter ini",
                            description = "Tekan tombol + untuk menambah booking walk-in atau ganti tanggal.",
                            icon = Icons.Outlined.CalendarMonth
                        )
                    }
                } else {
                    items(filteredBookings, key = { it.id }) { b ->
                        BookingItemCard(
                            b = b,
                            isDummy = state.reportData?.let { it.isDummy(it.bookingRoot(b.id)) } == true,
                            graceMinutes = state.businessSettings.graceMinutes,
                            onApprove = { onApprove(b.id) },
                            onReject = { rejectTarget = b },
                            onCancel = { cancelTarget = b },
                            onReschedule = { rescheduleTarget = b },
                            onStart = { onStartSession(b.id) },
                            onEnd = { onEndSession(b.id) },
                            onExtend = { extendTarget = b },
                            onNoShow = { onMarkNoShow(b.id) },
                            onConfirmPayment = { onConfirmPayment(b.id) }
                        )
                    }
                }
            } else if (viewTab == 1) {
                // 6-Court Matrix View (Horizontal scrollable hours x 6 courts)
                item {
                    CourtScheduleMatrix(
                        openingHour = state.businessSettings.openingHour,
                        closingHour = state.businessSettings.closingHour,
                        dayStartMillis = selectedDayStart,
                        bookings = dayBookings,
                        blocks = dayBlocks
                    )
                }
            } else {
                // Full Booking History (all dates, newest first, paginated)
                val allSorted = state.bookings.sortedByDescending { it.startAtMillis }
                val shown = allSorted.take(historyLimit)
                if (shown.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum ada riwayat booking",
                            description = "Seluruh transaksi booking lintas tanggal akan tersimpan di sini.",
                            icon = Icons.Outlined.CalendarMonth
                        )
                    }
                } else {
                    items(shown, key = { "hist-${it.id}" }) { b ->
                        BookingItemCard(
                            b = b,
                            isDummy = state.reportData?.let { it.isDummy(it.bookingRoot(b.id)) } == true,
                            graceMinutes = state.businessSettings.graceMinutes,
                            onApprove = { onApprove(b.id) },
                            onReject = { rejectTarget = b },
                            onCancel = { cancelTarget = b },
                            onReschedule = { rescheduleTarget = b },
                            onStart = { onStartSession(b.id) },
                            onEnd = { onEndSession(b.id) },
                            onExtend = { extendTarget = b },
                            onNoShow = { onMarkNoShow(b.id) },
                            onConfirmPayment = { onConfirmPayment(b.id) }
                        )
                    }
                    if (allSorted.size > historyLimit) {
                        item {
                            OutlinedButton(
                                onClick = { historyLimit += 20 },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Muat lebih banyak (${shown.size}/${allSorted.size})")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWalkIn) {
        WalkInBookingDialog(
            settings = state.businessSettings,
            selectedDayStartMillis = selectedDayStart,
            existingBookings = state.bookings,
            existingBlocks = state.blocks,
            onDismiss = { showWalkIn = false },
            onSubmit = onCreateWalkIn
        )
    }
    if (showBlockDialog) {
        BlockCourtDialog(
            selectedDayStartMillis = selectedDayStart,
            onDismiss = { showBlockDialog = false },
            onSubmit = onAddBlock
        )
    }
    rejectTarget?.let { target ->
        ReasonInputDialog(
            title = "Tolak Booking ${target.publicRef}",
            label = "Alasan penolakan (wajib)",
            confirmText = "Tolak & Lepas Slot",
            onDismiss = { rejectTarget = null },
            onSubmit = { reason -> onReject(target.id, reason) }
        )
    }
    cancelTarget?.let { target ->
        ReasonInputDialog(
            title = "Batalkan Booking ${target.publicRef}",
            label = "Alasan pembatalan",
            confirmText = "Batalkan Booking",
            onDismiss = { cancelTarget = null },
            onSubmit = { reason -> onCancel(target.id, reason) }
        )
    }
    rescheduleTarget?.let { target ->
        RescheduleBookingDialog(
            booking = target,
            settings = state.businessSettings,
            existingBookings = state.bookings,
            existingBlocks = state.blocks,
            onDismiss = { rescheduleTarget = null },
            onSubmit = { court, hour, cb -> onReschedule(target.id, court, hour, cb) }
        )
    }
    extendTarget?.let { target ->
        ExtendSessionDialog(
            booking = target,
            onDismiss = { extendTarget = null },
            onSubmit = { extra -> onExtendSession(target.id, extra) }
        )
    }
}

@Composable
private fun BookingItemCard(
    b: BookingEntity,
    isDummy: Boolean,
    graceMinutes: Int,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onCancel: () -> Unit,
    onReschedule: () -> Unit,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onExtend: () -> Unit,
    onNoShow: () -> Unit,
    onConfirmPayment: () -> Unit
) {
    val now = System.currentTimeMillis()
    val pastGrace = BusinessRules.isPastGracePeriod(b.startAtMillis, now, graceMinutes)
    val (resBg, resFg) = when (b.status) {
        BookingStatus.PENDING_APPROVAL -> StatusAmberBg to StatusAmberText
        BookingStatus.APPROVED -> StatusBlueBg to StatusBlueText
        BookingStatus.COMPLETED -> StatusEmeraldBg to StatusEmeraldText
        else -> StatusSlateBg to StatusSlateText
    }
    val (payBg, payFg) = when (b.paymentStatus) {
        PaymentStatus.PAID -> StatusEmeraldBg to StatusEmeraldText
        PaymentStatus.UNPAID -> StatusRedBg to StatusRedText
        PaymentStatus.VOID -> StatusSlateBg to StatusSlateText
    }

    GrahaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = GrahaGreenSoft) {
                        Text(
                            "Lap ${b.courtCode}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = GrahaGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(Formatters.idr(b.rentAmount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Text(b.publicRef, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(b.source.label, StatusSlateBg, StatusSlateText)
                if(isDummy) StatusPill("Dummy",StatusAmberBg,StatusAmberText)
            }

            Text(b.customerName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "${Formatters.wibTimeRange(b.startAtMillis, b.endAtMillis)} • Tarif snapshot ${Formatters.idr(b.rateSnapshot)}/jam",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 3 strictly separated status badges per v3.2!
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(b.status.label, resBg, resFg)
                StatusPill("Sesi: ${b.sessionStatus.label}", StatusSlateBg, StatusSlateText)
                StatusPill(b.paymentStatus.label, payBg, payFg)
            }

            if (!b.rejectionReason.isNullOrBlank()) {
                Text(
                    "Catatan: ${b.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusRedText
                )
            }

            // Action Buttons based on state machine
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (b.status == BookingStatus.PENDING_APPROVAL) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                    ) { Text("Setujui") }
                    OutlinedButton(onClick = onReject, modifier = Modifier.height(48.dp)) { Text("Tolak") }
                }
                if (b.status == BookingStatus.APPROVED && b.sessionStatus == SessionStatus.NOT_STARTED) {
                    Button(
                        onClick = onStart,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mulai Sesi")
                    }
                    OutlinedButton(onClick = onReschedule, modifier = Modifier.height(48.dp)) { Text("Reschedule") }
                    if (pastGrace) {
                        OutlinedButton(onClick = onNoShow, modifier = Modifier.height(48.dp)) { Text("No-Show") }
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.height(48.dp)) { Text("Batalkan") }
                }
                if (b.sessionStatus == SessionStatus.PLAYING) {
                    Button(
                        onClick = onEnd,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRedText)
                    ) {
                        Icon(Icons.Outlined.Stop, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Akhiri Sesi")
                    }
                    OutlinedButton(onClick = onExtend, modifier = Modifier.height(48.dp)) { Text("Extend") }
                }
                if (b.paymentStatus == PaymentStatus.UNPAID && b.status in setOf(BookingStatus.APPROVED, BookingStatus.COMPLETED)) {
                    OutlinedButton(
                        onClick = onConfirmPayment,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Payments, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Terima Uang")
                    }
                }
            }
        }
    }
}

@Composable
private fun CourtScheduleMatrix(
    openingHour: Int,
    closingHour: Int,
    dayStartMillis: Long,
    bookings: List<BookingEntity>,
    blocks: List<com.example.core.data.CourtBlockEntity>
) {
    GrahaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Jam", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                GrahaConstants.COURT_CODES.forEach { code ->
                    Text("Lap $code", modifier = Modifier.width(74.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            (openingHour until closingHour).forEach { hour ->
                val slotStart = BusinessRules.wibMillisAt(dayStartMillis, hour)
                val slotEnd = slotStart + GrahaConstants.ONE_HOUR_MS
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        String.format("%02d:00", hour),
                        modifier = Modifier.width(56.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GrahaConstants.COURT_CODES.forEach { code ->
                        val booking = bookings.firstOrNull {
                            it.courtCode == code &&
                                it.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED, BookingStatus.COMPLETED) &&
                                BusinessRules.hasIntervalOverlap(it.startAtMillis, it.endAtMillis, slotStart, slotEnd)
                        }
                        val block = blocks.firstOrNull {
                            it.courtCode == code && BusinessRules.hasIntervalOverlap(it.startAtMillis, it.endAtMillis, slotStart, slotEnd)
                        }
                        val (bg, fg, label) = when {
                            block != null -> Triple(StatusRedBg, StatusRedText, "Blok")
                            booking?.sessionStatus == SessionStatus.PLAYING -> Triple(StatusEmeraldBg, StatusEmeraldText, "Main")
                            booking?.status == BookingStatus.PENDING_APPROVAL -> Triple(StatusAmberBg, StatusAmberText, "Pending")
                            booking != null -> Triple(StatusBlueBg, StatusBlueText, booking.customerName.substringBefore(" ").take(6))
                            else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Kosong")
                        }
                        Box(
                            modifier = Modifier
                                .width(74.dp)
                                .height(34.dp)
                                .background(bg, RoundedCornerShape(8.dp))
                                .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
