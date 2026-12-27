package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.auth.AdminSessionState
import com.example.core.auth.AppMode
import com.example.core.auth.AuthService
import com.example.core.auth.AuthSessionManager
import com.example.core.auth.EmailUpdateResult
import com.example.core.auth.OtpVerificationResult
import com.example.core.auth.PasswordResetRequestResult
import com.example.core.data.ReportDataset
import com.example.core.data.ReportScope
import com.example.core.data.ReportClassification
import com.example.core.data.reportRange
import com.example.core.data.AdminProfileEntity
import com.example.core.data.AnalyticsCalculator
import com.example.core.data.AuditLogEntity
import com.example.core.data.BookingEntity
import com.example.core.data.BusinessSettingsEntity
import com.example.core.data.CourtBlockEntity
import com.example.core.data.EventEntity
import com.example.core.data.ExpenseEntity
import com.example.core.data.LiveGrahaRepository
import com.example.core.data.OrderEntity
import com.example.core.data.OrderItemEntity
import com.example.core.data.ProductEntity
import com.example.core.data.RacketServiceEntity
import com.example.core.data.ReceiptEntity
import com.example.core.data.WebsiteSettingsEntity
import com.example.core.domain.AnalyticsSummary
import com.example.core.domain.BusinessRules
import com.example.core.domain.DashboardSnapshot
import com.example.core.domain.DomainResult
import com.example.core.domain.ExpenseCategory
import com.example.core.domain.GrahaConstants
import com.example.core.domain.OrderStatus
import com.example.core.domain.ProductAvailability
import com.example.core.domain.ProductCategory
import com.example.core.domain.ReceiptSourceType
import com.example.core.domain.ReportPeriod
import com.example.core.notifications.AudioPlaybackResult
import com.example.core.notifications.NotificationDiagnostics
import com.example.core.notifications.NotificationHelper
import com.example.core.notifications.NotificationCursor
import com.example.core.domain.BookingSource
import com.example.core.domain.BookingStatus
import com.example.core.data.BookingResetPreview
import com.example.core.data.BookingResetScope
import com.example.core.data.ReportRange
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GrahaUiState(
    val session: AdminSessionState = AdminSessionState(),
    val adminProfile: AdminProfileEntity = AdminProfileEntity(),
    val businessSettings: BusinessSettingsEntity = BusinessSettingsEntity(),
    val websiteSettings: WebsiteSettingsEntity = WebsiteSettingsEntity(),
    val events: List<EventEntity> = emptyList(),
    val racketServices: List<RacketServiceEntity> = emptyList(),
    val bookings: List<BookingEntity> = emptyList(),
    val blocks: List<CourtBlockEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(),
    val orderItems: List<OrderItemEntity> = emptyList(),
    val receipts: List<ReceiptEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val dashboard: DashboardSnapshot = DashboardSnapshot(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    val selectedScheduleDayOffset: Int = 0,
    val lastRecoveryToken: String? = null,
    val notificationDiagnostics: NotificationDiagnostics = NotificationDiagnostics(
        permissionGranted = true,
        notificationsEnabled = true,
        ringerModeLabel = "Normal",
        dndActive = false,
        notifVolume = 0,
        notifMaxVolume = 0
    ),
    val isBusy: Boolean = false,
    val reportData: ReportDataset? = null,
    val testMode: Boolean = false
) {
    val isPreviewMode: Boolean get() = session.appMode == AppMode.LOCAL_PREVIEW
}

private data class CoreRecordsBundle(
    val business: BusinessSettingsEntity,
    val profile: AdminProfileEntity,
    val website: WebsiteSettingsEntity,
    val events: List<EventEntity>,
    val services: List<RacketServiceEntity>,
    val bookings: List<BookingEntity>
)

private data class OpsRecordsBundle(
    val blocks: List<CourtBlockEntity>,
    val products: List<ProductEntity>,
    val orders: List<OrderEntity>,
    val orderItems: List<OrderItemEntity>,
    val receipts: List<ReceiptEntity>
)

class GrahaAdminViewModel(
    private val repository: LiveGrahaRepository,
    private val authService: AuthService,
    private val sessionManager: AuthSessionManager,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    val liveProblem = repository.problem
    val testMode = repository.testMode
    fun setTestMode(enabled:Boolean) { repository.setTestMode(enabled) }
    val isMockAuthMode: Boolean get() = authService.isMockMode
    val authProviderAvailable: Boolean get() = authService.isAvailable
    val authProviderLabel: String get() = authService.providerLabel
    val authProviderDescription: String get() = authService.providerDescription
    val authEmailPlaceholder: String get() = authService.emailPlaceholder
    val authSimulatedOtpNotice: String? get() = authService.simulatedOtpNotice

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _scheduleDayOffset = MutableStateFlow(0)
    private val _recoveryToken = MutableStateFlow<String?>(null)
    private val _notifDiagnostics = MutableStateFlow(notificationHelper.getDiagnostics())

    private val coreFlow = combine(
        repository.businessSettings,
        repository.adminProfile,
        repository.websiteSettings,
        repository.events,
        repository.racketServices,
        repository.bookings
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreRecordsBundle(
            business = arr[0] as BusinessSettingsEntity,
            profile = arr[1] as AdminProfileEntity,
            website = arr[2] as WebsiteSettingsEntity,
            events = arr[3] as List<EventEntity>,
            services = arr[4] as List<RacketServiceEntity>,
            bookings = arr[5] as List<BookingEntity>
        )
    }

    private val opsFlow = combine(
        repository.blocks,
        repository.products,
        repository.orders,
        repository.orderItems,
        repository.receipts
    ) { bl, p, o, oi, r -> OpsRecordsBundle(bl, p, o, oi, r) }

    private val baseUiFlow = combine(
        sessionManager.sessionFlow,
        coreFlow,
        opsFlow,
        combine(repository.expenses, repository.auditLogs, _scheduleDayOffset, _recoveryToken, _notifDiagnostics) { ex, au, off, tok, diag ->
            Quint(ex, au, off, tok, diag)
        }
    ) { session, core, ops, extra ->
        GrahaUiState(
            session = session,
            adminProfile = core.profile,
            businessSettings = core.business,
            websiteSettings = core.website,
            events = core.events,
            racketServices = core.services,
            bookings = core.bookings,
            blocks = ops.blocks,
            products = ops.products,
            orders = ops.orders,
            orderItems = ops.orderItems,
            receipts = ops.receipts,
            expenses = extra.first,
            auditLogs = extra.second,

            selectedScheduleDayOffset = extra.third,
            lastRecoveryToken = extra.fourth,
            notificationDiagnostics = extra.fifth
        )
    }
    val uiState: StateFlow<GrahaUiState> = combine(baseUiFlow,repository.reportData,repository.testMode) { state,data,test ->
        state.copy(reportData=data,testMode=test,dashboard=data?.dashboard(System.currentTimeMillis()) ?: DashboardSnapshot(0,0,0,0,0,0,0,0,0,0))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GrahaUiState()
    )

    private val bookingCursor = NotificationCursor()
    private val orderCursor = NotificationCursor()
    init {
        // Observe every successful snapshot, including one loaded after a mutation or PDF export.
        viewModelScope.launch {
            combine(sessionManager.sessionFlow, repository.reportData) { prefs, data -> prefs to data }
                .collect { (prefs, data) ->
                    if (!prefs.isSignedIn) {
                        bookingCursor.reset(); orderCursor.reset()
                    } else if (data != null) {
                        val freshBookings = bookingCursor.newIds(data.bookings.map { it.id })
                        val freshOrders = orderCursor.newIds(data.orders.map { it.id })
                        if (prefs.bookingNotifEnabled) data.bookings.filter {
                            it.id in freshBookings && it.status in setOf(BookingStatus.PENDING_APPROVAL, BookingStatus.APPROVED)
                        }.forEach { notifyNewBooking(it) }
                        data.orders.filter { it.id in freshOrders && it.status == OrderStatus.WAITING }.forEach { order ->
                            notificationHelper.showOrderDingNotification("ord-new-${order.id}", order.publicRef, order.courtCode,
                                com.example.core.designsystem.Formatters.idr(order.total), prefs.orderDingEnabled)
                        }
                    }
                }
        }
    }

    private fun notifyNewBooking(booking: BookingEntity) {
        val title = if (booking.source == BookingSource.WALK_IN) "Walk-in Berhasil" else "Booking Online Baru"
        notificationHelper.showBookingNotification("bkg-new-${booking.id}", "$title • Lapangan ${booking.courtCode}", booking.publicRef, audible = true)
    }

    private data class Quint<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    private fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun refreshDiagnostics() {
        _notifDiagnostics.value = notificationHelper.getDiagnostics()
    }

    // Auth & Session (modular AuthService: dev MockAuthService now, SupabaseAuthService later)
    fun signIn(
        email: String,
        password: String,
        rememberEmail: Boolean,
        onResult: (DomainResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = authService.signIn(email, password)) {
                is DomainResult.Success -> {
                    val user = res.data
                    val refreshed = repository.refresh()
                    if (refreshed is DomainResult.Error) {
                        authService.signOut()
                        repository.clear()
                        onResult(refreshed)
                        return@launch
                    }
                    sessionManager.saveAuthenticatedSession(
                        user = user,
                        rememberEmail = rememberEmail
                    )
                    refreshDiagnostics()
                    val msg = if (user.isMockSession) {
                        "Masuk dengan akun simulasi (data lokal terpisah)."
                    } else {
                        "Berhasil masuk ke akun admin."
                    }
                    emitMessage(msg)
                    onResult(DomainResult.Success(Unit))
                }
                is DomainResult.Error -> {
                    onResult(res)
                }
            }
        }
    }

    fun forgetRememberedEmail() {
        viewModelScope.launch {
            sessionManager.forgetRememberedEmail()
            emitMessage("Email tersimpan dihapus dari perangkat ini.")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            sessionManager.signOut()
            authService.signOut()
            repository.clear()
            emitMessage("Keluar dari sesi admin.")
        }
    }

    fun updateAdminEmail(
        newEmail: String,
        currentPassword: String,
        onResult: (DomainResult<EmailUpdateResult>) -> Unit
    ) {
        viewModelScope.launch {
            val res = authService.updateEmail(newEmail, currentPassword)
            if (res is DomainResult.Success) {
                if (!res.data.verificationPending) {
                    sessionManager.updateCurrentEmail(res.data.updatedEmail)
                }
                emitMessage(res.data.message)
            }
            onResult(res)
        }
    }

    fun updateAdminPassword(
        currentPassword: String,
        newPassword: String,
        onResult: (DomainResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = authService.updatePassword(currentPassword, newPassword)
            if (res is DomainResult.Success) {
                sessionManager.signOut()
                repository.clear()
                emitMessage("Password berhasil diperbarui. Silakan masuk kembali dengan password baru.")
            }
            onResult(res)
        }
    }

    fun requestPasswordReset(
        email: String,
        onResult: (DomainResult<PasswordResetRequestResult>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(authService.requestPasswordReset(email))
        }
    }

    fun verifyResetOtp(
        email: String,
        otp: String,
        onResult: (DomainResult<OtpVerificationResult>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(authService.verifyResetOtp(email, otp))
        }
    }

    fun resetPassword(
        recoveryToken: String,
        newPassword: String,
        onResult: (DomainResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = authService.resetPassword(recoveryToken, newPassword)
            if (res is DomainResult.Success) {
                sessionManager.signOut()
                repository.clear()
            }
            onResult(res)
        }
    }

    fun setScheduleDayOffset(offset: Int) {
        _scheduleDayOffset.value = offset.coerceIn(0, GrahaConstants.DEFAULT_BOOKING_HORIZON_DAYS)
    }

    fun refreshExpirySweep() {
        viewModelScope.launch {
            when (val res = refreshAndNotify()) {
                is DomainResult.Success -> emitMessage("Data Supabase diperbarui.")
                is DomainResult.Error -> emitMessage(res.message)
            }
            refreshDiagnostics()
        }
    }

    // Foreground refresh. Not an FCM replacement; never creates simulated orders.
    suspend fun refreshLive() { refreshAndNotify() }

    private suspend fun refreshAndNotify(): DomainResult<Unit> = repository.refresh()

    // Booking Actions
    fun createWalkIn(
        name: String,
        phone: String,
        courtCode: String,
        startHour: Int,
        durationHours: Int,
        onResult: (DomainResult<BookingEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val targetDay = BusinessRules.startOfWibDay(System.currentTimeMillis()) +
                _scheduleDayOffset.value * GrahaConstants.ONE_DAY_MS
            val startMillis = BusinessRules.wibMillisAt(targetDay, startHour)
            val res = repository.createWalkInBooking(name, phone, courtCode, startMillis, durationHours)
            when (res) {
                is DomainResult.Success -> {
                    if (uiState.value.session.bookingNotifEnabled) notifyNewBooking(res.data)
                    emitMessage("Walk-in ${res.data.publicRef} berhasil dibuat.")
                }
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun approveBooking(id: String) {
        viewModelScope.launch {
            when (val res = repository.approveBooking(id)) {
                is DomainResult.Success -> {
                    if (uiState.value.session.bookingNotifEnabled) {
                        notificationHelper.showBookingNotification(
                            "bkg-approve-${res.data.id}",
                            "Booking Disetujui • ${res.data.courtCode}",
                            "${res.data.publicRef} atas nama ${res.data.customerName}"
                        )
                    }
                    emitMessage("Booking ${res.data.publicRef} disetujui.")
                }
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun rejectBooking(id: String, reason: String) {
        viewModelScope.launch {
            when (val res = repository.rejectBooking(id, reason)) {
                is DomainResult.Success -> emitMessage("Booking ${res.data.publicRef} ditolak & slot dilepas.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun cancelBooking(id: String, reason: String) {
        viewModelScope.launch {
            when (val res = repository.cancelBooking(id, reason)) {
                is DomainResult.Success -> emitMessage("Booking ${res.data.publicRef} dibatalkan & slot dilepas.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun rescheduleBooking(
        id: String,
        newCourtCode: String,
        newStartHour: Int,
        onResult: (DomainResult<BookingEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val existing = uiState.value.bookings.firstOrNull { it.id == id } ?: run { onResult(DomainResult.Error("NOT_FOUND", "Booking tidak ditemukan.")); return@launch }
            val day = BusinessRules.startOfWibDay(existing.startAtMillis)
            val newStart = BusinessRules.wibMillisAt(day, newStartHour)
            val res = repository.rescheduleBooking(id, newCourtCode, newStart)
            when (res) {
                is DomainResult.Success -> emitMessage("Reschedule ${res.data.publicRef} berhasil (harga tetap).")
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun startSession(id: String) {
        viewModelScope.launch {
            when (val res = repository.startSession(id)) {
                is DomainResult.Success -> emitMessage("Sesi ${res.data.publicRef} dimulai.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun endSession(id: String) {
        viewModelScope.launch {
            when (val res = repository.endSession(id)) {
                is DomainResult.Success -> emitMessage("Sesi selesai. Status bayar: ${res.data.paymentStatus.label}.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun extendSession(id: String, extraHours: Int) {
        viewModelScope.launch {
            when (val res = repository.extendSession(id, extraHours)) {
                is DomainResult.Success -> emitMessage("Sesi diperpanjang +${extraHours} jam.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun markNoShow(id: String) {
        viewModelScope.launch {
            when (val res = repository.markNoShow(id)) {
                is DomainResult.Success -> emitMessage("Booking ditandai No-Show (tanpa penalti otomatis).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun addBlock(courtCode: String, startDay: Long, endDay: Long, reason: String,
        onResult: (DomainResult<CourtBlockEntity>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.addCourtBlock(courtCode, startDay, BusinessRules.wibEndDateToExclusiveUtc(endDay), reason)
            when (res) {
                is DomainResult.Success -> emitMessage("Penonaktifan Lapangan $courtCode dijadwalkan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun removeBlock(id: String) {
        viewModelScope.launch {
            when (val res = repository.removeCourtBlock(id)) {
                is DomainResult.Success -> emitMessage("Blok maintenance dilepas.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun confirmBookingPayment(bookingId: String) {
        viewModelScope.launch {
            when (val res = repository.confirmBookingPayment(bookingId)) {
                is DomainResult.Success -> emitMessage("Pembayaran diterima & Nota ${res.data.number} dibuat.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Order Actions
    fun transitionOrder(orderId: String, target: OrderStatus, reason: String? = null) {
        viewModelScope.launch {
            when (val res = repository.transitionOrder(orderId, target, reason)) {
                is DomainResult.Success -> emitMessage("Order ${res.data.publicRef} -> ${target.label}.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun cancelOrderItem(orderId: String, itemId: String, reason: String) {
        viewModelScope.launch {
            when (val res = repository.cancelOrderItem(orderId, itemId, reason)) {
                is DomainResult.Success -> emitMessage("Item dibatalkan. Total baru Rp${res.data.total}.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun confirmOrderPayment(orderId: String) {
        viewModelScope.launch {
            when (val res = repository.confirmOrderPayment(orderId)) {
                is DomainResult.Success -> emitMessage("Pembayaran order diterima & Nota ${res.data.number} dibuat.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun simulateIncomingOrder() {
        viewModelScope.launch {
            when (val res = repository.simulateIncomingOrder()) {
                is DomainResult.Success -> {
                    val soundEnabled = uiState.value.session.orderDingEnabled
                    val audioRes = notificationHelper.showOrderDingNotification(
                        eventKey = "ord-new-${res.data.id}",
                        orderRef = res.data.publicRef,
                        courtCode = res.data.courtCode,
                        totalText = "Rp${res.data.total}",
                        soundEnabled = soundEnabled
                    )
                    val audioHint = when (audioRes) {
                        AudioPlaybackResult.Played -> " (ding diputar)"
                        is AudioPlaybackResult.MutedOrDnd -> " (${audioRes.reason})"
                        is AudioPlaybackResult.Failed -> " (audio gagal: ${audioRes.error})"
                    }
                    emitMessage("Order simulasi masuk: ${res.data.publicRef}$audioHint")
                }
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Catalog CRUD
    fun saveProduct(
        id: String?,
        name: String,
        description: String,
        category: ProductCategory,
        price: Long,
        availability: ProductAvailability,
        imageRef: String?
    ) {
        viewModelScope.launch {
            when (val res = repository.saveProduct(id, name, description, category, price, availability, imageRef)) {
                is DomainResult.Success -> emitMessage("Produk ${res.data.name} tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun toggleProductAvailability(id: String) {
        viewModelScope.launch {
            when (val res = repository.toggleProductAvailability(id)) {
                is DomainResult.Success -> {
                    val note = if (res.data > 0) " (${res.data} item Menunggu otomatis batal)" else ""
                    emitMessage("Status ketersediaan diperbarui.$note")
                }
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun deleteProduct(id: String) {
        viewModelScope.launch {
            when (val res = repository.softDeleteProduct(id)) {
                is DomainResult.Success -> emitMessage("Produk dihapus (soft delete). ${res.data} item Menunggu dibatalkan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Receipts & Corrections
    fun saveManualReceipt(id: String?, sourceType: ReceiptSourceType, title: String, description: String, amount: Long) {
        viewModelScope.launch {
            when (val res = repository.saveManualReceipt(id, sourceType, title, description, amount)) {
                is DomainResult.Success -> emitMessage("Nota manual ${res.data.number} tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun deleteManualReceipt(id: String) {
        viewModelScope.launch {
            when (val res = repository.softDeleteManualReceipt(id)) {
                is DomainResult.Success -> emitMessage("Nota manual dihapus (soft delete audit).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun correctAutoReceipt(receiptId: String, correctedAmount: Long, reason: String) {
        viewModelScope.launch {
            when (val res = repository.correctAutoReceipt(receiptId, correctedAmount, reason)) {
                is DomainResult.Success -> emitMessage("Koreksi audit ${res.data.number} dicatat.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Expenses
    fun saveExpense(id: String?, name: String, category: ExpenseCategory, amount: Long, description: String, proofRef: String?) {
        viewModelScope.launch {
            when (val res = repository.saveExpense(id, name, category, amount, description, proofRef)) {
                is DomainResult.Success -> emitMessage("Pengeluaran ${res.data.name} tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun deleteExpense(id: String) {
        viewModelScope.launch {
            when (val res = repository.softDeleteExpense(id)) {
                is DomainResult.Success -> emitMessage("Pengeluaran dihapus (soft delete audit).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Profile, Settings & Notifications
    fun updateAdminProfile(
        displayName: String,
        avatarImageRef: String?,
        officialWhatsapp: String,
        onResult: (DomainResult<AdminProfileEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateAdminProfile(displayName, avatarImageRef, officialWhatsapp)
            when (res) {
                is DomainResult.Success -> emitMessage("Profil admin & nomor WA resmi tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun updateBusinessSettings(openingHour: Int, closingHour: Int, hourlyRate: Long) {
        viewModelScope.launch {
            when (val res = repository.updateBusinessSettings(openingHour, closingHour, hourlyRate)) {
                is DomainResult.Success -> emitMessage("Pengaturan jam & tarif tersimpan (v${res.data.version}).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun updateNotificationPrefs(orderDing: Boolean, bookingNotif: Boolean) {
        viewModelScope.launch {
            sessionManager.updateNotificationPrefs(orderDing, bookingNotif)
            refreshDiagnostics()
            emitMessage("Preferensi notifikasi disimpan.")
        }
    }

    /** Plays the real bundled ding WAV file directly without creating fake orders or faking success. */
    fun testOrderDing(): AudioPlaybackResult {
        refreshDiagnostics()
        val result = if (!uiState.value.session.orderDingEnabled) {
            AudioPlaybackResult.MutedOrDnd("Suara notifikasi order sedang dinonaktifkan di pengaturan.")
        } else {
            notificationHelper.playBundledDing(forTest = true)
        }
        when (result) {
            AudioPlaybackResult.Played ->
                emitMessage("Nada ding order berhasil diputar (file audio order_ding.wav).")
            is AudioPlaybackResult.MutedOrDnd ->
                emitMessage("Audio tidak berbunyi: ${result.reason}")
            is AudioPlaybackResult.Failed ->
                emitMessage("Gagal memutar audio ding: ${result.error}")
        }
        return result
    }

    fun issueRecoveryToken(rawPhone: String, onResult: (DomainResult<String>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.issueCustomerRecoveryToken(rawPhone)
            when (res) {
                is DomainResult.Success -> {
                    _recoveryToken.value = res.data
                    emitMessage("Token recovery dibuat. Serahkan hanya setelah verifikasi penguasaan WA.")
                }
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun clearRecoveryToken() {
        _recoveryToken.value = null
    }

    fun resetDemoData() {
        viewModelScope.launch {
            emitMessage("Reset simulasi dinonaktifkan; tidak ada data server yang dihapus.")
        }
    }

    // Dynamic Content Management v3.2
    fun updateWebsiteSettings(
        heroRef: String,
        greeting: String,
        whatsapp: String,
        address: String,
        description: String,
        onResult: (DomainResult<WebsiteSettingsEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateWebsiteSettings(heroRef, greeting, whatsapp, address, description)
            when (res) {
                is DomainResult.Success -> emitMessage("Informasi website diperbarui (v${res.data.version}).")
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun saveEvent(
        id: String?,
        title: String,
        description: String,
        imageRef: String?,
        startAtMillis: Long?,
        endAtMillis: Long?,
        isPublished: Boolean,
        sortOrder: Int,
        onResult: (DomainResult<EventEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveEvent(id, title, description, imageRef, startAtMillis, endAtMillis, isPublished, sortOrder)
            when (res) {
                is DomainResult.Success -> emitMessage("Event '${res.data.title}' tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch {
            when (val res = repository.softDeleteEvent(id)) {
                is DomainResult.Success -> emitMessage("Event dihapus (soft delete).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun saveRacketService(
        id: String?,
        title: String,
        description: String,
        imageRef: String?,
        priceText: String?,
        isPublished: Boolean,
        sortOrder: Int
    ) {
        viewModelScope.launch {
            when (val res = repository.saveRacketService(id, title, description, imageRef, priceText, isPublished, sortOrder)) {
                is DomainResult.Success -> emitMessage("Layanan '${res.data.title}' tersimpan.")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun deleteRacketService(id: String) {
        viewModelScope.launch {
            when (val res = repository.softDeleteRacketService(id)) {
                is DomainResult.Success -> emitMessage("Layanan perbaikan frame dihapus (soft delete).")
                is DomainResult.Error -> emitMessage(res.message)
            }
        }
    }

    // Classification and official export both use the server snapshot, not screen-local edited totals.
    fun issueWebTestCode(onResult:(DomainResult<String>)->Unit) {
        viewModelScope.launch { onResult(repository.issueWebTestCode()) }
    }
    fun classifyReportRows(rows:List<ReportClassification>,dummy:Boolean,reason:String,onResult:(DomainResult<Unit>)->Unit) {
        viewModelScope.launch { onResult(repository.classifyReportRows(rows,dummy,reason)) }
    }
    private fun <T> reportAction(onResult:(DomainResult<Unit>)->Unit, operation:suspend ()->DomainResult<T>) {
        viewModelScope.launch {
            when(val result=operation()) {
                is DomainResult.Success -> onResult(DomainResult.Success(Unit))
                is DomainResult.Error -> onResult(result)
            }
        }
    }
    fun previewBookingReset(range:ReportRange, scope:BookingResetScope, onResult:(DomainResult<BookingResetPreview>)->Unit) {
        viewModelScope.launch { onResult(repository.previewBookingReset(range,scope)) }
    }
    fun executeBookingReset(preview:BookingResetPreview, reason:String, onResult:(DomainResult<Int>)->Unit) {
        viewModelScope.launch { onResult(repository.executeBookingReset(preview,reason)) }
    }
    fun testBookingNotification() {
        refreshDiagnostics()
        if (!uiState.value.session.bookingNotifEnabled) { emitMessage("Aktifkan notifikasi booking dahulu."); return }
        val posted=notificationHelper.showBookingNotification("booking-test-${System.nanoTime()}","Tes notifikasi booking","Tes suara — tidak membuat transaksi.",audible=true)
        emitMessage(if(posted) "Notifikasi tes dikirim. Periksa suara dan pengaturan Android." else "Notifikasi belum dikirim. Periksa izin dan channel Aktivitas Booking.")
    }
    fun reportSaveReceipt(id:String?,source:ReceiptSourceType,title:String,desc:String,amount:Long,onResult:(DomainResult<Unit>)->Unit) =
        reportAction(onResult) { repository.saveManualReceipt(id,source,title,desc,amount) }
    fun reportSaveExpense(id:String?,name:String,category:ExpenseCategory,amount:Long,desc:String,proof:String?,onResult:(DomainResult<Unit>)->Unit) =
        reportAction(onResult) { repository.saveExpense(id,name,category,amount,desc,proof) }
    fun reportDeleteReceipt(id:String,onResult:(DomainResult<Unit>)->Unit) = reportAction(onResult) { repository.softDeleteManualReceipt(id) }
    fun reportDeleteExpense(id:String,onResult:(DomainResult<Unit>)->Unit) = reportAction(onResult) { repository.softDeleteExpense(id) }
    fun reportCorrectReceipt(id:String,amount:Long,reason:String,onResult:(DomainResult<Unit>)->Unit) = reportAction(onResult) { repository.correctAutoReceipt(id,amount,reason) }
    fun prepareOfficialReport(period:ReportPeriod,from:Long,to:Long,onResult:(DomainResult<AnalyticsSummary>)->Unit) {
        viewModelScope.launch {
            when(val refreshed=repository.refresh()) {
                is DomainResult.Error -> onResult(refreshed)
                is DomainResult.Success -> {
                    val result:DomainResult<AnalyticsSummary> = try {
                        val data=repository.currentReportData() ?: error("Data laporan belum tersedia.")
                        DomainResult.Success(data.summary(reportRange(period,from,to),ReportScope.OPERATIONAL))
                    } catch(e:Exception) { DomainResult.Error("REPORT_FAILED",e.message ?: "Gagal menyiapkan laporan.") }
                    onResult(result)
                }
            }
        }
    }

    override fun onCleared() {
        notificationHelper.releasePlayer()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GrahaAdminViewModel(
                repository = container.repository,
                authService = container.authService,
                sessionManager = container.sessionManager,
                notificationHelper = container.notificationHelper
            ) as T
        }
    }
}
