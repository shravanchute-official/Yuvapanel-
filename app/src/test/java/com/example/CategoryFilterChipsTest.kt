package com.example

import com.example.data.local.ListingEntity
import com.example.ui.FilterState
import com.example.ui.LabhXViewModel
import com.example.ui.util.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFilterChipsTest {

    private fun sampleListing(
        id: String,
        title: String,
        category: String,
        state: String = "All India",
        daysRemaining: Int = 10,
        isTrending: Boolean = false
    ): ListingEntity {
        return ListingEntity(
            id = id,
            title = title,
            titleHi = title,
            description = "$title description",
            descriptionHi = "$title विवरण",
            category = category,
            state = state,
            educationLevel = "All",
            reservationCategory = "All",
            gender = "All",
            eligibilityCriteria = "All eligible",
            eligibilityCriteriaHi = "सभी पात्र",
            requiredDocuments = "Aadhaar",
            requiredDocumentsHi = "आधार",
            applicationProcess = "Apply online",
            applicationProcessHi = "ऑनलाइन आवेदन",
            officialLink = "https://example.gov.in",
            sourceName = "Official Portal",
            announcementDate = "01 Jan 2026",
            deadlineDate = "31 Dec 2026",
            daysRemaining = daysRemaining,
            isTrending = isTrending
        )
    }

    private val sampleListings = listOf(
        sampleListing("SCH_1", "PM Kisan Scheme", "SCHEME", daysRemaining = 5, isTrending = true),
        sampleListing("EXM_1", "UPSC CSE Exam", "EXAM", daysRemaining = 12, isTrending = true),
        sampleListing("EXM_2", "MPPSC State Exam", "EXAM", state = "Madhya Pradesh", daysRemaining = 3),
        sampleListing("SCL_1", "National Merit Scholarship", "SCHOLARSHIP", daysRemaining = 15, isTrending = true)
    )

    @Test
    fun `all category chip returns listings across all categories`() {
        val result = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "ALL"),
            query = ""
        )
        assertEquals(4, result.size)
        assertEquals(setOf("SCHEME", "EXAM", "SCHOLARSHIP"), result.map { it.category }.toSet())
    }

    @Test
    fun `government schemes chip filters strictly to SCHEME`() {
        val result = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "SCHEME"),
            query = ""
        )
        assertEquals(1, result.size)
        assertTrue(result.all { it.category == "SCHEME" })
    }

    @Test
    fun `exams chip filters strictly to EXAM`() {
        val result = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "EXAM"),
            query = ""
        )
        assertEquals(2, result.size)
        assertTrue(result.all { it.category == "EXAM" })
    }

    @Test
    fun `scholarships chip filters strictly to SCHOLARSHIP`() {
        val result = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "SCHOLARSHIP"),
            query = ""
        )
        assertEquals(1, result.size)
        assertTrue(result.all { it.category == "SCHOLARSHIP" })
    }

    @Test
    fun `category chip combines with state filter and search query`() {
        val stateFiltered = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "EXAM", state = "Madhya Pradesh"),
            query = ""
        )
        // Includes All India + Madhya Pradesh exams
        assertEquals(2, stateFiltered.size)

        val queryFiltered = LabhXViewModel.applyListingFilters(
            listings = sampleListings,
            filter = FilterState(category = "EXAM"),
            query = "MPPSC"
        )
        assertEquals(1, queryFiltered.size)
        assertEquals("EXM_2", queryFiltered.first().id)
    }

    @Test
    fun `trending listings respect selected category chip`() {
        val allTrending = LabhXViewModel.applyTrendingFilters(sampleListings, FilterState(category = "ALL"))
        assertEquals(4, allTrending.size)

        val examTrending = LabhXViewModel.applyTrendingFilters(sampleListings, FilterState(category = "EXAM"))
        assertEquals(2, examTrending.size)
        assertTrue(examTrending.all { it.category == "EXAM" })

        val scholarshipTrending = LabhXViewModel.applyTrendingFilters(sampleListings, FilterState(category = "SCHOLARSHIP"))
        assertEquals(1, scholarshipTrending.size)
        assertEquals("SCL_1", scholarshipTrending.first().id)
    }

    @Test
    fun `bilingual chip strings resolve properly`() {
        assertEquals("All", Strings.get("all_categories", isHindi = false))
        assertEquals("सभी", Strings.get("all_categories", isHindi = true))
        assertEquals("Government Schemes", Strings.get("govt_schemes", isHindi = false))
        assertEquals("सरकारी योजनाएं", Strings.get("govt_schemes", isHindi = true))
        assertEquals("Exams", Strings.get("exams", isHindi = false))
        assertEquals("Scholarships", Strings.get("scholarships", isHindi = false))
    }
}
