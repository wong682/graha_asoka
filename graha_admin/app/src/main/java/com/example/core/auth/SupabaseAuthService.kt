package com.example.core.auth

import com.example.core.domain.DomainResult
import com.example.core.network.SupabaseTransport
import com.example.core.network.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.UUID

class SupabaseAuthService(private val api: SupabaseTransport) : AuthService {
    override val providerKind = AuthProviderKind.SUPABASE
    override val isMockMode = false
    override val isAvailable get() = api.available
    override val providerLabel = "Supabase Auth"
    override val providerDescription = "Akun admin Graha Asoka • B8.9"
    override val emailPlaceholder = "Email admin"
    override val simulatedOtpNotice: String? = null

    private data class Session(val user: AuthenticatedUser, val refresh: String, val expiry: Long)
    private data class Recovery(val key: String, val access: String, val expiry: Long)
    private val lock = Mutex()
    @Volatile private var current: Session? = null
    @Volatile private var recovery: Recovery? = null

    private suspend fun <T> result(block: suspend () -> T): DomainResult<T> = try {
        DomainResult.Success(block())
    } catch (e: CancellationException) { throw e }
    catch (e: Exception) { DomainResult.Error("AUTH_FAILED", e.message ?: "Autentikasi gagal.") }

    private suspend fun checkAdmin(access: String) {
        check(api.request("/rest/v1/rpc/is_graha_admin", "POST", json(), access).trim() == "true") { "Akun bukan admin aktif." }
    }
    private suspend fun parseSession(raw: String): Session {
        val j = JSONObject(raw)
        val access = j.getString("access_token")
        checkAdmin(access)
        val user = j.getJSONObject("user")
        val email = user.getString("email")
        return Session(AuthenticatedUser(email, "Admin Graha Asoka", AppMode.REMOTE_API, access, false),
            j.getString("refresh_token"), System.currentTimeMillis() + j.optLong("expires_in", 3600) * 1000)
    }
    private suspend fun passwordSession(email: String, password: String): Session {
        require(AuthEmailValidator.isValid(email) && password.isNotEmpty()) { "Email dan password wajib valid." }
        return parseSession(api.request("/auth/v1/token?grant_type=password", "POST",
            json("email" to AuthEmailValidator.normalize(email), "password" to password)))
    }
    override suspend fun signIn(email: String, password: String): DomainResult<AuthenticatedUser> = result {
        lock.withLock { current = null; recovery = null; passwordSession(email, password).also { current = it }.user }
    }
    suspend fun accessToken(): String = lock.withLock {
        val s = current ?: error("Masuk kembali untuk mengakses database.")
        if (System.currentTimeMillis() >= s.expiry - 60_000) {
            current = parseSession(api.request("/auth/v1/token?grant_type=refresh_token", "POST", json("refresh_token" to s.refresh)))
        }
        current?.user?.accessToken ?: error("Sesi tidak valid.")
    }
    override suspend fun getSession(): AuthenticatedUser? = current?.user
    override suspend fun signOut() {
        lock.withLock {
            val access = current?.user?.accessToken
            current = null; recovery = null
            if (access != null) try { api.request("/auth/v1/logout?scope=local", "POST", json(), access) }
            catch (e: CancellationException) { throw e } catch (_: Exception) { /* Local access has been removed. */ }
        }
    }
    private fun mask(email: String) = email.substringBefore('@').take(2) + "***@" + email.substringAfter('@')
    override suspend fun requestPasswordReset(email: String): DomainResult<PasswordResetRequestResult> = result {
        val normalized = AuthEmailValidator.normalize(email)
        require(AuthEmailValidator.isValid(normalized)) { "Email tidak valid." }
        recovery = null
        api.request("/auth/v1/recover", "POST", json("email" to normalized))
        PasswordResetRequestResult(mask(normalized), 60, 300, "Jika akun terdaftar, periksa email untuk kode pemulihan.", false)
    }
    override suspend fun verifyResetOtp(email: String, otp: String): DomainResult<OtpVerificationResult> = result {
        require(otp.matches(Regex("[0-9]{6}"))) { "Kode harus 6 digit." }
        val normalized = AuthEmailValidator.normalize(email)
        val j = JSONObject(api.request("/auth/v1/verify", "POST", json("email" to normalized, "token" to otp, "type" to "recovery")))
        val access = j.getString("access_token")
        checkAdmin(access)
        val key = UUID.randomUUID().toString()
        recovery = Recovery(key, access, System.currentTimeMillis() + 300_000)
        OtpVerificationResult(key, mask(normalized), 300)
    }
    override suspend fun resetPassword(recoveryToken: String, newPassword: String): DomainResult<Unit> = result {
        PasswordPolicy.validateNewPassword(newPassword)?.let { error(it) }
        val r = recovery ?: error("Verifikasi OTP terlebih dahulu.")
        check(r.key == recoveryToken && r.expiry > System.currentTimeMillis()) { "Sesi pemulihan kedaluwarsa." }
        api.request("/auth/v1/user", "PUT", json("password" to newPassword), r.access)
        recovery = null; current = null
        try { api.request("/auth/v1/logout?scope=global", "POST", json(), r.access) }
        catch (e: CancellationException) { throw e } catch (_: Exception) { }
        Unit
    }
    override suspend fun updateEmail(newEmail: String, currentPassword: String): DomainResult<EmailUpdateResult> = result {
        val email = AuthEmailValidator.normalize(newEmail)
        require(AuthEmailValidator.isValid(email)) { "Email baru tidak valid." }
        val old = current?.user?.email ?: error("Masuk kembali.")
        require(email != old) { "Email baru harus berbeda." }
        lock.withLock {
            val verified = passwordSession(old, currentPassword)
            current = verified
            val updated = JSONObject(api.request("/auth/v1/user", "PUT", json("email" to email), verified.user.accessToken))
            val pending = updated.optString("email") != email
            if (!pending) current = verified.copy(user = verified.user.copy(email = email))
            EmailUpdateResult(email, pending, if (pending) "Periksa email untuk konfirmasi perubahan akun." else "Email diperbarui.")
        }
    }
    override suspend fun updatePassword(currentPassword: String, newPassword: String): DomainResult<Unit> = result {
        PasswordPolicy.validateNewPassword(newPassword, currentPassword)?.let { error(it) }
        val email = current?.user?.email ?: error("Masuk kembali.")
        lock.withLock {
            val verified = passwordSession(email, currentPassword)
            current = verified
            api.request("/auth/v1/user", "PUT", json("password" to newPassword), verified.user.accessToken)
            current = null
            try { api.request("/auth/v1/logout?scope=global", "POST", json(), verified.user.accessToken) }
            catch (e: CancellationException) { throw e } catch (_: Exception) { }
        }
        Unit
    }
}
