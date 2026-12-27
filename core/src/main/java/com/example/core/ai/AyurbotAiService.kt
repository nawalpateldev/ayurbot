package com.example.core.ai

import com.example.core.i18n.AppLanguage

data class PrakritiQuizAnswer(
    val question: String,
    val selectedOption: String
)

data class PrakritiAnalysisResult(
    val vataScore: Int,
    val pittaScore: Int,
    val kaphaScore: Int,
    val primaryDosha: String, // "vata" | "pitta" | "kapha" | "tridosha"
    val headline: String,
    val summary: String,
    val dailyRoutine: List<String>,
    val dietTips: List<String>,
    val recommendedCategories: List<String>,
    val shouldBookVaidya: Boolean
)

/**
 * Provider-independent domain contract for Ayurbot's Prakriti analysis and wellness chat.
 * UI and ViewModels depend solely on this interface.
 */
interface AiWellnessService {
    suspend fun analyzePrakriti(
        answers: List<PrakritiQuizAnswer>,
        language: AppLanguage,
        catalogSummary: String
    ): PrakritiAnalysisResult

    suspend fun streamWellnessReply(
        history: List<AiChatMessage>,
        userMessage: String,
        language: AppLanguage,
        doshaContext: String,
        catalogSummary: String,
        onPartialText: (String) -> Unit
    ): String
}

/**
 * Provider-independent prompts, DMRA safety rules, and neutral JSON schema for Ayurbot AI features.
 * Zero Firebase or vendor SDK dependencies.
 */
object AyurbotAiPrompts {
    val ALLOWED_DOSHAS: Set<String> = setOf("vata", "pitta", "kapha", "tridosha")
    val ALLOWED_CATEGORIES: List<String> = listOf("churna", "rasayana", "taila", "kwatha", "vati", "asava")

    val SYSTEM_INSTRUCTION: String = """
        You are Ayurbot, a respectful, evidence-minded Ayurvedic wellness guide for urban India.
        STRICT SAFETY & DMRA COMPLIANCE RULES:
        - Never diagnose medical conditions or claim any herb cures, treats, reverses, or prevents diseases (especially diabetes, cancer, heart disease, blood pressure, asthma, blindness, obesity, or chronic illnesses).
        - Use gentle traditional-wellness framing ("traditionally supports", "helps maintain balance", "may complement").
        - Never advise stopping or replacing prescribed modern medication.
        - If the user mentions severe, sudden, or red-flag symptoms (chest pain, breathlessness, high fever, fainting, bleeding, pregnancy complications), immediately advise urgent medical care or consulting a licensed doctor/Vaidya.
        - When recommending products, reference ONLY items/categories present in the provided approved catalog context.
        - Keep answers concise, practical, warm, and well-structured. Match the requested output language (English or Hindi in Devanagari script).
    """.trimIndent()

    val PRAKRITI_SCHEMA: AiJsonSchema = AiJsonSchema.Obj(
        properties = mapOf(
            "vataScore" to AiJsonSchema.IntField(
                description = "Percentage score for Vata (0-100). All three scores should sum to 100."
            ),
            "pittaScore" to AiJsonSchema.IntField(
                description = "Percentage score for Pitta (0-100)."
            ),
            "kaphaScore" to AiJsonSchema.IntField(
                description = "Percentage score for Kapha (0-100)."
            ),
            "primaryDosha" to AiJsonSchema.EnumStr(
                values = listOf("vata", "pitta", "kapha", "tridosha"),
                description = "Dominant dosha key."
            ),
            "headline" to AiJsonSchema.Str(
                description = "Short editorial title summarizing the user's dosha constitution."
            ),
            "summary" to AiJsonSchema.Str(
                description = "Concise 2-3 sentence wellness summary without any disease-cure claims."
            ),
            "dailyRoutine" to AiJsonSchema.Arr(
                items = AiJsonSchema.Str(),
                description = "3 to 4 practical Dinacharya daily routine tips."
            ),
            "dietTips" to AiJsonSchema.Arr(
                items = AiJsonSchema.Str(),
                description = "3 to 4 practical food, spice, and hydration habits."
            ),
            "recommendedCategories" to AiJsonSchema.Arr(
                items = AiJsonSchema.EnumStr(
                    values = ALLOWED_CATEGORIES,
                    description = "Catalog formulation category key."
                ),
                description = "1 to 3 matching approved formulation categories."
            ),
            "shouldBookVaidya" to AiJsonSchema.Bool(
                description = "True if the answers suggest personalized Vaidya consultation would be valuable."
            )
        )
    )

