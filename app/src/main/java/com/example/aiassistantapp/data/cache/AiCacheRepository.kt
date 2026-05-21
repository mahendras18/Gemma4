package com.example.aiassistantapp.data.cache

import android.util.Log
import com.example.aiassistantapp.data.embeddings.cosineSimilarity
import com.example.aiassistantapp.data.embeddings.formatEmbeddingPreview
import com.example.aiassistantapp.data.embeddings.l2Norm

/**
 * Repository — the single entry point for cache read/write.
 *
 * File location:
 *   app/src/main/java/com/example/aiassistantapp/data/cache/AiCacheRepository.kt
 *
 * Usage in ViewModel:
 *   val cached = cacheRepo.get(question)
 *   if (cached != null) return Pair(cached.aiResponse, cached.modelName + " (Cached)")
 *   // ...call API...
 *   cacheRepo.save(question, reply, modelName)
 */
class AiCacheRepository(private val dao: AiCacheDao) {

    companion object {
        private const val TAG = "AiCacheRepo"
    }

    /**
     * Returns a cached entry for [question], or null if nothing is stored.
     * The DAO query is case-insensitive and trims whitespace automatically.
     */
    suspend fun get(question: String): AiCacheEntity? {
        val hit = dao.getCachedResponse(question)
        if (hit != null) {
            Log.d(TAG, "Cache HIT for: \"${question.take(60)}\"")
        } else {
            Log.d(TAG, "Cache MISS for: \"${question.take(60)}\"")
        }
        return hit
    }

    /**
     * Saves an AI response to the cache.
     * If the same question already exists it is replaced (REPLACE strategy in DAO).
     */
    suspend fun save(question: String, response: String, modelName: String, embedding: FloatArray? = null) {
        dao.insertCache(
            AiCacheEntity(
                userQuestion = question.trim(),
                aiResponse   = response,
                modelName    = modelName,
                timestamp    = System.currentTimeMillis(),
                embedding    = embedding
            )
        )
        val embInfo = embedding?.let {
            " dims=${it.size} norm=${"%.6f".format(l2Norm(it))} preview=${formatEmbeddingPreview(it)}"
        } ?: " embedding=null"
        Log.d(TAG, "Cache SAVED: \"${question.take(60)}\" → model=$modelName$embInfo")
    }

    suspend fun findBestSemanticMatch(
        questionEmbedding: FloatArray?,
        threshold: Float = 0.85f,
        candidatesLimit: Int = 200
    ): Pair<AiCacheEntity, Float>? {
        val query = questionEmbedding ?: run {
            Log.d(TAG, "Semantic match skipped: query embedding is null.")
            return null
        }
        if (query.isEmpty()) {
            Log.d(TAG, "Semantic match skipped: query embedding is empty.")
            return null
        }
        Log.d(
            TAG,
            "Semantic scan: query dims=${query.size} norm=${"%.6f".format(l2Norm(query))} preview=${formatEmbeddingPreview(query)} threshold=$threshold"
        )

        val candidates = dao.getRecentWithEmbeddings(candidatesLimit)
        var best: AiCacheEntity? = null
        var bestScore = -1f
        for (c in candidates) {
            val emb = c.embedding ?: continue
            if (emb.size != query.size) {
                Log.w(
                    TAG,
                    "Dimension mismatch (skip row id=${c.id}): stored=${emb.size} query=${query.size}"
                )
                continue
            }
            val score = cosineSimilarity(query, emb)
            if (score > bestScore) {
                bestScore = score
                best = c
            }
        }
        if (best != null) {
            Log.d(
                TAG,
                "Best semantic candidate id=${best!!.id} score=${"%.4f".format(bestScore)} question=\"${best!!.userQuestion.take(48)}\""
            )
        } else {
            Log.d(TAG, "No embedding candidates to compare (empty cache or all skipped).")
        }
        return if (best != null && bestScore >= threshold) Pair(best!!, bestScore) else null
    }

    /** Total number of cached entries (useful for a settings/debug screen). */
    suspend fun count(): Int = dao.count()

    /** Wipe everything — expose via a "Clear Cache" button if desired. */
    suspend fun clearAll() {
        dao.clearAll()
        Log.d(TAG, "Cache cleared.")
    }

    /**
     * Delete entries older than [days] days.
     * Hook this up later for automatic cache expiry.
     */
    suspend fun deleteOlderThan(days: Int) {
        val cutoff = System.currentTimeMillis() - days.toLong() * 24 * 60 * 60 * 1000
        dao.deleteOlderThan(cutoff)
        Log.d(TAG, "Cache entries older than $days days deleted.")
    }
}
