package com.example.feature.settings

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.R
import com.example.core.auth.EmailUpdateResult
import com.example.core.data.AdminProfileEntity
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.InfoNoteBanner
import com.example.core.designsystem.MediaImage
import com.example.core.designsystem.StatusAmberBg
import com.example.core.designsystem.StatusAmberText
import com.example.core.designsystem.StatusEmeraldBg
import com.example.core.designsystem.StatusEmeraldText
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.DomainResult
import com.example.core.domain.IndonesianPhoneValidator
import com.example.core.notifications.AudioPlaybackResult
import com.example.core.notifications.NotificationHelper
import com.example.core.notifications.canRequestNotificationPermission
import com.example.core.notifications.markNotificationRequest
import com.example.core.notifications.openGrahaNotificationSettings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun SettingsScreen(
    state: GrahaUiState,
    isMockAuthMode: Boolean,
    onBack: () -> Unit,
    onUpdateAdminProfile: (
        displayName: String,
        avatarImageRef: String?,
        officialWhatsapp: String,
        onResult: (DomainResult<AdminProfileEntity>) -> Unit
    ) -> Unit,
    onUpdateEmail: (
        newEmail: String,
        currentPassword: String,
        onResult: (DomainResult<EmailUpdateResult>) -> Unit
    ) -> Unit,
    onUpdatePassword: (
        currentPassword: String,
        newPassword: String,
        onResult: (DomainResult<Unit>) -> Unit
    ) -> Unit,
    onUpdateBusinessSettings: (openingHour: Int, closingHour: Int, hourlyRate: Long) -> Unit,
    onUpdateNotifPrefs: (orderDing: Boolean, bookingNotif: Boolean) -> Unit,
    onTestDing: () -> AudioPlaybackResult,
    onTestBooking: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onIssueRecoveryToken: (String, (DomainResult<String>) -> Unit) -> Unit,
    onClearRecoveryToken: () -> Unit,
    onResetDemoData: () -> Unit,
    onSignOut: () -> Unit,
    onTestModeChange: (Boolean) -> Unit,
    onIssueWebTestCode: ((DomainResult<String>) -> Unit) -> Unit
) {
    val clipboard=LocalClipboardManager.current
    var webCode by remember { mutableStateOf<String?>(null) }
    var webCodeBusy by remember { mutableStateOf(false) }
    var webCodeMessage by remember { mutableStateOf("") }
    LaunchedEffect(state.testMode) { if(!state.testMode) { webCode=null;webCodeMessage="" } }
    val bs = state.businessSettings
    val profile = state.adminProfile
    val diag = state.notificationDiagnostics
    val notificationContext = LocalContext.current
    val notificationLifecycle = LocalLifecycleOwner.current.lifecycle
    val refreshNotificationStatus by rememberUpdatedState(onRefreshDiagnostics)
    DisposableEffect(notificationLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshNotificationStatus()
        }
        notificationLifecycle.addObserver(observer)
        onDispose { notificationLifecycle.removeObserver(observer) }
    }

    var openText by remember(bs) { mutableStateOf(bs.openingHour.toString()) }
    var closeText by remember(bs) { mutableStateOf(bs.closingHour.toString()) }
    var rateText by remember(bs) { mutableStateOf(bs.hourlyRate.toString()) }
    var recoveryPhone by remember { mutableStateOf("") }
    var recoveryTouched by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangeEmailDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showAllAuditLogs by remember { mutableStateOf(false) }
    var lastTestResult by remember { mutableStateOf<AudioPlaybackResult?>(null) }
    // 0 = permission only; 1 = booking test; 2 = order test.
    var pendingNotificationTest by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshDiagnostics()
        if (granted) {
            when (pendingNotificationTest) {
                1 -> onTestBooking()
                2 -> lastTestResult = onTestDing()
            }
        }
        pendingNotificationTest = 0
    }

    val recoveryValidation = IndonesianPhoneValidator.validate(recoveryPhone, required = true)
    val recoveryInlineError = recoveryError ?: if (recoveryTouched && recoveryValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
        recoveryValidation.message
    } else null

    val displayedLogs = if (showAllAuditLogs) state.auditLogs else state.auditLogs.take(25)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Pengaturan & Logout", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Profil, akun & keamanan, notifikasi, sesi & operasional",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            GrahaCard(modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Mode Pengujian",fontWeight=FontWeight.SemiBold)
                            Text(if(state.testMode) "AKTIF — data baru admin ditandai dummy" else "Nonaktif — data operasional",style=MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked=state.testMode,onCheckedChange=onTestModeChange)
                    }
                    Text("Berlaku pada perangkat ini untuk walk-in, nota manual, pengeluaran dan maintenance baru. Booking web baru memakai kode uji; booking lama ditandai melalui Kelola Data. Pesanan dan pembayaran mengikuti booking asal. Mode ini tidak membebaskan slot dan mati saat keluar atau aplikasi dimulai ulang.",style=MaterialTheme.typography.bodySmall)
                    if(state.testMode) {
                        OutlinedButton(onClick={webCodeBusy=true;webCode=null;webCodeMessage="";onIssueWebTestCode { result ->
                            webCodeBusy=false
                            when(result) {
                                is DomainResult.Success -> {webCode=result.data;webCodeMessage="Kode siap (sekali pakai, 15 menit)."}
                                is DomainResult.Error -> webCodeMessage=result.message
                            }
                        }},enabled=!webCodeBusy) {Text(if(webCodeBusy) "Membuat kode…" else "Buat kode uji Graha Shop")}
                        webCode?.let { code ->
                            Text(code,style=MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick={clipboard.setText(AnnotatedString(code));webCodeMessage="Kode disalin."}){Text("Salin kode uji")}
                            Text("Buka halaman /booking?test=1 di Graha Shop, lalu tempel kode ke formulir. Kode sebelumnya tidak berlaku jika dibuat kode baru.",style=MaterialTheme.typography.bodySmall)
                        }
                        if(webCodeMessage.isNotBlank()) Text(webCodeMessage,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        // A. Profil
        item {
            SettingsSectionLabel("A. PROFIL")
        }
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!profile.avatarImageRef.isNullOrBlank()) {
                            MediaImage(
                                imageRef = profile.avatarImageRef,
                                fallbackRes = R.drawable.img_gor_hero,
                                contentDescription = "Foto profil admin",
                                modifier = Modifier.size(56.dp).clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(GrahaGreenSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Person, null, tint = GrahaGreenDark, modifier = Modifier.size(28.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "WA Resmi: ${IndonesianPhoneValidator.formatDisplay(state.websiteSettings.whatsapp)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GrahaGreenDark
                            )
                            Text(
                                "Nomor publik untuk tombol Hubungi Admin di Graha Shop.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Profil & Nomor WA Resmi")
                    }
                }
            }
        }

        // B. Akun & Keamanan
        item {
            SettingsSectionLabel("B. AKUN & KEAMANAN")
        }
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(GrahaGreenSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = GrahaGreenDark)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Email Login (Privat)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = state.session.adminEmail.ifBlank { "Belum masuk" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("settings_current_email_text")
                            )
                        }
                        StatusPill(
                            if (state.session.isMockSession) "Mock Dev" else "Privat",
                            if (state.session.isMockSession) StatusAmberBg else StatusEmeraldBg,
                            if (state.session.isMockSession) StatusAmberText else StatusEmeraldText
                        )
                    }
                    Text(
                        "Email login bersifat privat, tidak ditampilkan di Graha Shop, dan terpisah dari nomor WhatsApp publik.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showChangeEmailDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_change_email_button")
                    ) {
                        Icon(Icons.Outlined.AlternateEmail, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ganti Email Akun")
                    }
                    OutlinedButton(
                        onClick = { showChangePasswordDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_change_password_button")
                    ) {
                        Icon(Icons.Outlined.LockReset, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ganti Password")
                    }
                }
            }
        }

        // Operating Hours & Rate
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Jam Operasional & Tarif Global (v${bs.version})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = openText,
                            onValueChange = { openText = it.filter(Char::isDigit) },
                            label = { Text("Jam Buka (WIB)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = closeText,
                            onValueChange = { closeText = it.filter(Char::isDigit) },
                            label = { Text("Jam Tutup (WIB)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it.filter(Char::isDigit) },
                        label = { Text("Tarif per Jam (IDR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    InfoNoteBanner("Minimum booking charge tetap Rp20.000 (total = max(tarif × jam, 20.000)). Perubahan harga tidak retroaktif terhadap booking lama.")
                    Button(
                        onClick = {
                            onUpdateBusinessSettings(
                                openText.toIntOrNull() ?: bs.openingHour,
                                closeText.toIntOrNull() ?: bs.closingHour,
                                rateText.toLongOrNull() ?: bs.hourlyRate
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Simpan Tarif & Jam") }
                }
            }
        }

        // C. Notifikasi
        item {
            SettingsSectionLabel("C. NOTIFIKASI")
        }
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Notifikasi & Audio Ding Order", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onRefreshDiagnostics) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Perbarui status audio")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            if (diag.permissionGranted && diag.notificationsEnabled) "Izin: Aktif" else "Izin: Nonaktif",
                            if (diag.permissionGranted && diag.notificationsEnabled) StatusEmeraldBg else StatusRedBg,
                            if (diag.permissionGranted && diag.notificationsEnabled) StatusEmeraldText else StatusRedText
                        )
                        StatusPill(
                            "Mode: ${diag.ringerModeLabel}",
                            if (diag.ringerModeLabel == "Normal") StatusEmeraldBg else StatusAmberBg,
                            if (diag.ringerModeLabel == "Normal") StatusEmeraldText else StatusAmberText
                        )
                        if (diag.dndActive) {
                            StatusPill("DND Aktif", StatusRedBg, StatusRedText)
                        }
                    }
                    Text(
                        "Volume notifikasi: ${diag.notifVolume}/${diag.notifMaxVolume} • Nada Graha: booking_chime.wav & order_ding.wav",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("Booking: ${diag.bookingChannelLabel}\nOrder: ${diag.orderChannelLabel}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        if (canRequestNotificationPermission(notificationContext)) {
                            pendingNotificationTest = 0
                            markNotificationRequest(notificationContext)
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else openGrahaNotificationSettings(notificationContext)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Aktifkan / Kelola Izin Notifikasi") }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        TextButton(onClick = { openGrahaNotificationSettings(notificationContext, NotificationHelper.CHANNEL_BOOKING) }) { Text("Pengaturan nada booking Android") }
                        TextButton(onClick = { openGrahaNotificationSettings(notificationContext, NotificationHelper.CHANNEL_ORDER_DING) }) { Text("Pengaturan nada order Android") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ding Khusus Order Baru", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Channel prioritas tinggi dengan file suara ding lokal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.session.orderDingEnabled,
                            onCheckedChange = { onUpdateNotifPrefs(it, state.session.bookingNotifEnabled) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notifikasi Booking & Walk-in", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Nada dua ketukan Graha saat booking baru berhasil", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.session.bookingNotifEnabled,
                            onCheckedChange = { onUpdateNotifPrefs(state.session.orderDingEnabled, it) }
                        )
                    }

                    lastTestResult?.let { res ->
                        val (bg, fg, msg) = when (res) {
                            AudioPlaybackResult.Posted -> Triple(StatusEmeraldBg, StatusEmeraldText, "Notifikasi tes dikirim. Periksa apakah nada Graha terdengar.")
                            is AudioPlaybackResult.MutedOrDnd -> Triple(StatusAmberBg, StatusAmberText, "Hasil tes: Tidak berbunyi — ${res.reason}")
                            is AudioPlaybackResult.Failed -> Triple(StatusRedBg, StatusRedText, "Hasil tes: Gagal — ${res.error}")
                        }
                        Surface(color = bg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(msg, color = fg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (canRequestNotificationPermission(notificationContext)) {
                                pendingNotificationTest = 2
                                markNotificationRequest(notificationContext)
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (!diag.permissionGranted || !diag.notificationsEnabled) {
                                openGrahaNotificationSettings(notificationContext)
                            } else lastTestResult = onTestDing()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Nada Dering Order")
                    }
                    OutlinedButton(onClick = {
                        if (canRequestNotificationPermission(notificationContext)) {
                            pendingNotificationTest = 1
                            markNotificationRequest(notificationContext)
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!diag.permissionGranted || !diag.notificationsEnabled) {
                            openGrahaNotificationSettings(notificationContext)
                        } else onTestBooking()
                    },modifier=Modifier.fillMaxWidth().height(48.dp)) { Text("Tes Notifikasi Booking") }
                    Text(
                        "Booking online dan order baru diperiksa saat aplikasi terbuka (sekitar 15 detik + waktu jaringan). Walk-in berbunyi setelah server sukses. Izin, volume, channel dan DND Android tetap berlaku; push FCM saat aplikasi tertutup belum aktif.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // D. Sesi
        item {
            SettingsSectionLabel("D. SESI")
        }
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Akhiri sesi aktif di perangkat ini. Setelah logout, aplikasi akan meminta email dan password kembali.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = StatusRedText)
                        Spacer(Modifier.width(8.dp))
                        Text("Logout dari Akun Admin", color = StatusRedText, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Operasional Lainnya (dipertahankan)
        item {
            SettingsSectionLabel("OPERASIONAL & AUDIT")
        }
        // Customer Recovery Token Issuance
        item {
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Security, null, tint = GrahaGreenDark)
                        Text("Recovery Akses Customer (WA)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Terbitkan token sekali pakai hanya setelah admin memverifikasi penguasaan nomor WhatsApp customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = recoveryPhone,
                        onValueChange = {
                            recoveryPhone = it
                            recoveryTouched = true
                            recoveryError = null
                        },
                        label = { Text("Nomor WA Customer") },
                        placeholder = { Text("085230012179") },
                        isError = recoveryInlineError != null,
                        supportingText = {
                            Text(
                                recoveryInlineError ?: "Format: 08..., 628..., atau +628...",
                                color = if (recoveryInlineError != null) StatusRedText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            recoveryTouched = true
                            if (recoveryValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
                                recoveryError = recoveryValidation.message
                                return@Button
                            }
                            onIssueRecoveryToken(recoveryPhone) { res ->
                                if (res is DomainResult.Error) recoveryError = res.message
                            }
                        },
                        enabled = recoveryValidation is IndonesianPhoneValidator.ValidationResult.Valid,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Terbitkan Token Sekali Pakai") }
                    state.lastRecoveryToken?.let { tok ->
                        InfoNoteBanner("Token recovery dibuat: $tok (jangan dibagikan selain pemilik WA sah).")
                        OutlinedButton(onClick = onClearRecoveryToken, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Sembunyikan Token")
                        }
                    }
                }
            }
        }

        // Reset Demo Data (only in preview mode)
        if (state.isPreviewMode) {
            item {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.RestartAlt, null, tint = StatusRedText)
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Data Simulasi Lokal", color = StatusRedText)
                }
            }
        }

        // Audit Log Viewer
        item {
            Text("Log Audit (${state.auditLogs.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        items(displayedLogs, key = { it.id }) { log ->
            GrahaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = GrahaGreenDark)
                        Text(Formatters.wibTime(log.atMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (state.auditLogs.size > 25) {
            item {
                OutlinedButton(
                    onClick = { showAllAuditLogs = !showAllAuditLogs },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (showAllAuditLogs) "Ringkas log audit" else "Tampilkan semua (${state.auditLogs.size})")
                }
            }
        }
    }

    if (showEditProfileDialog) {
        EditAdminProfileDialog(
            initialProfile = profile,
            initialWhatsapp = state.websiteSettings.whatsapp,
            onDismiss = { showEditProfileDialog = false },
            onSave = onUpdateAdminProfile
        )
    }

    if (showChangeEmailDialog) {
        ChangeEmailDialog(
            currentEmail = state.session.adminEmail,
            isMockAuthMode = isMockAuthMode,
            onDismiss = { showChangeEmailDialog = false },
            onSubmit = onUpdateEmail
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            isMockAuthMode = isMockAuthMode,
            onDismiss = { showChangePasswordDialog = false },
            onSubmit = onUpdatePassword
        )
    }

    if (showLogoutDialog) {
        ConfirmActionDialog(
            title = "Logout dari Graha Admin?",
            message = "Sesi aktif di perangkat ini akan diakhiri dan Anda akan kembali ke halaman login.",
            confirmText = "Logout",
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                onSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    if (showResetDialog) {
        ConfirmActionDialog(
            title = "Reset Data Simulasi?",
            message = "Semua perubahan lokal di Mode Simulasi akan dikembalikan ke data dummy awal.",
            confirmText = "Reset",
            isDestructive = true,
            onConfirm = { onResetDemoData(); showResetDialog = false },
            onDismiss = { showResetDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun EditAdminProfileDialog(
    initialProfile: AdminProfileEntity,
    initialWhatsapp: String,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, (DomainResult<AdminProfileEntity>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var displayName by remember { mutableStateOf(initialProfile.displayName) }
    var avatarRef by remember { mutableStateOf(initialProfile.avatarImageRef) }
    var whatsapp by remember { mutableStateOf(initialWhatsapp) }
    var waTouched by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val sizeBytes = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
            if (sizeBytes > 5L * 1024L * 1024L) {
                errorMessage = "Ukuran foto melebihi batas maksimal 5 MB."
            } else {
                avatarRef = uri.toString()
                errorMessage = null
            }
        }
    }

    val waValidation = IndonesianPhoneValidator.validate(whatsapp, required = true)
    val waError = if (waTouched && waValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
        waValidation.message
    } else null

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Edit Profil Admin") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!avatarRef.isNullOrBlank()) {
                        MediaImage(avatarRef, R.drawable.img_gor_hero, "Avatar admin", Modifier.size(64.dp).clip(CircleShape))
                    } else {
                        Box(
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(GrahaGreenSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Person, null, tint = GrahaGreenDark, modifier = Modifier.size(30.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pilih Foto")
                        }
                        if (!avatarRef.isNullOrBlank()) {
                            TextButton(onClick = { avatarRef = null }) {
                                Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(16.dp), tint = StatusRedText)
                                Spacer(Modifier.width(4.dp))
                                Text("Hapus Foto", color = StatusRedText)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; errorMessage = null },
                    label = { Text("Nama Tampilan Admin") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it; waTouched = true; errorMessage = null },
                    label = { Text("Nomor WhatsApp Resmi GOR") },
                    placeholder = { Text("085230012179") },
                    isError = waError != null,
                    supportingText = {
                        Text(
                            waError ?: "Tersinkron ke Kelola Website sebagai nomor resmi tunggal.",
                            color = if (waError != null) StatusRedText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMessage?.let { err ->
                    Surface(color = StatusRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(err, color = StatusRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    waTouched = true
                    if (waValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
                        errorMessage = waValidation.message
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    onSave(displayName, avatarRef, whatsapp) { res ->
                        isSubmitting = false
                        when (res) {
                            is DomainResult.Success -> onDismiss()
                            is DomainResult.Error -> errorMessage = res.message
                        }
                    }
                },
                enabled = !isSubmitting && displayName.isNotBlank() && waValidation is IndonesianPhoneValidator.ValidationResult.Valid
            ) { Text(if (isSubmitting) "Menyimpan..." else "Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") } }
    )
}
