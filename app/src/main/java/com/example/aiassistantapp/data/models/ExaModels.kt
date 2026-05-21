package com.example.aiassistantapp.data.models

import com.google.gson.annotations.SerializedName

data class ExaSearchRequest(
    val query: String,
    val type: String = "auto",
    val numResults: Int = 3, // Fetching top 3 to keep context concise
    val contents: ExaContentsRequest? = ExaContentsRequest()
)

data class ExaContentsRequest(
    val text: ExaTextOptions? = null,
    val highlights: ExaHighlightsOptions? = ExaHighlightsOptions()
)

data class ExaTextOptions(
    val maxCharacters: Int = 1000,
    val includeHtmlTags: Boolean = false
)

data class ExaHighlightsOptions(
    val numSentences: Int = 5,
    val highlightsPerUrl: Int = 1,
    val query: String? = null
)

data class ExaSearchResponse(
    val results: List<ExaSearchResult>?
)

data class ExaSearchResult(
    val title: String?,
    val url: String?,
    val id: String?,
    val score: Double?,
    val publishedDate: String?,
    val author: String?,
    val text: String?,
    val highlights: List<String>?,
    val highlightScores: List<Double>?
)

// ── Exa /answer endpoint models ──────────────────────────────────────────────

/** Request for Exa's /answer endpoint — returns a grounded LLM answer from live web results. */
data class ExaAnswerRequest(
    val query: String,
    val text: Boolean = true           // include source text in citations
)

data class ExaAnswerResponse(
    val answer: String?,               // ready-to-display answer from Exa
    val citations: List<ExaAnswerCitation>?
)

data class ExaAnswerCitation(
    val title: String?,
    val url: String?,
    val publishedDate: String?,
    val author: String?,
    val text: String?
)
