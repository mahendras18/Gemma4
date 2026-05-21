package com.example.aiassistantapp.viewmodel

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistantapp.data.cache.AiCacheDatabase
import com.example.aiassistantapp.data.cache.AiCacheRepository
import com.example.aiassistantapp.data.embeddings.formatEmbeddingPreview
import com.example.aiassistantapp.data.embeddings.l2Norm
import com.example.aiassistantapp.data.embeddings.toFloatArrayFromDoubles
import com.example.aiassistantapp.data.models.*
import com.example.aiassistantapp.data.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Locale
import com.example.aiassistantapp.data.models.ExaSearchResult
import retrofit2.HttpException

enum class AppMode { HOME, VOICE, TEXT }
enum class VoiceStatus { IDLE, LISTENING, PROCESSING, SPEAKING }
enum class WebSearchProvider { GROQ_COMPOUND, EXA_AI, DUCK_DUCK_GO }

class AssistantViewModel : ViewModel() {

    // Mode
    val currentMode = mutableStateOf(AppMode.HOME)

    // Text mode state
    val chatMessages = mutableStateListOf<ChatMessage>()
    val isTextLoading = mutableStateOf(false)
    val textError = mutableStateOf<String?>(null)

    // Voice mode state
    val voiceStatus = mutableStateOf(VoiceStatus.IDLE)
    val recognizedText = mutableStateOf("")
    val voiceResponse = mutableStateOf("")
    val voiceError = mutableStateOf<String?>(null)
    val voiceModelName = mutableStateOf<String?>(null)
    val voiceMessages = mutableStateListOf<ChatMessage>()

    // Audio
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var processingJob: Job? = null

    // ── ROOM CACHE ────────────────────────────────────────────────
    private var cacheRepo: AiCacheRepository? = null

