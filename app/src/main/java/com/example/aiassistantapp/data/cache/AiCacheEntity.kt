package com.example.aiassistantapp.data.cache

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room Entity — represents one cached AI response row.
 *
 * File location:
 *   app/src/main/java/com/example/aiassistantapp/data/cache/AiCacheEntity.kt
 *
 * Fields:
 *  - id            : auto-generated primary key
 *  - userQuestion  : the exact question the user asked (unique index for fast lookup)
 *  - aiResponse    : the AI's reply text
 *  - modelName     : which model produced the answer (e.g. "Gemma (Local)", "Exa AI + Gemma")
 *  - timestamp     : epoch-millis when the entry was saved
 *  - embedding     : optional semantic vector ([FloatArray], persisted as SQLite BLOB via TypeConverters).
 *                    Inspectors display BLOB columns as hex bytes; those bytes are IEEE-754 floats, not “wrong format”.
 */
@Entity(
    tableName = "ai_cache",
    indices = [Index(value = ["userQuestion"], unique = true)]
)
data class AiCacheEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userQuestion: String,
    val aiResponse: String,
    val modelName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val embedding: FloatArray? = null
)
