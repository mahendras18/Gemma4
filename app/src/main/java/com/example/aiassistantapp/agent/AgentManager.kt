package com.example.aiassistantapp.agent

import com.example.aiassistantapp.data.models.GroqChatMessage
import com.example.aiassistantapp.data.models.GroqCompoundRequest
import com.example.aiassistantapp.data.models.LocalNodeChatRequest
import com.example.aiassistantapp.data.models.NodeMessage
import com.example.aiassistantapp.data.network.RetrofitClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/**
 * Kotlin implementation of the Swift AgentManager.
 */
object AgentManager {

    // API Keys (Ideally these should be securely injected or placed in a BuildConfig, 
    // but they are kept here to match the internal logic structure currently used in app)
    private const val GROQ_COMPOUND_API_KEY = YOUR_API_KEY
    
    private val scope = CoroutineScope(Dispatchers.IO)

    data class Decision(val action: String, val tool: String, val inlineAnswer: String = "")

    fun run(
        question: String,
        historyPrompt: String,
        onToken: (String) -> Unit,
        onComplete: () -> Unit
    ) {
        val lower = question.lowercase()

        // ⚡ FAST PATH (instant for common real-time queries)
        if (lower.contains("weather") ||
            lower.contains("news") ||
            lower.contains("today")
        ) {
            askGroq(question) { result ->
                onToken(result)
                onComplete()
            }
            return
        }
        // 🧠 DECISION STEP
        val decisionPrompt = buildDecisionPrompt(question)

        askLocalFull(decisionPrompt) { decisionText ->
            val decision = parseDecision(decisionText)

            // TOOL PATH
            if (decision.action == "tool" && decision.tool == "groq") {
                askGroq(question) { result ->
                    onToken(result)
                    onComplete()
                }
            } else {
                // Reuse decision-pass answer when available to avoid a second local generation.
                if (decision.inlineAnswer.isNotBlank()) {
                    onToken(decision.inlineAnswer)
                    onComplete()
                } else {
                    // LOCAL STREAMING RESPONSE
                    askLocal(
                        historyPrompt,
                        onToken = { token ->
                            if (token != null) {
                                onToken(token)
                            }
                        },
                        onComplete = {
                            onComplete()
                        }
                    )
                }
            }
        }
    }

    private fun buildDecisionPrompt(question: String): String {
        return """
        Classify this question: Does it require real-time internet search (news, current weather, latest events)?
        Reply with exactly one word:
        GROQ (if it needs internet)
        LOCAL (if it can be answered from general knowledge)
        
        Question: $question
        Classification:
        """.trimIndent()
    }

    private fun parseDecision(text: String): Decision {
        val lower = text.lowercase()
        return if (lower.contains("groq")) {
            Decision("tool", "groq")
        } else {
            // Remove control tags if present and keep direct answer from same call.
            val cleaned = text
                .replace(Regex("(?im)^\\s*action\\s*:\\s*.*$"), "")
                .replace(Regex("(?im)^\\s*tool\\s*:\\s*.*$"), "")
                .trim()
            Decision("answer", "none", cleaned)
        }
    }

    // ── Helper Callers ───────────────────────────────────────────

    private fun askGroq(question: String, callback: (String) -> Unit) {
        scope.launch {
            try {
                val compoundRequest = GroqCompoundRequest(
                    messages = listOf(
                        GroqChatMessage(role = "user", content = question)
                    )
                )

                val response = RetrofitClient.groqApi.generateChatCompletion(
                    authHeader = "Bearer $GROQ_COMPOUND_API_KEY",
                    request = com.example.aiassistantapp.data.models.GroqChatRequest(
                        messages = compoundRequest.messages,
                        model = compoundRequest.model
                    )
                )
                val reply = response.choices.firstOrNull()?.message?.content ?: "No response"

                withContext(Dispatchers.Main) {
                    callback(reply)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val message = if (e is HttpException && e.code() == 413) {
                        "Your query is too large for web lookup. Please try a shorter request."
                    } else if (e is HttpException) {
                        val body = try {
                            e.response()?.errorBody()?.string()
                        } catch (_: Exception) {
                            null
                        }
                        "Sorry, I failed to fetch info: ${body?.take(220) ?: "HTTP ${e.code()}"}"
                    } else {
                        "Sorry, I failed to fetch info: ${e.message}"
                    }
                    callback(message)
                }
            }
        }
    }

    private fun askLocalFull(prompt: String, callback: (String) -> Unit) {
        scope.launch {
            try {
                val response = RetrofitClient.localNodeApi.generateChatCompletion(
                    LocalNodeChatRequest(messages = listOf(NodeMessage(role = "user", content = prompt)))
                )
                withContext(Dispatchers.Main) {
                    callback(response.reply)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    callback("ANSWER") // Fallback
                }
            }
        }
    }

    private fun askLocal(prompt: String, onToken: (String?) -> Unit, onComplete: () -> Unit) {
        scope.launch {
            try {
                val response = RetrofitClient.localNodeApi.generateChatCompletion(
                    LocalNodeChatRequest(messages = listOf(NodeMessage(role = "user", content = prompt)))
                )
                withContext(Dispatchers.Main) {
                    // Simulating throwing single token with full response 
                    // since local API currently doesn't natively stream in Retrofit interface
                    onToken(response.reply)
                    onComplete()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onToken("Error querying local Gemma: ${e.message}")
                    onComplete()
                }
            }
        }
    }
}
