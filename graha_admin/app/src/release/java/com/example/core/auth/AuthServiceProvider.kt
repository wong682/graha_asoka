package com.example.core.auth

import android.content.Context
import com.example.core.domain.DomainResult

/**
 * Release-variant AuthService stub.
 * Mock Authentication, development credentials, and fixed OTP recovery are
 * completely excluded and disabled in production builds.
 * Replace this provider with SupabaseAuthService when backend integration begins.
 */
class DisabledReleaseAuthService : AuthService {
    override val providerKind: AuthProviderKind = AuthProviderKind.DISABLED
    override val isMockMode: Boolean = false
    override val isAvailable: Boolean = false
    override val providerLabel: String = "Autentikasi Produksi Belum Aktif"
    override val providerDescription: String =
        "Mock Authentication dinonaktifkan pada build produksi. Hubungkan Supabase Auth untuk mengaktifkan akses admin."
    override val emailPlaceholder: String = "admin@grahaasoka.id"
    override val simulatedOtpNotice: String? = null

    private fun unavailable(): DomainResult.Error = DomainResult.Error(
        code = "AUTH_NOT_CONFIGURED",
        message = "Autentikasi produksi (Supabase Auth) belum dikonfigurasi pada build ini."
    )

    override suspend fun getSession(): AuthenticatedUser? = null

    override suspend fun signIn(email: String, password: String): DomainResult<AuthenticatedUser> =
        unavailable()

    override suspend fun signOut() {
        // No-op until SupabaseAuthService is wired.
    }

    override suspend fun updateEmail(
        newEmail: String,
        currentPassword: String
    ): DomainResult<EmailUpdateResult> = unavailable()

    override suspend fun updatePassword(
        currentPassword: String,
        newPassword: String
    ): DomainResult<Unit> = unavailable()

    override suspend fun requestPasswordReset(email: String): DomainResult<PasswordResetRequestResult> =
        unavailable()

    override suspend fun verifyResetOtp(
        email: String,
        otp: String
    ): DomainResult<OtpVerificationResult> = unavailable()

    override suspend fun resetPassword(
        recoveryToken: String,
        newPassword: String
    ): DomainResult<Unit> = unavailable()
}

object AuthServiceProvider {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context): AuthService = DisabledReleaseAuthService()
}
