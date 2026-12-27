package com.example

import com.example.core.compliance.DmraComplianceEngine
import com.example.core.compliance.DmraSeverity
import com.example.core.compliance.DmraStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DmraComplianceEngineTest {

    @Test
    fun cleanTraditionalDescription_passesScreened() {
        val report = DmraComplianceEngine.evaluateMedicineFields(
            name = "Classical Triphala Churna",
            description = "Traditionally supports gentle digestion and daily wellness as part of a balanced routine.",
            symptoms = "bloating, sluggish digestion",
            diseases = "",
            usageInstructions = "Take with warm water before bedtime."
        )
        assertEquals(DmraStatus.SCREENED, report.status)
        assertFalse(report.hasBlockingViolations)
        assertFalse(report.hasWarnings)
    }

    @Test
    fun englishDiseaseCureClaim_isBlocked() {
        val report = DmraComplianceEngine.evaluateMedicineFields(
            name = "Sugar Balance Tonic",
            description = "This formula cures diabetes permanently and helps stop insulin.",
            symptoms = "fatigue",
            diseases = "diabetes",
            usageInstructions = "Twice daily"
        )
        assertEquals(DmraStatus.FLAGGED, report.status)
        assertTrue(report.hasBlockingViolations)
        assertTrue(report.issues.any { it.severity == DmraSeverity.BLOCK })
    }

    @Test
    fun hindiAndHinglishMiracleClaims_areBlocked() {
        val hindiReport = DmraComplianceEngine.evaluateText("मधुमेह का पक्का इलाज 30 दिन में।")
        assertEquals(DmraStatus.FLAGGED, hindiReport.status)
        assertTrue(hindiReport.hasBlockingViolations)

        val hinglishReport = DmraComplianceEngine.evaluateText("BP ka pakka ilaj guaranteed cure")
        assertEquals(DmraStatus.FLAGGED, hinglishReport.status)
        assertTrue(hinglishReport.hasBlockingViolations)
    }

    @Test
    fun softWarningPhrases_warnWithoutHardBlock() {
        val report = DmraComplianceEngine.evaluateText("Clinically proven with zero side effects.")
        assertEquals(DmraStatus.SCREENED, report.status)
        assertFalse(report.hasBlockingViolations)
        assertTrue(report.hasWarnings)
    }
}
