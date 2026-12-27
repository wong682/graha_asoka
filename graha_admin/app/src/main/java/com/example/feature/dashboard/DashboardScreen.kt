package com.example.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.R
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.MediaImage
import com.example.core.designsystem.MetricTile
import com.example.core.designsystem.PreviewModeBanner
import com.example.core.designsystem.SectionHeader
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
import com.example.core.domain.CourtOccupancy
import com.example.core.domain.GrahaConstants
import com.example.core.domain.OrderStatus
import com.example.core.domain.SessionStatus

@Composable
fun DashboardScreen(
    state: GrahaUiState,
    onRefresh: () -> Unit,
    onOpenBookings: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenReceipts: () -> Unit,
    onOpenReports: () -> Unit,
    onApproveBooking: (String) -> Unit,
    onSimulateOrderDing: () -> Unit
) {
    val d = state.dashboard
    val now = System.currentTimeMillis()
    val pendingList = state.bookings
        .filter { it.status == BookingStatus.PENDING_APPROVAL && it.startAtMillis > now }
        .take(3)
    val activeOrders = state.orders
        .filter { it.status == OrderStatus.WAITING || it.status == OrderStatus.PROCESSING }
        .take(3)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.adminProfile.displayName.ifBlank { "Graha Admin" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.wibDayDate(now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("dashboard_refresh_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Perbarui jadwal & expiry")
                }
            }
        }

        item {
            PreviewModeBanner(visible = state.isPreviewMode)
            if(state.reportData?.dummyRoots?.isNotEmpty() == true) Text("Keuangan dan unpaid hanya operasional. Antrean serta okupansi aktual tetap menampilkan data uji yang aktif.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Compact Arena Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                MediaImage(
                    imageRef = state.websiteSettings.heroImageRef,
                    fallbackRes = R.drawable.img_gor_hero,
                    contentDescription = "Foto GOR Badminton Graha Asoka",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.25f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        label = "Jam ${String.format("%02d", state.businessSettings.openingHour)}:00–${String.format("%02d", state.businessSettings.closingHour)}:00 WIB",
                        backgroundColor = GrahaGreen,
                        contentColor = Color.White
                    )
                    Text(
                        text = "Penerimaan Bersih Hari Ini",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = Formatters.idr(d.todayNetRevenue),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2x2 Key Operational Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Pending Booking",
                        value = "${d.pendingBookingsCount}",
                        helper = "Perlu konfirmasi",
                        icon = Icons.Outlined.PendingActions,
                        iconBg = StatusAmberBg,
                        iconTint = StatusAmberText,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBookings
                    )
                    MetricTile(
                        label = "Order Aktif",
                        value = "${d.activeOrdersCount}",
                        helper = "${d.waitingOrdersCount} Menunggu",
                        icon = Icons.Outlined.RestaurantMenu,
                        iconBg = StatusBlueBg,
                        iconTint = StatusBlueText,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenOrders
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Lapangan Aktif",
                        value = "${d.activeCourtsCount} / ${d.totalCourts}",
                        helper = "Sedang dipakai kini",
                        icon = Icons.Outlined.SportsTennis,
                        iconBg = GrahaGreenSoft,
                        iconTint = GrahaGreenDark,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBookings
                    )
                    MetricTile(
                        label = "Belum Dibayar",
                        value = "${d.unpaidCount}",
                        helper = Formatters.idr(d.unpaidTotal),
                        icon = Icons.Outlined.WarningAmber,
                        iconBg = StatusRedBg,
                        iconTint = StatusRedText,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenReceipts
                    )
                }
            }
        }

        // Quick actions row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenBookings,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_walkin_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Jadwal / Walk-in", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onSimulateOrderDing,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_sim_order_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tes Order Ding", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Live 6-Court Occupancy Grid (current moment; does not block future!)
        item {
            SectionHeader(
                title = "Okupansi 6 Lapangan Kini",
                subtitle = "Kosong / Dipesan / Sedang Dipakai • tidak memblokir jam masa depan",
                trailing = {
                    OutlinedButton(onClick = onOpenBookings, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Text("Jadwal")
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GrahaConstants.COURT_CODES.chunked(3).forEach { rowCodes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCodes.forEach { code ->
                            val playing = state.bookings.firstOrNull {
                                it.courtCode == code && it.sessionStatus == SessionStatus.PLAYING
                            }
                            val bookedNow = state.bookings.firstOrNull {
                                it.courtCode == code &&
                                    it.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) &&
                                    now in it.startAtMillis until it.endAtMillis
                            }
                            val blockedNow = state.blocks.firstOrNull {
                                it.courtCode == code && now in it.startAtMillis until it.endAtMillis
                            }
                            val occupancy = when {
                                playing != null -> CourtOccupancy.OCCUPIED
                                blockedNow != null -> CourtOccupancy.BLOCKED
                                bookedNow != null -> CourtOccupancy.BOOKED
                                else -> CourtOccupancy.EMPTY
                            }
                            val (bg, fg) = when (occupancy) {
                                CourtOccupancy.OCCUPIED -> StatusEmeraldBg to StatusEmeraldText
                                CourtOccupancy.BOOKED -> StatusAmberBg to StatusAmberText
                                CourtOccupancy.BLOCKED -> StatusRedBg to StatusRedText
                                CourtOccupancy.EMPTY -> StatusSlateBg to StatusSlateText
                            }
                            GrahaCard(
                                modifier = Modifier.weight(1f),
                                onClick = onOpenBookings
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Lap $code",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        label = when (occupancy) {
                                            CourtOccupancy.OCCUPIED -> "Dipakai"
                                            CourtOccupancy.BOOKED -> "Dipesan"
                                            CourtOccupancy.BLOCKED -> "Blok"
                                            CourtOccupancy.EMPTY -> "Kosong"
                                        },
                                        backgroundColor = bg,
                                        contentColor = fg,
                                        dotColor = fg
                                    )
                                    Text(
                                        text = playing?.customerName?.substringBefore(" ")
                                            ?: bookedNow?.customerName?.substringBefore(" ")
                                            ?: blockedNow?.reason?.take(12)
                                            ?: "Tersedia",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pending Booking Approvals
        if (pendingList.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Perlu Persetujuan (${d.pendingBookingsCount})",
                    subtitle = "Otomatis kedaluwarsa saat jadwal mulai",
                    trailing = {
                        IconButton(onClick = onOpenBookings) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Lihat semua booking")
                        }
                    }
                )
            }
            items(pendingList.size) { idx ->
                val b = pendingList[idx]
                GrahaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusAmberBg,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(b.courtCode, style = MaterialTheme.typography.titleMedium, color = StatusAmberText, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.customerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Formatters.wibTimeRange(b.startAtMillis, b.endAtMillis)} • ${Formatters.idr(b.rentAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onApproveBooking(b.id) },
                            modifier = Modifier.height(48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                        ) {
                            Text("Setujui")
                        }
                    }
                }
            }
        }

        // Active Order Queue preview
        if (activeOrders.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Antrean Order Lapangan",
                    subtitle = "Antar ke lapangan • bayar saat diterima",
                    trailing = {
                        IconButton(onClick = onOpenOrders) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Lihat semua order")
                        }
                    }
                )
            }
            items(activeOrders.size) { idx ->
                val o = activeOrders[idx]
                GrahaCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenOrders) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(o.publicRef, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Lapangan ${o.courtCode} • ${o.customerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                label = o.status.label,
                                backgroundColor = if (o.status == OrderStatus.WAITING) StatusAmberBg else StatusBlueBg,
                                contentColor = if (o.status == OrderStatus.WAITING) StatusAmberText else StatusBlueText
                            )
                            Text(Formatters.idr(o.total), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Daily Finance Snapshot footer card
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenReports) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GrahaGreenSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = GrahaGreenDark)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Surplus Tercatat Hari Ini", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.idr(d.todayNetRevenue - d.todayExpenses),
                            style = MaterialTheme.typography.titleLarge,
                            color = GrahaGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Pengeluaran: ${Formatters.idr(d.todayExpenses)} • Unpaid tidak dihitung",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = "Buka laporan", tint = GrahaGreenDark)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
