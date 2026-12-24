package com.example.data.search

import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.Vendor

data class SearchMatchResult(
    val medicine: Medicine,
    val score: Int,
    val matchedFields: List<String>
)

object MedicineSearchEngine {

    val QUICK_SEARCH_SUGGESTIONS: List<String> = listOf(
        "Digestion",
        "Stress",
        "Sleep",
        "Memory",
        "Immunity",
        "Skin",
        "Joint Pain",
        "Cough"
    )

    private val STOP_WORDS = setOf(
        "for", "of", "and", "the", "in", "to", "with", "by", "on", "from", "a", "an", "or"
    )

    private val TOKEN_SPLIT_REGEX = Regex("[^a-z0-9]+")

    fun tokenize(raw: String): List<String> {
        val parts = raw.trim()
            .lowercase()
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.isNotBlank() }
            .distinct()
        if (parts.isEmpty()) return emptyList()
        val meaningful = parts.filter { it !in STOP_WORDS }
        return meaningful.ifEmpty { parts }
    }

    private fun extractWords(text: String): List<String> =
        if (text.isBlank()) emptyList()
        else text.lowercase().split(TOKEN_SPLIT_REGEX).filter { it.isNotBlank() }

    private fun tokenMatchesWords(token: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        return if (token.length <= 2) {
            words.any { it == token }
        } else {
            words.any { it == token || it.startsWith(token) }
        }
    }

    private fun phraseMatches(normalizedPhrase: String, rawText: String): Boolean {
        if (normalizedPhrase.length < 3 || rawText.isBlank()) return false
        val hay = rawText.lowercase().replace(TOKEN_SPLIT_REGEX, " ").trim()
        return Regex("(^|\\s)${Regex.escape(normalizedPhrase)}(\\s|$)").containsMatchIn(hay)
    }

    /**
     * Evaluates a single medicine against a search query strictly across:
     * medicine name, brand name, Vaidhya/vendor name & specialty, symptoms,
     * diseases/conditions, description, usage instructions/dosage, ingredients,
     * category, and dosha suitability.
     *
     * Every meaningful keyword in the query must match at least one field;
     * irrelevant medicines return null.
     */
    fun match(
        medicine: Medicine,
        vendor: Vendor?,
        query: String
    ): SearchMatchResult? {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) {
            return SearchMatchResult(medicine = medicine, score = 0, matchedFields = emptyList())
        }

        val normalizedPhrase = tokens.joinToString(" ")

        data class IndexedField(
            val label: String,
            val raw: String,
            val words: List<String>,
            val tokenWeight: Int,
            val phraseBonus: Int
        )

        val effectiveVendorName = listOf(medicine.vendorName, vendor?.name.orEmpty())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

        val usageCombined = listOf(medicine.usageInstructions, medicine.dosage)
            .filter { it.isNotBlank() }
            .joinToString(" ")

        val categoryLabel = MedicineCategory.fromKey(medicine.category).label
        val doshaLabel = DoshaType.fromKey(medicine.doshaSuitability).label
        val vendorMeta = listOf(vendor?.specialty.orEmpty(), vendor?.region.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" ")

        val fields = listOf(
            IndexedField("Name", medicine.name, extractWords(medicine.name), 40, 25),
            IndexedField("Brand", medicine.brandName, extractWords(medicine.brandName), 36, 20),
            IndexedField("Vaidhya", effectiveVendorName, extractWords(effectiveVendorName), 32, 20),
            IndexedField("Symptom", medicine.symptoms, extractWords(medicine.symptoms), 30, 18),
            IndexedField("Disease", medicine.diseases, extractWords(medicine.diseases), 30, 18),
            IndexedField("Description", medicine.description, extractWords(medicine.description), 20, 12),
            IndexedField("Use", usageCombined, extractWords(usageCombined), 20, 12),
            IndexedField("Ingredient", medicine.ingredients, extractWords(medicine.ingredients), 16, 8),
            IndexedField("Vaidhya", vendorMeta, extractWords(vendorMeta), 12, 8),
            IndexedField("Category", "$categoryLabel ${medicine.category}", extractWords("$categoryLabel ${medicine.category}"), 10, 6),
            IndexedField("Dosha", "$doshaLabel ${medicine.doshaSuitability}", extractWords("$doshaLabel ${medicine.doshaSuitability}"), 10, 6)
        )

        var totalScore = 0
        val matchedLabels = LinkedHashSet<String>()

        // Strict AND requirement: every meaningful keyword must match at least one field.
        for (token in tokens) {
            var tokenMatched = false
            for (field in fields) {
                if (tokenMatchesWords(token, field.words)) {
                    tokenMatched = true
                    totalScore += field.tokenWeight
                    // Bonus for exact whole-word match over prefix match
                    if (field.words.any { it == token }) {
                        totalScore += 6
                    }
                    matchedLabels.add(field.label)
                }
            }
            if (!tokenMatched) {
                return null
            }
        }

        // Phrase bonus rewards medicines mentioning the full multi-word query together.
        if (tokens.size >= 2) {
            for (field in fields) {
                if (phraseMatches(normalizedPhrase, field.raw)) {
                    totalScore += field.phraseBonus
                }
            }
        }

        return SearchMatchResult(
            medicine = medicine,
            score = totalScore,
            matchedFields = matchedLabels.toList()
        )
    }

    /**
     * Filters strictly to relevant matching medicines and orders highest relevance first.
     * When query is blank, returns all medicines with empty match badges in original order.
     */
    fun searchAndRank(
        medicines: List<Medicine>,
        vendors: List<Vendor>,
        query: String
    ): List<SearchMatchResult> {
        if (query.isBlank()) {
            return medicines.map { SearchMatchResult(it, score = 0, matchedFields = emptyList()) }
        }
        val vendorById = vendors.associateBy { it.id }
        return medicines
            .mapNotNull { med -> match(med, vendorById[med.vendorId], query) }
            .sortedWith(
                compareByDescending<SearchMatchResult> { it.score }
                    .thenBy { it.medicine.name.lowercase() }
            )
    }
}
