package com.example

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import com.example.feature.auth.AdminSignInScreen
import com.example.core.domain.DomainResult
import com.example.core.designsystem.GrahaCard
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import org.json.JSONArray

private class LiveApi {
    private val http = OkHttpClient()
    private val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    private val key = BuildConfig.SUPABASE_ANON_KEY.trim()
    private var token: String? = null
    suspend fun request(path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        require(base.startsWith("https://") && key.isNotBlank()) { "Konfigurasi Supabase belum tersedia" }
        val b = Request.Builder().url(base + path).header("apikey", key)
        token?.let { b.header("Authorization", "Bearer $it") }
        if (body != null) b.post(body.toString().toRequestBody("application/json".toMediaType()))
        http.newCall(b.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                val code = runCatching { JSONObject(text).let { it.optString("message").ifBlank { it.optString("msg").ifBlank { it.optString("error_description").ifBlank { it.optString("error_code") } } } } }.getOrDefault("")
                throw IllegalStateException("${if (path.startsWith("/auth/")) "Autentikasi" else "Database"} HTTP ${r.code}: " + code.ifBlank { "Respons tanpa detail; periksa konfigurasi dan akun." }.take(150))
            }
            text
        }
    }
    suspend fun login(email: String, password: String) {
        token = null
        val result = JSONObject(request("/auth/v1/token?grant_type=password", JSONObject().put("email", email.trim()).put("password", password)))
        token = result.getString("access_token")
        try {
            check(request("/rest/v1/rpc/is_graha_admin", JSONObject()).trim() == "true") { "Akun bukan admin aktif" }
        } catch (e: Exception) { token = null; throw e }
    }
    fun logout() { token = null }
    suspend fun rows(path: String): List<JSONObject> {
        val a = JSONArray(request("/rest/v1/" + path))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }
    suspend fun rpc(name: String, args: JSONObject) { request("/rest/v1/rpc/" + name, args) }
}

