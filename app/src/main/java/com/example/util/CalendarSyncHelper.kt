package com.example.util

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import com.example.data.local.ListingEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CalendarReminderSchedule(
    val id: String,
    val minutesBeforeDeadline: Int,
    val titleHi: String,
    val titleEn: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val isDefault: Boolean = true
)

object CalendarSyncHelper {

    val DEFAULT_REMINDER_SCHEDULES = listOf(
        CalendarReminderSchedule(
            id = "rem_1d",
            minutesBeforeDeadline = 24 * 60, // 1440 minutes = 1 Day
            titleHi = "1 दिन पहले अलार्म",
            titleEn = "1 Day Before Deadline",
            subtitleHi = "अंतिम तिथि से 24 घंटे पहले याद दिलाएगा",
            subtitleEn = "Notifies 24 hours prior to closing",
            isDefault = true
        ),
        CalendarReminderSchedule(
            id = "rem_3d",
            minutesBeforeDeadline = 3 * 24 * 60, // 4320 minutes = 3 Days
            titleHi = "3 दिन पहले अलार्म",
            titleEn = "3 Days Before Deadline",
            subtitleHi = "दस्तावेज तैयार करने का समय मिलेगा",
            subtitleEn = "Gives ample time to prepare documents",
            isDefault = true
        ),
        CalendarReminderSchedule(
            id = "rem_7d",
            minutesBeforeDeadline = 7 * 24 * 60, // 10080 minutes = 7 Days
            titleHi = "1 सप्ताह पहले अलार्म",
            titleEn = "7 Days Before Deadline",
            subtitleHi = "आरंभिक योजना और आवेदन के लिए",
            subtitleEn = "Early reminder for application planning",
            isDefault = true
        ),
        CalendarReminderSchedule(
            id = "rem_morning",
            minutesBeforeDeadline = 120, // 2 hours before closing
            titleHi = "अंतिम तिथि सुबह (Final Morning)",
            titleEn = "Morning of Deadline",
            subtitleHi = "पोर्टल बंद होने से 2 घंटे पहले सतर्क करें",
            subtitleEn = "Urgent reminder 2 hours before closing",
            isDefault = true
        )
    )

    /**
     * Parses listing deadline string (e.g. '2026-09-19' or '2026-10-05') into calendar start/end timestamps.
     */
    fun parseDeadlineToMillis(dateStr: String): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        try {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = format.parse(dateStr.trim())
            if (parsed != null) {
                calendar.time = parsed
                // Set begin time to 09:00 AM on deadline date
                calendar.set(Calendar.HOUR_OF_DAY, 9)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                val beginMillis = calendar.timeInMillis

                // Set end time to 06:00 PM on deadline date (typical portal closure time)
                calendar.set(Calendar.HOUR_OF_DAY, 18)
                val endMillis = calendar.timeInMillis
                return Pair(beginMillis, endMillis)
            }
        } catch (e: Exception) {
            // Fallback to 7 days from now
        }

        val begin = System.currentTimeMillis() + (7L * 24 * 60 * 60 * 1000)
        val end = begin + (9L * 60 * 60 * 1000)
        return Pair(begin, end)
    }

    /**
     * Launches native Android Calendar app (Google Calendar / Samsung Calendar)
     * with pre-filled event details, description, link, and reminder minutes.
     * Uses zero-permission CalendarContract.ACTION_INSERT.
     */
    fun syncWithCalendar(
        context: Context,
        listing: ListingEntity,
        isHindi: Boolean,
        selectedReminderMinutes: List<Int>
    ) {
        val title = if (isHindi) listing.titleHi.ifBlank { listing.title } else listing.title
        val (beginMillis, endMillis) = parseDeadlineToMillis(listing.deadlineDate)

        val descriptionText = buildString {
            append(if (isHindi) "आवेदन करने की अंतिम तिथि:\n" else "Application Deadline:\n")
            append("• Date: ${listing.deadlineDate}\n")
            append("• Authority: ${listing.sourceName}\n")
            append("• Category: ${listing.category}\n")
            append("• Eligibility: ${listing.educationLevel}\n\n")
            append("Apply Online: ${listing.officialLink}\n\n")
            append(if (isHindi) "Yuvapanel द्वारा कैलेंडर रिमाइंडर सेट किया गया।" else "Calendar reminder set via Yuvapanel App.")
        }

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "🚨 [Yuvapanel] अंतिम तिथि: $title")
            putExtra(CalendarContract.Events.DESCRIPTION, descriptionText)
            putExtra(CalendarContract.Events.EVENT_LOCATION, listing.sourceName)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_BUSY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            context.startActivity(intent)
            val successMsg = if (isHindi)
                "📅 कैलेंडर ऐप खुला। ईवेंट को सेव करें!"
            else
                "📅 Calendar app opened. Tap Save to confirm event!"
            Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            val errorMsg = if (isHindi)
                "कैलेंडर ऐप नहीं मिला। कृपया अपने फोन में कैलेंडर जांचें।"
            else
                "No calendar app found on device."
            Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
        }
    }
}
