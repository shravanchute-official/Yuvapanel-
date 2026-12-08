package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_SCHEMES_ID = "yuvapanel_schemes_channel"
    const val CHANNEL_EXAMS_ID = "yuvapanel_exams_channel"
    const val CHANNEL_SCHOLARSHIPS_ID = "yuvapanel_scholarships_channel"
    const val CHANNEL_DEADLINES_ID = "yuvapanel_deadlines_channel"
    const val CHANNEL_GENERAL_ID = "labhx_alerts_channel"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val schemesChannel = NotificationChannel(
                CHANNEL_SCHEMES_ID,
                "Government Schemes & Welfare (सरकारी योजनाएं)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "FCM push alerts for new government youth schemes, subsidy benefits, and policy updates"
                enableVibration(true)
            }

            val examsChannel = NotificationChannel(
                CHANNEL_EXAMS_ID,
                "Competitive Exams & Admit Cards (प्रतियोगी परीक्षाएं)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Push notifications for competitive exam schedules, application forms, and admit card releases"
                enableVibration(true)
            }

            val scholarshipsChannel = NotificationChannel(
                CHANNEL_SCHOLARSHIPS_ID,
                "Scholarships & Grants (छात्रवृत्तियां)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for national and state scholarship openings and financial assistance programs"
                enableVibration(true)
            }

            val deadlineChannel = NotificationChannel(
                CHANNEL_DEADLINES_ID,
                "Urgent Application Deadlines (अंतिम तिथि अनुस्मारक)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority push reminders for saved schemes and exams closing soon"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 200, 250)
            }

            val generalChannel = NotificationChannel(
                CHANNEL_GENERAL_ID,
                "General Announcements (सामान्य सूचनाएं)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General portal announcements and important notices"
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(
                listOf(schemesChannel, examsChannel, scholarshipsChannel, deadlineChannel, generalChannel)
            )
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        message: String,
        notificationId: Int = (System.currentTimeMillis() % 10000).toInt(),
        targetListingId: String? = null,
        category: String = "GENERAL",
        isDeadlineUrgent: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS") != 0
        ) {
            return
        }
        createNotificationChannels(context)

        val channelId = when {
            isDeadlineUrgent || category.equals("DEADLINE", ignoreCase = true) -> CHANNEL_DEADLINES_ID
            category.equals("SCHEME", ignoreCase = true) -> CHANNEL_SCHEMES_ID
            category.equals("EXAM", ignoreCase = true) -> CHANNEL_EXAMS_ID
            category.equals("SCHOLARSHIP", ignoreCase = true) -> CHANNEL_SCHOLARSHIPS_ID
            else -> CHANNEL_GENERAL_ID
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetListingId.isNullOrBlank()) {
                putExtra("target_listing_id", targetListingId)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isUrgent = isDeadlineUrgent || category.equals("DEADLINE", ignoreCase = true) || category.equals("EXAM", ignoreCase = true)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_yuvapanel_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isDeadlineUrgent) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_EVENT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, builder.build())
    }
}
