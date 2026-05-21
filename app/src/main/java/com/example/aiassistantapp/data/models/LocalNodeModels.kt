package com.example.aiassistantapp.data.models

data class NodeMessage(
    val role: String,
    val content: String
)

data class LocalNodeChatRequest(
    val messages: List<NodeMessage>
)
data class LocalNodeChatResponse(
    val reply: String,
    val source: String
)
