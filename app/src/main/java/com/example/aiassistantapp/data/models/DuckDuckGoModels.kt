package com.example.aiassistantapp.data.models

/**
 * Request body for the server-side DuckDuckGo search endpoint.
 * The server performs full text search + page scraping + Gemma synthesis.
 */
data class DuckDuckGoSearchRequest(
    /** The search query to perform */
    val query: String
)
