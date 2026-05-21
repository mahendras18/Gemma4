package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.GroqTranscriptionResponse
import com.example.aiassistantapp.data.models.GroqEmbeddingRequest
import com.example.aiassistantapp.data.models.GroqEmbeddingResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface GroqApi {
    @Multipart
    @POST("openai/v1/audio/transcriptions")
    suspend fun transcribeAudio(
        @Header("Authorization") authHeader: String,
        @Part file: MultipartBody.Part,
        @Part("model") model: RequestBody,
        @Part("temperature") temperature: RequestBody,
        @Part("response_format") responseFormat: RequestBody
    ): GroqTranscriptionResponse

    @POST("openai/v1/chat/completions")
    suspend fun generateChatCompletion(
        @Header("Authorization") authHeader: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: com.example.aiassistantapp.data.models.GroqChatRequest
    ): com.example.aiassistantapp.data.models.GroqChatResponse

    @POST("openai/v1/chat/completions")
    suspend fun generateCompoundChatCompletion(
        @Header("Authorization") authHeader: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: com.example.aiassistantapp.data.models.GroqCompoundRequest
    ): com.example.aiassistantapp.data.models.GroqChatResponse

    @POST("openai/v1/embeddings")
    suspend fun createEmbedding(
        @Header("Authorization") authHeader: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: GroqEmbeddingRequest
    ): GroqEmbeddingResponse
}
