package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

@Composable
fun OnlineGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    fun connected(): Boolean = runCatching {
        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)
    var online by remember { mutableStateOf(connected()) }
    var opened by remember { mutableStateOf(online) }
    LaunchedEffect(manager) {
        while (true) {
            online = connected()
            if (online) opened = true
            delay(500)
        }
    }
    if (opened) content()
    if (!online) {
        AlertDialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text("Tidak Ada Koneksi Internet") },
            text = { Text("Sambungkan internet untuk mengakses Graha Admin. Perubahan data tidak boleh dilakukan saat offline.") },
            confirmButton = { Button(onClick = { online = connected(); if (online) opened = true }) { Text("Coba Lagi") } })
    }
}
