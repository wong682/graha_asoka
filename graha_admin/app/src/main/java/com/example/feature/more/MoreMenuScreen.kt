package com.example.feature.more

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.PreviewModeBanner
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedText
import com.example.core.designsystem.StatusSlateBg
import com.example.core.designsystem.StatusSlateText

@Composable
fun MoreMenuScreen(
    state: GrahaUiState,
    onOpenCatalog: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenContentCms: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Lainnya", style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.session.adminEmail.ifBlank { "Admin" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusPill(
                        if (state.session.isMockSession) "Mock Dev" else state.session.appMode.label,
                        StatusSlateBg,
                        StatusSlateText
                    )
                }
            }
        }

        item { PreviewModeBanner(visible = state.isPreviewMode) }

        item {
            MenuRowCard(
                title = "Katalog Produk",
                subtitle = "${state.products.size} produk • makanan, minuman, perlengkapan (tanpa stok numerik)",
                icon = Icons.Outlined.Inventory2,
                testTag = "menu_catalog",
                onClick = onOpenCatalog
            )
        }
        item {
            MenuRowCard(
                title = "Pengeluaran GOR",
                subtitle = "${state.expenses.size} entri tercatat • foto bukti opsional",
                icon = Icons.Outlined.MoneyOff,
                testTag = "menu_expenses",
                onClick = onOpenExpenses
            )
        }
        item {
            MenuRowCard(
                title = "Analitik & Ekspor PDF A4",
                subtitle = "Surplus tercatat, utilisasi, jam ramai, produk terlaris",
                icon = Icons.Outlined.Assessment,
                testTag = "menu_reports",
                onClick = onOpenReports
            )
        }
        item {
            MenuRowCard(
                title = "Kelola Website (CMS v3.2)",
                subtitle = "Hero/greeting, Event (${state.events.size}), Perbaikan Frame (${state.racketServices.size})",
                icon = Icons.Outlined.Web,
                testTag = "menu_content_cms",
                onClick = onOpenContentCms
            )
        }
        item {
            MenuRowCard(
                title = "Pengaturan & Log Audit",
                subtitle = "Jam buka/tutup, tarif Rp${state.businessSettings.hourlyRate}/jam, FCM ding, recovery WA",
                icon = Icons.Outlined.Settings,
                testTag = "menu_settings",
                onClick = onOpenSettings
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = StatusRedText)
                Spacer(Modifier.size(8.dp))
                Text("Keluar dari Akun Admin", color = StatusRedText)
            }
        }
    }
}

@Composable
private fun MenuRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    GrahaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                Icon(icon, contentDescription = null, tint = GrahaGreenDark)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
