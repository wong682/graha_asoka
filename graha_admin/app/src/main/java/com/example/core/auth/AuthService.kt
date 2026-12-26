package com.example.core.auth

import com.example.core.domain.DomainResult

/**
 * Identifies which authentication backend is active for the current build variant.
 * Keeping UI and ViewModel dependent only on [AuthService] lets the temporary
 * development MockAuthService be swapped for a real SupabaseAuthService without
 * redesigning Login, Account Security, or Password Recovery screens.
 */
enum class AuthProviderKind {
    MOCK_DEV,
    SUPABASE,
    DISABLED
}

data class AuthenticatedUser(
    val email: String,
    val displayName: String,
    val appMode: AppMode,
    val accessToken: String? = null,
    val isMockSession: Boolean = false
)

data class PasswordResetRequestResult(
    val maskedEmail: String,
    val resendAfterSeconds: Int,
    val expiresInSeconds: Int,
    val noticeMessage: String,
    val isSimulatedOtp: Boolean
)

data class OtpVerificationResult(
    val recoveryToken: String,
    val maskedEmail: String,
    val expiresInSeconds: Int
)

/**
 * Result of updating the admin email.
 * - On [MockAuthService], [verificationPending] is false and login identifier updates immediately
 *   (with a clear simulation notice).
 * - On future `SupabaseAuthService`, [verificationPending] is true until the user verifies
 *   the new address via Supabase's secure email change link/OTP.
 */
data class EmailUpdateResult(
    val updatedEmail: String,
    val verificationPending: Boolean,
    val message: String
)

/**
 * Modular authentication contract decoupling all UI flows from the auth provider.
 *
 * Future Supabase Auth swap:
 * Implement `SupabaseAuthService : AuthService` using official Supabase Auth APIs:
 * - signIn / signOut / getSession
 * - reauthenticate + updateEmail (secure email change)
 * - reauthenticate + updatePassword (revoking stale sessions)
 * - resetPasswordForEmail (configured with OTP template) -> verifyOTP(RECOVERY) -> updateUser(password)
 */
interface AuthService {
    val providerKind: AuthProviderKind
    val isMockMode: Boolean
    val isAvailable: Boolean
    val providerLabel: String
    val providerDescription: String
    val emailPlaceholder: String
    val simulatedOtpNotice: String?

    suspend fun getSession(): AuthenticatedUser?
    suspend fun signIn(email: String, password: String): DomainResult<AuthenticatedUser>
    suspend fun signOut()

    suspend fun updateEmail(
        newEmail: String,
        currentPassword: String
    ): DomainResult<EmailUpdateResult>

    suspend fun updatePassword(
        currentPassword: String,
        newPassword: String
    ): DomainResult<Unit>

    suspend fun requestPasswordReset(email: String): DomainResult<PasswordResetRequestResult>

    suspend fun verifyResetOtp(
        email: String,
        otp: String
    ): DomainResult<OtpVerificationResult>

    suspend fun resetPassword(
        recoveryToken: String,
        newPassword: String
    ): DomainResult<Unit>
}

internal object AuthEmailValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun normalize(email: String): String = email.trim().lowercase()

    fun isValid(email: String): Boolean = EMAIL_REGEX.matches(email.trim())
}
