package com.example

import android.app.Application
import com.example.core.auth.AuthService
import com.example.core.auth.AuthServiceProvider
import com.example.core.auth.AuthSessionManager
import com.example.core.data.GrahaDatabase
import com.example.core.data.GrahaRepository
import com.example.core.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: GrahaDatabase = GrahaDatabase.getInstance(application)
    val authService: AuthService = AuthServiceProvider.create(application)
    val sessionManager: AuthSessionManager = AuthSessionManager(application)
    val notificationHelper: NotificationHelper = NotificationHelper(application)
    val repository: GrahaRepository = GrahaRepository(
        dao = database.dao(),
        actorName = { "Admin Graha Asoka" }
    )
}

class GrahaAdminApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannels()
        appScope.launch {
            container.repository.ensureSeeded()
            container.repository.expireDuePendingBookings()
        }
    }
}
