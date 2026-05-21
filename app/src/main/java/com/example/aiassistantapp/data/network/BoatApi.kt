package com.example.aiassistantapp.data.network

import com.example.aiassistantapp.data.models.BoatRequest
import com.example.aiassistantapp.data.models.BoatResponse
import retrofit2.http.*

interface BoatApi {
    @POST("chat")
    suspend fun sendMessage(
        @Body request: BoatRequest
    ): BoatResponse
}

