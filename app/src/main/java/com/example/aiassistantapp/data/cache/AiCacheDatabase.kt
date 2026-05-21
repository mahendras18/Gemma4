package com.example.aiassistantapp.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Room Database — single source of truth for the AI response cache.
 *
 * File location:
 *   app/src/main/java/com/example/aiassistantapp/data/cache/AiCacheDatabase.kt
 *
 * Rules:
 *  - Singleton — one instance for the entire app lifetime.
 *  - Bump [version] and add a Migration when you change the schema.
 *    For now, fallbackToDestructiveMigration() is used so dev builds
 *    simply wipe the DB on schema changes instead of crashing.
 */
@Database(
    entities = [AiCacheEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(AiCacheTypeConverters::class)
abstract class AiCacheDatabase : RoomDatabase() {

    abstract fun aiCacheDao(): AiCacheDao

    companion object {
        @Volatile
        private var INSTANCE: AiCacheDatabase? = null

        fun getInstance(context: Context): AiCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AiCacheDatabase::class.java,
                    "ai_cache_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
