package com.amelia.ai.data.repository

import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.ai.AmeliaAiReply
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.KeyImportResult
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.local.AmeliaDatabase
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import com.amelia.ai.data.prefs.AmeliaPreferences
import com.amelia.ai.data.prefs.AmeliaUserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class AmeliaRepository(
    private val database: AmeliaDatabase,
    val preferences: AmeliaPreferences
) {
    private val chatDao = database.chatMessageDao()
    private val memoryDao = database.memoryNoteDao()
    private val keyDao = database.apiKeySlotDao()
    private val codeDao = database.codeSnippetDao()
    private val aiClient = AmeliaAiClient(keyDao)

    val settingsFlow: Flow<AmeliaUserSettings> = preferences.settingsFlow
    val messagesFlow: Flow<List<ChatMessageEntity>> = chatDao.observeMessages()
    val memoryNotesFlow: Flow<List<MemoryNoteEntity>> = memoryDao.observeNotes()
    val apiKeySlotsFlow: Flow<List<ApiKeySlotEntity>> = keyDao.observeAllSlots()
    val codeSnippetsFlow: Flow<List<CodeSnippetEntity>> = codeDao.observeSnippets()

    val localStorageBytesFlow: Flow<Long> = combine(
        chatDao.observeChatByteSize(),
        memoryDao.observeMemoryByteSize()
    ) { chatBytes, memBytes -> chatBytes + memBytes }

    val availableModelsFlow: Flow<List<AiModelOption>> = apiKeySlotsFlow.combine(settingsFlow) { slots, _ ->
        val builtIns = ModelCatalog.builtInModels.toMutableList()
        val existingIds = builtIns.map { "${it.provider.id}:${it.modelId.lowercase()}" }.toMutableSet()

        slots.filter { it.isEnabled && it.modelName.isNotBlank() }.forEach { slot ->
            val provider = AiProvider.fromId(slot.provider)
            val key = "${provider.id}:${slot.modelName.lowercase()}"
            if (existingIds.add(key)) {
                builtIns.add(
                    AiModelOption(
                        provider = provider,
                        modelId = slot.modelName,
                        shortPillLabel = ModelCatalog.shortLabelFor(slot.modelName),
                        displayName = "${slot.label} · ${slot.modelName}",
                        supportsVision = provider == AiProvider.GEMINI,
                        badge = "Imported · Free",
                        customBaseUrl = slot.baseUrl
                    )
                )
            }
        }
        builtIns
    }

    suspend fun sendMessageToAmelia(
        userMessage: String,
        imageUri: String? = null,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        screenContextSummary: String? = null
    ): AmeliaAiReply {
        val settings = settingsFlow.first()
        val recent = chatDao.getRecentMessages(6).reversed()

        chatDao.insert(
            ChatMessageEntity(
                role = "user",
                content = userMessage,
                imageUri = imageUri
            )
        )

        if (settings.longTermMemoryEnabled) {
            maybeDistillMemory(userMessage)
        }

        val topMemories = if (settings.longTermMemoryEnabled) {
            memoryDao.getTopNotes(12)
        } else {
            emptyList()
        }

        val reply = aiClient.generateReply(
            userName = settings.userName,
            userMessage = userMessage,
            preferredProvider = AiProvider.fromId(settings.selectedProvider),
            preferredModelId = settings.selectedModel,
            memoryNotes = topMemories,
            recentMessages = recent,
            imageBase64 = imageBase64,
            imageMimeType = imageMimeType,
            translateMode = settings.translateModeEnabled,
            screenContextSummary = screenContextSummary
        )

        chatDao.insert(
            ChatMessageEntity(
                role = "amelia",
                content = reply.text,
                codeLanguage = reply.extractedCode?.language,
                codeContent = reply.extractedCode?.code,
                modelUsed = reply.modelUsed.ifBlank { null }
            )
        )

        reply.extractedCode?.let { code ->
            val title = userMessage.trim().take(42).ifBlank { "Amelia ${code.language.uppercase()} Snippet" }
            codeDao.insert(
                CodeSnippetEntity(
                    title = title,
                    language = code.language,
                    code = code.code
                )
            )
        }

        return reply
    }

    suspend fun insertDirectExchange(userMessage: String, ameliaReply: String) {
        chatDao.insert(ChatMessageEntity(role = "user", content = userMessage))
        chatDao.insert(ChatMessageEntity(role = "amelia", content = ameliaReply))
    }

    suspend fun clearChatHistory() {
        chatDao.clearAll()
    }

    suspend fun addMemoryNote(category: String, summary: String, isPinned: Boolean = false) {
        val trimmed = summary.trim()
        if (trimmed.isBlank()) return
        memoryDao.insert(
            MemoryNoteEntity(
                category = category,
                summary = trimmed.take(320),
                isPinned = isPinned
            )
        )
    }

    suspend fun toggleMemoryPin(note: MemoryNoteEntity) {
        memoryDao.update(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMemoryNote(id: Long) {
        memoryDao.deleteById(id)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAll()
    }

    suspend fun saveApiKeySlot(slot: ApiKeySlotEntity) {
        keyDao.upsert(slot)
    }

    suspend fun deleteApiKeySlot(slotIndex: Int) {
        keyDao.deleteSlot(slotIndex)
    }

    suspend fun resetAllExhaustedSlots() {
        keyDao.resetAllExhausted()
    }

    suspend fun importKeysFromJson(rawJson: String): KeyImportResult {
        val existing = keyDao.getAllSlotsOnce()
        val existingKeys = existing.map { it.apiKey.trim() }.toSet()
        val usedIndices = existing.map { it.slotIndex }.toSet()
        val freeIndices = (1..KeyImportParser.MAX_SLOTS).filter { it !in usedIndices }.toMutableList()

        val parsed = KeyImportParser.parseJson(rawJson, startSlotIndex = 1)
        val freshUnique = parsed.slots.filter { it.apiKey.trim() !in existingKeys }
        if (freshUnique.isEmpty()) {
            return if (parsed.slots.isNotEmpty()) {
                KeyImportResult(emptyList(), "All ${parsed.slots.size} keys from that JSON are already saved.")
            } else {
                parsed
            }
        }

        // Fill free slots first; if importing more keys than remaining free slots, overwrite from slot 1 upward
        val assignedSlots = if (freshUnique.size <= freeIndices.size) {
            freshUnique.mapIndexed { i, slot ->
                slot.copy(slotIndex = freeIndices[i])
            }
        } else {
            freshUnique.take(KeyImportParser.MAX_SLOTS).mapIndexed { i, slot ->
                slot.copy(slotIndex = i + 1)
            }
        }

        keyDao.upsertAll(assignedSlots)
        val firstImported = assignedSlots.first()
        preferences.setSelectedModel(
            provider = firstImported.provider,
            modelId = firstImported.modelName,
            displayLabel = ModelCatalog.shortLabelFor(firstImported.modelName)
        )
        val providerCount = assignedSlots.map { it.provider }.distinct().size
        return KeyImportResult(
            slots = assignedSlots,
            summary = "Imported ${assignedSlots.size} key slot${if (assignedSlots.size == 1) "" else "s"} across $providerCount provider${if (providerCount == 1) "" else "s"}."
        )
    }

    suspend fun deleteCodeSnippet(id: Long) {
        codeDao.deleteById(id)
    }

    suspend fun seedStarterSnippetIfEmpty() {
        val existing = codeSnippetsFlow.first()
        if (existing.isEmpty()) {
            codeDao.insert(
                CodeSnippetEntity(
                    title = "Amelia Neon Welcome Card",
                    language = "html",
                    code = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<style>
  body {
    margin: 0; min-height: 100vh; display: grid; place-items: center;
    background: linear-gradient(160deg, #0B0B12, #14101F);
    font-family: system-ui, sans-serif; color: #fff;
  }
  .card {
    padding: 28px; border-radius: 24px; text-align: center;
    background: rgba(255,255,255,0.06);
    border: 1px solid rgba(244,114,182,0.35);
    box-shadow: 0 20px 50px rgba(168,85,247,0.28);
    max-width: 300px;
  }
  .orb {
    width: 72px; height: 72px; margin: 0 auto 16px; border-radius: 50%;
    background: linear-gradient(135deg, #F472B6, #A855F7);
    display: grid; place-items: center; font-size: 32px;
    box-shadow: 0 0 32px rgba(244,114,182,0.65);
  }
  button {
    margin-top: 14px; border: 0; border-radius: 999px; padding: 10px 22px;
    background: linear-gradient(90deg, #F472B6, #A855F7); color: #fff; font-weight: 600;
  }
</style>
</head>
<body>
  <div class="card">
    <div class="orb">✦</div>
    <h2>Hello, Rio!</h2>
    <p id="msg">Amelia's live HTML preview is ready.</p>
    <button onclick="document.getElementById('msg').innerText='Sparkling live inside Amelia ✨'">Tap Me</button>
  </div>
</body>
</html>
                    """.trimIndent()
                )
            )
        }
    }

    private suspend fun maybeDistillMemory(message: String) {
        val trimmed = message.trim()
        if (trimmed.length < 8) return
        val lower = trimmed.lowercase()

        val category = when {
            lower.contains("remember") || lower.contains("yaad rakhna") || lower.contains("don't forget") -> "Fact"
            lower.contains("i like ") || lower.contains("i love ") || lower.contains("my favorite") ||
                lower.contains("mujhe pasand") || lower.contains("favorite") -> "Preference"
            lower.contains("my name is") || lower.contains("i live in") || lower.contains("my birthday") ||
                lower.contains("mera naam") || lower.contains("my phone") || lower.contains("my friend") -> "Personal"
            else -> null
        }

        if (category != null) {
            val cleaned = trimmed
                .replace(Regex("^(please\\s+)?(remember\\s+(that)?|yaad\\s+rakhna\\s+(ki)?)\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { trimmed }
            memoryDao.insert(
                MemoryNoteEntity(
                    category = category,
                    summary = cleaned.take(240),
                    isPinned = category == "Personal"
                )
            )
        }
    }
}
