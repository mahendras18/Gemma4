package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.OpenRouterRequest
import com.example.aiassistantapp.data.models.OpenRouterResponse
import retrofit2.http.*

interface OpenRouterApi {
    @POST("v1/chat/completions")
    suspend fun sendMessage(
        @Header("Authorization") authHeader: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: OpenRouterRequest
    ): OpenRouterResponse
}
