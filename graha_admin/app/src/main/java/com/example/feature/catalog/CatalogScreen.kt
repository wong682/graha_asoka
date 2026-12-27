package com.example.feature.catalog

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
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.example.core.designsystem.GrahaChoiceChip as FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.core.data.ProductEntity
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.InfoNoteBanner
import com.example.core.designsystem.MediaImage
import com.example.core.designsystem.SelectedImagePreview
import com.example.core.designsystem.StatusEmeraldBg
import com.example.core.designsystem.StatusEmeraldText
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.ProductAvailability
import com.example.core.domain.ProductCategory

@Composable
fun CatalogScreen(
    state: GrahaUiState,
    onBack: () -> Unit,
    onSaveProduct: (String?, String, String, ProductCategory, Long, ProductAvailability, String?) -> Unit,
    onToggleAvailability: (String) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var categoryFilter by remember { mutableStateOf<ProductCategory?>(null) }
    var editing by remember { mutableStateOf<ProductEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProductEntity?>(null) }

    val filtered = state.products.filter { categoryFilter == null || it.category == categoryFilter }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = GrahaGreen,
                contentColor = Color.White
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah produk")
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
                        Text("Katalog Produk", style = MaterialTheme.typography.headlineSmall)
                        Text("Tanpa stok numerik • hanya Tersedia / Stok Habis", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                InfoNoteBanner("Mengubah produk ke Stok Habis atau menghapus produk akan otomatis membatalkan item pada order berstatus Menunggu.")
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("Semua") }, modifier = Modifier.height(48.dp))
                    ProductCategory.entries.forEach { cat ->
                        FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat.label) }, modifier = Modifier.height(48.dp))
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard("Katalog kosong", "Tambahkan makanan, minuman, atau perlengkapan badminton.", Icons.Outlined.Inventory2)
                }
            } else {
                items(filtered, key = { it.id }) { p ->
                    val isAvail = p.availability == ProductAvailability.AVAILABLE
                    GrahaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MediaImage(
                                imageRef = p.imageRef,
                                fallbackRes = R.drawable.img_product_shuttlecock,
                                contentDescription = p.name,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${p.category.label} • ${Formatters.idr(p.price)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill(
                                    label = p.availability.label,
                                    backgroundColor = if (isAvail) StatusEmeraldBg else StatusRedBg,
                                    contentColor = if (isAvail) StatusEmeraldText else StatusRedText
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Switch(checked = isAvail, onCheckedChange = { onToggleAvailability(p.id) })
                                Row {
                                    IconButton(onClick = { editing = p; showForm = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit produk", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deleteTarget = p }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus produk", modifier = Modifier.size(18.dp), tint = StatusRedText)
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
        ProductFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { name, desc, cat, price, avail, imgRef ->
                onSaveProduct(editing?.id, name, desc, cat, price, avail, imgRef)
                showForm = false
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmActionDialog(
            title = "Hapus Produk?",
            message = "Produk '${target.name}' akan di-soft delete dan item Menunggu yang memuatnya otomatis dibatalkan.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = { onDeleteProduct(target.id); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ProductFormDialog(
    initial: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, ProductCategory, Long, ProductAvailability, String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ProductCategory.DRINK) }
    var priceText by remember { mutableStateOf(initial?.price?.toString() ?: "") }
    var available by remember { mutableStateOf((initial?.availability ?: ProductAvailability.AVAILABLE) == ProductAvailability.AVAILABLE) }
    var imageRef by remember { mutableStateOf(initial?.imageRef) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) imageRef = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Produk" else "Edit Produk") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Produk") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit) },
                    label = { Text("Harga (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori dipilih: ${category.label}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }, modifier = Modifier.height(48.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tersedia dijual", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = available, onCheckedChange = { available = it })
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (imageRef.isNullOrBlank()) "Pilih Foto (Photo Picker)" else "Ganti Foto Produk")
                }
                SelectedImagePreview(imageRef, "Pratinjau foto produk")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toLongOrNull() ?: 0L
                    onSave(name, desc, category, p, if (available) ProductAvailability.AVAILABLE else ProductAvailability.OUT_OF_STOCK, imageRef)
                },
                enabled = name.isNotBlank() && (priceText.toLongOrNull() ?: 0L) > 0L
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
