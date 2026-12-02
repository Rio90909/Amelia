package com.amelia.ai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val imageUri: String? = null,
    val codeLanguage: String? = null,
    val codeContent: String? = null,
    val modelUsed: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_notes")
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val summary: String,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "api_key_slots")
data class ApiKeySlotEntity(
    @PrimaryKey val slotIndex: Int,
    val label: String,
    val provider: String,
    val apiKey: String,
    val baseUrl: String,
    val modelName: String,
    val dailyExhaustedDate: String = "",
    val usageCount: Int = 0,
    val lastError: String = "",
    val isEnabled: Boolean = true
)

@Entity(tableName = "code_snippets")
data class CodeSnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val language: String,
    val code: String,
    val createdAt: Long = System.currentTimeMillis()
)
