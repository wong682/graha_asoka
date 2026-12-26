package com.example.feature.booking

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.data.BookingEntity
import com.example.core.data.BusinessSettingsEntity
import com.example.core.data.CourtBlockEntity
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.BookingStatus
import com.example.core.domain.BusinessRules
import com.example.core.domain.DomainResult
import com.example.core.domain.GrahaConstants
import com.example.core.domain.IndonesianPhoneValidator
import com.example.core.domain.SessionStatus

private fun activeCourtIntervalsForDay(
    courtCode: String,
    dayStartMillis: Long,
    bookings: List<BookingEntity>,
    blocks: List<CourtBlockEntity>,
    excludeBookingId: String? = null
): List<Pair<Long, Long>> {
    val dayEnd = dayStartMillis + GrahaConstants.ONE_DAY_MS
    val bookingIntervals = bookings.filter { b ->
        val isBlocking = b.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) ||
            b.sessionStatus == SessionStatus.PLAYING
        b.id != excludeBookingId &&
            b.courtCode == courtCode &&
            isBlocking &&
            b.endAtMillis > dayStartMillis &&
            b.startAtMillis < dayEnd
    }.map { it.startAtMillis to it.endAtMillis }

    val blockIntervals = blocks.filter { blk ->
        blk.courtCode == courtCode &&
            blk.endAtMillis > dayStartMillis &&
            blk.startAtMillis < dayEnd
    }.map { it.startAtMillis to it.endAtMillis }

    return bookingIntervals + blockIntervals
}

