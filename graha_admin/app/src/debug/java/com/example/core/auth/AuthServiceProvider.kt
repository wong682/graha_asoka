package com.example.core.auth

import android.content.Context
import com.example.BuildConfig
import com.example.core.domain.DomainResult
import kotlinx.coroutines.delay
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

/**
 * Development-only Mock Authentication service.
 *
 * Security & isolation guarantees:
 * 1. Placed inside `src/debug/`, so this class, initial fixture credentials, and fixed OTP
 *    are completely excluded from `release` (production) APK bytecode.
 * 2. Also checks [isEnabled] (defaults to [BuildConfig.DEBUG]) at runtime.
 * 3. Returns `AppMode.LOCAL_PREVIEW` with `accessToken = null` so it never grants
 *    access to any remote database or real administrative API.
 * 4. Persists simulated email/password changes via salted PBKDF2 verifier — NEVER raw passwords.
 * 5. Simulates OTP rules: 6 digits, 5-minute expiry, 60-second resend cooldown, max 5 attempts,
 *    single-use OTP & single-use recovery token, invalidating old OTP on resend.
 */
class MockAuthService(
    private val credentialStore: DevCredentialStore = InMemoryDevCredentialStore(),
    private val isEnabled: Boolean = BuildConfig.DEBUG,
    private val simulatedDelayMs: Long = 450L,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : AuthService {

    override val providerKind: AuthProviderKind = AuthProviderKind.MOCK_DEV
    override val isMockMode: Boolean = true
    override val isAvailable: Boolean = isEnabled
    override val providerLabel: String = "Mode Development (Mock Auth)"
    override val providerDescription: String =
        "Autentikasi simulasi khusus pratinjau lokal. Hanya membuka data dummy Room, tanpa akses ke API atau database produksi."
    override val emailPlaceholder: String = INITIAL_DEV_EMAIL
    override val simulatedOtpNotice: String =
        "Mode simulasi: email belum dikirim. Gunakan kode OTP $SIMULATED_OTP_CODE untuk pengujian."

    private var currentSession: AuthenticatedUser? = null

    private data class PendingOtpChallenge(
        val targetEmail: String,
        val otpSalt: String,
        val otpHash: String,
        val issuedAtMillis: Long,
        val expiresAtMillis: Long,
        var failedAttempts: Int = 0,
        var consumed: Boolean = false
    )

    private data class RecoveryGrant(
        val targetEmail: String,
        val token: String,
        val expiresAtMillis: Long,
        var consumed: Boolean = false
    )

    private var lastOtpRequestAtMillis: Long = 0L
    private var activeChallenge: PendingOtpChallenge? = null
    private var activeRecoveryGrant: RecoveryGrant? = null

    private suspend fun pause() {
        if (simulatedDelayMs > 0L) delay(simulatedDelayMs)
    }

    private fun checkEnabled(): DomainResult.Error? {
        if (!isEnabled) {
            return DomainResult.Error(
                code = "MOCK_DISABLED",
                message = "Mock Authentication dinonaktifkan pada environment ini."
            )
        }
        return null
    }

    private suspend fun loadAccount(): DevAccountRecord {
        return credentialStore.loadOrInit(INITIAL_DEV_EMAIL, INITIAL_DEV_PASSWORD)
    }

    override suspend fun getSession(): AuthenticatedUser? {
        return if (isEnabled) currentSession else null
    }

    override suspend fun signIn(email: String, password: String): DomainResult<AuthenticatedUser> {
        checkEnabled()?.let { return it }

        val normalizedEmail = AuthEmailValidator.normalize(email)
        if (normalizedEmail.isBlank()) {
            return DomainResult.Error("VALIDATION", "Email admin wajib diisi.")
        }
        if (!AuthEmailValidator.isValid(normalizedEmail)) {
            return DomainResult.Error("VALIDATION", "Masukkan format email admin yang valid.")
        }
        if (password.isEmpty()) {
            return DomainResult.Error("VALIDATION", "Password admin wajib diisi.")
        }

        pause()

        val account = loadAccount()
        val emailMatches = constantTimeEquals(normalizedEmail, account.email)
        val passwordMatches = credentialStore.verifyPassword(password, account.verifier)

        if (!emailMatches || !passwordMatches) {
            return DomainResult.Error(
                code = "INVALID_CREDENTIALS",
                message = "Email atau password salah. Silakan periksa kembali kredensial Anda."
            )
        }

        val user = AuthenticatedUser(
            email = account.email,
            displayName = "Admin Graha Asoka (Dev)",
            appMode = AppMode.LOCAL_PREVIEW,
            accessToken = null,
            isMockSession = true
        )
        currentSession = user
        return DomainResult.Success(user)
    }

    override suspend fun signOut() {
        currentSession = null
    }

    override suspend fun updateEmail(
        newEmail: String,
        currentPassword: String
    ): DomainResult<EmailUpdateResult> {
        checkEnabled()?.let { return it }
        if (currentSession == null) {
            return DomainResult.Error("UNAUTHORIZED", "Sesi admin tidak aktif. Silakan masuk kembali.")
        }

        val normalized = AuthEmailValidator.normalize(newEmail)
        if (normalized.isBlank()) {
            return DomainResult.Error("VALIDATION", "Email baru wajib diisi.")
        }
        if (!AuthEmailValidator.isValid(normalized)) {
            return DomainResult.Error("VALIDATION", "Format email baru tidak valid.")
        }
        if (currentPassword.isEmpty()) {
            return DomainResult.Error("VALIDATION", "Password saat ini wajib diisi untuk konfirmasi.")
        }

        pause()

        val account = loadAccount()
        if (normalized == account.email) {
            return DomainResult.Error("VALIDATION", "Email baru tidak boleh sama dengan email saat ini.")
        }
        if (!credentialStore.verifyPassword(currentPassword, account.verifier)) {
            return DomainResult.Error("INVALID_PASSWORD", "Password saat ini salah.")
        }

        val updated = credentialStore.updateEmail(normalized)
        currentSession = currentSession?.copy(email = updated.email)
        // Invalidate any pending OTP/recovery grants tied to the old email.
        activeChallenge = null
        activeRecoveryGrant = null

        return DomainResult.Success(
            EmailUpdateResult(
                updatedEmail = updated.email,
                verificationPending = false,
                message = "Simulasi verifikasi email selesai. Email login diperbarui menjadi ${updated.email}. Email lama tidak lagi dapat digunakan."
            )
        )
    }

    override suspend fun updatePassword(
        currentPassword: String,
        newPassword: String
    ): DomainResult<Unit> {
        checkEnabled()?.let { return it }
        if (currentSession == null) {
            return DomainResult.Error("UNAUTHORIZED", "Sesi admin tidak aktif. Silakan masuk kembali.")
        }
        if (currentPassword.isEmpty()) {
            return DomainResult.Error("VALIDATION", "Password saat ini wajib diisi.")
        }

        PasswordPolicy.validateNewPassword(newPassword, currentPassword)?.let { msg ->
            return DomainResult.Error("VALIDATION", msg)
        }

        pause()

        val account = loadAccount()
        if (!credentialStore.verifyPassword(currentPassword, account.verifier)) {
            return DomainResult.Error("INVALID_PASSWORD", "Password saat ini salah.")
        }

        credentialStore.updatePassword(newPassword)
        // End session and revoke any pending recovery authorizations.
        currentSession = null
        activeChallenge = null
        activeRecoveryGrant = null
        return DomainResult.Success(Unit)
    }

    override suspend fun requestPasswordReset(email: String): DomainResult<PasswordResetRequestResult> {
        checkEnabled()?.let { return it }

        val normalized = AuthEmailValidator.normalize(email)
        if (normalized.isBlank()) {
            return DomainResult.Error("VALIDATION", "Email akun wajib diisi.")
        }
        if (!AuthEmailValidator.isValid(normalized)) {
            return DomainResult.Error("VALIDATION", "Format email tidak valid.")
        }

        val now = clockMillis()
        val elapsedSinceLast = now - lastOtpRequestAtMillis
        if (lastOtpRequestAtMillis > 0L && elapsedSinceLast < OTP_RESEND_COOLDOWN_MS) {
            val remainingSec = ((OTP_RESEND_COOLDOWN_MS - elapsedSinceLast + 999L) / 1000L).toInt()
            return DomainResult.Error(
                code = "RATE_LIMITED",
                message = "Tunggu $remainingSec detik sebelum meminta kode OTP baru."
            )
        }

        pause()

        val account = loadAccount()
        lastOtpRequestAtMillis = now
        // Always invalidate any previous OTP challenge and recovery token.
        activeRecoveryGrant = null

        if (normalized == account.email) {
            val salt = UUID.randomUUID().toString()
            activeChallenge = PendingOtpChallenge(
                targetEmail = account.email,
                otpSalt = salt,
                otpHash = Pbkdf2PasswordHasher.sha256Hex(SIMULATED_OTP_CODE, salt),
                issuedAtMillis = now,
                expiresAtMillis = now + OTP_EXPIRY_MS
            )
        } else {
            // Mirror production anti-enumeration: return generic response without issuing a valid OTP.
            activeChallenge = null
        }

        return DomainResult.Success(
            PasswordResetRequestResult(
                maskedEmail = maskEmailForDisplay(normalized),
                resendAfterSeconds = (OTP_RESEND_COOLDOWN_MS / 1000L).toInt(),
                expiresInSeconds = (OTP_EXPIRY_MS / 1000L).toInt(),
                noticeMessage = simulatedOtpNotice,
                isSimulatedOtp = true
            )
        )
    }

    override suspend fun verifyResetOtp(
        email: String,
        otp: String
    ): DomainResult<OtpVerificationResult> {
        checkEnabled()?.let { return it }

        val normalized = AuthEmailValidator.normalize(email)
        val cleanOtp = otp.trim()
        if (cleanOtp.length != 6 || !cleanOtp.all(Char::isDigit)) {
            return DomainResult.Error("VALIDATION", "Masukkan kode OTP 6 digit.")
        }

        pause()

        val challenge = activeChallenge
        if (challenge == null || challenge.consumed || challenge.targetEmail != normalized) {
            return DomainResult.Error(
                code = "OTP_INVALID",
                message = "Kode OTP tidak valid. Silakan periksa kembali atau kirim ulang kode."
            )
        }

        val now = clockMillis()
        if (now >= challenge.expiresAtMillis) {
            challenge.consumed = true
            activeChallenge = null
            return DomainResult.Error(
                code = "OTP_EXPIRED",
                message = "Kode OTP sudah kedaluwarsa. Silakan kirim ulang kode baru."
            )
        }

        if (challenge.failedAttempts >= MAX_OTP_ATTEMPTS) {
            challenge.consumed = true
            activeChallenge = null
            return DomainResult.Error(
                code = "OTP_LOCKED",
                message = "Terlalu banyak percobaan gagal. Silakan kirim ulang kode OTP baru."
            )
        }

        val actualHash = Pbkdf2PasswordHasher.sha256Hex(cleanOtp, challenge.otpSalt)
        if (!constantTimeEquals(actualHash, challenge.otpHash)) {
            challenge.failedAttempts += 1
            val remaining = (MAX_OTP_ATTEMPTS - challenge.failedAttempts).coerceAtLeast(0)
            if (remaining == 0) {
                challenge.consumed = true
                activeChallenge = null
                return DomainResult.Error(
                    code = "OTP_LOCKED",
                    message = "Batas percobaan OTP tercapai. Silakan kirim ulang kode OTP baru."
                )
            }
            return DomainResult.Error(
                code = "OTP_INVALID",
                message = "Kode OTP salah. Sisa percobaan: $remaining kali."
            )
        }

        // Single-use OTP: consume immediately and issue a short-lived single-use recovery grant.
        challenge.consumed = true
        activeChallenge = null

        val token = UUID.randomUUID().toString()
        activeRecoveryGrant = RecoveryGrant(
            targetEmail = challenge.targetEmail,
            token = token,
            expiresAtMillis = now + RECOVERY_GRANT_EXPIRY_MS
        )

        return DomainResult.Success(
            OtpVerificationResult(
                recoveryToken = token,
                maskedEmail = maskEmailForDisplay(challenge.targetEmail),
                expiresInSeconds = (RECOVERY_GRANT_EXPIRY_MS / 1000L).toInt()
            )
        )
    }

    override suspend fun resetPassword(
        recoveryToken: String,
        newPassword: String
    ): DomainResult<Unit> {
        checkEnabled()?.let { return it }

        val grant = activeRecoveryGrant
        if (grant == null || grant.consumed || !constantTimeEquals(recoveryToken, grant.token)) {
            return DomainResult.Error(
                code = "RECOVERY_UNAUTHORIZED",
                message = "Sesi pemulihan tidak sah atau sudah digunakan. Ulangi verifikasi OTP."
            )
        }

        val now = clockMillis()
        if (now >= grant.expiresAtMillis) {
            grant.consumed = true
            activeRecoveryGrant = null
            return DomainResult.Error(
                code = "RECOVERY_EXPIRED",
                message = "Sesi pemulihan telah kedaluwarsa. Ulangi verifikasi OTP."
            )
        }

        PasswordPolicy.validateNewPassword(newPassword)?.let { msg ->
            return DomainResult.Error("VALIDATION", msg)
        }

        val account = loadAccount()
        if (credentialStore.verifyPassword(newPassword, account.verifier)) {
            return DomainResult.Error("VALIDATION", "Password baru tidak boleh sama dengan password lama.")
        }

        pause()

        credentialStore.updatePassword(newPassword)
        // Consume recovery authorization and clear any active session immediately.
        grant.consumed = true
        activeRecoveryGrant = null
        activeChallenge = null
        currentSession = null

        return DomainResult.Success(Unit)
    }

    private fun constantTimeEquals(actual: String, expected: String): Boolean {
        return MessageDigest.isEqual(
            actual.toByteArray(StandardCharsets.UTF_8),
            expected.toByteArray(StandardCharsets.UTF_8)
        )
    }

    companion object {
        private const val INITIAL_DEV_EMAIL = "handsomeguy082@gmail.com"
        private const val INITIAL_DEV_PASSWORD = "admin123"
        const val SIMULATED_OTP_CODE = "123456"
        const val OTP_EXPIRY_MS = 5 * 60 * 1000L
        const val OTP_RESEND_COOLDOWN_MS = 60 * 1000L
        const val RECOVERY_GRANT_EXPIRY_MS = 10 * 60 * 1000L
        const val MAX_OTP_ATTEMPTS = 5
    }
}

object AuthServiceProvider {
    fun create(context: Context): AuthService {
        return MockAuthService(
            credentialStore = DataStoreDevCredentialStore(context.applicationContext),
            isEnabled = BuildConfig.DEBUG
        )
    }
}
