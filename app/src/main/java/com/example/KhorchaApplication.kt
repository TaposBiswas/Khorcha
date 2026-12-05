package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.local.KhorchaDatabase
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.FinanceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KhorchaApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { KhorchaDatabase.getDatabase(this, applicationScope) }
    val repository: FinanceRepository by lazy {
        FinanceRepository(
            context = this,
            accountDao = database.accountDao(),
            transactionDao = database.transactionDao(),
            categoryDao = database.categoryDao(),
            appSettingsDao = database.appSettingsDao(),
            scope = applicationScope
        )
    }

    val syncManager: FirestoreSyncManager by lazy {
        repository.syncManager ?: FirestoreSyncManager(this, repository).also {
            repository.attachSyncManager(it)
            it.attachScope(applicationScope)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Ensure default categories exist
        applicationScope.launch(Dispatchers.IO) {
            KhorchaDatabase.populateDefaults(database)
        }
        try {
            syncManager.attachScope(applicationScope)
        } catch (e: Exception) {
            android.util.Log.w("KhorchaApp", "Sync attach skipped: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Daily Khorcha Reminder"
            val descriptionText = "Daily reminders to record expenses and income"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
            }
            val notificationManager: NotificationManager =
                getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "khorcha_daily_reminder_channel"
    }
}
