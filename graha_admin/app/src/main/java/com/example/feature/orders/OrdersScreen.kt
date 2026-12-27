package com.example.feature.orders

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.core.data.OrderEntity
import com.example.core.data.OrderItemEntity
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.InfoNoteBanner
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
import com.example.core.domain.OrderItemStatus
import com.example.core.domain.OrderStatus
import com.example.core.domain.PaymentStatus
import com.example.feature.booking.ReasonInputDialog

@Composable
fun OrdersScreen(
    state: GrahaUiState,
    onTransition: (orderId: String, target: OrderStatus, reason: String?) -> Unit,
    onCancelItem: (orderId: String, itemId: String, reason: String) -> Unit,
    onConfirmPayment: (orderId: String) -> Unit,
    onSimulateIncomingOrder: () -> Unit
) {
    var filterStatus by remember { mutableStateOf("SEMUA") }
    var cancelOrderTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var cancelItemTarget by remember { mutableStateOf<Pair<OrderEntity, OrderItemEntity>?>(null) }

    val filtered = state.orders.filter { o ->
        when (filterStatus) {
            "WAITING" -> o.status == OrderStatus.WAITING
            "PROCESSING" -> o.status == OrderStatus.PROCESSING
            "COMPLETED" -> o.status == OrderStatus.COMPLETED
            "CANCELLED" -> o.status == OrderStatus.CANCELLED
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Order Lapangan", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Antar ke lapangan • bayar saat diterima",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSimulateIncomingOrder,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("simulate_order_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tes Ding")
                }
            }
        }

        item { PreviewModeBanner(visible = state.isPreviewMode) }

        item {
            InfoNoteBanner(
                text = "Hanya booking ONLINE dengan sesi aktif (Sedang Bermain) yang bisa order. Walk-in & pengunjung beli langsung di kantin (dicatat Nota manual)."
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "SEMUA" to "Semua (${state.orders.size})",
                    "WAITING" to "Menunggu (${state.orders.count { it.status == OrderStatus.WAITING }})",
                    "PROCESSING" to "Diproses (${state.orders.count { it.status == OrderStatus.PROCESSING }})",
                    "COMPLETED" to "Selesai",
                    "CANCELLED" to "Cancel"
                ).forEach { (k, lbl) ->
                    FilterChip(
                        selected = filterStatus == k,
                        onClick = { filterStatus = k },
                        label = { Text(lbl) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Antrean order kosong",
                    description = "Pesanan pelanggan akan muncul setelah sinkronisasi Supabase. Data diperbarui selama aplikasi terbuka.",
                    icon = Icons.Outlined.RestaurantMenu
                )
            }
        } else {
            items(filtered, key = { it.id }) { order ->
                val items = state.orderItems.filter { it.orderId == order.id }
                OrderCard(
                    order = order,
                    isDummy = state.reportData?.let { it.isDummy(it.bookingRoot(order.bookingId)) } == true,
                    items = items,
                    onProcess = { onTransition(order.id, OrderStatus.PROCESSING, null) },
                    onComplete = { onTransition(order.id, OrderStatus.COMPLETED, null) },
                    onCancel = { cancelOrderTarget = order },
                    onCancelItem = { item -> cancelItemTarget = order to item },
                    onConfirmPayment = { onConfirmPayment(order.id) }
                )
            }
        }
    }

    cancelOrderTarget?.let { target ->
        ReasonInputDialog(
            title = "Batalkan Order ${target.publicRef}",
            label = "Alasan pembatalan",
            confirmText = "Batalkan Order",
            onDismiss = { cancelOrderTarget = null },
            onSubmit = { reason -> onTransition(target.id, OrderStatus.CANCELLED, reason) }
        )
    }

    cancelItemTarget?.let { (order, item) ->
        ReasonInputDialog(
            title = "Batalkan Item: ${item.nameSnapshot}",
            label = "Alasan (mis. stok habis)",
            confirmText = "Batalkan Item",
            onDismiss = { cancelItemTarget = null },
            onSubmit = { reason -> onCancelItem(order.id, item.id, reason) }
        )
    }
}

@Composable
private fun OrderCard(
    order: OrderEntity,
    isDummy: Boolean,
    items: List<OrderItemEntity>,
    onProcess: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onCancelItem: (OrderItemEntity) -> Unit,
    onConfirmPayment: () -> Unit
) {
    val (stBg, stFg) = when (order.status) {
        OrderStatus.WAITING -> StatusAmberBg to StatusAmberText
        OrderStatus.PROCESSING -> StatusBlueBg to StatusBlueText
        OrderStatus.COMPLETED -> StatusEmeraldBg to StatusEmeraldText
        OrderStatus.CANCELLED -> StatusSlateBg to StatusSlateText
    }
    val (payBg, payFg) = when (order.paymentStatus) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = GrahaGreenSoft) {
                        Text(
                            "Lap ${order.courtCode}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = GrahaGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(order.publicRef, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(Formatters.wibTime(order.createdAtMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if(isDummy) StatusPill("Dummy",StatusAmberBg,StatusAmberText)
            Text("${order.customerName} • Booking ${order.bookingRef}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(order.status.label, stBg, stFg)
                StatusPill(order.paymentStatus.label, payBg, payFg)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            items.forEach { item ->
                val isCancelled = item.status == OrderItemStatus.CANCELLED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.qty}× ${item.nameSnapshot}",
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (isCancelled) TextDecoration.LineThrough else null,
                            color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                        if (isCancelled && !item.cancelReason.isNullOrBlank()) {
                            Text("Batal: ${item.cancelReason}", style = MaterialTheme.typography.labelSmall, color = StatusRedText)
                        }
                    }
                    Text(
                        text = Formatters.idr(item.qty.toLong() * item.unitPriceSnapshot),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    if (!isCancelled && order.status in setOf(OrderStatus.WAITING, OrderStatus.PROCESSING)) {
                        IconButton(onClick = { onCancelItem(item) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Batalkan item", modifier = Modifier.size(18.dp), tint = StatusRedText)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total Tagihan Order", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formatters.idr(order.total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (order.status == OrderStatus.WAITING) {
                    Button(
                        onClick = onProcess,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                    ) { Text("Proses") }
                    OutlinedButton(onClick = onCancel, modifier = Modifier.height(48.dp)) { Text("Cancel") }
                }
                if (order.status == OrderStatus.PROCESSING) {
                    Button(
                        onClick = onComplete,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                    ) { Text("Selesai Antar") }
                    OutlinedButton(onClick = onCancel, modifier = Modifier.height(48.dp)) { Text("Cancel") }
                }
                if (order.paymentStatus == PaymentStatus.UNPAID && order.status == OrderStatus.COMPLETED) {
                    OutlinedButton(onClick = onConfirmPayment, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Outlined.Payments, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Terima Uang")
                    }
                }
            }
        }
    }
}