    fun buildPrakritiPrompt(
        answers: List<PrakritiQuizAnswer>,
        language: AppLanguage,
        catalogSummary: String
    ): String {
        val langDirective = if (language == AppLanguage.HINDI) {
            "Respond with all natural-language text fields in natural Hindi (Devanagari script). Keep primaryDosha and recommendedCategories as exact English enum keys."
        } else {
            "Respond in clear, modern English suitable for urban Indian wellness shoppers."
        }
        return buildString {
            appendLine(langDirective)
            appendLine("Analyze these ${answers.size} Ayurvedic Prakriti quiz responses and generate a balanced wellness blueprint:")
            answers.forEachIndexed { idx, a ->
                appendLine("${idx + 1}. ${a.question} -> ${a.selectedOption}")
            }
            if (catalogSummary.isNotBlank()) {
                appendLine()
                appendLine("Approved marketplace catalog context (reference only if appropriate):")
                appendLine(catalogSummary)
            }
        }
    }

    fun buildChatPrompt(
        userMessage: String,
        language: AppLanguage,
        doshaContext: String,
        catalogSummary: String
    ): String {
        val langInstruction = if (language == AppLanguage.HINDI) {
            "Reply strictly in natural Hindi (Devanagari script)."
        } else {
            "Reply in clear English."
        }
        return buildString {
            appendLine("[Language: $langInstruction]")
            if (doshaContext.isNotBlank() && doshaContext != "unspecified") {
                appendLine("[User Dosha Profile: $doshaContext]")
            }
            if (catalogSummary.isNotBlank()) {
                appendLine("[Approved In-Stock Catalog Reference:\n$catalogSummary]")
            }
            append(userMessage.trim())
        }
    }
}

/**
 * Pure-Kotlin Prakriti JSON parser and score normalizer.
 * Works identically on Android, plain JVM unit tests, and non-Firebase AI backends.
 */
object PrakritiJsonParser {
    private val allowedCategorySet = AyurbotAiPrompts.ALLOWED_CATEGORIES.toSet()

    fun parse(rawJson: String): PrakritiAnalysisResult {
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty Prakriti assessment.")
        }
        val map = MinimalJsonReader(rawJson).parseRootObject()

        val rawVata = readInt(map["vataScore"], defaultValue = 33).coerceIn(0, 100)
        val rawPitta = readInt(map["pittaScore"], defaultValue = 33).coerceIn(0, 100)
        val rawKapha = readInt(map["kaphaScore"], defaultValue = 34).coerceIn(0, 100)
        val total = (rawVata + rawPitta + rawKapha).coerceAtLeast(1)
        val vataPct = ((rawVata * 100f) / total).toInt()
        val pittaPct = ((rawPitta * 100f) / total).toInt()
        val kaphaPct = (100 - vataPct - pittaPct).coerceIn(0, 100)

        val candidateDosha = (map["primaryDosha"] as? String)?.trim()?.lowercase().orEmpty()
        val normalizedDosha = if (candidateDosha in AyurbotAiPrompts.ALLOWED_DOSHAS) {
            candidateDosha
        } else {
            when {
                vataPct >= pittaPct && vataPct >= kaphaPct && vataPct > 40 -> "vata"
                pittaPct >= vataPct && pittaPct >= kaphaPct && pittaPct > 40 -> "pitta"
                kaphaPct >= vataPct && kaphaPct >= pittaPct && kaphaPct > 40 -> "kapha"
                else -> "tridosha"
            }
        }

        val categories = readStringList(map["recommendedCategories"])
            .map { it.lowercase() }
            .filter { it in allowedCategorySet }
            .distinct()

