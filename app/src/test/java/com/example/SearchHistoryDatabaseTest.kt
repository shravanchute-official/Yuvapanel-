package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.SearchHistoryDao
import com.example.data.local.SearchHistoryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchHistoryDatabaseTest {

    private lateinit var database: AppDatabase
    private lateinit var searchHistoryDao: SearchHistoryDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        searchHistoryDao = database.searchHistoryDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun insertAndRetrieveRecentSearches() = runBlocking {
        // Insert search query for a government scheme
        val query1 = SearchHistoryEntity(query = "PM Kisan", category = "SCHEME", resultCount = 5)
        searchHistoryDao.insert(query1)

        val recent = searchHistoryDao.getRecentSearches().first()
        assertEquals(1, recent.size)
        assertEquals("PM Kisan", recent[0].query)
        assertEquals("SCHEME", recent[0].category)
        assertEquals(5, recent[0].resultCount)
    }

    @Test
    fun deleteSpecificSearchQuery() = runBlocking {
        searchHistoryDao.insert(SearchHistoryEntity(query = "NSP Scholarship"))
        searchHistoryDao.insert(SearchHistoryEntity(query = "UPSC Prelims"))

        searchHistoryDao.deleteByQuery("NSP Scholarship")

        val recent = searchHistoryDao.getRecentSearches().first()
        assertEquals(1, recent.size)
        assertEquals("UPSC Prelims", recent[0].query)
    }

    @Test
    fun clearAllRecentSearches() = runBlocking {
        searchHistoryDao.insert(SearchHistoryEntity(query = "MPTAAS"))
        searchHistoryDao.insert(SearchHistoryEntity(query = "PM Vidyalaxmi"))

        searchHistoryDao.clearAll()

        val recent = searchHistoryDao.getRecentSearches().first()
        assertTrue(recent.isEmpty())
        assertEquals(0, searchHistoryDao.getCount())
    }
}
