package com.example.aiassistantapp.data.models

data class ChatMessage(
    val content: String,
    val isUser: Boolean,
    val modelName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

// Backend API models
data class BoatRequest(val text: String, val language: String = "English")
data class BoatResponse(val reply: String)

