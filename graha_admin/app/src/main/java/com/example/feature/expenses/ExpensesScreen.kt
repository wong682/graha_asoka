package com.example.feature.expenses

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoneyOff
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.R
import com.example.core.data.ExpenseEntity
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.MediaImage
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedText
import com.example.core.designsystem.StatusSlateBg
import com.example.core.designsystem.StatusSlateText
import com.example.core.domain.ExpenseCategory

@Composable
fun ExpensesScreen(
    state: GrahaUiState,
    onBack: () -> Unit,
    onSave: (String?, String, ExpenseCategory, Long, String, String?) -> Unit,
    onDelete: (String) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ExpenseEntity?>(null) }

    val totalExpenses = state.expenses.sumOf { it.amount }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = GrahaGreen,
                contentColor = Color.White
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah pengeluaran")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Pengeluaran GOR", style = MaterialTheme.typography.headlineSmall)
                        Text("Total tercatat: ${Formatters.idr(totalExpenses)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (state.expenses.isEmpty()) {
                item {
                    EmptyStateCard("Belum ada pengeluaran", "Catat belanja operasional atau perawatan beserta foto bukti opsional.", Icons.Outlined.MoneyOff)
                }
            } else {
                items(state.expenses, key = { it.id }) { e ->
                    GrahaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!e.proofImageRef.isNullOrBlank()) {
                                MediaImage(
                                    imageRef = e.proofImageRef,
                                    fallbackRes = R.drawable.img_gor_hero,
                                    contentDescription = "Bukti ${e.name}",
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill(e.category.label, StatusSlateBg, StatusSlateText)
                                Text(e.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${Formatters.wibDate(e.expenseDateMillis)} • ${e.description.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Formatters.idr(e.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = StatusRedText)
                                Row {
                                    IconButton(onClick = { editing = e; showForm = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit pengeluaran", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deleteTarget = e }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus pengeluaran", modifier = Modifier.size(18.dp), tint = StatusRedText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ExpenseFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { name, cat, amt, desc, proof ->
                onSave(editing?.id, name, cat, amt, desc, proof)
                showForm = false
            }
        )
    }

    deleteTarget?.let { t ->
        ConfirmActionDialog(
            title = "Hapus Pengeluaran?",
            message = "Pengeluaran '${t.name}' akan di-soft delete dengan jejak audit.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = { onDelete(t.id); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
internal fun ExpenseFormDialog(
    initial: ExpenseEntity?,
    onDismiss: () -> Unit,
    busy:Boolean = false,
    onSave: (String, ExpenseCategory, Long, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ExpenseCategory.OPERATIONAL) }
    var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var proofRef by remember { mutableStateOf(initial?.proofImageRef) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) proofRef = uri.toString()
    }

    AlertDialog(
        onDismissRequest = { if(!busy) onDismiss() },
        title = { Text(if (initial == null) "Tambah Pengeluaran" else "Edit Pengeluaran") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Pengeluaran") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }, modifier = Modifier.height(48.dp))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Keterangan") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (proofRef.isNullOrBlank()) "Foto Bukti (Opsional)" else "Ganti Foto Bukti")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, category, amountText.toLongOrNull() ?: 0L, desc, proofRef) },
                enabled = !busy && name.isNotBlank() && (amountText.toLongOrNull() ?: 0L) > 0L
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss,enabled=!busy) { Text("Batal") } }
    )
}
