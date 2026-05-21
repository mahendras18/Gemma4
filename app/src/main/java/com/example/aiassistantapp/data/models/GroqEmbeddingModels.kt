package com.example.aiassistantapp.data.models

import com.google.gson.annotations.SerializedName

/**
 * OpenAI-compatible embeddings request (Groq: POST /openai/v1/embeddings).
 *
 * Important:
 * - Groq embedding models use IDs like [nomic-embed-text-v1_5], not OpenAI's text-embedding-* IDs.
 * - Use encoding_format = "float" so the API returns a JSON array of numbers (not base64).
 */
data class GroqEmbeddingRequest(
    val model: String,
    val input: String,
    @SerializedName("encoding_format")
    val encodingFormat: String = "float"
)

/**
 * Minimal parsing surface for Gson.
 *
 * Gson parses JSON numbers as [Double]; map them to [Float] explicitly when converting.
 */
data class GroqEmbeddingResponse(
    val model: String? = null,
    val data: List<GroqEmbeddingData> = emptyList()
)

data class GroqEmbeddingData(
    val index: Int = 0,
    /**
     * Prefer numeric array responses (`encoding_format=float`).
     * If the server returns base64 (misconfigured request), this may deserialize incorrectly —
     * validate length/norm after conversion.
     */
    val embedding: List<Double>? = null
)
