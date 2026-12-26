package com.example.core.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

private val Context.sessionDataStore by preferencesDataStore(name = "graha_admin_prefs")

enum class AppMode(val label: String) {
    LOCAL_PREVIEW("Mode Simulasi Lokal"),
    REMOTE_API("Terhubung Server API")
}

data class AdminSessionState(
    val isSignedIn: Boolean = false,
    val appMode: AppMode = AppMode.LOCAL_PREVIEW,
    val isMockSession: Boolean = false,
    val adminEmail: String = "",
    val adminDisplayName: String = "",
    val rememberedEmail: String = "",
    val apiBaseUrl: String = "",
    val orderDingEnabled: Boolean = true,
    val bookingNotifEnabled: Boolean = true
)

/**
 * Auth session state manager following secure-by-default rules:
 * - Access tokens (JWT), mock session flag, and active sign-in state live in memory only
 *   so reopening the app always requires authentication rather than bypassing login.
 * - Only non-secret remembered email identifier is persisted for autofill convenience,
 *   with an explicit "Lupakan akun" action. Raw passwords are NEVER persisted anywhere.
 */
class AuthSessionManager(private val context: Context) {
    private object Keys {
        val APP_MODE = stringPreferencesKey("app_mode")
        val REMEMBERED_EMAIL = stringPreferencesKey("remembered_email")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val ORDER_DING_ENABLED = booleanPreferencesKey("order_ding_enabled")
        val BOOKING_NOTIF_ENABLED = booleanPreferencesKey("booking_notif_enabled")
    }

    private data class InMemoryAuth(
        val isSignedIn: Boolean = false,
        val appMode: AppMode = AppMode.LOCAL_PREVIEW,
        val isMockSession: Boolean = false,
        val adminEmail: String = "",
        val adminDisplayName: String = ""
    )

    private val authState = MutableStateFlow(InMemoryAuth())

    // Never persist raw JWT or password in DataStore; keep session token strictly in memory.
    @Volatile
    var inMemoryAccessToken: String? = null
        private set

    val sessionFlow: Flow<AdminSessionState> = combine(
        context.sessionDataStore.data,
        authState
    ) { prefs, mem ->
        val storedMode = prefs[Keys.APP_MODE] ?: AppMode.LOCAL_PREVIEW.name
        val remembered = prefs[Keys.REMEMBERED_EMAIL] ?: ""
        AdminSessionState(
            isSignedIn = mem.isSignedIn,
            appMode = if (mem.isSignedIn) mem.appMode else runCatching { AppMode.valueOf(storedMode) }.getOrDefault(AppMode.LOCAL_PREVIEW),
            isMockSession = mem.isMockSession,
            adminEmail = mem.adminEmail,
            adminDisplayName = mem.adminDisplayName,
            rememberedEmail = remembered,
            apiBaseUrl = prefs[Keys.API_BASE_URL] ?: "",
            orderDingEnabled = prefs[Keys.ORDER_DING_ENABLED] ?: true,
            bookingNotifEnabled = prefs[Keys.BOOKING_NOTIF_ENABLED] ?: true
        )
    }

    suspend fun saveAuthenticatedSession(
        user: AuthenticatedUser,
        rememberEmail: Boolean = true,
        apiBaseUrl: String? = null
    ) {
        val cleanEmail = user.email.trim()
        // Mock sessions never hold an API access token.
        inMemoryAccessToken = if (user.isMockSession) null else user.accessToken
        authState.value = InMemoryAuth(
            isSignedIn = true,
            appMode = user.appMode,
            isMockSession = user.isMockSession,
            adminEmail = cleanEmail,
            adminDisplayName = user.displayName
        )
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.APP_MODE] = user.appMode.name
            if (!apiBaseUrl.isNullOrBlank()) {
                prefs[Keys.API_BASE_URL] = apiBaseUrl.trim()
            }
            if (rememberEmail && cleanEmail.isNotBlank()) {
                prefs[Keys.REMEMBERED_EMAIL] = cleanEmail
            } else if (!rememberEmail) {
                prefs.remove(Keys.REMEMBERED_EMAIL)
            }
        }
    }

    suspend fun updateCurrentEmail(newEmail: String) {
        val cleanEmail = newEmail.trim()
        val current = authState.value
        authState.value = current.copy(adminEmail = cleanEmail)
        context.sessionDataStore.edit { prefs ->
            val prevRemembered = prefs[Keys.REMEMBERED_EMAIL]
            if (!prevRemembered.isNullOrBlank()) {
                prefs[Keys.REMEMBERED_EMAIL] = cleanEmail
            }
        }
    }

    suspend fun updateNotificationPrefs(orderDing: Boolean, bookingNotif: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.ORDER_DING_ENABLED] = orderDing
            prefs[Keys.BOOKING_NOTIF_ENABLED] = bookingNotif
        }
    }

    suspend fun forgetRememberedEmail() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.REMEMBERED_EMAIL)
        }
    }

    fun signOut() {
        inMemoryAccessToken = null
        authState.value = InMemoryAuth(
            isSignedIn = false,
            appMode = AppMode.LOCAL_PREVIEW,
            isMockSession = false,
            adminEmail = "",
            adminDisplayName = ""
        )
    }
}
