package com.example.feature.content

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.GrahaUiState
import com.example.R
import com.example.core.data.EventEntity
import com.example.core.data.RacketServiceEntity
import com.example.core.data.WebsiteSettingsEntity
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.InfoNoteBanner
import com.example.core.designsystem.MediaImage
import com.example.core.designsystem.SelectedImagePreview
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
import com.example.core.domain.BusinessRules
import com.example.core.domain.DomainResult
import com.example.core.domain.EventLifecycle
import com.example.core.domain.IndonesianPhoneValidator

/**
 * Dynamic Content Management v3.2:
 * - Hero / Greeting / Info / Official WhatsApp (single source of truth, no prefill)
 * - Events (WIB Tanggal Mulai & Berakhir pickers, lifecycle Scheduled/Active/Draft/Expired, auto-archive)
 * - Racket Frame Repair Services (informative only, optional price_text, no checkout/order)
 */
@Composable
fun ContentCmsScreen(
    state: GrahaUiState,
    onBack: () -> Unit,
    onSaveWebsite: (
        heroRef: String,
        greeting: String,
        whatsapp: String,
        address: String,
        description: String,
        onResult: (DomainResult<WebsiteSettingsEntity>) -> Unit
    ) -> Unit,
    onSaveEvent: (
        String?,
        String,
        String,
        String?,
        Long?,
        Long?,
        Boolean,
        Int,
        (DomainResult<EventEntity>) -> Unit
    ) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveService: (String?, String, String, String?, String?, Boolean, Int) -> Unit,
    onDeleteService: (String) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Website, 1=Event, 2=Perbaikan Frame
    var showArchivedEvents by remember { mutableStateOf(false) }

    var showEventForm by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var deleteEventTarget by remember { mutableStateOf<EventEntity?>(null) }
    var previewEvent by remember { mutableStateOf<EventEntity?>(null) }

    var showServiceForm by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<RacketServiceEntity?>(null) }
    var deleteServiceTarget by remember { mutableStateOf<RacketServiceEntity?>(null) }
    var previewService by remember { mutableStateOf<RacketServiceEntity?>(null) }

    val now = System.currentTimeMillis()
    val activeEvents = state.events.filter {
        BusinessRules.resolveEventLifecycle(it.isPublished, it.deletedAtMillis, it.startAtMillis, it.endAtMillis, now) != EventLifecycle.EXPIRED
    }
    val expiredEvents = state.events.filter {
        BusinessRules.resolveEventLifecycle(it.isPublished, it.deletedAtMillis, it.startAtMillis, it.endAtMillis, now) == EventLifecycle.EXPIRED
    }

    if (showEventForm) {
        EventFormDialog(
            initial = editingEvent,
            onDismiss = { showEventForm = false },
            onSave = { title, desc, img, startMs, endMs, pub, sort, cb ->
                onSaveEvent(editingEvent?.id, title, desc, img, startMs, endMs, pub, sort, cb)
            }
        )
        return
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (tab == 1 || tab == 2) {
                FloatingActionButton(
                    onClick = {
                        if (tab == 1) { editingEvent = null; showEventForm = true }
                        else { editingService = null; showServiceForm = true }
                    },
                    containerColor = GrahaGreen,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah konten")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Kelola Website", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Konten informatif saja • tombol WA tanpa prefill",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = tab == 0, onClick = { tab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 3)) { Text("Info & Hero", maxLines = 1) }
                    SegmentedButton(selected = tab == 1, onClick = { tab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 3)) { Text("Event", maxLines = 1) }
                    SegmentedButton(selected = tab == 2, onClick = { tab = 2 }, shape = SegmentedButtonDefaults.itemShape(2, 3)) { Text("Frame", maxLines = 1) }
                }
            }

            when (tab) {
                0 -> item { WebsiteSettingsEditor(state, onSaveWebsite) }
                1 -> {
                    item {
                        InfoNoteBanner("Event baru default Draft. Event otomatis pindah ke arsip saat melewati Tanggal Berakhir (WIB) dan tidak tampil lagi ke pelanggan.")
                    }
                    items(activeEvents, key = { it.id }) { e ->
                        EventAdminCard(
                            event = e,
                            nowMillis = now,
                            onPreview = { previewEvent = e },
                            onEdit = { editingEvent = e; showEventForm = true },
                            onDelete = { deleteEventTarget = e }
                        )
                    }
                    if (expiredEvents.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { showArchivedEvents = !showArchivedEvents },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Archive, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Arsip Kedaluwarsa (${expiredEvents.size})")
                                Spacer(Modifier.width(6.dp))
                                Icon(if (showArchivedEvents) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                            }
                        }
                        if (showArchivedEvents) {
                            items(expiredEvents, key = { "arch-${it.id}" }) { e ->
                                EventAdminCard(
                                    event = e,
                                    nowMillis = now,
                                    onPreview = { previewEvent = e },
                                    onEdit = { editingEvent = e; showEventForm = true },
                                    onDelete = { deleteEventTarget = e }
                                )
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        InfoNoteBanner("Layanan Perbaikan Frame Raket hanya informatif (tanpa checkout/antrean/order). Jasa aktual onsite dicatat melalui Nota manual.")
                    }
                    items(state.racketServices, key = { it.id }) { s ->
                        val (bg, fg, lbl) = if (s.isPublished) Triple(StatusEmeraldBg, StatusEmeraldText, "Publik") else Triple(StatusAmberBg, StatusAmberText, "Draft")
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MediaImage(
                                        imageRef = s.imageRef,
                                        fallbackRes = R.drawable.img_racket_repair,
                                        contentDescription = s.title,
                                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusPill(lbl, bg, fg)
                                        Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (!s.priceText.isNullOrBlank()) {
                                            Text(s.priceText, style = MaterialTheme.typography.bodySmall, color = GrahaGreen, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                Text(s.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { previewService = s }, modifier = Modifier.height(48.dp)) {
                                        Icon(Icons.Outlined.Visibility, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preview")
                                    }
                                    OutlinedButton(
                                        onClick = { Formatters.openWhatsAppWithoutPrefill(context, state.websiteSettings.whatsapp) },
                                        enabled = IndonesianPhoneValidator.toWaDigitsOrNull(state.websiteSettings.whatsapp) != null,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WA")
                                    }
                                    IconButton(onClick = { editingService = s; showServiceForm = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit layanan")
                                    }
                                    IconButton(onClick = { deleteServiceTarget = s }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus layanan", tint = StatusRedText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showServiceForm) {
        ServiceFormDialog(
            initial = editingService,
            onDismiss = { showServiceForm = false },
            onSave = { title, desc, img, priceText, pub, sort ->
                onSaveService(editingService?.id, title, desc, img, priceText, pub, sort)
                showServiceForm = false
            }
        )
    }
    deleteEventTarget?.let { t ->
        ConfirmActionDialog(
            "Hapus Event?",
            "Event '${t.title}' akan di-soft delete dan hilang dari website publik.",
            "Hapus",
            true,
            { onDeleteEvent(t.id); deleteEventTarget = null },
            { deleteEventTarget = null }
        )
    }
    deleteServiceTarget?.let { t ->
        ConfirmActionDialog(
            "Hapus Layanan?",
            "Layanan '${t.title}' akan di-soft delete dan hilang dari website publik.",
            "Hapus",
            true,
            { onDeleteService(t.id); deleteServiceTarget = null },
            { deleteServiceTarget = null }
        )
    }
    previewEvent?.let { e ->
        val dateText = BusinessRules.formatEventDateRangeWib(e.startAtMillis, e.endAtMillis)
        AlertDialog(
            onDismissRequest = { previewEvent = null },
            title = { Text("Preview Event") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaImage(e.imageRef, R.drawable.img_event_banner, e.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                    Text(dateText, style = MaterialTheme.typography.labelMedium, color = GrahaGreen, fontWeight = FontWeight.SemiBold)
                    Text(e.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(e.description, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Tombol Hubungi Admin mengarah ke ${BusinessRules.buildWhatsAppUrlNoPrefill(state.websiteSettings.whatsapp)} tanpa teks prefill.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { previewEvent = null }) { Text("Tutup") } }
        )
    }
    previewService?.let { s ->
        AlertDialog(
            onDismissRequest = { previewService = null },
            title = { Text("Preview Layanan Frame") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaImage(s.imageRef, R.drawable.img_racket_repair, s.title, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp)))
                    Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!s.priceText.isNullOrBlank()) Text(s.priceText, style = MaterialTheme.typography.bodySmall, color = GrahaGreen, fontWeight = FontWeight.SemiBold)
                    Text(s.description, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { previewService = null }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun EventAdminCard(
    event: EventEntity,
    nowMillis: Long,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val lifecycle = BusinessRules.resolveEventLifecycle(event.isPublished, event.deletedAtMillis, event.startAtMillis, event.endAtMillis, nowMillis)
    val (bg, fg, lbl) = when (lifecycle) {
        EventLifecycle.ACTIVE -> Triple(StatusEmeraldBg, StatusEmeraldText, "Aktif")
        EventLifecycle.SCHEDULED -> Triple(StatusBlueBg, StatusBlueText, "Terjadwal")
        EventLifecycle.UNPUBLISHED -> Triple(StatusAmberBg, StatusAmberText, "Draft")
        EventLifecycle.EXPIRED -> Triple(StatusSlateBg, StatusSlateText, "Kedaluwarsa")
    }
    val dateRangeText = BusinessRules.formatEventDateRangeWib(event.startAtMillis, event.endAtMillis)

    GrahaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaImage(
                imageRef = event.imageRef,
                fallbackRes = R.drawable.img_event_banner,
                contentDescription = event.title,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(lbl, bg, fg)
                Text("Urutan #${event.sortOrder}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp), tint = GrahaGreen)
                Text(dateRangeText, style = MaterialTheme.typography.bodySmall, color = GrahaGreen, fontWeight = FontWeight.SemiBold)
            }
            Text(event.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onPreview, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.Visibility, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Preview")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit event")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus event", tint = StatusRedText)
                }
            }
        }
    }
}

@Composable
private fun WebsiteSettingsEditor(
    state: GrahaUiState,
    onSave: (String, String, String, String, String, (DomainResult<WebsiteSettingsEntity>) -> Unit) -> Unit
) {
    val ws = state.websiteSettings
    var heroRef by remember(ws) { mutableStateOf(ws.heroImageRef) }
    var greeting by remember(ws) { mutableStateOf(ws.greeting) }
    var whatsapp by remember(ws) { mutableStateOf(ws.whatsapp) }
    var waTouched by remember { mutableStateOf(false) }
    var address by remember(ws) { mutableStateOf(ws.address) }
    var description by remember(ws) { mutableStateOf(ws.description) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val waValidation = IndonesianPhoneValidator.validate(whatsapp, required = true)
    val waError = if (waTouched && waValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
        waValidation.message
    } else null

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) heroRef = uri.toString()
    }

    GrahaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MediaImage(heroRef, R.drawable.img_gor_hero, "Hero GOR", Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)))
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ganti Foto Hero (Photo Picker)")
            }
            OutlinedTextField(value = greeting, onValueChange = { greeting = it }, label = { Text("Greeting Beranda") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it; waTouched = true; saveError = null },
                label = { Text("Nomor WhatsApp Resmi GOR") },
                placeholder = { Text("085230012179") },
                isError = waError != null,
                supportingText = {
                    Text(
                        waError ?: "Sumber utama tombol WA di Event & Perbaikan Frame (tanpa prefill).",
                        color = if (waError != null) StatusRedText else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat Lengkap") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Deskripsi GOR") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            saveError?.let { err ->
                Surface(color = StatusRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(err, color = StatusRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }
            Button(
                onClick = {
                    waTouched = true
                    if (waValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
                        saveError = waValidation.message
                        return@Button
                    }
                    saveError = null
                    onSave(heroRef, greeting, whatsapp, address, description) { res ->
                        if (res is DomainResult.Error) saveError = res.message
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Simpan Perubahan Website (v${ws.version})") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventFormDialog(
    initial: EventEntity?,
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        String?,
        Long?,
        Long?,
        Boolean,
        Int,
        (DomainResult<EventEntity>) -> Unit
    ) -> Unit
) {
    val todayWibStart = remember { BusinessRules.startOfWibDay(System.currentTimeMillis()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var imageRef by remember { mutableStateOf(initial?.imageRef ?: "drawable:img_event_banner") }
    var isPublished by remember { mutableStateOf(initial?.isPublished ?: false) } // default Draft per v3.2
    var sortText by remember { mutableStateOf((initial?.sortOrder ?: 0).toString()) }

    var startDayWib by remember {
        mutableStateOf(initial?.startAtMillis?.let { BusinessRules.startOfWibDay(it) } ?: todayWibStart)
    }
    var endDayWib by remember {
        mutableStateOf(
            initial?.endAtMillis?.let { BusinessRules.exclusiveEndToInclusiveWibDay(it) }
                ?: (todayWibStart + 3L * com.example.core.domain.GrahaConstants.ONE_DAY_MS)
        )
    }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) imageRef = uri.toString()
    }

    val rangeValidationError = BusinessRules.validateEventDateRange(
        startDayWibMillis = startDayWib,
        endDayWibMillis = endDayWib,
        todayStartWibMillis = todayWibStart,
        originalStartDayWibMillis = initial?.startAtMillis
    )

    androidx.activity.compose.BackHandler(enabled = true) { if (!isSubmitting) onDismiss() }
    // NavHost already applies IME insets. One scroll container keeps actions below inputs.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss, enabled = !isSubmitting) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Batal") }
            Text(if (initial == null) "Tambah Event" else "Edit Event", style = MaterialTheme.typography.titleLarge)
        }
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; submitError = null },
                    label = { Text("Judul Event (max 120)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it; submitError = null },
                    label = { Text("Deskripsi") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )
                Text("Jadwal Tayang Event (WIB)", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mulai: ${BusinessRules.formatWibDateFull(startDayWib)}")
                }
                OutlinedButton(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Berakhir: ${BusinessRules.formatWibDateFull(endDayWib)}")
                }
                Text(
                    "Rentang: ${BusinessRules.formatEventDateRangeWib(startDayWib, BusinessRules.wibEndDateToExclusiveUtc(endDayWib))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = GrahaGreen,
                    fontWeight = FontWeight.SemiBold
                )
                if (rangeValidationError != null) {
                    Surface(color = StatusRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(rangeValidationError, color = StatusRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
                OutlinedTextField(
                    value = sortText,
                    onValueChange = { sortText = it.filter(Char::isDigit) },
                    label = { Text("Urutan Tampil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Publikasikan (default Draft)")
                    Switch(checked = isPublished, onCheckedChange = { isPublished = it })
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Pilih Banner Event") }
                SelectedImagePreview(imageRef, "Pratinjau banner event")
                submitError?.let { err ->
                    Surface(color = StatusRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(err, color = StatusRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") }
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    if (rangeValidationError != null) {
                        submitError = rangeValidationError
                        return@Button
                    }
                    isSubmitting = true
                    submitError = null
                    val endExclusive = BusinessRules.wibEndDateToExclusiveUtc(endDayWib)
                    onSave(title, desc, imageRef, startDayWib, endExclusive, isPublished, sortText.toIntOrNull() ?: 0) { res ->
                        isSubmitting = false
                        when (res) {
                            is DomainResult.Success -> onDismiss()
                            is DomainResult.Error -> submitError = res.message
                        }
                    }
                },
                enabled = !isSubmitting && title.isNotBlank() && rangeValidationError == null
            ) { Text(if (isSubmitting) "Menyimpan..." else "Simpan") }
        }
    }

    if (showStartPicker) {
        val todayPickerUtc = remember { BusinessRules.wibDayStartToDatePickerUtc(todayWibStart) }
        val origStartUtc = remember(initial) { initial?.startAtMillis?.let { BusinessRules.wibDayStartToDatePickerUtc(it) } }
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = BusinessRules.wibDayStartToDatePickerUtc(startDayWib),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis >= todayPickerUtc || (origStartUtc != null && utcTimeMillis == origStartUtc)
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { utc ->
                        val pickedWib = BusinessRules.datePickerUtcToWibDayStart(utc)
                        startDayWib = pickedWib
                        if (endDayWib < pickedWib) endDayWib = pickedWib
                        submitError = null
                    }
                    showStartPicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("Batal") } }
        ) {
            DatePicker(state = dpState)
        }
    }

    if (showEndPicker) {
        val minEndPickerUtc = remember(startDayWib) { BusinessRules.wibDayStartToDatePickerUtc(startDayWib) }
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = BusinessRules.wibDayStartToDatePickerUtc(endDayWib.coerceAtLeast(startDayWib)),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis >= minEndPickerUtc
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { utc ->
                        endDayWib = BusinessRules.datePickerUtcToWibDayStart(utc)
                        submitError = null
                    }
                    showEndPicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showEndPicker = false }) { Text("Batal") } }
        ) {
            DatePicker(state = dpState)
        }
    }
}

@Composable
private fun ServiceFormDialog(
    initial: RacketServiceEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String?, Boolean, Int) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var priceText by remember { mutableStateOf(initial?.priceText ?: "") }
    var imageRef by remember { mutableStateOf(initial?.imageRef ?: "drawable:img_racket_repair") }
    var isPublished by remember { mutableStateOf(initial?.isPublished ?: false) } // default Draft per v3.2
    var sortText by remember { mutableStateOf((initial?.sortOrder ?: 0).toString()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) imageRef = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Layanan Frame" else "Edit Layanan Frame") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nama Layanan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Teks Harga Informatif (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(value = sortText, onValueChange = { sortText = it.filter(Char::isDigit) }, label = { Text("Urutan Tampil") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Publikasikan (default Draft)")
                    Switch(checked = isPublished, onCheckedChange = { isPublished = it })
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Pilih Foto Layanan") }
                SelectedImagePreview(imageRef, "Pratinjau foto layanan frame")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, desc, imageRef, priceText.ifBlank { null }, isPublished, sortText.toIntOrNull() ?: 0) },
                enabled = title.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
