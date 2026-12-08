package com.example.util

/**
 * Utility for hierarchical education matching.
 * Instead of strict string equality, applies the Minimum Qualification rule:
 * User Education Tier >= Target Education Tier
 *
 * Tier 0: All / Open to all
 * Tier 1: Class 8-10 (8वीं / 10वीं पास)
 * Tier 2: Class 11-12 (12वीं पास)
 * Tier 3: Undergraduate / Graduate (स्नातक)
 * Tier 4: Postgraduate / Masters (परास्नातक)
 * Tier 5: PhD / Doctorate (शोध)
 */
object EducationEligibilityHelper {

    const val TIER_ALL = 0
    const val TIER_CLASS_8_10 = 1
    const val TIER_CLASS_11_12 = 2
    const val TIER_UNDERGRADUATE = 3
    const val TIER_POSTGRADUATE = 4
    const val TIER_PHD = 5

    /**
     * Maps an education string to its integer tier.
     */
    fun getEducationTier(level: String?): Int {
        if (level.isNullOrBlank()) return TIER_ALL
        val normalized = level.trim().lowercase()

        return when {
            normalized.contains("phd") || normalized.contains("doctorate") || normalized.contains("research") -> TIER_PHD
            normalized.contains("postgraduate") || normalized.contains("post graduate") || normalized.contains("master") || normalized.contains("pg") -> TIER_POSTGRADUATE
            normalized.contains("undergraduate") || normalized.contains("graduate") || normalized.contains("graduation") || normalized.contains("degree") || normalized.contains("bachelor") || normalized.contains("diploma") || normalized.contains("iti") -> TIER_UNDERGRADUATE
            normalized.contains("11-12") || normalized.contains("12th") || normalized.contains("intermediate") || normalized.contains("higher secondary") || normalized.contains("senior secondary") || normalized.contains("10+2") -> TIER_CLASS_11_12
            normalized.contains("8-10") || normalized.contains("10th") || normalized.contains("8th") || normalized.contains("secondary") || normalized.contains("matric") || normalized.contains("high school") -> TIER_CLASS_8_10
            normalized == "all" || normalized == "all levels" || normalized == "open" || normalized == "any" -> TIER_ALL
            else -> TIER_ALL
        }
    }

    /**
     * Evaluates if a student with [userLevel] meets or exceeds the required [requiredLevel].
     * Rule: User Education Tier >= Target Education Tier
     *
     * Example:
     * - User = "Undergraduate" (Tier 3), Required = "Class 11-12" (Tier 2) -> 3 >= 2 -> true (Eligible)
     * - User = "Class 8-10" (Tier 1), Required = "Undergraduate" (Tier 3) -> 1 >= 3 -> false (Ineligible)
     * - Required = "All" (Tier 0) -> true (Eligible for all)
     */
    fun isEducationEligible(userLevel: String?, requiredLevel: String?): Boolean {
        val requiredTier = getEducationTier(requiredLevel)
        if (requiredTier == TIER_ALL) return true

        val userTier = getEducationTier(userLevel)
        if (userTier == TIER_ALL) return true

        return userTier >= requiredTier
    }

    /**
     * Returns cumulative FCM topics a student should be subscribed to based on their education level.
     * An Undergraduate student receives alerts broadcast to edu_all, edu_class_8_10, edu_class_11_12,
     * and edu_undergraduate.
     */
    fun getCumulativeEducationTopics(userLevel: String?): List<String> {
        val userTier = getEducationTier(userLevel)
        val topics = mutableListOf("edu_all")

        if (userTier >= TIER_CLASS_8_10) topics.add("edu_class_8_10")
        if (userTier >= TIER_CLASS_11_12) topics.add("edu_class_11_12")
        if (userTier >= TIER_UNDERGRADUATE) topics.add("edu_undergraduate")
        if (userTier >= TIER_POSTGRADUATE) topics.add("edu_postgraduate")
        if (userTier >= TIER_PHD) topics.add("edu_phd")

        return topics
    }

    fun getTierName(tier: Int, isHindi: Boolean): String {
        return when (tier) {
            TIER_CLASS_8_10 -> if (isHindi) "Tier 1: 8वीं/10वीं पास (Class 8-10)" else "Tier 1: Class 8-10"
            TIER_CLASS_11_12 -> if (isHindi) "Tier 2: 12वीं पास (Class 11-12)" else "Tier 2: Class 11-12"
            TIER_UNDERGRADUATE -> if (isHindi) "Tier 3: स्नातक / कॉलेज (Undergraduate)" else "Tier 3: Undergraduate / Graduate"
            TIER_POSTGRADUATE -> if (isHindi) "Tier 4: परास्नातक (Postgraduate)" else "Tier 4: Postgraduate / Masters"
            TIER_PHD -> if (isHindi) "Tier 5: शोध / पीएचडी (PhD)" else "Tier 5: PhD / Research"
            else -> if (isHindi) "Tier 0: सभी के लिए खुला (All Levels)" else "Tier 0: All Levels"
        }
    }

    fun getEligibleTiersDescription(userLevel: String?, isHindi: Boolean): String {
        val tier = getEducationTier(userLevel)
        return when (tier) {
            TIER_PHD -> if (isHindi) "PhD, PG, Graduate, 12वीं और 10वीं" else "PhD, PG, Graduate, 12th & 10th"
            TIER_POSTGRADUATE -> if (isHindi) "PG, Graduate, 12वीं और 10वीं" else "PG, Graduate, 12th & 10th"
            TIER_UNDERGRADUATE -> if (isHindi) "Graduate, 12वीं और 10वीं" else "Graduate, 12th & 10th"
            TIER_CLASS_11_12 -> if (isHindi) "12वीं और 10वीं" else "12th & 10th"
            TIER_CLASS_8_10 -> if (isHindi) "10वीं और 8वीं" else "10th & 8th"
            else -> if (isHindi) "सभी स्तर (All Levels)" else "All Levels"
        }
    }
}
