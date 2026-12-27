package com.example.core.notifications

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal fun notificationsAllowed(context: Context): Boolean =
    (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        NotificationManagerCompat.from(context).areNotificationsEnabled()

private tailrec fun activityOf(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> if (context.baseContext === context) null else activityOf(context.baseContext)
    else -> null
}
private fun permissionPrefs(context: Context) = context.getSharedPreferences("graha_notification_permission", Context.MODE_PRIVATE)
internal fun markNotificationRequest(context: Context) {
    permissionPrefs(context).edit().putBoolean("requested", true).apply()
}
internal fun canRequestNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false
    if (!permissionPrefs(context).getBoolean("requested", false)) return true
    return activityOf(context)?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS) } == true
}

internal fun openGrahaNotificationSettings(context: Context, channelId: String? = null) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        if (channelId == null) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        else Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    } else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** Mount ONLY after successful login; do not block admin if permission is declined. */
@Composable
internal fun NotificationPermissionPrompt(onRefresh: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val refresh by rememberUpdatedState(onRefresh)
    var allowed by rememberSaveable { mutableStateOf(notificationsAllowed(context)) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    var requestedHere by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = notificationsAllowed(context)
        // If denied, leave one explicit choice to open Settings; never loop the system request.
        if (allowed) dismissed = true
        refresh()
    }
    DisposableEffect(lifecycle, context) {
        fun update() { allowed = notificationsAllowed(context); refresh() }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) update() }
        lifecycle.addObserver(observer)
        update()
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!allowed && !dismissed) {
        val canAsk = !requestedHere && canRequestNotificationPermission(context)
        AlertDialog(
            onDismissRequest = { dismissed = true },
            title = { Text("Aktifkan notifikasi Graha Admin") },
            text = { Text("Izinkan notifikasi agar booking online, walk-in, dan pesanan baru dapat memberi tanda suara. " +
                "Jika tidak diizinkan, admin tetap bisa bekerja tetapi pemberitahuan suara tidak dikirim. " +
                "Volume, mode senyap dan Jangan Ganggu tetap mengikuti pengaturan HP.") },
            confirmButton = {
                Button(onClick = {
                    if (canAsk) {
                        requestedHere = true
                        markNotificationRequest(context)
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        dismissed = true
                        openGrahaNotificationSettings(context)
                    }
                }) { Text(if (canAsk) "Izinkan notifikasi" else "Buka pengaturan HP") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Nanti") } }
        )
    }
}