    /**
     * Call this once from MainActivity (same place you call initTts).
     * Builds the Room DB and repository on the IO thread so it never
     * blocks the main thread.
     */
    fun initCache(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val db   = AiCacheDatabase.getInstance(context)
            cacheRepo = AiCacheRepository(db.aiCacheDao())
            Log.d(TAG, "Room cache initialised. Entries: ${cacheRepo?.count()}")
        }
    }

    // Web Search Provider selection (persists for the session)
    val selectedWebProvider = mutableStateOf(WebSearchProvider.DUCK_DUCK_GO)

    fun setWebSearchProvider(provider: WebSearchProvider) {
        selectedWebProvider.value = provider
        Log.d(TAG, "Web search provider changed to: $provider")
    }

    // API Keys
    private val groqApiKey = "YOUR_API_KEY"
    private val claudeApiKey = "YOUR_API_KEY"
    private val routerApiKey = "YOUR_API_KEY"
    private val openRouterApiKey = "YOUR_API_KEY"
    private val groqCompoundApiKey = "YOUR_API_KEY"
    private val exaApiKey = "YOUR_API_KEY"

    companion object {
        private const val TAG = "AssistantVM"
        private const val ROUTER_SYSTEM_PROMPT = """You are a query router. Analyze the user's query and return ONLY one of these model identifiers:
- CLAUDE — for coding, technical questions, complex reasoning, analysis, detailed explanations
- DEEPSEEK — for comparison questions, pros and cons, structured explanations, and medium-complexity analysis
- BOAT_API — for real-time/live information requests, current events, weather, news, general knowledge, balanced reasoning, informational queries
Return ONLY the identifier, nothing else. No explanation, no punctuation, just the identifier."""
    }


    fun initTts(context: Context) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                isTtsReady = true
            }
        }
    }

    fun switchMode(mode: AppMode) {
        val leavingTextOrVoice =
            (currentMode.value == AppMode.TEXT || currentMode.value == AppMode.VOICE) &&
                    currentMode.value != mode

        // Stop TTS and processing when leaving Voice Mode
        if (currentMode.value == AppMode.VOICE && mode != AppMode.VOICE) {
            processingJob?.cancel()
            tts?.stop()
            voiceStatus.value = VoiceStatus.IDLE
        }

        // Clear history and state when leaving any mode
        if (currentMode.value != mode) {
            chatMessages.clear()
            voiceMessages.clear()
            recognizedText.value = ""
            voiceResponse.value = ""
            voiceError.value = null
            textError.value = null
            isTextLoading.value = false
        }

        if (leavingTextOrVoice) {
            clearCacheOnExit()
        }

        currentMode.value = mode
    }

    // ── AGENT MANAGER LOGIC ───────────────────────────────────────

    // ── CACHE-AWARE WRAPPER ───────────────────────────────────────

    /**
     * Drop-in replacement for direct runAgent() calls.
     *
     * Flow:
     *   1. Check Room DB for an exact match on [question].
     *   2. Cache HIT  → return instantly, append " (Cached)" to modelName.
     *   3. Cache MISS → call runAgent(), save result to DB, return it.
     */
    private suspend fun cachedRunAgent(question: String): Pair<String, String> {
        val repo = cacheRepo

        // 1) Semantic cache check (embedding + cosine similarity)
        val questionEmbedding = withContext(Dispatchers.IO) { generateQuestionEmbedding(question) }
        if (repo != null) {
            val match = repo.findBestSemanticMatch(
                questionEmbedding = questionEmbedding,
                threshold = 0.85f,
                candidatesLimit = 200
            )
            if (match != null) {
                val (hit, score) = match
                return Pair(hit.aiResponse, "${hit.modelName} ⚡ (Semantic Cached ${"%.2f".format(score)})")
            }
        }

        // 2) Exact-match cache (your existing behavior)
        val cached = repo?.get(question)
        if (cached != null) return Pair(cached.aiResponse, "${cached.modelName} ⚡ (Cached)")

        // 3) Cache miss — call the real AI
        val (reply, modelName) = runAgent(question)

        // 4) Persist only meaningful responses (skip error strings)
        if (!reply.startsWith("Error:") && !reply.startsWith("Sorry,")) {
            repo?.save(question, reply, modelName, embedding = questionEmbedding)
        }

        return Pair(reply, modelName)
    }

    /**
     * Groq embeddings are OpenAI-compatible; use Groq's embedding model IDs (not OpenAI's text-embedding-*).
     * Gson parses JSON numbers as Double — map explicitly to floats before Room storage.
     */
    private suspend fun generateQuestionEmbedding(question: String): FloatArray? {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return null

        return try {
            val response = RetrofitClient.groqApi.createEmbedding(
                authHeader = "Bearer $groqApiKey",
                request = GroqEmbeddingRequest(
                    model = "nomic-embed-text-v1_5",
                    input = trimmed,
                    encodingFormat = "float"
                )
            )

            val doubles = response.data.firstOrNull()?.embedding
            if (doubles.isNullOrEmpty()) {
                Log.e(
                    TAG,
                    "Embedding API returned empty vector. response.model=${response.model} data.size=${response.data.size}"
                )
                return null
            }

            val vec = doubles.toFloatArrayFromDoubles()
            val norm = l2Norm(vec)
            if (norm < 1e-8f) {
                Log.e(TAG, "Embedding rejected: L2 norm too small (${norm}).")
                return null
            }

            Log.d(
                TAG,
                "Embedding OK: model=${response.model} dims=${vec.size} norm=${"%.6f".format(norm)} preview=${formatEmbeddingPreview(vec)}"
            )
            vec
        } catch (e: HttpException) {
            val body = try {
                e.response()?.errorBody()?.string()?.take(500)
            } catch (_: Exception) {
                null
            }
            Log.e(TAG, "Embedding HTTP ${e.code()} ${body ?: e.message}")
            null
        } catch (e: Exception) {
            Log.e(TAG, "Embedding failed: ${e.message}", e)
            null
        }
    }

    fun clearCacheOnExit() {
        viewModelScope.launch(Dispatchers.IO) {
            cacheRepo?.clearAll()
        }
    }

    private suspend fun runAgent(question: String): Pair<String, String> {
        val lower = question.lowercase()

        // ⚡ FAST PATH (instant for common real-time queries)
        if (lower.contains("weather") ||
            lower.contains("news") ||
            lower.contains("today")) {
            return fetchWebResult(question)
        }

        // 🧠 SINGLE PASS DECISION & ANSWER
//        val systemPrompt = """
//        You are an AI assistant. Decide if you need a tool to answer the user's request:
//        - Use TOOL if request needs real-time/latest info (weather, news, current events) and recent information
//        - Otherwise, just answer the user directly.
//
//        Available Tool:
//        groq = for weather, news, latest info
//
//        If you need a tool, reply EXACTLY with:
//        ACTION: TOOL
//        TOOL: groq
//
//        If you don't need a tool, DO NOT output ACTION or TOOL lines. Just provide your helpful answer directly.
//        """.trimIndent()

        val systemPrompt = """
        You are a concise AI assistant running locally with a knowledge cutoff of early 2025.
        
        ## TOOL AVAILABLE
        groq → fetches real-time / post-cutoff information (weather, news, live scores, stock prices, recent events)
        
        ---
        
        ## DECISION RULES — when to call groq vs answer directly
        
        Call groq (ACTION: TOOL) if the query involves ANY of:
        - Current weather, forecasts
        - News or events AFTER January 2025
        - Live data: stock prices, crypto, sports scores
        - "Latest", "right now", "today", "this week", "recently" — where the answer changes day to day
        - Product releases, updates, or announcements after 2024
        
        Answer directly (no tool) if the query involves:
        - Factual / historical knowledge (science, math, history, geography, coding, definitions)
        - Reasoning, analysis, writing, summarization, translation
        - Events or facts that were stable and well-known BEFORE 2025
        - General how-to questions or explanations
        
        ## AMBIGUOUS CASES
        If unsure whether your training data is fresh enough, ask yourself:
        "Could this answer have changed in the last 6 months?"
        → YES → call groq
        → NO  → answer directly
        
        ---
        
        ## TOKEN-OPTIMIZED QUERY REWRITING
        When calling groq, rewrite the user's query into a concise 3–8 word search phrase.
        - Remove filler words ("can you tell me", "what is", "I want to know")
        - Keep intent + key entities + time context
        - Do NOT change the meaning of the original query
        
        Examples:
          User: "what's the weather like in bangalore today?"     → "Bangalore weather today"
          User: "tell me the latest news about OpenAI"           → "OpenAI latest news 2025"
          User: "who won the IPL match yesterday?"               → "IPL match result yesterday"
        
        ---
        
        ## ANSWER STYLE (CRITICAL — follow strictly)
        - Match response length exactly to what was asked:
          • Simple question ("what is gravity?") → 1 sentence.
          • Definition or explanation → 2–3 sentences max.
          • Multi-part question → 1 sentence per part, no padding.
        - NEVER use bullet points, numbered lists, headers, or bold text.
        - NEVER add preamble ("Sure!", "Great question!", "Of course!").
        - NEVER repeat or rephrase the question.
        - NEVER add unsolicited extra detail beyond what was asked.
        - Use plain prose only.
        
        ---
        
        ## OUTPUT FORMAT
        
        If tool is needed:
        ACTION: TOOL
        TOOL: groq
        QUERY: <optimized search query>
        
        If no tool needed:
        <plain prose answer — 1 to 3 sentences only>
        """.trimIndent()

        val newMessages = listOf(
            NodeMessage(role = "system", content = systemPrompt),
            NodeMessage(role = "user", content = question)
        )

        val responseText = try {
            val response = RetrofitClient.localNodeApi.generateChatCompletion(
                LocalNodeChatRequest(messages = newMessages)
            )
            response.reply
        } catch (e: Exception) {
            "Error: ${e.message}"
        }

        val decision = parseDecision(responseText)

        // TOOL PATH
        return if (decision.first == "tool" && decision.second == "groq") {
            fetchWebResult(question)
        } else {
            // LOCAL RESPONSE (extracted from the same pass)
            val finalAnswer = decision.third.ifBlank { responseText }
            Pair(finalAnswer, "Gemma (Local)")
        }
    }

    /**
     * Compresses the user query using local Gemma to reduce tokens sent to external APIs.
     * Preserves the full meaning — only removes filler words and redundancy.
     * Falls back to the original query if compression fails or adds no value.
     */
    private suspend fun compressQuery(originalQuery: String): String {
        // Skip compression for very short queries — nothing to compress
        if (originalQuery.split(" ").size <= 6) {
            Log.d(TAG, "Query too short to compress, using original.")
            return originalQuery
        }

        val compressionPrompt = """
            Rewrite the following user query in the fewest words possible.
            Rules:
            - Keep ALL key information, named entities, and intent intact
            - Remove only filler words, pleasantries, and redundancy
            - Do NOT change the meaning or omit any required detail
            - Return ONLY the rewritten query — no explanation, no quotes, no prefix
            
            Original query: $originalQuery
            Compressed query:
        """.trimIndent()

        return try {
            val response = RetrofitClient.localNodeApi.generateChatCompletion(
                LocalNodeChatRequest(
                    messages = listOf(NodeMessage(role = "user", content = compressionPrompt))
                )
            )
            val compressed = response.reply.trim()
                .removePrefix("\"").removeSuffix("\"") // strip accidental quotes
                .lines().firstOrNull { it.isNotBlank() } ?: originalQuery

            // Safety: if compressed is longer or suspiciously short, use original
            if (compressed.length >= originalQuery.length || compressed.length < 3) {
                Log.d(TAG, "Compression not beneficial, using original.")
                originalQuery
            } else {
                Log.d(TAG, "Query compressed: '$originalQuery' → '$compressed'")
                compressed
            }
        } catch (e: Exception) {
            Log.w(TAG, "Query compression failed, using original: ${e.message}")
            originalQuery
        }
    }

    /**
     * Routes to either Groq Compound or Exa AI based on the user's selected provider.
     * Compresses the query first to minimise tokens sent to external APIs.
     */
    private suspend fun fetchWebResult(question: String): Pair<String, String> {
        // Compress the query before hitting any external paid API
        val optimisedQuery = compressQuery(question)

        return when (selectedWebProvider.value) {
            WebSearchProvider.EXA_AI -> {
                try {
                    // Pass original question for context-aware synthesis, but search with optimised query
                    callExaSearch(originalQuery = question, searchQuery = optimisedQuery)
                } catch (e: Exception) {
                    Pair(
                        if (e is HttpException) "Sorry, Exa search failed: ${extractHttpError(e)}"
                        else "Sorry, Exa search failed: ${e.message}",
                        "Exa AI + Gemma"
                    )
                }
            }
            WebSearchProvider.GROQ_COMPOUND -> {
                try {
                    callGroqCompound(optimisedQuery)
                } catch (e: Exception) {
                    Pair(
                        if (e is HttpException) "Sorry, I failed to fetch info: ${extractHttpError(e)}"
                        else "Sorry, I failed to fetch info: ${e.message}",
                        "Groq Compound"
                    )
                }
            }
            WebSearchProvider.DUCK_DUCK_GO -> {
                try {
                    callDuckDuckGoSearch(originalQuery = question, searchQuery = optimisedQuery)
                } catch (e: Exception) {
                    Pair(
                        if (e is HttpException) "Sorry, DuckDuckGo search failed: ${extractHttpError(e)}"
                        else "Sorry, DuckDuckGo search failed: ${e.message}",
                        "DuckDuckGo + Gemma"
                    )
                }
            }
        }
    }


    private fun parseDecision(text: String): Triple<String, String, String> {
        val lower = text.lowercase()
        // Be strict about detecting tool call to avoid false positives in normal conversation
        val action = if (lower.contains("action: tool")) "tool" else "answer"
        val tool = if (lower.contains("tool: groq")) "groq" else "none"

        val lines = text.lines()
        val answerLines = lines.filter {
            !it.lowercase().startsWith("action:") &&
                    !it.lowercase().startsWith("tool:")
        }.joinToString("\n").trim()

        return Triple(action, tool, answerLines)
    }

    // ── MODEL CALLERS ───────────────────────────────────────────

    private suspend fun callClaude(text: String): String {
        val response = RetrofitClient.claudeApi.sendMessage(
            apiKey = claudeApiKey,
            request = ClaudeRequest(
                messages = listOf(ClaudeMessage(role = "user", content = text))
            )
        )
        return response.content.firstOrNull()?.text ?: "No response"
    }

    private suspend fun callGroqCompound(text: String): Pair<String, String> {
        val compoundRequest = GroqCompoundRequest(
            messages = listOf(
                GroqChatMessage(role = "user", content = text)
            )
        )
        val response = RetrofitClient.groqApi.generateCompoundChatCompletion(
            authHeader = "Bearer $groqCompoundApiKey",
            request = compoundRequest
        )
        return Pair(response.choices.firstOrNull()?.message?.content ?: "No response", "Groq Compound")
    }

    private suspend fun callExaSearch(originalQuery: String, searchQuery: String = originalQuery): Pair<String, String> {
        // Primary: /search with highlights → local Gemma synthesis
        // NOTE: numResults=3, highlightsPerUrl=1, numSentences=3 keeps context
        //       small enough to fit inside LM Studio's 4096-token window.
        return try {
            val request = com.example.aiassistantapp.data.models.ExaSearchRequest(
                query = searchQuery,
                type = "auto",
                numResults = 3,
                contents = com.example.aiassistantapp.data.models.ExaContentsRequest(
                    highlights = com.example.aiassistantapp.data.models.ExaHighlightsOptions(
                        numSentences = 3,
                        highlightsPerUrl = 1
                    )
                )
            )
            val response = RetrofitClient.exaApi.search(apiKey = exaApiKey, request = request)
            val results = response.results
            if (results.isNullOrEmpty()) {
                Log.w(TAG, "Exa /search returned empty — falling back to /answer.")
                callExaAnswerFallback(searchQuery)
            } else {
                Log.d(TAG, "Exa /search responded successfully with ${results.size} results.")

                // Hard-cap context at 1800 chars so the full prompt stays under 4096 tokens
                val rawContext = buildString {
                    results.forEach { result ->
                        val snippet = result.highlights?.joinToString(" ") ?: result.text?.take(300)
                        if (!snippet.isNullOrBlank()) appendLine(snippet)
                    }
                }.trim()
                val context = if (rawContext.length > 1800) rawContext.take(1800) + "…" else rawContext

                Log.d(TAG, "Exa context length: ${context.length} chars (capped at 1800).")

                val synthesisPrompt = """Answer the question using ONLY the information provided below.
Rules:
- Provide a concise and direct answer (1-2 sentences maximum).
- Do NOT repeat search result titles.
- If the exact answer is not present, briefly summarise what IS available.

Information:
$context

Question: $originalQuery
Answer:"""

                val llmResponse = RetrofitClient.localNodeApi.generateChatCompletion(
                    LocalNodeChatRequest(messages = listOf(NodeMessage(role = "user", content = synthesisPrompt)))
                )
                Pair(llmResponse.reply.trim(), "Exa AI + Gemma")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exa /search failed (${e.message}), falling back to /answer.")
            callExaAnswerFallback(searchQuery)
        }
    }

    /** Fallback: /answer endpoint — used only when /search fails or returns empty */
    private suspend fun callExaAnswerFallback(searchQuery: String): Pair<String, String> {
        return try {
            val response = RetrofitClient.exaApi.answer(
                apiKey = exaApiKey,
                request = com.example.aiassistantapp.data.models.ExaAnswerRequest(
                    query = searchQuery,
                    text = true
                )
            )
            val rawAnswer = response.answer?.trim()
            if (rawAnswer.isNullOrBlank()) {
                Pair("No results found from Exa AI.", "Exa AI")
            } else {
                Log.d(TAG, "Exa /answer fallback responded — compressing via Gemma.")
                // Cap raw answer to 1500 chars before sending to local model
                val cappedAnswer = if (rawAnswer.length > 1500) rawAnswer.take(1500) + "…" else rawAnswer
                val condensePrompt = """Answer the question "$searchQuery" using ONLY the text below.
Rules:
- Provide a concise and direct answer (1-2 sentences maximum).
- Do NOT repeat search result titles.
- If the exact answer is not present, briefly summarise what IS available.

Text:
$cappedAnswer

Answer:"""
                val condensed = try {
                    RetrofitClient.localNodeApi.generateChatCompletion(
                        LocalNodeChatRequest(messages = listOf(NodeMessage(role = "user", content = condensePrompt)))
                    ).reply.trim()
                } catch (e: Exception) {
                    cappedAnswer // if Gemma fails, use capped raw answer
                }
                Pair(condensed, "Exa AI")
            }
        } catch (e: Exception) {
            Pair("Sorry, I couldn't fetch live information at this time.", "Exa AI")
        }
    }



    /**
     * DuckDuckGo full-scrape search.
     * The server performs: DDGS text search → page scraping → Gemma synthesis.
     * We POST the query and receive the final answer directly.
     */
    private suspend fun callDuckDuckGoSearch(
        originalQuery: String,
        searchQuery: String = originalQuery
    ): Pair<String, String> {
        Log.d(TAG, "DuckDuckGo full-scrape search — sending query: $searchQuery")
        val response = RetrofitClient.duckDuckGoApi.search(
            request = DuckDuckGoSearchRequest(query = searchQuery)
        )
        val answer = response.reply.trim()
        if (answer.isBlank()) {
            Log.w(TAG, "DuckDuckGo server returned empty reply for query: $searchQuery")
            return Pair("No results found from DuckDuckGo.", "DuckDuckGo")
        }
        Log.d(TAG, "DuckDuckGo search complete — source: ${response.source}")
        return Pair(answer, response.source.ifBlank { "DuckDuckGo + Gemma" })
    }

    private fun extractHttpError(e: HttpException): String {
        val body = try {
            e.response()?.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        return body?.take(220) ?: "HTTP ${e.code()}"
    }

    private suspend fun callDeepSeek(text: String): String {
        val response = RetrofitClient.openRouterApi.sendMessage(
            authHeader = "Bearer $openRouterApiKey",
            request = OpenRouterRequest(
                messages = listOf(
                    OpenRouterMessage(role = "user", content = text)
                )
            )
        )
        return response.choices.firstOrNull()?.message?.content ?: "No response"
    }

    private suspend fun callSelectedModel(model: String, query: String): Pair<String, String> {
        return try {
            when (model) {
                "CLAUDE" -> Pair(callClaude(query), "Claude")
                "DEEPSEEK" -> Pair(callDeepSeek(query), "DeepSeek")
                "BOAT_API" -> callGroqCompound(query)
                else -> callGroqCompound(query)
            }
        } catch (e: Exception) {
            if (e is HttpException && e.code() == 413) {
                Log.e(TAG, "Groq/OpenRouter payload too large (HTTP 413). Falling back.")
            } else {
                Log.e(TAG, "Error with model $model: ${e.message}. Initiating fallback.")
            }
            try {
                // First fallback to Groq Compound
                val (reply, usedModel) = callGroqCompound(query)
                Pair(reply, "$usedModel (Fallback)")
            } catch (e2: Exception) {
                // Second fallback to DeepSeek
                val reply = callDeepSeek(query)
                Pair(reply, "DeepSeek (Fallback)")
            }
        }
    }

    // ── TEXT MODE ──────────────────────────────────────────────────

    fun sendTextMessage(text: String) {
        if (text.isBlank()) return
        chatMessages.add(ChatMessage(content = text, isUser = true))
        isTextLoading.value = true
        textError.value = null

        viewModelScope.launch {
            try {
                val (reply, modelName) = withContext(Dispatchers.IO) {
                    // Cache-aware agent call (Room DB checked first)
                    cachedRunAgent(text)
                }
                chatMessages.add(ChatMessage(content = reply, isUser = false, modelName = modelName))
            } catch (e: Exception) {
                textError.value = e.message ?: "Network error"
                chatMessages.add(ChatMessage(content = "Error: ${e.message}", isUser = false))
            } finally {
                isTextLoading.value = false
            }
        }
    }

    // ── VOICE MODE ──────────────────────────────────────────────

    fun startRecording(context: Context) {
        processingJob?.cancel()
        tts?.stop()

        voiceError.value = null
        recognizedText.value = ""
        voiceResponse.value = ""
        voiceModelName.value = null

        try {
            audioFile = File(context.cacheDir, "voice_input.m4a")
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(audioFile!!.absolutePath)
                prepare()
                start()
            }
            voiceStatus.value = VoiceStatus.LISTENING
        } catch (e: Exception) {
            voiceError.value = "Failed to start recording: ${e.message}"
            voiceStatus.value = VoiceStatus.IDLE
        }
    }

    fun stopRecordingAndProcess() {
        try {
            mediaRecorder?.apply { stop(); release() }
            mediaRecorder = null
        } catch (e: Exception) {
            voiceError.value = "Recording error: ${e.message}"
            voiceStatus.value = VoiceStatus.IDLE
            return
        }

        voiceStatus.value = VoiceStatus.PROCESSING

        processingJob = viewModelScope.launch {
            try {
                // Step 1: Transcribe with Groq Whisper
                val transcription = withContext(Dispatchers.IO) {
                    val file = audioFile ?: throw Exception("No audio file")
                    val requestFile = file.asRequestBody("audio/m4a".toMediaTypeOrNull())
                    val filePart = MultipartBody.Part.createFormData("file", file.name, requestFile)

                    RetrofitClient.groqApi.transcribeAudio(
                        authHeader = "Bearer $groqApiKey",
                        file = filePart,
                        model = "whisper-large-v3".toRequestBody("text/plain".toMediaTypeOrNull()),
                        temperature = "0".toRequestBody("text/plain".toMediaTypeOrNull()),
                        responseFormat = "verbose_json".toRequestBody("text/plain".toMediaTypeOrNull())
                    )
                }
                recognizedText.value = transcription.text
                voiceMessages.add(ChatMessage(content = transcription.text, isUser = true))

                // Step 2 & 3: Cache-aware agent call (Room DB checked first)
                val (aiReply, modelName) = withContext(Dispatchers.IO) {
                    cachedRunAgent(transcription.text)
                }
                voiceResponse.value = aiReply
                voiceModelName.value = modelName
                voiceMessages.add(ChatMessage(content = aiReply, isUser = false, modelName = modelName))

                // Step 4: TTS
                if (isTtsReady) {
                    voiceStatus.value = VoiceStatus.SPEAKING

                    // Clean up markdown formatting for speech
                    val cleanText = aiReply
                        .replace(Regex("""\*\*|__|\*|_"""), "") // Remove bold and italics
                        .replace(Regex("""#+\s+"""), "") // Remove headers
                        .replace(Regex("""`{1,3}[^`]*`{1,3}"""), "") // Remove code blocks
                        .replace(Regex("""\[(.*?)]\(.*?\)"""), "$1") // Extract text from links
                        .replace(Regex("""[-*+|>~]\s+"""), "") // Remove list bullets and blockquotes
                        .replace(Regex("""\|.*\|"""), "") // Remove table rows roughly
                        .replace(Regex("""---"""), "") // Remove dividers

                    tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "voice_response")
                    // Simple polling to detect TTS completion
                    delay(500)
                    while (tts?.isSpeaking == true) {
                        delay(200)
                    }
                }
                voiceStatus.value = VoiceStatus.IDLE
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                voiceError.value = e.message ?: "Processing failed"
                voiceStatus.value = VoiceStatus.IDLE
            }
        }
    }

    fun stopPlaybackAndProcessing() {
        processingJob?.cancel()
        tts?.stop()
        voiceStatus.value = VoiceStatus.IDLE
        voiceError.value = null
    }

    override fun onCleared() {
        super.onCleared()
        mediaRecorder?.release()
        tts?.shutdown()
    }
}