package com.amelia.ai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryNoteEntity::class,
        ApiKeySlotEntity::class,
        CodeSnippetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AmeliaDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun memoryNoteDao(): MemoryNoteDao
    abstract fun apiKeySlotDao(): ApiKeySlotDao
    abstract fun codeSnippetDao(): CodeSnippetDao

    companion object {
        @Volatile
        private var INSTANCE: AmeliaDatabase? = null

        fun getInstance(context: Context): AmeliaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AmeliaDatabase::class.java,
                    "amelia_local_memory.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
