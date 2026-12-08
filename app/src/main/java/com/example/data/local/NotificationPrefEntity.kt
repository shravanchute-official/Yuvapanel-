package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_prefs")
data class NotificationPrefEntity(
    @PrimaryKey
    val id: Int = 1,
    val masterEnabled: Boolean = true,
    val schemesEnabled: Boolean = true,
    val examsEnabled: Boolean = true,
    val scholarshipsEnabled: Boolean = true,
    val onlySavedReminders: Boolean = false,
    val reminder7Days: Boolean = true,
    val reminder3Days: Boolean = true,
    val reminder1Day: Boolean = true
)
