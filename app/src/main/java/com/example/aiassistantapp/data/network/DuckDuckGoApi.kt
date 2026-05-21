package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.DuckDuckGoSearchRequest
import com.example.aiassistantapp.data.models.LocalNodeChatResponse
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * DuckDuckGo full-scrape search endpoint (served by local Node.js server).
 * The server performs: DDGS text search → page scraping → Gemma synthesis.
 * Returns the final synthesized answer directly as { reply, source }.
 */
interface DuckDuckGoApi {

    @POST("search/duckduckgo")
    suspend fun search(
        @Body request: DuckDuckGoSearchRequest
    ): LocalNodeChatResponse
}