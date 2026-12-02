package com.amelia.ai.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.ai.AmeliaAiReply
import com.amelia.ai.data.ai.AmeliaGifItem
import com.amelia.ai.data.ai.AmeliaImageResult
import com.amelia.ai.data.ai.AmeliaVideoResult
import com.amelia.ai.data.ai.FirebaseSetupTracker
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.KeyImportResult
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.ai.ModelJob
import com.amelia.ai.data.ai.ProviderCategory
import com.amelia.ai.data.ai.VoiceAudioResult
import com.amelia.ai.data.local.AmeliaDatabase
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import com.amelia.ai.data.prefs.AmeliaPreferences
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.data.security.ApiKeyCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.io.File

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
        memoryDao.observeMemoryByteSize(),
        codeDao.observeCodeByteSize()
    ) { chatBytes, memBytes, codeBytes -> chatBytes + memBytes + codeBytes }

    val availableModelsFlow: Flow<List<AiModelOption>> = apiKeySlotsFlow.combine(settingsFlow) { slots, _ ->
        val builtIns = ModelCatalog.builtInModels.toMutableList()
        val existingIds = builtIns.map { "${it.provider.id}:${it.modelId.lowercase()}" }.toMutableSet()

        slots.filter { it.isEnabled && it.modelName.isNotBlank() }.forEach { slot ->
            val provider = AiProvider.fromId(slot.provider)
            val key = "${provider.id}:${slot.modelName.lowercase()}"
            if (existingIds.add(key)) {
                val job = when (provider.category) {
                    ProviderCategory.VOICE_TTS -> ModelJob.VOICE_TTS
                    ProviderCategory.IMAGE -> ModelJob.IMAGE
                    ProviderCategory.VIDEO -> ModelJob.VIDEO
                    ProviderCategory.GIF_MEDIA -> ModelJob.GIF_MEDIA
                    ProviderCategory.CHAT -> if (slot.modelName.contains("code", true) || slot.modelName.contains("r1", true)) {
                        ModelJob.CODING
                    } else {
                        ModelJob.TALKING
                    }
                }
                builtIns.add(
                    AiModelOption(
                        provider = provider,
                        modelId = slot.modelName,
                        shortPillLabel = ModelCatalog.shortLabelFor(slot.modelName),
                        displayName = "${slot.label} · ${slot.modelName}",
                        job = job,
                        pricingTier = provider.pricingTier,
                        supportsVision = provider == AiProvider.GEMINI || provider == AiProvider.FIREBASE_GEMINI,
                        badge = "Slot #${slot.slotIndex}",
                        customBaseUrl = slot.baseUrl
                    )
                )
            }
        }
        builtIns
    }

    suspend fun hasAnyEnabledKey(): Boolean {
        return keyDao.getAllSlotsOnce().any { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }
    }

    suspend fun isAnyAiBackendReady(): Boolean {
        return FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini || hasAnyEnabledKey()
    }

    suspend fun sendMessageToAmelia(
        userMessage: String,
        imageUri: String? = null,
        imageBitmap: Bitmap? = null,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        screenContextSummary: String? = null,
        onPartialText: ((String) -> Unit)? = null
    ): AmeliaAiReply {
        val settings = settingsFlow.first()
        preferences.markLastInteraction()
        val recent = chatDao.getRecentMessages(6).reversed()

        if (!isAnyAiBackendReady()) {
            return AmeliaAiReply(
                text = FirebaseSetupTracker.status.value.detailMessage,
                isMissingKeyNotice = true
            )
        }

        chatDao.insert(
            ChatMessageEntity(
                role = "user",
                content = userMessage,
                imageUri = imageUri
            )
        )

        // Private Memory option: when ON, NOTHING from this chat is saved into main memory!
        val allowMemoryWrite = settings.longTermMemoryEnabled && !settings.privateMemoryChatEnabled
        if (allowMemoryWrite) {
            maybeDistillMemory(userMessage)
        }

        // All chat/coding models share the exact same main memory unless Private Memory is ON.
        val topMemories = if (settings.longTermMemoryEnabled && !settings.privateMemoryChatEnabled) {
            memoryDao.getTopNotes(12)
        } else {
            emptyList()
        }

        val reply = aiClient.generateReply(
            userName = settings.userName,
            userMessage = userMessage,
            preferredProvider = AiProvider.fromId(settings.selectedProvider),
            preferredModelId = settings.selectedModel,
            routingMode = settings.providerRoutingMode,
            memoryNotes = topMemories,
            recentMessages = recent,
            imageBitmap = imageBitmap,
            imageBase64 = imageBase64,
            imageMimeType = imageMimeType,
            translateMode = settings.translateModeEnabled,
            screenContextSummary = screenContextSummary,
            onPartialText = onPartialText
        )

        if (!reply.isMissingKeyNotice) {
            val tag = if (settings.privateMemoryChatEnabled) {
                "${reply.modelUsed.ifBlank { "Amelia" }} · Private"
            } else {
                reply.modelUsed.ifBlank { null }
            }
            chatDao.insert(
                ChatMessageEntity(
                    role = "amelia",
                    content = reply.text,
                    codeLanguage = reply.extractedCode?.language,
                    codeContent = reply.extractedCode?.code,
                    modelUsed = tag
                )
            )
        }

        reply.extractedCode?.let { code ->
            val title = userMessage.trim().take(42).ifBlank { "Amelia ${code.language.uppercase()} Project" }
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

    suspend fun synthesizeVoice(text: String): VoiceAudioResult {
        val settings = settingsFlow.first()
        return aiClient.synthesizeVoice(
            text = text,
            voiceName = settings.selectedVoiceName.ifBlank { "Aoede" },
            routingMode = settings.providerRoutingMode,
            preferredTtsProvider = settings.preferredTtsProvider
        )
    }

    suspend fun generateImageWithAmelia(context: Context, prompt: String): AmeliaImageResult {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return AmeliaImageResult(caption = "Tell me what picture you'd like me to make.")
        }
        preferences.markLastInteraction()

        chatDao.insert(
            ChatMessageEntity(
                role = "user",
                content = "Make a picture: $cleanPrompt"
            )
        )

        val settings = settingsFlow.first()
        val result = aiClient.generateImage(
            context = context,
            prompt = cleanPrompt,
            routingMode = settings.providerRoutingMode,
            preferredImageProvider = settings.preferredImageProvider
        )
        if (!result.isMissingKeyNotice) {
            chatDao.insert(
                ChatMessageEntity(
                    role = "amelia",
                    content = result.caption,
                    imageUri = result.imageUri,
                    modelUsed = result.modelUsed.ifBlank { null }
                )
            )
        }
        return result
    }

    suspend fun generateVideoWithAmelia(prompt: String): AmeliaVideoResult {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return AmeliaVideoResult(statusText = "Tell me what video scene you want to make.")
        }
        preferences.markLastInteraction()

        chatDao.insert(
            ChatMessageEntity(
                role = "user",
                content = "Generate a video: $cleanPrompt"
            )
        )

        val settings = settingsFlow.first()
        val result = aiClient.generateVideo(
            prompt = cleanPrompt,
            preferredVideoProvider = settings.preferredVideoProvider
        )
        val content = if (!result.videoUrl.isNullOrBlank()) {
            "${result.statusText}\n${result.videoUrl}"
        } else {
            result.statusText
        }
        chatDao.insert(
            ChatMessageEntity(
                role = "amelia",
                content = content,
                modelUsed = result.modelUsed.ifBlank { "Video Router" }
            )
        )
        return result
    }

    suspend fun searchGifs(query: String): List<AmeliaGifItem> = aiClient.searchGifs(query)

    suspend fun insertGifMessage(gif: AmeliaGifItem, fromUser: Boolean = true) {
        preferences.markLastInteraction()
        chatDao.insert(
            ChatMessageEntity(
                role = if (fromUser) "user" else "amelia",
                content = gif.title.ifBlank { "GIF" },
                imageUri = gif.fullUrl,
                modelUsed = if (fromUser) null else gif.source
            )
        )
    }

    suspend fun insertCaringCheckInMessage(message: String) {
        val clean = message.trim()
        if (clean.isBlank()) return
        chatDao.insert(
            ChatMessageEntity(
                role = "amelia",
                content = clean,
                modelUsed = "Amelia Check-in"
            )
        )
    }

    suspend fun deleteLastMessage(): Boolean = chatDao.deleteLastMessage() > 0

    suspend fun deleteMessageById(id: Long) = chatDao.deleteById(id)

    suspend fun clearChatHistory() = chatDao.clearAll()

    fun getGeneratedImagesByteSize(context: Context): Long {
        val dir = File(context.filesDir, "amelia_images")
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearGeneratedImages(context: Context) {
        val dir = File(context.filesDir, "amelia_images")
        dir.listFiles()?.forEach { it.delete() }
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

    suspend fun deleteMemoryNote(id: Long) = memoryDao.deleteById(id)

    suspend fun clearAllMemories() = memoryDao.clearAll()

    suspend fun saveApiKeySlot(slot: ApiKeySlotEntity) {
        val encryptedSlot = slot.copy(apiKey = ApiKeyCrypto.encrypt(slot.apiKey))
        keyDao.upsert(encryptedSlot)
    }

    suspend fun deleteApiKeySlot(slotIndex: Int) = keyDao.deleteSlot(slotIndex)

    suspend fun resetAllExhaustedSlots() = keyDao.resetAllExhausted()

    suspend fun importKeysFromJson(rawJson: String): KeyImportResult {
        val existing = keyDao.getAllSlotsOnce()
        val existingPlainKeys = existing.map { ApiKeyCrypto.decrypt(it.apiKey).trim() }.toSet()
        val usedIndices = existing.map { it.slotIndex }.toSet()
        val freeIndices = (1..KeyImportParser.MAX_SLOTS).filter { it !in usedIndices }.toMutableList()

        val parsed = KeyImportParser.parseJson(rawJson, startSlotIndex = 1)
        val freshUnique = parsed.slots.filter { it.apiKey.trim() !in existingPlainKeys }
        if (freshUnique.isEmpty()) {
            return if (parsed.slots.isNotEmpty()) {
                KeyImportResult(emptyList(), "All ${parsed.slots.size} keys from that JSON are already saved.")
            } else {
                parsed
            }
        }

        val assignedSlots = if (freshUnique.size <= freeIndices.size) {
            freshUnique.mapIndexed { i, slot ->
                slot.copy(
                    slotIndex = freeIndices[i],
                    apiKey = ApiKeyCrypto.encrypt(slot.apiKey)
                )
            }
        } else {
            freshUnique.take(KeyImportParser.MAX_SLOTS).mapIndexed { i, slot ->
                slot.copy(
                    slotIndex = i + 1,
                    apiKey = ApiKeyCrypto.encrypt(slot.apiKey)
                )
            }
        }

        keyDao.upsertAll(assignedSlots)
        val providerCount = assignedSlots.map { it.provider }.distinct().size
        return KeyImportResult(
            slots = assignedSlots,
            summary = "Encrypted & imported ${assignedSlots.size} key slot${if (assignedSlots.size == 1) "" else "s"} across $providerCount provider${if (providerCount == 1) "" else "s"}."
        )
    }

    suspend fun saveCodeSnippet(title: String, language: String, code: String): Long {
        return codeDao.insert(
            CodeSnippetEntity(
                title = title.trim().ifBlank { "HTML Project" },
                language = language.trim().lowercase().ifBlank { "html" },
                code = code
            )
        )
    }

    suspend fun updateCodeSnippet(snippet: CodeSnippetEntity) = codeDao.update(snippet)

    suspend fun deleteCodeSnippet(id: Long) = codeDao.deleteById(id)

    suspend fun seedStarterSnippetIfEmpty() {
        val existing = codeSnippetsFlow.first()
        if (existing.isEmpty()) {
            codeDao.insert(
                CodeSnippetEntity(
                    title = "Amelia Neon Welcome App",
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
    <p id="msg">Amelia's live HTML project preview is ready.</p>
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

    companion object {
        const val MAX_LOCAL_MEMORY_BYTES = 300L * 1024L * 1024L // 300 MB local budget
    }
}
