package com.example.core.ai

/**
 * Provider-agnostic message representation for multi-turn wellness conversations.
 */
data class AiChatMessage(
    val role: String, // "user" | "model"
    val text: String
)

/**
 * Neutral structured-generation request passed to any [AiTextProvider] implementation
 * (e.g., Firebase AI Logic, OpenAI, Anthropic, custom backend REST proxy, or test doubles).
 */
data class AiStructuredRequest(
    val systemInstruction: String,
    val prompt: String,
    val schema: AiJsonSchema,
    val maxOutputTokens: Int = 4096
)

/**
 * Neutral multi-turn streaming chat request passed to any [AiTextProvider] implementation.
 */
data class AiChatRequest(
    val systemInstruction: String,
    val history: List<AiChatMessage>,
    val userMessage: String
)

/**
 * Provider-independent JSON schema description so domain services never import vendor SDK schemas.
 * Adapters translate this tree into the target SDK's native schema format (e.g., Firebase `Schema`,
 * JSON Schema Draft-07 for OpenAI/Anthropic/REST APIs, etc.).
 */
sealed interface AiJsonSchema {
    data class Obj(
        val properties: Map<String, AiJsonSchema>,
        val optionalProperties: List<String> = emptyList()
    ) : AiJsonSchema

    data class Str(
        val description: String? = null,
        val nullable: Boolean = false
    ) : AiJsonSchema

    data class IntField(
        val description: String? = null,
        val nullable: Boolean = false
    ) : AiJsonSchema

    data class Bool(
        val description: String? = null,
        val nullable: Boolean = false
    ) : AiJsonSchema

    data class Arr(
        val items: AiJsonSchema,
        val description: String? = null,
        val nullable: Boolean = false
    ) : AiJsonSchema

    data class EnumStr(
        val values: List<String>,
        val description: String? = null
    ) : AiJsonSchema
}

enum class AiProviderErrorKind {
    TRANSIENT,
    AUTH_OR_CONFIG,
    NON_TRANSIENT,
    TIMEOUT,
    UNKNOWN
}

class AiProviderException(
    message: String,
    val kind: AiProviderErrorKind,
    cause: Throwable? = null
) : RuntimeException(message, cause)

/**
 * Pluggable AI transport interface.
 * Implement this for Firebase AI Logic, direct REST backends, OpenAI, Anthropic, local models, etc.
 */
interface AiTextProvider {
    val providerName: String

    /**
     * Executes a structured JSON generation call and returns raw JSON text.
     */
    suspend fun generateStructuredJson(request: AiStructuredRequest): String

    /**
     * Streams assistant reply chunks via [onPartialText] (accumulated text) and returns the full text.
     */
    suspend fun streamChatReply(
        request: AiChatRequest,
        onPartialText: (String) -> Unit
    ): String
}
