package com.example

import android.app.Application
import com.example.core.auth.AuthSessionManager
import com.example.core.auth.SupabaseAuthService
import com.example.core.data.LiveGrahaRepository
import com.example.core.network.SupabaseTransport
import com.example.core.notifications.NotificationHelper

class AppContainer(application: Application) {
    private val transport = SupabaseTransport()
    val authService = SupabaseAuthService(transport)
    val sessionManager = AuthSessionManager(application)
    val notificationHelper = NotificationHelper(application)
    val repository = LiveGrahaRepository(application, transport, authService)
}

class GrahaAdminApp : Application() {
    lateinit var container: AppContainer
        private set
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannels()
    }
}
