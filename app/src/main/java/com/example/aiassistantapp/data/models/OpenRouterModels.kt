package com.example.aiassistantapp.data.models

data class OpenRouterRequest(
    val model: String = "deepseek/deepseek-v3.2",
    val messages: List<OpenRouterMessage>
)

data class OpenRouterMessage(
    val role: String,
    val content: String
)

data class OpenRouterResponse(
    val choices: List<OpenRouterChoice>
)

data class OpenRouterChoice(
    val message: OpenRouterMessage
)
