package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.stringsFor
import com.example.data.model.ConsultationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ConsultationAndLanguageTest {

    @Test
    fun appLanguageToggle_switchesBetweenEnglishAndHindi() {
        assertEquals(AppLanguage.HINDI, AppLanguage.ENGLISH.toggled())
        assertEquals(AppLanguage.ENGLISH, AppLanguage.HINDI.toggled())
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
    }

    @Test
    fun stringsForLanguage_providesDistinctLocalizedCopy() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)
        assertNotEquals(en.navShop, hi.navShop)
        assertNotEquals(en.navConsult, hi.navConsult)
        assertNotEquals(en.aiMedicalDisclaimer, hi.aiMedicalDisclaimer)
    }

    @Test
    fun consultationStatus_parsesKnownAndFallbackKeys() {
        assertEquals(ConsultationStatus.REQUESTED, ConsultationStatus.fromKey("requested"))
        assertEquals(ConsultationStatus.CONFIRMED, ConsultationStatus.fromKey("confirmed"))
        assertEquals(ConsultationStatus.COMPLETED, ConsultationStatus.fromKey("completed"))
        assertEquals(ConsultationStatus.CANCELLED, ConsultationStatus.fromKey("cancelled"))
        assertEquals(ConsultationStatus.REQUESTED, ConsultationStatus.fromKey("unknown"))
    }
}
