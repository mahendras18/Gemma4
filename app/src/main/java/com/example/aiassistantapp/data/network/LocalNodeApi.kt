package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.LocalNodeChatRequest
import com.example.aiassistantapp.data.models.LocalNodeChatResponse
import retrofit2.http.Body
import retrofit2.http.POST

interface LocalNodeApi {
    @POST("chat")
    suspend fun generateChatCompletion(
        @Body request: LocalNodeChatRequest
    ): LocalNodeChatResponse
}
