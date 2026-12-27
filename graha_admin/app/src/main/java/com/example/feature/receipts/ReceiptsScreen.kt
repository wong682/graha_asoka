package com.example.feature.receipts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.core.data.ReceiptEntity
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.InfoNoteBanner
import com.example.core.designsystem.PreviewModeBanner
import com.example.core.designsystem.StatusAmberBg
import com.example.core.designsystem.StatusAmberText
import com.example.core.designsystem.StatusBlueBg
import com.example.core.designsystem.StatusBlueText
import com.example.core.designsystem.StatusEmeraldBg
import com.example.core.designsystem.StatusEmeraldText
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.ReceiptKind
import com.example.core.domain.ReceiptSourceType

@Composable
fun ReceiptsScreen(
    state: GrahaUiState,
    onSaveManual: (id: String?, sourceType: ReceiptSourceType, title: String, desc: String, amount: Long) -> Unit,
    onDeleteManual: (String) -> Unit,
    onCorrectAuto: (receiptId: String, correctedAmount: Long, reason: String) -> Unit
) {
    var filterKind by remember { mutableStateOf<ReceiptKind?>(null) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingManual by remember { mutableStateOf<ReceiptEntity?>(null) }
    var deleteManualTarget by remember { mutableStateOf<ReceiptEntity?>(null) }
    var correctTarget by remember { mutableStateOf<ReceiptEntity?>(null) }

    val filtered = state.receipts.filter { filterKind == null || it.kind == filterKind }
    val totalNet = state.receipts.sumOf { it.amount }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingManual = null; showManualDialog = true },
                containerColor = GrahaGreen,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_manual_receipt")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Catat nota manual")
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
                Column {
                    Text("Nota Penerimaan", style = MaterialTheme.typography.headlineSmall)
                    Text("Bukan POS • total bersih tercatat: ${Formatters.idr(totalNet)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item { PreviewModeBanner(visible = state.isPreviewMode) }

            item {
                InfoNoteBanner("Nota otomatis dibuat 1× saat admin mengonfirmasi uang diterima. Koreksi Nota otomatis dicatat sebagai entri audit bertanda (bukan hapus diam-diam).")
            }

            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filterKind == null, onClick = { filterKind = null }, label = { Text("Semua") }, modifier = Modifier.height(48.dp))
                    ReceiptKind.entries.forEach { k ->
                        FilterChip(selected = filterKind == k, onClick = { filterKind = k }, label = { Text(k.label) }, modifier = Modifier.height(48.dp))
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard("Belum ada Nota", "Konfirmasi pembayaran booking/order atau tekan + untuk mencatat penjualan langsung/jasa frame raket.", Icons.Outlined.ReceiptLong)
                }
            } else {
                items(filtered, key = { it.id }) { r ->
                    val (bg, fg) = when (r.kind) {
                        ReceiptKind.AUTO -> StatusEmeraldBg to StatusEmeraldText
                        ReceiptKind.MANUAL -> StatusBlueBg to StatusBlueText
                        ReceiptKind.CORRECTION -> StatusAmberBg to StatusAmberText
                    }
                    GrahaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Keep the amount independent of the potentially long receipt ID.
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(r.kind.label, bg, fg)
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Text(
                                        if (r.kind == ReceiptKind.CORRECTION) Formatters.idrSigned(r.amount) else Formatters.idr(r.amount),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (r.amount < 0) StatusRedText else GrahaGreenDark,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                r.number,
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(r.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("${r.sourceType.label} • ${Formatters.wibDateTime(r.paidAtMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (r.description.isNotBlank()) {
                                Text(r.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (r.kind == ReceiptKind.MANUAL) {
                                    IconButton(onClick = { editingManual = r; showManualDialog = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit nota manual", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deleteManualTarget = r }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus nota manual", modifier = Modifier.size(18.dp), tint = StatusRedText)
                                    }
                                } else if (r.kind == ReceiptKind.AUTO) {
                                    OutlinedButton(onClick = { correctTarget = r }, modifier = Modifier.height(48.dp)) {
                                        Text("Koreksi Audit")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ManualReceiptDialog(
            initial = editingManual,
            onDismiss = { showManualDialog = false },
            onSave = { src, title, desc, amt ->
                onSaveManual(editingManual?.id, src, title, desc, amt)
                showManualDialog = false
            }
        )
    }
    deleteManualTarget?.let { t ->
        ConfirmActionDialog(
            title = "Hapus Nota Manual?",
            message = "Nota ${t.number} akan di-soft delete dan dicatat di log audit.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = { onDeleteManual(t.id); deleteManualTarget = null },
            onDismiss = { deleteManualTarget = null }
        )
    }
    correctTarget?.let { t ->
        CorrectionReceiptDialog(
            receipt = t,
            onDismiss = { correctTarget = null },
            onSubmit = { amt, reason ->
                onCorrectAuto(t.id, amt, reason)
                correctTarget = null
            }
        )
    }
}

@Composable
internal fun ManualReceiptDialog(
    initial: ReceiptEntity?,
    onDismiss: () -> Unit,
    busy:Boolean = false,
    onSave: (ReceiptSourceType, String, String, Long) -> Unit
) {
    var source by remember { mutableStateOf(initial?.sourceType ?: ReceiptSourceType.DIRECT_SALE) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = { if(!busy) onDismiss() },
        title = { Text(if (initial == null) "Catat Nota Manual" else "Edit Nota Manual") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ReceiptSourceType.DIRECT_SALE, ReceiptSourceType.RACKET_REPAIR).forEach { s ->
                        FilterChip(selected = source == s, onClick = { source = s }, label = { Text(s.label) }, modifier = Modifier.height(48.dp))
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Transaksi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Keterangan / Rincian") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Diterima (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(source, title, desc, amountText.toLongOrNull() ?: 0L) },
                enabled = !busy && title.isNotBlank() && (amountText.toLongOrNull() ?: 0L) > 0L
            ) { Text("Simpan Nota") }
        },
        dismissButton = { TextButton(onClick = onDismiss,enabled=!busy) { Text("Batal") } }
    )
}

@Composable
internal fun CorrectionReceiptDialog(
    receipt: ReceiptEntity,
    onDismiss: () -> Unit,
    busy:Boolean = false,
    onSubmit: (correctedAmount: Long, reason: String) -> Unit
) {
    var amountText by remember { mutableStateOf(receipt.amount.toString()) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if(!busy) onDismiss() },
        title = { Text("Koreksi Audit ${receipt.number}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Nominal asal: ${Formatters.idr(receipt.amount)}. Sistem akan menambahkan entri selisih bertanda tanpa menghapus nota asli.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Seharusnya (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Koreksi (wajib)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amountText.toLongOrNull() ?: receipt.amount, reason) },
                enabled = !busy && reason.isNotBlank() && amountText.toLongOrNull()!=null
            ) { Text("Catat Koreksi") }
        },
        dismissButton = { TextButton(onClick = onDismiss,enabled=!busy) { Text("Batal") } }
    )
}