@Composable
fun LiveAdminScreen() {
    val api = remember { LiveApi() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("live_admin_email", android.content.Context.MODE_PRIVATE) }
    var rememberedEmail by remember { mutableStateOf(prefs.getString("email", "").orEmpty()) }
    var recoveryNotice by remember { mutableStateOf(false) }
    var signedIn by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var bookings by remember { mutableStateOf(emptyList<JSONObject>()) }
    var orders by remember { mutableStateOf(emptyList<JSONObject>()) }
    var payments by remember { mutableStateOf(emptyList<JSONObject>()) }
    var orderItems by remember { mutableStateOf(emptyList<JSONObject>()) }
    var tab by remember { mutableStateOf(0) }
    var pending by remember { mutableStateOf<Pair<String, JSONObject>?>(null) }
    var reason by remember { mutableStateOf("") }
    suspend fun refresh() {
        bookings = api.rows("bookings?select=*,customers(name,whatsapp_number)&order=start_at.desc")
        orders = api.rows("orders?select=*&order=created_at.desc")
        payments = api.rows("payments?select=booking_id,order_id,status,amount")
        orderItems = api.rows("order_items?select=*")
    }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { action() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "Operasi gagal" }
            finally { busy = false }
        }
    }
    fun confirm(name: String, args: JSONObject) { reason = ""; pending = name to args }
    if (!signedIn) {
        AdminSignInScreen(
            rememberedEmail = rememberedEmail,
            emailPlaceholder = "Email admin",
            isMockAuthMode = false,
            isProviderAvailable = true,
            providerLabel = "Supabase Auth",
            providerDescription = "Login admin Graha Asoka",
            onSignIn = { email, password, rememberEmail, callback ->
                scope.launch {
                    busy = true
                    try {
                        api.login(email, password)
                        rememberedEmail = if (rememberEmail) email.trim() else ""
                        prefs.edit().putString("email", rememberedEmail).apply()
                        callback(DomainResult.Success(Unit))
                        signedIn = true
                        message = ""
                        refresh()
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        val detail = e.message ?: "Operasi gagal"
                        if (signedIn) message = detail else callback(DomainResult.Error("LOGIN_FAILED", detail))
                    } finally { busy = false }
                }
            },
            onForgotPassword = { recoveryNotice = true },
            onForgetRememberedEmail = { rememberedEmail = ""; prefs.edit().remove("email").apply() }
        )
        if (recoveryNotice) AlertDialog(onDismissRequest = { recoveryNotice = false },
            title = { Text("Pemulihan sandi") },
            text = { Text("Pemulihan sandi dalam aplikasi belum tersedia. Gunakan pengelolaan akun Supabase.") },
            confirmButton = { TextButton(onClick = { recoveryNotice = false }) { Text("Tutup") } })
    } else {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Graha Admin", style = MaterialTheme.typography.headlineSmall)
            Text("Operasional lapangan", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { run { refresh() } }) { Text("Muat ulang") }
                OutlinedButton(enabled = !busy, onClick = { api.logout(); signedIn = false; bookings = emptyList(); orders = emptyList(); payments = emptyList(); orderItems = emptyList() }) { Text("Keluar") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Booking") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Pesanan") })
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(if (tab == 0) bookings else orders, key = { it.getString("id") }) { b ->
                    val id = b.getString("id")
                    val status = b.optString("status")
                    val payment = payments.firstOrNull { it.optString(if (tab == 0) "booking_id" else "order_id") == id }
                    val amount = if (tab == 0) payment?.optLong("amount") ?: b.optLong("total_amount") else b.optLong("total_amount")
                    val isBooking = tab == 0
                    val paid = payments.any { it.optString(if (isBooking) "booking_id" else "order_id") == id && it.optString("status") == "PAID" }
                    GrahaCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(b.optString(if (isBooking) "booking_code" else "order_code"), style = MaterialTheme.typography.titleMedium)
                            if (isBooking) {
                                Text("Lapangan ${b.optString("court_id")} • ${b.optJSONObject("customers")?.optString("name").orEmpty()}")
                                Text("${b.optString("start_at")} — ${b.optString("end_at")} (waktu server)")
                            } else {
                                orderItems.filter { it.optString("order_id") == id }.forEach { item -> Text("${item.optInt("quantity")} × ${item.optString("product_name")}${if (item.optBoolean("is_cancelled")) " (batal)" else ""}") }
                            }
                            Text("$status • Rp$amount • ${if (paid) "Lunas" else "Belum dibayar"}")
                            if (isBooking && status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = !busy, onClick = { confirm("admin_decide_booking", JSONObject().put("p_booking_id", id).put("p_approve", true)) }) { Text("Setujui") }
                                    OutlinedButton(enabled = !busy, onClick = { confirm("admin_decide_booking", JSONObject().put("p_booking_id", id).put("p_approve", false)) }) { Text("Tolak") }
                                }
                            }
                            if (isBooking && status in listOf("APPROVED", "PLAYING")) Button(enabled = !busy, onClick = { confirm(if (status == "APPROVED") "admin_start_session" else "admin_end_session", JSONObject().put("p_booking_id", id)) }) { Text(if (status == "APPROVED") "Mulai bermain" else "Akhiri bermain") }
                            if (!isBooking && status in listOf("WAITING", "PROCESSING")) Button(enabled = !busy, onClick = { confirm("admin_live_order_transition", JSONObject().put("p_order_id", id).put("p_target", if (status == "WAITING") "PROCESSING" else "COMPLETED")) }) { Text(if (status == "WAITING") "Proses" else "Selesaikan") }
                            if (status == "COMPLETED" && !paid && amount > 0) Button(enabled = !busy, onClick = { confirm("admin_confirm_onsite_payment", JSONObject().put("p_source", if (isBooking) "BOOKING" else "ORDER").put("p_source_id", id).put("p_expected_amount", amount)) }) { Text("Konfirmasi uang diterima Rp$amount") }
                        }
                    }
                }
            }
        }
    }
    pending?.let { (name, args) ->
        val reject = name == "admin_decide_booking" && !args.optBoolean("p_approve")
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Konfirmasi tindakan") }, text = {
            Column { Text(if (name == "admin_confirm_onsite_payment") "Pastikan uang benar-benar sudah diterima." else "Lanjutkan perubahan pada database produksi?")
                if (reject) OutlinedTextField(reason, { reason = it }, label = { Text("Alasan penolakan") }) }
        }, confirmButton = { Button(enabled = !busy && (!reject || reason.isNotBlank()), onClick = { if (reject) args.put("p_reason", reason); pending = null; run { api.rpc(name, args); refresh() } }) { Text("Konfirmasi") } }, dismissButton = { TextButton(onClick = { pending = null }) { Text("Batal") } })
    }
}
