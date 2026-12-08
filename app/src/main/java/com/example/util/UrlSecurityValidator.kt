package com.example.util

import androidx.core.net.toUri

object UrlSecurityValidator {

    private val TRUSTED_GOV_SUFFIXES = listOf(
        ".gov.in",
        ".nic.in",
        ".ac.in",
        ".edu.in",
        ".res.in"
    )

    private val TRUSTED_SPECIFIC_DOMAINS = listOf(
        "myscheme.gov.in",
        "india.gov.in",
        "scholarships.gov.in",
        "mptaas.mp.gov.in",
        "mahadbt.maharashtra.gov.in",
        "upsc.gov.in",
        "ssc.gov.in",
        "nta.ac.in",
        "mppsc.mp.gov.in",
        "mpsc.gov.in",
        "mahacet.org",
        "peb.mp.gov.in",
        "esb.mp.gov.in",
        "mponline.gov.in",
        "aaplesarkar.mahaonline.gov.in",
        "dhe.mp.gov.in"
    )

    /**
     * Sanitizes URL string and strictly ensures https:// protocol.
     * Rejects dangerous URI schemes like javascript:, file:, intent:, data:, etc.
     */
    fun sanitizeAndNormalizeUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null

        val lower = trimmed.lowercase()
        // Reject dangerous schemes
        if (lower.startsWith("javascript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("intent:") ||
            lower.startsWith("content:") ||
            lower.startsWith("data:")
        ) {
            return null
        }

        val urlWithProtocol = if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            "https://$trimmed"
        } else if (lower.startsWith("http://")) {
            // Upgrade insecure HTTP to secure HTTPS
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }

        return try {
            val uri = urlWithProtocol.toUri()
            if (uri.scheme == "https" && !uri.host.isNullOrBlank()) {
                urlWithProtocol
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Checks if the given URL belongs to a verified official Indian government / education domain.
     */
    fun isVerifiedGovernmentDomain(url: String): Boolean {
        return try {
            val normalized = sanitizeAndNormalizeUrl(url) ?: return false
            val uri = normalized.toUri()
            val host = uri.host?.lowercase() ?: return false

            TRUSTED_SPECIFIC_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                    TRUSTED_GOV_SUFFIXES.any { host.endsWith(it) }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Extracts host domain name safely for UI display.
     */
    fun extractHost(url: String): String {
        return try {
            val normalized = sanitizeAndNormalizeUrl(url) ?: url
            normalized.toUri().host ?: url
        } catch (_: Exception) {
            url
        }
    }
}
