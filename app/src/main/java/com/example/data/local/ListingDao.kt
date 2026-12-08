package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ListingDao {
    @Query("SELECT * FROM listings ORDER BY createdAt DESC")
    fun getAllListings(): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE category = :category ORDER BY createdAt DESC")
    fun getListingsByCategory(category: String): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE isSaved = 1 ORDER BY createdAt DESC")
    fun getSavedListings(): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE isSaved = 1 ORDER BY createdAt DESC")
    suspend fun getSavedListingsDirect(): List<ListingEntity>

    @Query("SELECT * FROM listings WHERE id = :id")
    fun getListingById(id: String): Flow<ListingEntity?>

    @Query("SELECT * FROM listings WHERE id = :id")
    suspend fun getListingDirect(id: String): ListingEntity?

    @Query("SELECT * FROM listings WHERE id = :id")
    fun getListingByIdDirect(id: String): ListingEntity?

    @Query("SELECT COUNT(*) FROM listings")
    suspend fun getCount(): Int

    @Query("SELECT id FROM listings")
    suspend fun getAllIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(listings: List<ListingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(listing: ListingEntity)

    @Update
    suspend fun update(listing: ListingEntity)

    @Query("UPDATE listings SET isSaved = :isSaved WHERE id = :id")
    suspend fun updateSavedStatus(id: String, isSaved: Boolean)

    @Query("UPDATE listings SET isSaved = 0")
    suspend fun clearAllSavedBookmarks()

    @Query("DELETE FROM listings WHERE id = :id")
    suspend fun deleteById(id: String)
}
