package com.example

import com.example.data.model.Medicine
import com.example.data.model.Vendor
import com.example.data.search.MedicineSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicineSearchEngineTest {

    private val vendorNair = Vendor(
        id = "v_nair",
        name = "Vaidhya Madhavan Nair",
        specialty = "Rasayana & Panchakarma",
        region = "Thrissur, Kerala"
    )

    private val vendorDevbhoomi = Vendor(
        id = "v_dev",
        name = "Devbhoomi Herbals Co-op",
        specialty = "Mountain Botanicals",
        region = "Rishikesh, Uttarakhand"
    )

    private val ashwagandha = Medicine(
        id = "m_ashwa",
        vendorId = "v_dev",
        vendorName = "Devbhoomi Herbals Co-op",
        name = "Ashwagandha Rasayana",
        brandName = "Devbhoomi Pure",
        category = "rasayana",
        doshaSuitability = "vata",
        description = "Single-origin root blended with organic sugar-free jaggery for calm vitality and restorative sleep.",
        symptoms = "stress, anxiety, fatigue, sleeplessness",
        diseases = "insomnia, chronic stress, adrenal fatigue",
        usageInstructions = "Used for stress relief and deeper sleep quality.",
        ingredients = "Withania somnifera, Amla"
    )

    private val triphala = Medicine(
        id = "m_triphala",
        vendorId = "v_dev",
        vendorName = "Devbhoomi Herbals Co-op",
        name = "Organic Triphala Churna",
        brandName = "Devbhoomi Pure",
        category = "churna",
        doshaSuitability = "tridosha",
        description = "Equal-ratio sun-dried blend supporting gentle digestion.",
        symptoms = "constipation, bloating, acidity, gas",
        diseases = "chronic constipation, indigestion",
        usageInstructions = "Daily powder used for bowel cleansing and gut balance.",
        ingredients = "Amalaki, Bibhitaki, Haritaki"
    )

    private val kumkumadi = Medicine(
        id = "m_kumkumadi",
        vendorId = "v_nair",
        vendorName = "Vaidhya Madhavan Nair",
        name = "Kumkumadi Taila Elixir",
        brandName = "Nair Classical",
        category = "taila",
        doshaSuitability = "pitta",
        description = "Saffron and red sandalwood facial oil crafted in bronze vessels.",
        symptoms = "dull skin, dark spots, pigmentation",
        diseases = "hyperpigmentation, blemishes",
        usageInstructions = "Nightly facial oil used for glowing skin.",
        ingredients = "Crocus sativus, Manjistha"
    )

    private val catalog = listOf(ashwagandha, triphala, kumkumadi)
    private val vendors = listOf(vendorNair, vendorDevbhoomi)

    @Test
    fun searchByVaidhyaReturnsOnlyThatVaidhyaMedicines() {
        val results = MedicineSearchEngine.searchAndRank(catalog, vendors, "Madhavan")
        assertEquals(listOf("m_kumkumadi"), results.map { it.medicine.id })
        assertTrue(results.first().matchedFields.contains("Vaidhya"))
    }

    @Test
    fun searchByBrandMatchesExactBrandMedicines() {
        val results = MedicineSearchEngine.searchAndRank(catalog, vendors, "Nair Classical")
        assertEquals(listOf("m_kumkumadi"), results.map { it.medicine.id })
        assertTrue(results.first().matchedFields.contains("Brand"))
    }

    @Test
    fun searchBySymptomAndDiseaseExcludesUnrelatedMedicines() {
        val bloatResults = MedicineSearchEngine.searchAndRank(catalog, vendors, "bloating")
        assertEquals(listOf("m_triphala"), bloatResults.map { it.medicine.id })
        assertTrue(bloatResults.first().matchedFields.contains("Symptom"))

        val diseaseResults = MedicineSearchEngine.searchAndRank(catalog, vendors, "hyperpigmentation")
        assertEquals(listOf("m_kumkumadi"), diseaseResults.map { it.medicine.id })
        assertTrue(diseaseResults.first().matchedFields.contains("Disease"))
    }

    @Test
    fun searchByUsageAndDescriptionMatchesRelevantOnly() {
        val usageResults = MedicineSearchEngine.searchAndRank(catalog, vendors, "bowel cleansing")
        assertEquals(listOf("m_triphala"), usageResults.map { it.medicine.id })
        assertTrue(usageResults.first().matchedFields.contains("Use"))

        val descResults = MedicineSearchEngine.searchAndRank(catalog, vendors, "bronze vessels")
        assertEquals(listOf("m_kumkumadi"), descResults.map { it.medicine.id })
        assertTrue(descResults.first().matchedFields.contains("Description"))
    }

    @Test
    fun wordBoundaryPreventsFalseSubstringNoise() {
        // "gas" must match Triphala (symptom: "gas"), NOT Ashwagandha (description contains "sugar")
        val results = MedicineSearchEngine.searchAndRank(catalog, vendors, "gas")
        assertEquals(listOf("m_triphala"), results.map { it.medicine.id })
    }

    @Test
    fun multiWordQueryRequiresAllKeywordsToMatch() {
        val match = MedicineSearchEngine.searchAndRank(catalog, vendors, "stress for sleep")
        assertEquals(listOf("m_ashwa"), match.map { it.medicine.id })

        val noMatch = MedicineSearchEngine.searchAndRank(catalog, vendors, "stress glowing")
        assertTrue(noMatch.isEmpty())

        val absentKeyword = MedicineSearchEngine.searchAndRank(catalog, vendors, "arthritis")
        assertTrue(absentKeyword.isEmpty())
    }

    @Test
    fun blankQueryReturnsAllMedicinesWithoutMatchBadges() {
        val results = MedicineSearchEngine.searchAndRank(catalog, vendors, "   ")
        assertEquals(3, results.size)
        assertTrue(results.all { it.matchedFields.isEmpty() })
    }
}