@Composable
private fun DialogErrorBanner(message: String?) {
    if (message.isNullOrBlank()) return
    Surface(
        color = StatusRedBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = StatusRedText,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
fun WalkInBookingDialog(
    settings: BusinessSettingsEntity,
    selectedDayStartMillis: Long,
    existingBookings: List<BookingEntity>,
    existingBlocks: List<CourtBlockEntity>,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        phone: String,
        courtCode: String,
        startHour: Int,
        durationHours: Int,
        onResult: (DomainResult<BookingEntity>) -> Unit
    ) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    val todayStart = remember { BusinessRules.startOfWibDay(now) }
    val isToday = BusinessRules.startOfWibDay(selectedDayStartMillis) == todayStart
    val currentWibHour = remember { BusinessRules.wibHourOfDay(now) }

    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var phoneTouched by remember { mutableStateOf(false) }
    var courtCode by remember { mutableStateOf("01") }
    var startHour by remember {
        mutableIntStateOf(
            if (isToday) currentWibHour.coerceIn(settings.openingHour, (settings.closingHour - 1).coerceAtLeast(settings.openingHour))
            else settings.openingHour
        )
    }
    var duration by remember { mutableIntStateOf(1) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val courtIntervals = remember(courtCode, selectedDayStartMillis, existingBookings, existingBlocks) {
        activeCourtIntervalsForDay(courtCode, selectedDayStartMillis, existingBookings, existingBlocks)
    }

    fun slotStatusLabel(hour: Int): String? {
        if (isToday && hour < currentWibHour) return "Lewat"
        val s = BusinessRules.wibMillisAt(selectedDayStartMillis, hour)
        val e = s + GrahaConstants.ONE_HOUR_MS
        val blkHit = existingBlocks.any {
            it.courtCode == courtCode && BusinessRules.hasIntervalOverlap(it.startAtMillis, it.endAtMillis, s, e)
        }
        if (blkHit) return "Blok"
        val bkgHit = existingBookings.any {
            val blocking = it.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED) ||
                it.sessionStatus == SessionStatus.PLAYING
            it.courtCode == courtCode && blocking && BusinessRules.hasIntervalOverlap(it.startAtMillis, it.endAtMillis, s, e)
        }
        if (bkgHit) return "Terisi"
        return null
    }

    // Automatically move startHour to first free slot when court changes and selected hour is blocked/occupied.
    LaunchedEffect(courtCode, courtIntervals) {
        if (slotStatusLabel(startHour) != null) {
            val firstFree = (settings.openingHour until settings.closingHour).firstOrNull { slotStatusLabel(it) == null }
            if (firstFree != null) startHour = firstFree
        }
    }

    val selectedStartMillis = BusinessRules.wibMillisAt(selectedDayStartMillis, startHour)
    val startSlotBlocked = slotStatusLabel(startHour) != null
    val maxFreeDuration = if (startSlotBlocked) 0 else BusinessRules.maxAvailableConsecutiveHours(
        startMillis = selectedStartMillis,
        closingHour = settings.closingHour,
        activeIntervals = courtIntervals
    )
    val safeDuration = if (maxFreeDuration >= 1) duration.coerceIn(1, maxFreeDuration) else 1
    val estTotal = BusinessRules.calculateRentAmount(safeDuration, settings.hourlyRate, settings.minimumBookingCharge)

    val phoneValidation = IndonesianPhoneValidator.validate(phone, required = true)
    val phoneError = if (phoneTouched && phoneValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
        phoneValidation.message
    } else null

    val canSubmit = !isSubmitting &&
        name.isNotBlank() &&
        phoneValidation is IndonesianPhoneValidator.ValidationResult.Valid &&
        maxFreeDuration >= 1

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Tambah Booking Walk-in") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Tanggal: ${Formatters.wibDayDate(selectedDayStartMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        submitError = null
                    },
                    label = { Text("Nama Pelanggan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        phoneTouched = true
                        submitError = null
                    },
                    label = { Text("Nomor WhatsApp (wajib)") },
                    placeholder = { Text("085230012179") },
                    isError = phoneError != null,
                    supportingText = {
                        Text(
                            phoneError ?: "Format: 08..., 628..., atau +628...",
                            color = if (phoneError != null) StatusRedText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Pilih Lapangan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GrahaConstants.COURT_CODES.forEach { code ->
                        FilterChip(
                            selected = courtCode == code,
                            onClick = {
                                courtCode = code
                                submitError = null
                            },
                            label = { Text(code) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text("Jam Mulai (WIB) — slot terisi/lewat dinonaktifkan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (settings.openingHour until settings.closingHour).forEach { h ->
                        val statusTag = slotStatusLabel(h)
                        val label = if (statusTag != null) String.format("%02d:00 (%s)", h, statusTag)
                        else String.format("%02d:00", h)
                        FilterChip(
                            selected = startHour == h && statusTag == null,
                            onClick = {
                                startHour = h
                                submitError = null
                            },
                            enabled = statusTag == null,
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                if (maxFreeDuration == 0) {
                    DialogErrorBanner("Tidak ada jam kosong yang tersedia di Lapangan $courtCode pada tanggal ini. Pilih lapangan atau tanggal lain.")
                } else {
                    Text("Durasi Berurutan Tersedia (maks ${maxFreeDuration} jam)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..maxFreeDuration.coerceAtMost(6)).forEach { d ->
                            FilterChip(
                                selected = safeDuration == d,
                                onClick = {
                                    duration = d
                                    submitError = null
                                },
                                label = { Text("${d} jam") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Text(
                        "Estimasi Biaya: ${Formatters.idr(estTotal)} (min Rp20.000, bayar setelah main)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                DialogErrorBanner(submitError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    phoneTouched = true
                    if (phoneValidation is IndonesianPhoneValidator.ValidationResult.Invalid) {
                        submitError = phoneValidation.message
                        return@Button
                    }
                    isSubmitting = true
                    submitError = null
                    onSubmit(name, phone, courtCode, startHour, safeDuration) { res ->
                        isSubmitting = false
                        when (res) {
                            is DomainResult.Success -> onDismiss()
                            is DomainResult.Error -> submitError = res.message
                        }
                    }
                },
                enabled = canSubmit
            ) { Text(if (isSubmitting) "Menyimpan..." else "Simpan Walk-in") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") }
        }
    )
}

@Composable
fun BlockCourtDialog(
    settings: BusinessSettingsEntity,
    selectedDayStartMillis: Long,
    existingBookings: List<BookingEntity>,
    existingBlocks: List<CourtBlockEntity>,
    onDismiss: () -> Unit,
    onSubmit: (
        courtCode: String,
        startHour: Int,
        durationHours: Int,
        reason: String,
        onResult: (DomainResult<CourtBlockEntity>) -> Unit
    ) -> Unit
) {
    var courtCode by remember { mutableStateOf("01") }
    var startHour by remember { mutableIntStateOf(settings.openingHour.coerceAtLeast(10)) }
    var duration by remember { mutableIntStateOf(1) }
    var reason by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val courtIntervals = remember(courtCode, selectedDayStartMillis, existingBookings, existingBlocks) {
        activeCourtIntervalsForDay(courtCode, selectedDayStartMillis, existingBookings, existingBlocks)
    }

    fun isBlockedHour(h: Int): Boolean {
        val s = BusinessRules.wibMillisAt(selectedDayStartMillis, h)
        val e = s + GrahaConstants.ONE_HOUR_MS
        return courtIntervals.any { (a, b) -> BusinessRules.hasIntervalOverlap(a, b, s, e) }
    }

    val maxFree = BusinessRules.maxAvailableConsecutiveHours(
        startMillis = BusinessRules.wibMillisAt(selectedDayStartMillis, startHour),
        closingHour = settings.closingHour,
        activeIntervals = courtIntervals
    )
    val safeDuration = if (maxFree >= 1) duration.coerceIn(1, maxFree) else 1

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Block Maintenance Lapangan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pilih Lapangan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GrahaConstants.COURT_CODES.forEach { code ->
                        FilterChip(
                            selected = courtCode == code,
                            onClick = { courtCode = code; submitError = null },
                            label = { Text(code) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text("Jam Mulai Maintenance (WIB)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (settings.openingHour until settings.closingHour).forEach { h ->
                        val busy = isBlockedHour(h)
                        FilterChip(
                            selected = startHour == h && !busy,
                            onClick = { startHour = h; submitError = null },
                            enabled = !busy,
                            label = { Text(if (busy) String.format("%02d:00 (Terisi)", h) else String.format("%02d:00", h)) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                if (maxFree >= 1) {
                    Text("Durasi (maks ${maxFree} jam)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..maxFree.coerceAtMost(5)).forEach { d ->
                            FilterChip(
                                selected = safeDuration == d,
                                onClick = { duration = d; submitError = null },
                                label = { Text("${d}j") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                } else {
                    DialogErrorBanner("Jam mulai bentrok dengan booking/blok aktif.")
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; submitError = null },
                    label = { Text("Alasan Maintenance (wajib)") },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogErrorBanner(submitError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    submitError = null
                    onSubmit(courtCode, startHour, safeDuration, reason) { res ->
                        isSubmitting = false
                        when (res) {
                            is DomainResult.Success -> onDismiss()
                            is DomainResult.Error -> submitError = res.message
                        }
                    }
                },
                enabled = !isSubmitting && reason.isNotBlank() && maxFree >= 1
            ) { Text(if (isSubmitting) "Menyimpan..." else "Block Slot") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") } }
    )
}

@Composable
fun ReasonInputDialog(
    title: String,
    label: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(label) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(reason)
                    onDismiss()
                },
                enabled = reason.isNotBlank()
            ) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun RescheduleBookingDialog(
    booking: BookingEntity,
    settings: BusinessSettingsEntity,
    existingBookings: List<BookingEntity>,
    existingBlocks: List<CourtBlockEntity>,
    onDismiss: () -> Unit,
    onSubmit: (
        newCourt: String,
        newStartHour: Int,
        onResult: (DomainResult<BookingEntity>) -> Unit
    ) -> Unit
) {
    val bookingDayStart = remember(booking) { BusinessRules.startOfWibDay(booking.startAtMillis) }
    val durationHours = remember(booking) {
        ((booking.endAtMillis - booking.startAtMillis) / GrahaConstants.ONE_HOUR_MS).toInt().coerceAtLeast(1)
    }
    var courtCode by remember { mutableStateOf(booking.courtCode) }
    var startHour by remember { mutableIntStateOf(BusinessRules.wibHourOfDay(booking.startAtMillis)) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val intervals = remember(courtCode, bookingDayStart, existingBookings, existingBlocks, booking.id) {
        activeCourtIntervalsForDay(courtCode, bookingDayStart, existingBookings, existingBlocks, excludeBookingId = booking.id)
    }

    fun hasConflict(hour: Int): Boolean {
        val s = BusinessRules.wibMillisAt(bookingDayStart, hour)
        val e = s + durationHours * GrahaConstants.ONE_HOUR_MS
        return intervals.any { (a, b) -> BusinessRules.hasIntervalOverlap(a, b, s, e) }
    }

    val currentConflict = hasConflict(startHour)

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Reschedule ${booking.publicRef}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Durasi (${durationHours} jam) & harga (${Formatters.idr(booking.rentAmount)}) tetap sama sesuai aturan v3.2.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Pilih Lapangan Baru", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GrahaConstants.COURT_CODES.forEach { code ->
                        FilterChip(
                            selected = courtCode == code,
                            onClick = { courtCode = code; submitError = null },
                            label = { Text(code) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text("Pilih Jam Mulai Baru (WIB)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (settings.openingHour..(settings.closingHour - durationHours).coerceAtLeast(settings.openingHour)).forEach { h ->
                        val busy = hasConflict(h)
                        FilterChip(
                            selected = startHour == h && !busy,
                            onClick = { startHour = h; submitError = null },
                            enabled = !busy,
                            label = { Text(if (busy) String.format("%02d:00 (Bentrok)", h) else String.format("%02d:00", h)) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                if (currentConflict) {
                    DialogErrorBanner("Slot jam yang dipilih bentrok dengan jadwal lain di Lapangan $courtCode.")
                }
                DialogErrorBanner(submitError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    submitError = null
                    onSubmit(courtCode, startHour) { res ->
                        isSubmitting = false
                        when (res) {
                            is DomainResult.Success -> onDismiss()
                            is DomainResult.Error -> submitError = res.message
                        }
                    }
                },
                enabled = !isSubmitting && !currentConflict
            ) { Text(if (isSubmitting) "Menyimpan..." else "Simpan Jadwal") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") } }
    )
}

@Composable
fun ExtendSessionDialog(
    booking: BookingEntity,
    onDismiss: () -> Unit,
    onSubmit: (extraHours: Int) -> Unit
) {
    var extraHours by remember { mutableIntStateOf(1) }
    val extraCost = booking.rateSnapshot * extraHours
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Perpanjang Sesi ${booking.publicRef}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 2, 3).forEach { h ->
                        FilterChip(
                            selected = extraHours == h,
                            onClick = { extraHours = h },
                            label = { Text("+${h} jam") },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text(
                    "Usulan biaya tambahan: ${Formatters.idr(extraCost)} (divalidasi tidak bentrok slot berikutnya).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSubmit(extraHours)
                onDismiss()
            }) { Text("Konfirmasi Extend") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
