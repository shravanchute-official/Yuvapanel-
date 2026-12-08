package com.example

import com.example.util.EducationEligibilityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EducationEligibilityHierarchyTest {

    @Test
    fun testTierMappings() {
        assertEquals(EducationEligibilityHelper.TIER_ALL, EducationEligibilityHelper.getEducationTier("All"))
        assertEquals(EducationEligibilityHelper.TIER_ALL, EducationEligibilityHelper.getEducationTier("All Levels"))
        assertEquals(EducationEligibilityHelper.TIER_CLASS_8_10, EducationEligibilityHelper.getEducationTier("Class 8-10"))
        assertEquals(EducationEligibilityHelper.TIER_CLASS_8_10, EducationEligibilityHelper.getEducationTier("10th Pass"))
        assertEquals(EducationEligibilityHelper.TIER_CLASS_11_12, EducationEligibilityHelper.getEducationTier("Class 11-12"))
        assertEquals(EducationEligibilityHelper.TIER_CLASS_11_12, EducationEligibilityHelper.getEducationTier("12th Pass"))
        assertEquals(EducationEligibilityHelper.TIER_UNDERGRADUATE, EducationEligibilityHelper.getEducationTier("Undergraduate"))
        assertEquals(EducationEligibilityHelper.TIER_UNDERGRADUATE, EducationEligibilityHelper.getEducationTier("Graduate"))
        assertEquals(EducationEligibilityHelper.TIER_POSTGRADUATE, EducationEligibilityHelper.getEducationTier("Postgraduate"))
        assertEquals(EducationEligibilityHelper.TIER_PHD, EducationEligibilityHelper.getEducationTier("PhD"))
    }

    @Test
    fun testGraduateIsEligibleFor12thAnd10thOpportunities() {
        // Graduate (Tier 3) evaluating 12th pass listing (Tier 2) -> MUST BE ELIGIBLE
        assertTrue(
            "Graduate must be eligible for 12th Pass opportunities",
            EducationEligibilityHelper.isEducationEligible(userLevel = "Graduate", requiredLevel = "12th Pass")
        )

        // Graduate (Tier 3) evaluating Class 8-10 listing (Tier 1) -> MUST BE ELIGIBLE
        assertTrue(
            "Graduate must be eligible for 10th Pass opportunities",
            EducationEligibilityHelper.isEducationEligible(userLevel = "Undergraduate", requiredLevel = "Class 8-10")
        )

        // Graduate evaluating All (Tier 0) -> MUST BE ELIGIBLE
        assertTrue(
            "Graduate must be eligible for open opportunities",
            EducationEligibilityHelper.isEducationEligible(userLevel = "Undergraduate", requiredLevel = "All")
        )
    }

    @Test
    fun testLowerTierCannotAccessHigherTierOpportunities() {
        // Class 8-10 (Tier 1) evaluating Graduate listing (Tier 3) -> NOT ELIGIBLE
        assertFalse(
            "10th pass student cannot access Graduate opportunities",
            EducationEligibilityHelper.isEducationEligible(userLevel = "Class 8-10", requiredLevel = "Undergraduate")
        )

        // Class 11-12 (Tier 2) evaluating Postgraduate listing (Tier 4) -> NOT ELIGIBLE
        assertFalse(
            "12th pass student cannot access Postgraduate opportunities",
            EducationEligibilityHelper.isEducationEligible(userLevel = "Class 11-12", requiredLevel = "Postgraduate")
        )
    }

    @Test
    fun testCumulativeEducationTopics() {
        val undergraduateTopics = EducationEligibilityHelper.getCumulativeEducationTopics("Undergraduate")
        assertTrue(undergraduateTopics.contains("edu_all"))
        assertTrue(undergraduateTopics.contains("edu_class_8_10"))
        assertTrue(undergraduateTopics.contains("edu_class_11_12"))
        assertTrue(undergraduateTopics.contains("edu_undergraduate"))
        assertFalse(undergraduateTopics.contains("edu_postgraduate"))
        assertFalse(undergraduateTopics.contains("edu_phd"))

        val class10Topics = EducationEligibilityHelper.getCumulativeEducationTopics("Class 8-10")
        assertTrue(class10Topics.contains("edu_all"))
        assertTrue(class10Topics.contains("edu_class_8_10"))
        assertFalse(class10Topics.contains("edu_class_11_12"))
        assertFalse(class10Topics.contains("edu_undergraduate"))
    }
}
