package com.example.aiassistantapp.data.models

data class ClaudeRequest(
    val model: String = "claude-opus-4-6",
    val max_tokens: Int = 512,
    val messages: List<ClaudeMessage>
)

data class ClaudeMessage(
    val role: String,
    val content: String
)

data class ClaudeResponse(
    val content: List<ClaudeContentBlock>
)

data class ClaudeContentBlock(
    val type: String,
    val text: String? = null
)


