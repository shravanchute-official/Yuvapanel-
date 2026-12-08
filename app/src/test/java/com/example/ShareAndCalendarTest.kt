package com.example

import com.example.data.local.ListingEntity
import com.example.util.CalendarSyncHelper
import com.example.util.ShareCardHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareAndCalendarTest {

    private val sampleListing = ListingEntity(
        id = "test_scheme_101",
        title = "PM Internship Scheme 2026",
        titleHi = "पीएम इंटर्नशिप योजना 2026",
        description = "One year internship program with monthly stipend of Rs 5000.",
        descriptionHi = "प्रति माह ₹5000 वजीफे के साथ एक वर्षीय इंटर्नशिप कार्यक्रम।",
        category = "SCHEME",
        state = "All India",
        educationLevel = "Graduate",
        reservationCategory = "All",
        gender = "All",
        eligibilityCriteria = "Age 21-24 years\n10th/12th/Graduate",
        eligibilityCriteriaHi = "आयु 21-24 वर्ष\n10वीं/12वीं/स्नातक",
        requiredDocuments = "Aadhaar Card, Degree Certificate",
        requiredDocumentsHi = "आधार कार्ड, डिग्री प्रमाण पत्र",
        applicationProcess = "Apply on official portal",
        applicationProcessHi = "आधिकारिक पोर्टल पर आवेदन करें",
        officialLink = "https://pminternship.mca.gov.in",
        sourceName = "Ministry of Corporate Affairs (MCA)",
        announcementDate = "2026-10-01",
        deadlineDate = "2026-11-30",
        daysRemaining = 24,
        isTrending = true,
        isSaved = false
    )

    @Test
    fun testShareCardMessageFormatting_Hindi() {
        val shareMessage = ShareCardHelper.buildShareMessage(sampleListing, isHindi = true)

        assertTrue("Message must contain Hindi title", shareMessage.contains("पीएम इंटर्नशिप योजना 2026"))
        assertTrue("Message must contain official source", shareMessage.contains("Ministry of Corporate Affairs"))
        assertTrue("Message must contain deadline date", shareMessage.contains("2026-11-30"))
        assertTrue("Message must contain direct official link", shareMessage.contains("https://pminternship.mca.gov.in"))
        assertTrue("Message must contain Yuvapanel tag", shareMessage.contains("Yuvapanel"))
        assertTrue("Message must include source reference header", shareMessage.contains("Yuvapanel Official Source Reference"))
    }

    @Test
    fun testShareCardMessageFormatting_English() {
        val shareMessage = ShareCardHelper.buildShareMessage(sampleListing, isHindi = false)

        assertTrue("Message must contain English title", shareMessage.contains("PM Internship Scheme 2026"))
        assertTrue("Message must contain department", shareMessage.contains("Ministry of Corporate Affairs"))
        assertTrue("Message must contain deadline", shareMessage.contains("2026-11-30"))
        assertTrue("Message must contain direct link", shareMessage.contains("https://pminternship.mca.gov.in"))
        assertTrue("Message must contain Yuvapanel tag", shareMessage.contains("Yuvapanel"))
    }

    @Test
    fun testCalendarDateParsing_ValidDate() {
        val (startMillis, endMillis) = CalendarSyncHelper.parseDeadlineToMillis("2026-11-30")

        assertTrue("Start time must be positive", startMillis > 0)
        assertTrue("End time must be after start time", endMillis > startMillis)
    }

    @Test
    fun testCalendarDateParsing_InvalidFallback() {
        val (startMillis, endMillis) = CalendarSyncHelper.parseDeadlineToMillis("INVALID_DATE_STRING")

        assertTrue("Fallback start time must be positive", startMillis > 0)
        assertTrue("Fallback end time must be after start time", endMillis > startMillis)
    }

    @Test
    fun testDefaultReminderSchedules() {
        val schedules = CalendarSyncHelper.DEFAULT_REMINDER_SCHEDULES
        assertEquals(4, schedules.size)

        val minutes = schedules.map { it.minutesBeforeDeadline }
        assertTrue("Must include 1 day before (1440m)", minutes.contains(1440))
        assertTrue("Must include 3 days before (4320m)", minutes.contains(4320))
        assertTrue("Must include 7 days before (10080m)", minutes.contains(10080))
        assertTrue("Must include Morning of deadline (120m)", minutes.contains(120))
    }
}
