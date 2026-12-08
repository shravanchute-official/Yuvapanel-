package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.data.local.ListingEntity

object ShareCardHelper {

    /**
     * Builds a structured, high-conversion message formatted for WhatsApp and Telegram.
     */
    fun buildShareMessage(listing: ListingEntity, isHindi: Boolean): String {
        val title = if (isHindi) listing.titleHi.ifBlank { listing.title } else listing.title
        val catLabel = when (listing.category.uppercase()) {
            "SCHEME" -> if (isHindi) "सरकारी योजना" else "Govt Scheme"
            "EXAM" -> if (isHindi) "प्रतियोगी परीक्षा" else "Competitive Exam"
            "SCHOLARSHIP" -> if (isHindi) "छात्रवृत्ति" else "Scholarship"
            else -> listing.category
        }

        return buildString {
            append("📢 *Yuvapanel Official Source Reference*\n")
            append("━━━━━━━━━━━━━━━━━━━━\n")
            append("🎯 *$title*\n\n")
            append("🏷️ *श्रेणी:* $catLabel\n")
            append("🏛️ *विभाग/संस्थान:* ${listing.sourceName}\n")
            append("🎓 *न्यूनतम पात्रता:* ${listing.educationLevel}\n")
            append("📍 *राज्य/क्षेत्र:* ${listing.state}\n")
            append("⏳ *आवेदन अंतिम तिथि:* ${listing.deadlineDate} (${listing.daysRemaining} दिन शेष)\n\n")
            append("🔗 *आधिकारिक पोर्टल लिंक (Official Apply Link):*\n")
            append("${listing.officialLink}\n\n")
            append("━━━━━━━━━━━━━━━━━━━━\n")
            append("📲 *Yuvapanel App:* आधिकारिक सरकारी पोर्टलों से संकलित योजनाएं, परीक्षा अलर्ट एवं अंतिम तिथि रिमाइंडर (गैर-सरकारी स्वतंत्र पोर्टल)।")
        }
    }

    /**
     * Direct share to WhatsApp (Personal or Business), falling back to universal chooser if not installed.
     */
    fun shareToWhatsApp(context: Context, message: String, isHindi: Boolean) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Try WhatsApp Business package
            val businessIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp.w4b")
            }
            try {
                context.startActivity(businessIntent)
            } catch (e2: Exception) {
                // WhatsApp not installed, fallback to general chooser
                val toastMsg = if (isHindi) "WhatsApp नहीं मिला, अन्य माध्यम से शेयर करें" else "WhatsApp not found, opening share chooser"
                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                shareGeneric(context, message, isHindi)
            }
        }
    }

    /**
     * Direct share to Telegram, falling back to universal chooser if not installed.
     */
    fun shareToTelegram(context: Context, message: String, isHindi: Boolean) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("org.telegram.messenger")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            val toastMsg = if (isHindi) "Telegram नहीं मिला, अन्य माध्यम से शेयर करें" else "Telegram not found, opening share chooser"
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
            shareGeneric(context, message, isHindi)
        }
    }

    /**
     * Copies formatted share text to clipboard.
     */
    fun copyToClipboard(context: Context, message: String, isHindi: Boolean) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Yuvapanel Alert", message)
        clipboard.setPrimaryClip(clip)
        val toastMsg = if (isHindi) "📋 विवरण क्लिपबोर्ड में कॉपी किया गया!" else "📋 Details copied to clipboard!"
        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
    }

    /**
     * Standard Android share chooser.
     */
    fun shareGeneric(context: Context, message: String, isHindi: Boolean) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooserTitle = if (isHindi) "अवसर शेयर करें" else "Share Opportunity via"
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
