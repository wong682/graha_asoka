package com.example.core.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Debug-only salted PBKDF2 password verifier.
 * Stores ONLY salt, iteration count, and derived hash — never the raw password.
 */
data class StoredPasswordVerifier(
    val saltBase64: String,
    val hashBase64: String,
    val iterations: Int
)

data class DevAccountRecord(
    val email: String,
    val verifier: StoredPasswordVerifier
)

interface DevCredentialStore {
    suspend fun loadOrInit(defaultEmail: String, defaultPassword: String): DevAccountRecord
    suspend fun updateEmail(newEmail: String): DevAccountRecord
    suspend fun updatePassword(newPassword: String): DevAccountRecord
    fun verifyPassword(password: String, verifier: StoredPasswordVerifier): Boolean
}

object Pbkdf2PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val DEFAULT_ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val secureRandom = SecureRandom()

    fun createVerifier(password: String): StoredPasswordVerifier {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = derive(password, salt, DEFAULT_ITERATIONS)
        return StoredPasswordVerifier(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            iterations = DEFAULT_ITERATIONS
        )
    }

    fun verify(password: String, verifier: StoredPasswordVerifier): Boolean {
        val salt = runCatching { Base64.getDecoder().decode(verifier.saltBase64) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.getDecoder().decode(verifier.hashBase64) }.getOrNull() ?: return false
        val actualHash = derive(password, salt, verifier.iterations)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    fun sha256Hex(value: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$value".toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * In-memory implementation used for fast, deterministic JVM unit tests.
 */
class InMemoryDevCredentialStore : DevCredentialStore {
    private var record: DevAccountRecord? = null

    override suspend fun loadOrInit(defaultEmail: String, defaultPassword: String): DevAccountRecord {
        return record ?: DevAccountRecord(
            email = AuthEmailValidator.normalize(defaultEmail),
            verifier = Pbkdf2PasswordHasher.createVerifier(defaultPassword)
        ).also { record = it }
    }

    override suspend fun updateEmail(newEmail: String): DevAccountRecord {
        val current = checkNotNull(record) { "Credential store not initialized" }
        return current.copy(email = AuthEmailValidator.normalize(newEmail)).also { record = it }
    }

    override suspend fun updatePassword(newPassword: String): DevAccountRecord {
        val current = checkNotNull(record) { "Credential store not initialized" }
        return current.copy(verifier = Pbkdf2PasswordHasher.createVerifier(newPassword)).also { record = it }
    }

    override fun verifyPassword(password: String, verifier: StoredPasswordVerifier): Boolean {
        return Pbkdf2PasswordHasher.verify(password, verifier)
    }
}

private val Context.devAuthDataStore by preferencesDataStore(name = "graha_dev_auth_fixture")

/**
 * Android debug-only DataStore credential fixture.
 * Persists simulated email and salted PBKDF2 password verifier across app restarts
 * on the same device without ever storing raw passwords.
 */
class DataStoreDevCredentialStore(private val context: Context) : DevCredentialStore {
    private object Keys {
        val EMAIL = stringPreferencesKey("dev_admin_email")
        val SALT = stringPreferencesKey("dev_pwd_salt")
        val HASH = stringPreferencesKey("dev_pwd_hash")
        val ITERATIONS = intPreferencesKey("dev_pwd_iterations")
    }

    override suspend fun loadOrInit(defaultEmail: String, defaultPassword: String): DevAccountRecord {
        val prefs = context.devAuthDataStore.data.first()
        val savedEmail = prefs[Keys.EMAIL]
        val salt = prefs[Keys.SALT]
        val hash = prefs[Keys.HASH]
        val iterations = prefs[Keys.ITERATIONS]

        if (!savedEmail.isNullOrBlank() && !salt.isNullOrBlank() && !hash.isNullOrBlank() && iterations != null) {
            return DevAccountRecord(
                email = savedEmail,
                verifier = StoredPasswordVerifier(salt, hash, iterations)
            )
        }

        val initialEmail = AuthEmailValidator.normalize(defaultEmail)
        val initialVerifier = Pbkdf2PasswordHasher.createVerifier(defaultPassword)
        context.devAuthDataStore.edit { p ->
            p[Keys.EMAIL] = initialEmail
            p[Keys.SALT] = initialVerifier.saltBase64
            p[Keys.HASH] = initialVerifier.hashBase64
            p[Keys.ITERATIONS] = initialVerifier.iterations
        }
        return DevAccountRecord(initialEmail, initialVerifier)
    }

    override suspend fun updateEmail(newEmail: String): DevAccountRecord {
        val normalized = AuthEmailValidator.normalize(newEmail)
        lateinit var updated: DevAccountRecord
        context.devAuthDataStore.edit { p ->
            p[Keys.EMAIL] = normalized
            updated = DevAccountRecord(
                email = normalized,
                verifier = StoredPasswordVerifier(
                    saltBase64 = p[Keys.SALT].orEmpty(),
                    hashBase64 = p[Keys.HASH].orEmpty(),
                    iterations = p[Keys.ITERATIONS] ?: 10_000
                )
            )
        }
        return updated
    }

    override suspend fun updatePassword(newPassword: String): DevAccountRecord {
        val verifier = Pbkdf2PasswordHasher.createVerifier(newPassword)
        lateinit var updated: DevAccountRecord
        context.devAuthDataStore.edit { p ->
            p[Keys.SALT] = verifier.saltBase64
            p[Keys.HASH] = verifier.hashBase64
            p[Keys.ITERATIONS] = verifier.iterations
            updated = DevAccountRecord(
                email = p[Keys.EMAIL].orEmpty(),
                verifier = verifier
            )
        }
        return updated
    }

    override fun verifyPassword(password: String, verifier: StoredPasswordVerifier): Boolean {
        return Pbkdf2PasswordHasher.verify(password, verifier)
    }
}
