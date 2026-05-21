package com.example.aiassistantapp.data.models

data class GroqTranscriptionResponse(
    val text: String,
    val language: String? = null,
    val duration: Double? = null
)

data class GroqChatRequest(
    val messages: List<GroqChatMessage>,
    val model: String
)

data class GroqChatMessage(
    val role: String,
    val content: String
)

data class GroqChatResponse(
    val choices: List<GroqChoice>
)

data class GroqChoice(
    val message: GroqChatMessage
)

// Router model types
data class GroqRouterRequest(
    val model: String = "openai/gpt-oss-120b",
    val messages: List<GroqChatMessage>,
    val temperature: Double = 1.0,
    val max_completion_tokens: Int = 256,
    val top_p: Double = 1.0
)

// Groq Compound model types
data class GroqCompoundRequest(
    val model: String = "groq/compound",
    val messages: List<GroqChatMessage>,
    val temperature: Double = 1.0,
    val max_completion_tokens: Int = 1024,
    val top_p: Double = 1.0,
    val compound_custom: CompoundCustom = CompoundCustom()
)

data class CompoundCustom(
    val tools: CompoundTools = CompoundTools()
)

data class CompoundTools(
    val enabled_tools: List<String> = listOf("web_search", "code_interpreter", "visit_website")
)