package com.example

import com.example.core.auth.AppMode
import com.example.core.auth.AuthProviderKind
import com.example.core.auth.InMemoryDevCredentialStore
import com.example.core.auth.MockAuthService
import com.example.core.auth.PasswordPolicy
import com.example.core.auth.maskEmailForDisplay
import com.example.core.domain.DomainResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockAuthServiceTest {

    private class FakeClock(var now: Long = 1_700_000_000_000L) {
        fun advanceSeconds(seconds: Long) {
            now += seconds * 1_000L
        }
    }

    private fun service(
        enabled: Boolean = true,
        clock: FakeClock = FakeClock(),
        store: InMemoryDevCredentialStore = InMemoryDevCredentialStore()
    ): MockAuthService = MockAuthService(
        credentialStore = store,
        isEnabled = enabled,
        simulatedDelayMs = 0L,
        clockMillis = { clock.now }
    )

    @Test
    fun loginWithDefaultDevAccount_succeedsAndGetSessionMatches() = runTest {
        val auth = service()
        assertEquals(AuthProviderKind.MOCK_DEV, auth.providerKind)
        assertTrue(auth.isMockMode)
        assertTrue(auth.isAvailable)
        assertNull(auth.getSession())

        val result = auth.signIn("handsomeguy082@gmail.com", "admin123")
        assertTrue(result is DomainResult.Success)

        val user = (result as DomainResult.Success).data
        assertEquals("handsomeguy082@gmail.com", user.email)
        assertEquals(AppMode.LOCAL_PREVIEW, user.appMode)
        assertTrue(user.isMockSession)
        assertNull(user.accessToken)
        assertEquals(user, auth.getSession())

        auth.signOut()
        assertNull(auth.getSession())
    }

    @Test
    fun loginEmailNormalizationAndInvalidCredentials() = runTest {
        val auth = service()

        assertTrue(auth.signIn("  HANDSOMEGUY082@Gmail.COM ", "admin123") is DomainResult.Success)
        auth.signOut()

        val wrongPwd = auth.signIn("handsomeguy082@gmail.com", "Admin123")
        assertTrue(wrongPwd is DomainResult.Error)
        assertEquals("INVALID_CREDENTIALS", (wrongPwd as DomainResult.Error).code)

        val wrongEmail = auth.signIn("admin@grahaasoka.test", "admin123")
        assertTrue(wrongEmail is DomainResult.Error)
        assertEquals("INVALID_CREDENTIALS", (wrongEmail as DomainResult.Error).code)

        val blankEmail = auth.signIn("", "admin123")
        assertEquals("VALIDATION", (blankEmail as DomainResult.Error).code)

        val badEmail = auth.signIn("bukan-email", "admin123")
        assertEquals("VALIDATION", (badEmail as DomainResult.Error).code)

        val blankPwd = auth.signIn("handsomeguy082@gmail.com", "")
        assertEquals("VALIDATION", (blankPwd as DomainResult.Error).code)
    }

    @Test
    fun disabledService_rejectsAllOperations() = runTest {
        val auth = service(enabled = false)
        assertFalse(auth.isAvailable)
        assertEquals("MOCK_DISABLED", (auth.signIn("handsomeguy082@gmail.com", "admin123") as DomainResult.Error).code)
        assertEquals("MOCK_DISABLED", (auth.requestPasswordReset("handsomeguy082@gmail.com") as DomainResult.Error).code)
        assertNull(auth.getSession())
    }

    @Test
    fun changeEmail_requiresAuthAndPassword_thenRejectsOldEmailAndAcceptsNew() = runTest {
        val auth = service()
        assertEquals("UNAUTHORIZED", (auth.updateEmail("baru@grahaasoka.id", "admin123") as DomainResult.Error).code)

        assertTrue(auth.signIn("handsomeguy082@gmail.com", "admin123") is DomainResult.Success)

        assertEquals("VALIDATION", (auth.updateEmail("handsomeguy082@gmail.com", "admin123") as DomainResult.Error).code)
        assertEquals("VALIDATION", (auth.updateEmail("invalid-email", "admin123") as DomainResult.Error).code)
        assertEquals("INVALID_PASSWORD", (auth.updateEmail("baru@grahaasoka.id", "salah123") as DomainResult.Error).code)

        val updated = auth.updateEmail("baru@grahaasoka.id", "admin123")
        assertTrue(updated is DomainResult.Success)
        assertEquals("baru@grahaasoka.id", (updated as DomainResult.Success).data.updatedEmail)
        assertEquals("baru@grahaasoka.id", auth.getSession()?.email)

        auth.signOut()
        assertTrue(auth.signIn("handsomeguy082@gmail.com", "admin123") is DomainResult.Error)
        assertTrue(auth.signIn("baru@grahaasoka.id", "admin123") is DomainResult.Success)
    }

    @Test
    fun changePassword_validatesPolicy_endsSession_andInvalidatesOldPassword() = runTest {
        val auth = service()
        assertEquals("UNAUTHORIZED", (auth.updatePassword("admin123", "KuatBanget2026") as DomainResult.Error).code)

        assertTrue(auth.signIn("handsomeguy082@gmail.com", "admin123") is DomainResult.Success)

        assertEquals("INVALID_PASSWORD", (auth.updatePassword("salah", "KuatBanget2026") as DomainResult.Error).code)
        assertEquals("VALIDATION", (auth.updatePassword("admin123", "admin123") as DomainResult.Error).code)
        assertEquals("VALIDATION", (auth.updatePassword("admin123", "password123") as DomainResult.Error).code)
        assertEquals("VALIDATION", (auth.updatePassword("admin123", "pendek1") as DomainResult.Error).code)
        assertEquals("VALIDATION", (auth.updatePassword("admin123", "hanyaHurufSaja") as DomainResult.Error).code)

        val ok = auth.updatePassword("admin123", "GrahaBaru2026")
        assertTrue(ok is DomainResult.Success)
        assertNull("Session must end after password change", auth.getSession())

        assertTrue(auth.signIn("handsomeguy082@gmail.com", "admin123") is DomainResult.Error)
        assertTrue(auth.signIn("handsomeguy082@gmail.com", "GrahaBaru2026") is DomainResult.Success)
    }

    @Test
    fun otpRecovery_fullHappyPath_singleUseOtpAndRecoveryToken() = runTest {
        val clock = FakeClock()
        val auth = service(clock = clock)

        val req = auth.requestPasswordReset("handsomeguy082@gmail.com")
        assertTrue(req is DomainResult.Success)
        val reqData = (req as DomainResult.Success).data
        assertTrue(reqData.isSimulatedOtp)
        assertEquals(60, reqData.resendAfterSeconds)
        assertEquals(300, reqData.expiresInSeconds)
        assertEquals("ha***@gmail.com", reqData.maskedEmail)
        assertTrue(reqData.noticeMessage.contains("123456"))

        val verified = auth.verifyResetOtp("handsomeguy082@gmail.com", "123456")
        assertTrue(verified is DomainResult.Success)
        val token = (verified as DomainResult.Success).data.recoveryToken
        assertTrue(token.isNotBlank())

        // OTP cannot be reused.
        assertEquals("OTP_INVALID", (auth.verifyResetOtp("handsomeguy082@gmail.com", "123456") as DomainResult.Error).code)

        // Unauthorized token rejected.
        assertEquals("RECOVERY_UNAUTHORIZED", (auth.resetPassword("fake-token", "SandiBaru2026") as DomainResult.Error).code)

        // Same-as-old password rejected.
        assertEquals("VALIDATION", (auth.resetPassword(token, "admin123") as DomainResult.Error).code)

        // Valid reset succeeds.
        assertTrue(auth.resetPassword(token, "SandiBaru2026") is DomainResult.Success)

        // Recovery token cannot be reused.
        assertEquals("RECOVERY_UNAUTHORIZED", (auth.resetPassword(token, "SandiLain2026") as DomainResult.Error).code)

        // Old password fails, new password works.
        assertTrue(auth.signIn("handsomeguy082@gmail.com", "admin123") is DomainResult.Error)
        assertTrue(auth.signIn("handsomeguy082@gmail.com", "SandiBaru2026") is DomainResult.Success)
    }

    @Test
    fun otpRecovery_enforcesCooldown_expiry_maxAttempts_andAntiEnumeration() = runTest {
        val clock = FakeClock()
        val auth = service(clock = clock)

        // Wrong email returns generic success but does NOT issue valid OTP.
        val unknownReq = auth.requestPasswordReset("tidakada@gmail.com")
        assertTrue(unknownReq is DomainResult.Success)
        assertEquals("OTP_INVALID", (auth.verifyResetOtp("tidakada@gmail.com", "123456") as DomainResult.Error).code)

        // Immediate resend is rate-limited (< 60s).
        assertEquals("RATE_LIMITED", (auth.requestPasswordReset("handsomeguy082@gmail.com") as DomainResult.Error).code)

        // After 60 seconds, resend succeeds.
        clock.advanceSeconds(60)
        assertTrue(auth.requestPasswordReset("handsomeguy082@gmail.com") is DomainResult.Success)

        // 5 failed attempts lock out the challenge.
        repeat(4) {
            val err = auth.verifyResetOtp("handsomeguy082@gmail.com", "000000") as DomainResult.Error
            assertEquals("OTP_INVALID", err.code)
        }
        val locked = auth.verifyResetOtp("handsomeguy082@gmail.com", "000000") as DomainResult.Error
        assertEquals("OTP_LOCKED", locked.code)
        assertEquals("OTP_INVALID", (auth.verifyResetOtp("handsomeguy082@gmail.com", "123456") as DomainResult.Error).code)

        // After cooldown, request again and verify 5-minute expiry.
        clock.advanceSeconds(60)
        assertTrue(auth.requestPasswordReset("handsomeguy082@gmail.com") is DomainResult.Success)
        clock.advanceSeconds(300)
        assertEquals("OTP_EXPIRED", (auth.verifyResetOtp("handsomeguy082@gmail.com", "123456") as DomainResult.Error).code)
    }

    @Test
    fun passwordPolicyAndMaskEmail_workCorrectly() {
        assertNotNull(PasswordPolicy.validateNewPassword("admin123"))
        assertNotNull(PasswordPolicy.validateNewPassword("short1"))
        assertNotNull(PasswordPolicy.validateNewPassword("11111111"))
        assertNull(PasswordPolicy.validateNewPassword("Asoka2026!"))
        assertEquals("ha***@gmail.com", maskEmailForDisplay("handsomeguy082@gmail.com"))
    }
}
