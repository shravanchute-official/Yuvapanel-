package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "listings")
data class ListingEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val titleHi: String,
    val description: String,
    val descriptionHi: String,
    val category: String,
    val state: String,
    val educationLevel: String,
    val reservationCategory: String,
    val gender: String,
    val eligibilityCriteria: String,
    val eligibilityCriteriaHi: String,
    val requiredDocuments: String,
    val requiredDocumentsHi: String,
    val applicationProcess: String,
    val applicationProcessHi: String,
    val officialLink: String,
    val sourceName: String,
    val announcementDate: String,
    val deadlineDate: String,
    val daysRemaining: Int = 0,
    val isTrending: Boolean = false,
    val isSaved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
