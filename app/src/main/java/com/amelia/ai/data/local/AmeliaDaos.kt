package com.amelia.ai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages WHERE id = (SELECT id FROM chat_messages ORDER BY timestamp DESC LIMIT 1)")
    suspend fun deleteLastMessage(): Int

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()

    @Query("SELECT COALESCE(SUM(LENGTH(content) + COALESCE(LENGTH(codeContent), 0)), 0) FROM chat_messages")
    fun observeChatByteSize(): Flow<Long>
}

@Dao
interface MemoryNoteDao {
    @Query("SELECT * FROM memory_notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeNotes(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    suspend fun getTopNotes(limit: Int): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: MemoryNoteEntity): Long

    @Update
    suspend fun update(note: MemoryNoteEntity)

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memory_notes")
    suspend fun clearAll()

    @Query("SELECT COALESCE(SUM(LENGTH(summary) + LENGTH(category)), 0) FROM memory_notes")
    fun observeMemoryByteSize(): Flow<Long>

    @Query("SELECT COUNT(*) FROM memory_notes")
    suspend fun count(): Int
}

@Dao
interface ApiKeySlotDao {
    @Query("SELECT * FROM api_key_slots ORDER BY slotIndex ASC")
    fun observeAllSlots(): Flow<List<ApiKeySlotEntity>>

    @Query("SELECT * FROM api_key_slots ORDER BY slotIndex ASC")
    suspend fun getAllSlotsOnce(): List<ApiKeySlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(slot: ApiKeySlotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(slots: List<ApiKeySlotEntity>)

    @Query("DELETE FROM api_key_slots WHERE slotIndex = :slotIndex")
    suspend fun deleteSlot(slotIndex: Int)

    @Query("UPDATE api_key_slots SET dailyExhaustedDate = :date, lastError = :error WHERE slotIndex = :slotIndex")
    suspend fun markExhausted(slotIndex: Int, date: String, error: String)

    @Query("UPDATE api_key_slots SET usageCount = usageCount + 1, lastError = '' WHERE slotIndex = :slotIndex")
    suspend fun markUsed(slotIndex: Int)

    @Query("UPDATE api_key_slots SET dailyExhaustedDate = '', lastError = ''")
    suspend fun resetAllExhausted()
}

@Dao
interface CodeSnippetDao {
    @Query("SELECT * FROM code_snippets ORDER BY createdAt DESC")
    fun observeSnippets(): Flow<List<CodeSnippetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snippet: CodeSnippetEntity): Long

    @Update
    suspend fun update(snippet: CodeSnippetEntity)

    @Query("DELETE FROM code_snippets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COALESCE(SUM(LENGTH(code) + LENGTH(title)), 0) FROM code_snippets")
    fun observeCodeByteSize(): Flow<Long>
}
