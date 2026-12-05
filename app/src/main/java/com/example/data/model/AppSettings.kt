package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey
    val id: Int = 1,
    val isOnboarded: Boolean = false,
    val hideBalance: Boolean = false,
    val themeMode: String = "DARK_GREEN",
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 21, // 9:00 PM default
    val reminderMinute: Int = 0,
    val currencySymbol: String = "৳",
    val dateFormat: String = "dd/MM/yyyy",
    val firstDayOfWeek: Int = 7,
    val isPinEnabled: Boolean = false,
    val pinCode: String = "" // 4-6 digit numeric PIN
)
