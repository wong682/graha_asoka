package com.example.core.designsystem

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** A visible selected state independent of Material's default tonal surface colors. */
@Composable
fun GrahaChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val selectedIcon: (@Composable () -> Unit)? = if (selected && enabled) { {
        Icon(Icons.Outlined.CheckCircle, contentDescription = "Terpilih", modifier = Modifier.size(16.dp))
    } } else null
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = selectedIcon,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = GrahaSurface,
            labelColor = GrahaTextPrimary,
            selectedContainerColor = GrahaGreenDark,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            disabledLabelColor = GrahaTextSecondary
        )
    )
}

/** Preview the exact image picked on the device, before the existing save/upload action. */
@Composable
fun SelectedImagePreview(imageRef: String?, label: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        if (imageRef.isNullOrBlank() || imageRef.startsWith("drawable:")) {
            Text("Belum ada foto yang dipilih.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            var status by remember(imageRef) { mutableStateOf("Memuat pratinjau…") }
            Surface(color = GrahaBackground, shape = RoundedCornerShape(12.dp)) {
                AsyncImage(
                    model = Uri.parse(imageRef),
                    contentDescription = label,
                    modifier = Modifier.fillMaxWidth().height(152.dp),
                    contentScale = ContentScale.Fit,
                    onLoading = { status = "Memuat pratinjau…" },
                    onSuccess = { status = "Foto siap ditinjau. Simpan untuk mengirim perubahan." },
                    onError = { status = "Foto tidak dapat ditampilkan. Pilih ulang foto jika perlu." }
                )
            }
            Text(status, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