        return PrakritiAnalysisResult(
            vataScore = vataPct,
            pittaScore = pittaPct,
            kaphaScore = kaphaPct,
            primaryDosha = normalizedDosha,
            headline = (map["headline"] as? String)?.takeIf { it.isNotBlank() }
                ?: "Balanced Tridosha Constitution",
            summary = (map["summary"] as? String).orEmpty(),
            dailyRoutine = readStringList(map["dailyRoutine"]),
            dietTips = readStringList(map["dietTips"]),
            recommendedCategories = categories,
            shouldBookVaidya = (map["shouldBookVaidya"] as? Boolean) ?: true
        )
    }

    private fun readInt(value: Any?, defaultValue: Int): Int = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toDoubleOrNull()?.toInt() ?: defaultValue
        else -> defaultValue
    }

    private fun readStringList(value: Any?): List<String> =
        (value as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()
}

/**
 * Pure-Kotlin AI wellness orchestrator decoupled from any specific LLM vendor or Firebase SDK.
 * Supply any [AiTextProvider] (e.g., [FirebaseAiTextProvider], OpenAI, Anthropic, or custom API).
 */
class AyurbotAiService(
    private val provider: AiTextProvider
) : AiWellnessService {

    override suspend fun analyzePrakriti(
        answers: List<PrakritiQuizAnswer>,
        language: AppLanguage,
        catalogSummary: String
    ): PrakritiAnalysisResult {
        val request = AiStructuredRequest(
            systemInstruction = AyurbotAiPrompts.SYSTEM_INSTRUCTION,
            prompt = AyurbotAiPrompts.buildPrakritiPrompt(answers, language, catalogSummary),
            schema = AyurbotAiPrompts.PRAKRITI_SCHEMA,
            maxOutputTokens = 4096
        )
        val rawJson = provider.generateStructuredJson(request)
        return PrakritiJsonParser.parse(rawJson)
    }

    override suspend fun streamWellnessReply(
        history: List<AiChatMessage>,
        userMessage: String,
        language: AppLanguage,
        doshaContext: String,
        catalogSummary: String,
        onPartialText: (String) -> Unit
    ): String {
        val request = AiChatRequest(
            systemInstruction = AyurbotAiPrompts.SYSTEM_INSTRUCTION,
            history = history.takeLast(12),
            userMessage = AyurbotAiPrompts.buildChatPrompt(
                userMessage = userMessage,
                language = language,
                doshaContext = doshaContext,
                catalogSummary = catalogSummary
            )
        )
        return provider.streamChatReply(request, onPartialText)
    }
}

/**
 * Tiny pure-Kotlin JSON parser so core Prakriti parsing has zero Android (`org.json`) or external library coupling.
 */
private class MinimalJsonReader(private val input: String) {
    private var pos = 0

    fun parseRootObject(): Map<String, Any?> {
        skipWhitespace()
        val value = parseObject()
        skipWhitespace()
        return value
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON input")
        return when (input[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> expectLiteral("true", true)
            'f' -> expectLiteral("false", false)
            'n' -> expectLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected token '${input[pos]}' at index $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        expectChar('{')
        skipWhitespace()
        val result = linkedMapOf<String, Any?>()
        if (pos < input.length && input[pos] == '}') {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expectChar(':')
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when {
                pos < input.length && input[pos] == ',' -> pos++
                pos < input.length && input[pos] == '}' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' in JSON object at index $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expectChar('[')
        skipWhitespace()
        val result = mutableListOf<Any?>()
        if (pos < input.length && input[pos] == ']') {
            pos++
            return result
        }
        while (true) {
            result.add(parseValue())
            skipWhitespace()
            when {
                pos < input.length && input[pos] == ',' -> pos++
                pos < input.length && input[pos] == ']' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' in JSON array at index $pos")
            }
        }
    }

    private fun parseString(): String {
        expectChar('"')
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape sequence")
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                            val code = input.substring(pos, pos + 4).toInt(16)
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (input[pos] == '-') pos++
        while (pos < input.length && input[pos] in '0'..'9') pos++
        var isFloat = false
        if (pos < input.length && input[pos] == '.') {
            isFloat = true
            pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        val token = input.substring(start, pos)
        return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun expectLiteral(literal: String, value: Any?): Any? {
        if (!input.startsWith(literal, pos)) {
            throw IllegalArgumentException("Expected '$literal' at index $pos")
        }
        pos += literal.length
        return value
    }

    private fun expectChar(expected: Char) {
        if (pos >= input.length || input[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at index $pos")
        }
        pos++
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }
}
