package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

sealed interface AudioPlaybackResult {
    data object Played : AudioPlaybackResult
    data class MutedOrDnd(val reason: String) : AudioPlaybackResult
    data class Failed(val error: String) : AudioPlaybackResult
}

data class NotificationDiagnostics(
    val permissionGranted: Boolean,
    val notificationsEnabled: Boolean,
    val ringerModeLabel: String,
    val dndActive: Boolean,
    val notifVolume: Int,
    val notifMaxVolume: Int
)

/**
 * Dual-channel notification manager matching v3.2:
 * - CHANNEL_ORDER_DING_V2: bundled res/raw/order_ding.wav exclusively for new product orders.
 * - CHANNEL_BOOKING: standard notification without special ding.
 * Includes in-memory eventKey deduplication and real MediaPlayer playback feedback
 * (never fakes audio success when muted, DND, or failed).
 */
class NotificationHelper(private val context: Context) {
    companion object {
        // Bumped to v2 so Android 8+ registers the bundled custom ding sound.
        const val CHANNEL_ORDER_DING = "graha_order_new_ding_v2"
        const val CHANNEL_BOOKING = "graha_booking_standard"
    }

    private val deliveredEventKeys = LinkedHashSet<String>()
    private var activePlayer: MediaPlayer? = null

    private fun bundledDingUri(): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.order_ding}")

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val orderChannel = NotificationChannel(
                CHANNEL_ORDER_DING,
                context.getString(R.string.notif_channel_order_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_order_desc)
                setSound(bundledDingUri(), audioAttrs)
                enableVibration(true)
            }

            val bookingChannel = NotificationChannel(
                CHANNEL_BOOKING,
                context.getString(R.string.notif_channel_booking_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_booking_desc)
                setSound(null, null)
            }

            nm.createNotificationChannel(orderChannel)
            nm.createNotificationChannel(bookingChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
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
        val dnd = nm?.currentInterruptionFilter?.let {
            it != NotificationManager.INTERRUPTION_FILTER_ALL
        } ?: false
        val notifVol = am?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) ?: 0
        val notifMax = am?.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION) ?: 0
        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return NotificationDiagnostics(
            permissionGranted = hasNotificationPermission(),
            notificationsEnabled = appEnabled,
            ringerModeLabel = ringer,
            dndActive = dnd,
            notifVolume = notifVol,
            notifMaxVolume = notifMax
        )
    }

    fun showOrderDingNotification(
        eventKey: String,
        orderRef: String,
        courtCode: String,
        totalText: String,
        soundEnabled: Boolean = true
    ): AudioPlaybackResult {
        if (!recordDedupKey(eventKey)) return AudioPlaybackResult.MutedOrDnd("Notifikasi duplikat diabaikan.")
        val audioResult = if (soundEnabled) {
            playBundledDing(forTest = false)
        } else {
            AudioPlaybackResult.MutedOrDnd("Suara notifikasi sedang dinonaktifkan di pengaturan aplikasi.")
        }
        if (!hasNotificationPermission()) return audioResult

        ensureChannels()
        val builder = NotificationCompat.Builder(context, CHANNEL_ORDER_DING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Order Baru • Lapangan $courtCode")
            .setContentText("$orderRef • Total $totalText (Bayar di tempat)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(if (soundEnabled) bundledDingUri() else null)
            .setAutoCancel(true)

        runCatching {
            NotificationManagerCompat.from(context).notify(eventKey.hashCode(), builder.build())
        }
        return audioResult
    }

    fun showBookingNotification(eventKey: String, title: String, body: String) {
        if (!recordDedupKey(eventKey)) return
        if (!hasNotificationPermission()) return

        ensureChannels()
        val builder = NotificationCompat.Builder(context, CHANNEL_BOOKING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        runCatching {
            NotificationManagerCompat.from(context).notify(eventKey.hashCode(), builder.build())
        }
    }

    /**
     * Play the bundled order_ding.wav asset directly using MediaPlayer.
     * Reports real playback state without faking success when muted/DND/error.
     */
    fun playBundledDing(forTest: Boolean): AudioPlaybackResult {
        val am = context.getSystemService(AudioManager::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)

        if (!forTest) {
            if (nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                return AudioPlaybackResult.MutedOrDnd("Mode Jangan Ganggu (DND) aktif di perangkat.")
            }
            if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return AudioPlaybackResult.MutedOrDnd("Perangkat sedang dalam mode Getar atau Senyap.")
            }
        }

        val streamType = if (forTest) AudioManager.STREAM_MUSIC else AudioManager.STREAM_NOTIFICATION
        val streamVol = am?.getStreamVolume(streamType) ?: 1
        if (streamVol <= 0) {
            val streamLabel = if (forTest) "media" else "notifikasi"
            return AudioPlaybackResult.MutedOrDnd("Volume $streamLabel perangkat 0 (senyap).")
        }

        return try {
            releasePlayer()
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (forTest) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, bundledDingUri())
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (activePlayer === mp) activePlayer = null
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (activePlayer === mp) activePlayer = null
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
            AudioPlaybackResult.Played
        } catch (e: Exception) {
            releasePlayer()
            AudioPlaybackResult.Failed(e.message ?: "Gagal memutar file audio ding.")
        }
    }

    fun releasePlayer() {
        runCatching {
            activePlayer?.stop()
        }
        runCatching {
            activePlayer?.release()
        }
        activePlayer = null
    }

    @Synchronized
    private fun recordDedupKey(eventKey: String): Boolean {
        if (deliveredEventKeys.contains(eventKey)) return false
        deliveredEventKeys.add(eventKey)
        if (deliveredEventKeys.size > 200) {
            val first = deliveredEventKeys.iterator().next()
            deliveredEventKeys.remove(first)
        }
        return true
    }
}
