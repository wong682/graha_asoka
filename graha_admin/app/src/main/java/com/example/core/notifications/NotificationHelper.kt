package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

sealed interface AudioPlaybackResult {
    // Android accepted the notification. Actual audible playback is controlled by the OS.
    data object Posted : AudioPlaybackResult
    data class MutedOrDnd(val reason: String) : AudioPlaybackResult
    data class Failed(val error: String) : AudioPlaybackResult
}

data class NotificationDiagnostics(
    val permissionGranted: Boolean,
    val notificationsEnabled: Boolean,
    val ringerModeLabel: String,
    val dndActive: Boolean,
    val notifVolume: Int,
    val notifMaxVolume: Int,
    val bookingChannelLabel: String = "Belum diperiksa",
    val orderChannelLabel: String = "Belum diperiksa"
)

/** Native Android sound once per notification. No separate MediaPlayer or system-default fallback. */
class NotificationHelper(private val context: Context) {
    companion object {
        // Android persists channel sound choices. New identifiers install the new defaults once.
        const val CHANNEL_ORDER_DING = "graha_order_custom_v4"
        const val CHANNEL_BOOKING = "graha_booking_custom_v4"
    }
    private val deliveredEventKeys = LinkedHashSet<String>()
    // Named resources avoid changing the URI when resource integer IDs change across builds.
    private fun soundUri(resource: String): Uri =
        Uri.parse("android.resource://${context.packageName}/raw/$resource")
    private fun soundFor(channelId: String) = soundUri(
        if (channelId == CHANNEL_ORDER_DING) "order_ding" else "booking_chime"
    )

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            // Never rewrite/delete existing channels: respect user choices after creation.
            fun create(id: String, name: String, desc: String) {
                if (nm.getNotificationChannel(id) != null) return
                nm.createNotificationChannel(NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    setSound(soundFor(id), attrs)
                    enableVibration(true)
                })
            }
            create(CHANNEL_ORDER_DING, "Graha — Ding Order Baru", "Bunyi ding khusus pesanan produk")
            create(CHANNEL_BOOKING, "Graha — Nada Booking & Walk-in", "Nada dua ketukan untuk booking baru")
        }
    }

    fun hasNotificationPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun channelLabel(id: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "Suara aplikasi (Android lama)"
        val channel = context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(id)
            ?: return "Belum tersedia"
        return when {
            channel.importance == NotificationManager.IMPORTANCE_NONE -> "Dinonaktifkan"
            channel.importance < NotificationManager.IMPORTANCE_DEFAULT || channel.sound == null -> "Senyap"
            channel.sound == soundFor(id) -> "Nada Graha dipilih"
            else -> "Nada dari pengaturan Android (periksa jika berbeda)"
        }
    }

    fun getDiagnostics(): NotificationDiagnostics {
        val nm = context.getSystemService(NotificationManager::class.java)
        val am = context.getSystemService(AudioManager::class.java)
        val ringer = when (am?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Senyap"
            AudioManager.RINGER_MODE_VIBRATE -> "Getar"
            AudioManager.RINGER_MODE_NORMAL -> "Normal"
            else -> "Tidak diketahui"
        }
        return NotificationDiagnostics(
            permissionGranted = hasNotificationPermission(),
            notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            ringerModeLabel = ringer,
            dndActive = nm?.currentInterruptionFilter?.let { it != NotificationManager.INTERRUPTION_FILTER_ALL } ?: false,
            notifVolume = am?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) ?: 0,
            notifMaxVolume = am?.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION) ?: 0,
            bookingChannelLabel = channelLabel(CHANNEL_BOOKING),
            orderChannelLabel = channelLabel(CHANNEL_ORDER_DING)
        )
    }

    fun showOrderDingNotification(eventKey: String, orderRef: String, courtCode: String,
        totalText: String, soundEnabled: Boolean = true): AudioPlaybackResult =
        post(eventKey, CHANNEL_ORDER_DING, "Order Baru • Lapangan $courtCode",
            "$orderRef • Total $totalText (Bayar di tempat)", soundEnabled)

    fun showBookingNotification(eventKey: String, title: String, body: String, audible: Boolean = false): Boolean =
        post(eventKey, CHANNEL_BOOKING, title, body, audible) is AudioPlaybackResult.Posted

    fun testOrderNotification(): AudioPlaybackResult = post(
        "order-test-${System.nanoTime()}", CHANNEL_ORDER_DING, "Tes nada order Graha",
        "Tes notifikasi saja — tidak membuat transaksi.", true
    )

    private fun post(eventKey: String, channelId: String, title: String, body: String,
        audible: Boolean): AudioPlaybackResult {
        if (!hasNotificationPermission() || !NotificationManagerCompat.from(context).areNotificationsEnabled())
            return AudioPlaybackResult.MutedOrDnd("Izin notifikasi belum aktif. Buka pengaturan Android.")
        return try {
            ensureChannels()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE)
                return AudioPlaybackResult.MutedOrDnd("Kategori notifikasi dinonaktifkan di Android.")
            if (!recordDedupKey(eventKey)) return AudioPlaybackResult.MutedOrDnd("Notifikasi duplikat diabaikan.")
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title).setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true).setOnlyAlertOnce(true)
            if (!audible) builder.setSilent(true)
            else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) builder.setSound(soundFor(channelId))
            // API 26+: channel is sole source of sound. OS honors volume, DND and user preferences.
            NotificationManagerCompat.from(context).notify(eventKey.hashCode(), builder.build())
            AudioPlaybackResult.Posted
        } catch (e: Exception) {
            synchronized(this) { deliveredEventKeys.remove(eventKey) }
            AudioPlaybackResult.Failed(e.message ?: "Gagal mengirim notifikasi.")
        }
    }

    @Synchronized
    private fun recordDedupKey(eventKey: String): Boolean {
        if (!deliveredEventKeys.add(eventKey)) return false
        if (deliveredEventKeys.size > 200) deliveredEventKeys.remove(deliveredEventKeys.iterator().next())
        return true
    }
}
