package com.example.core.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiTextProvider"
private const val DEFAULT_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:429|503|504)\b""")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:400|401|403)\b""")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Firebase AI Logic implementation of [AiTextProvider].
 * Swap this out with any other [AiTextProvider] (e.g., OpenAI, Anthropic, Vertex/Laravel proxy,
 * or an in-memory test fake) without touching Prakriti or chat domain logic.
 */
class FirebaseAiTextProvider(
    private val primaryModelName: String = DEFAULT_PRIMARY_MODEL,
    private val fallbackModelName: String = DEFAULT_FALLBACK_MODEL
) : AiTextProvider {

    override val providerName: String = "firebase-ai-logic"

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String,
        schema: Schema? = null,
        maxOutputTokens: Int? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstruction) },
        generationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            if (maxOutputTokens != null) {
                this.maxOutputTokens = maxOutputTokens
            }
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun AiJsonSchema.toFirebaseSchema(): Schema = when (this) {
        is AiJsonSchema.Obj -> Schema.obj(
            properties = properties.mapValues { (_, child) -> child.toFirebaseSchema() },
            optionalProperties = optionalProperties
        )
        is AiJsonSchema.Str -> Schema.string(description = description, nullable = nullable)
        is AiJsonSchema.IntField -> Schema.integer(description = description, nullable = nullable)
        is AiJsonSchema.Bool -> Schema.boolean(description = description, nullable = nullable)
        is AiJsonSchema.Arr -> Schema.array(
            items = items.toFirebaseSchema(),
            description = description,
            nullable = nullable
        )
        is AiJsonSchema.EnumStr -> Schema.enumeration(
            values = values,
            description = description
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private fun wrapProviderError(e: Exception): AiProviderException {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        val kind = when {
            e is TimeoutCancellationException || e is RequestTimeoutException -> AiProviderErrorKind.TIMEOUT
            "app check" in lower || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(lower) -> {
                AiProviderErrorKind.AUTH_OR_CONFIG
            }
            isTransientFailure(e) -> AiProviderErrorKind.TRANSIENT
            else -> AiProviderErrorKind.UNKNOWN
        }
        return AiProviderException(
            message = msg.ifBlank { "Firebase AI Logic request failed." },
            kind = kind,
            cause = e
        )
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryModelName timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw wrapProviderError(e)
            }
            Log.w(TAG, "Primary model $primaryModelName transient failure; falling back", e)
        }
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            throw wrapProviderError(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw wrapProviderError(e)
        }
    }

    override suspend fun generateStructuredJson(request: AiStructuredRequest): String {
        val firebaseSchema = request.schema.toFirebaseSchema()
        val primary = buildModel(
            modelName = primaryModelName,
            level = ThinkingLevel.LOW,
            systemInstruction = request.systemInstruction,
            schema = firebaseSchema,
            maxOutputTokens = request.maxOutputTokens
        )
        val fallback = buildModel(
            modelName = fallbackModelName,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = request.systemInstruction,
            schema = firebaseSchema,
            maxOutputTokens = request.maxOutputTokens
        )
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(request.prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
    }

    override suspend fun streamChatReply(
        request: AiChatRequest,
        onPartialText: (String) -> Unit
    ): String {
        val primary = buildModel(
            modelName = primaryModelName,
            level = ThinkingLevel.LOW,
            systemInstruction = request.systemInstruction
        )
        val fallback = buildModel(
            modelName = fallbackModelName,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = request.systemInstruction
        )
        val sdkHistory = request.history.map { msg ->
            content(role = msg.role) { text(msg.text) }
        }
        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(request.userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
