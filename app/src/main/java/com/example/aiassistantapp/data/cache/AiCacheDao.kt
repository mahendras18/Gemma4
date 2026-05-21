package com.example.aiassistantapp.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Room DAO — Data Access Object for the AI response cache.
 *
 * File location:
 *   app/src/main/java/com/example/aiassistantapp/data/cache/AiCacheDao.kt
 */
@Dao
interface AiCacheDao {

    /**
     * Look up a cached response for an exact question (case-insensitive trim).
     * Returns null if no match is found.
     */
    @Query("SELECT * FROM ai_cache WHERE LOWER(TRIM(userQuestion)) = LOWER(TRIM(:question)) LIMIT 1")
    suspend fun getCachedResponse(question: String): AiCacheEntity?

    /**
     * Insert a new cache entry.
     * REPLACE strategy: if the same question already exists (unique index hit),
     * the old row is overwritten with the fresh response.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(entry: AiCacheEntity)

    @Query("SELECT * FROM ai_cache WHERE embedding IS NOT NULL ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentWithEmbeddings(limit: Int): List<AiCacheEntity>

    /**
     * Delete all cache rows older than [olderThanMs] epoch-millis.
     * Call this periodically if you want cache-expiry support later.
     */
    @Query("DELETE FROM ai_cache WHERE timestamp < :olderThanMs")
    suspend fun deleteOlderThan(olderThanMs: Long)

    /**
     * Wipe the entire cache — useful for a "Clear Cache" settings button.
     */
    @Query("DELETE FROM ai_cache")
    suspend fun clearAll()

    /**
     * Total number of cached entries (for debugging / settings display).
     */
    @Query("SELECT COUNT(*) FROM ai_cache")
    suspend fun count(): Int

    /**
     * Debug helper (optional): dump rows that actually carry vectors for semantic search.
     *
     * ```
     * @Query("SELECT * FROM ai_cache WHERE embedding IS NOT NULL ORDER BY id DESC LIMIT :limit")
     * suspend fun debugListEmbeddings(limit: Int): List<AiCacheEntity>
     * ```
     */
}
