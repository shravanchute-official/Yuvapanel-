package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val id: Int = 1,
    val isOnboarded: Boolean = false,
    val selectedState: String = "All India",
    val selectedEducationLevel: String = "All Levels",
    val selectedReservationCategory: String = "All Categories",
    val selectedGender: String = "All",
    val preferredLanguage: String = "EN",
    val phoneNumber: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val isAuthenticated: Boolean = false,
    val isAuthSkipped: Boolean = false
)
