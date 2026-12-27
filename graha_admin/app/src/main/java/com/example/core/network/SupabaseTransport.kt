package com.example.core.network

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal fun json(vararg values: Pair<String, Any?>): JSONObject = JSONObject().apply {
    values.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
}

class SupabaseTransport {
    val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    private val key = BuildConfig.SUPABASE_ANON_KEY.trim()
    val available: Boolean get() = base.startsWith("https://") && key.isNotBlank() && !key.startsWith("sb_secret_")
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS).writeTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()

    suspend fun request(path: String, method: String = "GET", body: JSONObject? = null,
                        token: String? = null, bytes: ByteArray? = null, mime: String = "application/json"): String = withContext(Dispatchers.IO) {
        check(available) { "Konfigurasi Supabase belum tersedia." }
        check(path.startsWith("/") && !path.startsWith("//"))
        val builder = Request.Builder().url(base + path).header("apikey", key).header("Accept", "application/json")
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
        val payload = when {
            bytes != null -> bytes.toRequestBody(mime.toMediaType())
            body != null -> body.toString().toRequestBody("application/json".toMediaType())
            method in setOf("POST", "PUT", "PATCH") -> "{}".toRequestBody("application/json".toMediaType())
            else -> null
        }
        client.newCall(builder.method(method, payload).build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { JSONObject(text).let { j ->
                    listOf("message", "msg", "error_description", "error_code", "error").map { j.optString(it) }.firstOrNull { it.isNotBlank() && it != "null" }.orEmpty()
                } }.getOrDefault("")
                val safe = when {
                    detail.contains("invalid login", true) || detail.contains("invalid_credentials", true) -> "Email atau password tidak tepat."
                    detail.contains("overlap", true) || detail.contains("23P01") -> "Jadwal bentrok dengan reservasi lain."
                    response.code == 401 -> "Sesi tidak valid. Masuk kembali."
                    response.code == 403 -> "Akses ditolak oleh server."
                    else -> detail.take(180).ifBlank { "Permintaan ditolak server." }
                }
                throw IllegalStateException("HTTP ${response.code}: $safe")
            }
            text
        }
    }
}
