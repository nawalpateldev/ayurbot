package com.example

import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiChatRequest
import com.example.core.ai.AiStructuredRequest
import com.example.core.ai.AiTextProvider
import com.example.core.ai.AyurbotAiService
import com.example.core.ai.PrakritiJsonParser
import com.example.core.ai.PrakritiQuizAnswer
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeCustomAiProvider(
    private val structuredResponse: String = "",
    private val streamedChunks: List<String> = emptyList()
) : AiTextProvider {
    override val providerName: String = "custom-non-firebase"
    var lastStructuredRequest: AiStructuredRequest? = null
    var lastChatRequest: AiChatRequest? = null

    override suspend fun generateStructuredJson(request: AiStructuredRequest): String {
        lastStructuredRequest = request
        return structuredResponse
    }

    override suspend fun streamChatReply(
        request: AiChatRequest,
        onPartialText: (String) -> Unit
    ): String {
        lastChatRequest = request
        val acc = StringBuilder()
        streamedChunks.forEach { chunk ->
            acc.append(chunk)
            onPartialText(acc.toString())
        }
        return acc.toString()
    }
}

class AyurbotAiServiceTest {

    @Test
    fun analyzePrakriti_worksWithNonFirebaseProviderAndNormalizesScores() = runTest {
        val provider = FakeCustomAiProvider(
            structuredResponse = """
                {
                  "vataScore": 50,
                  "pittaScore": 30,
                  "kaphaScore": 40,
                  "primaryDosha": "VATA",
                  "headline": "Grounded Vata Balance",
                  "summary": "Supports calm routines and warm nourishment.",
                  "dailyRoutine": ["Wake before sunrise", "Warm oil massage"],
                  "dietTips": ["Favor warm soups"],
                  "recommendedCategories": ["churna", "unknown_cat", "rasayana"],
                  "shouldBookVaidya": true
                }
            """.trimIndent()
        )
        val service = AyurbotAiService(provider)

        val result = service.analyzePrakriti(
            answers = listOf(PrakritiQuizAnswer("Body frame?", "Lean")),
            language = AppLanguage.ENGLISH,
            catalogSummary = "- Ashwagandha Churna (churna, vata)"
        )

        assertEquals(100, result.vataScore + result.pittaScore + result.kaphaScore)
        assertEquals("vata", result.primaryDosha)
        assertEquals("Grounded Vata Balance", result.headline)
        assertEquals(listOf("churna", "rasayana"), result.recommendedCategories)
        assertTrue(result.shouldBookVaidya)
        assertTrue(provider.lastStructuredRequest?.systemInstruction?.contains("DMRA") == true)
        assertTrue(provider.lastStructuredRequest?.prompt?.contains("Ashwagandha Churna") == true)
    }

    @Test
    fun streamWellnessReply_sendsHindiDirectiveAndTruncatesHistoryToLast12() = runTest {
        val provider = FakeCustomAiProvider(streamedChunks = listOf("नमस्ते ", "कैसे मदद करूँ?"))
        val service = AyurbotAiService(provider)
        val longHistory = (1..16).map { i ->
            AiChatMessage(role = if (i % 2 == 1) "user" else "model", text = "msg-$i")
        }
        val partials = mutableListOf<String>()

        val full = service.streamWellnessReply(
            history = longHistory,
            userMessage = "पाचन के लिए सलाह",
            language = AppLanguage.HINDI,
            doshaContext = "pitta",
            catalogSummary = "- Triphala Churna (churna, tridosha)",
            onPartialText = { partials.add(it) }
        )

        assertEquals("नमस्ते कैसे मदद करूँ?", full)
        assertEquals(listOf("नमस्ते ", "नमस्ते कैसे मदद करूँ?"), partials)
        assertEquals(12, provider.lastChatRequest?.history?.size)
        assertEquals("msg-5", provider.lastChatRequest?.history?.first()?.text)
        assertTrue(provider.lastChatRequest?.userMessage?.contains("Devanagari") == true)
        assertTrue(provider.lastChatRequest?.userMessage?.contains("pitta") == true)
    }

    @Test
    fun parser_fallsBackToComputedDoshaAndSafeDefaultsOnInvalidEnum() {
        val result = PrakritiJsonParser.parse(
            """{"vataScore":10,"pittaScore":70,"kaphaScore":20,"primaryDosha":"invalid","shouldBookVaidya":false}"""
        )
        assertEquals("pitta", result.primaryDosha)
        assertEquals("Balanced Tridosha Constitution", result.headline)
        assertFalse(result.shouldBookVaidya)
    }

    @Test(expected = IllegalStateException::class)
    fun parser_rejectsBlankResponse() {
        PrakritiJsonParser.parse("   ")
    }
}
