package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.ExaAnswerRequest
import com.example.aiassistantapp.data.models.ExaAnswerResponse
import com.example.aiassistantapp.data.models.ExaSearchRequest
import com.example.aiassistantapp.data.models.ExaSearchResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

interface ExaApi {

    /** Semantic search — returns raw page snippets/highlights */
    @Headers("Content-Type: application/json")
    @POST("search")
    suspend fun search(
        @Header("x-api-key") apiKey: String,
        @Body request: ExaSearchRequest
    ): ExaSearchResponse

    /** Answer endpoint — returns a grounded LLM answer from live web results (best for real-time queries) */
    @Headers("Content-Type: application/json")
    @POST("answer")
    suspend fun answer(
        @Header("x-api-key") apiKey: String,
        @Body request: ExaAnswerRequest
    ): ExaAnswerResponse
}
