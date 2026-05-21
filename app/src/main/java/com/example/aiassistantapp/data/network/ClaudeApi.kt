package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.ClaudeRequest
import com.example.aiassistantapp.data.models.ClaudeResponse
import retrofit2.http.*

interface ClaudeApi {
    @POST("v1/messages")
    suspend fun sendMessage(
        @Header("x-api-key") apiKey: String,
        @Header("anthropic-version") version: String = "2023-06-01",
        @Header("content-type") contentType: String = "application/json",
        @Body request: ClaudeRequest
    ): ClaudeResponse
}

