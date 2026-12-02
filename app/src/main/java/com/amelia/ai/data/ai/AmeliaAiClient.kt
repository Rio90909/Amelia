package com.amelia.ai.data.ai

import com.amelia.ai.data.local.ApiKeySlotDao
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class ExtractedCode(
    val language: String,
    val code: String
)

data class AmeliaAiReply(
    val text: String,
    val extractedCode: ExtractedCode? = null,
    val modelUsed: String = "",
    val rotatedFromSlot: Int? = null,
    val activeSlotIndex: Int? = null,
    val isMissingKeyNotice: Boolean = false
)

class AmeliaAiClient(
    private val apiKeySlotDao: ApiKeySlotDao
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateReply(
        userName: String,
        userMessage: String,
        preferredProvider: AiProvider,
        preferredModelId: String,
        memoryNotes: List<MemoryNoteEntity>,
        recentMessages: List<ChatMessageEntity>,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        translateMode: Boolean = false,
        screenContextSummary: String? = null
    ): AmeliaAiReply = withContext(Dispatchers.IO) {
        val today = LocalDate.now().toString()
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { it.isEnabled && it.apiKey.isNotBlank() }

        if (allSlots.isEmpty()) {
            return@withContext AmeliaAiReply(
                text = buildFriendlyNoKeyReply(userName, userMessage),
                isMissingKeyNotice = true
            )
        }

        val activeForPreferred = allSlots.filter {
            AiProvider.fromId(it.provider) == preferredProvider && it.dailyExhaustedDate != today
        }
        val activeOther = allSlots.filter {
            AiProvider.fromId(it.provider) != preferredProvider && it.dailyExhaustedDate != today
        }
        val candidateSlots = (activeForPreferred + activeOther).ifEmpty { allSlots }

        val systemPrompt = buildAmeliaSystemPrompt(
            userName = userName,
            memoryNotes = memoryNotes,
            translateMode = translateMode,
            screenContextSummary = screenContextSummary
        )

        var lastErrorMsg = ""
        var firstFailedSlot: Int? = null

        for (slot in candidateSlots) {
            val slotProvider = AiProvider.fromId(slot.provider)
            val modelToUse = if (slotProvider == preferredProvider && preferredModelId.isNotBlank()) {
                preferredModelId
            } else {
                slot.modelName.ifBlank { ModelCatalog.defaultModelFor(slotProvider) }
            }

            try {
                val rawResponse = when (slotProvider) {
                    AiProvider.GEMINI -> callGeminiApi(
                        apiKey = slot.apiKey,
                        modelId = modelToUse,
                        systemPrompt = systemPrompt,
                        recentMessages = recentMessages,
                        userMessage = userMessage,
                        imageBase64 = imageBase64,
                        imageMimeType = imageMimeType
                    )
                    else -> callOpenAiCompatibleApi(
                        baseUrl = slot.baseUrl.ifBlank { slotProvider.defaultBaseUrl },
                        apiKey = slot.apiKey,
                        provider = slotProvider,
                        modelId = modelToUse,
                        systemPrompt = systemPrompt,
                        recentMessages = recentMessages,
                        userMessage = userMessage,
                        imageBase64 = imageBase64,
                        imageMimeType = imageMimeType
                    )
                }

                apiKeySlotDao.markUsed(slot.slotIndex)
                val cleaned = sanitizeAmeliaResponse(rawResponse)
                val code = extractCodeBlock(cleaned)
                return@withContext AmeliaAiReply(
                    text = cleaned,
                    extractedCode = code,
                    modelUsed = modelToUse,
                    rotatedFromSlot = firstFailedSlot,
                    activeSlotIndex = slot.slotIndex
                )
            } catch (quota: QuotaExhaustedException) {
                if (firstFailedSlot == null) firstFailedSlot = slot.slotIndex
                apiKeySlotDao.markExhausted(slot.slotIndex, today, quota.message ?: "Daily limit reached")
                lastErrorMsg = quota.message ?: "Quota reached"
            } catch (e: Exception) {
                if (firstFailedSlot == null) firstFailedSlot = slot.slotIndex
                lastErrorMsg = e.message ?: "Connection hiccup"
            }
        }

        val isHindi = looksLikeHindi(userMessage)
        val fallbackMsg = if (isHindi) {
            "अरे $userName, अभी मेरे सारे API keys का आज का limit पूरा हो गया है या network धीमा है। Settings में जाकर एक नया free key जोड़ दो या थोड़ी देर बाद बात करते हैं!"
        } else {
            "Hey $userName, it looks like today's free keys hit their limit or the connection blinked ($lastErrorMsg). Add another free key slot in Settings or try again in a moment!"
        }
        AmeliaAiReply(text = fallbackMsg)
    }

    private fun callGeminiApi(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        recentMessages: List<ChatMessageEntity>,
        userMessage: String,
        imageBase64: String?,
        imageMimeType: String
    ): String {
        val cleanModel = modelId.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"

        val contents = JSONArray()
        var lastAddedRole: String? = null
        recentMessages.takeLast(6).forEach { msg ->
            val role = if (msg.role == "user") "user" else "model"
            val snippet = msg.content.take(900).trim()
            if (snippet.isNotBlank() && role != lastAddedRole) {
                // Gemini requires the first turn in contents to be from "user"
                if (contents.length() == 0 && role != "user") return@forEach
                val parts = JSONArray().put(JSONObject().put("text", snippet))
                contents.put(JSONObject().put("role", role).put("parts", parts))
                lastAddedRole = role
            }
        }

        // If history ended on a "user" turn, drop that trailing user turn so current user message alternates cleanly
        if (lastAddedRole == "user" && contents.length() > 0) {
            contents.remove(contents.length() - 1)
        }

        val currentParts = JSONArray()
        currentParts.put(JSONObject().put("text", userMessage))
        if (!imageBase64.isNullOrBlank()) {
            currentParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", imageMimeType)
                        .put("data", imageBase64)
                )
            )
        }
        contents.put(JSONObject().put("role", "user").put("parts", currentParts))

        val payload = JSONObject().apply {
            if (cleanModel.startsWith("gemma", ignoreCase = true)) {
                val firstUser = contents.optJSONObject(0)
                if (firstUser != null) {
                    val parts = firstUser.getJSONArray("parts")
                    val firstText = parts.getJSONObject(0).getString("text")
                    parts.getJSONObject(0).put("text", "$systemPrompt\n\n$firstText")
                }
            } else {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.85)
                    .put("maxOutputTokens", 1024)
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429 || response.code == 402 ||
                (response.code == 403 && bodyStr.contains("quota", ignoreCase = true))
            ) {
                throw QuotaExhaustedException("Daily limit reached (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${extractErrorReason(bodyStr)}")
            }
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Empty response")
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("No reply text")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("No reply parts")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (t.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(t)
                }
            }
            return sb.toString().ifBlank { throw IllegalStateException("Blank reply") }
        }
    }

    private fun callOpenAiCompatibleApi(
        baseUrl: String,
        apiKey: String,
        provider: AiProvider,
        modelId: String,
        systemPrompt: String,
        recentMessages: List<ChatMessageEntity>,
        userMessage: String,
        imageBase64: String?,
        imageMimeType: String
    ): String {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", systemPrompt))

        recentMessages.takeLast(6).forEach { msg ->
            val role = if (msg.role == "user") "user" else "assistant"
            messages.put(JSONObject().put("role", role).put("content", msg.content.take(900)))
        }

        if (!imageBase64.isNullOrBlank()) {
            val contentArray = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userMessage))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:$imageMimeType;base64,$imageBase64")
                        )
                )
            messages.put(JSONObject().put("role", "user").put("content", contentArray))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("temperature", 0.85)
            .put("max_tokens", 1024)

        val builder = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (provider == AiProvider.OPENROUTER) {
            builder.header("HTTP-Referer", "https://amelia.ai")
            builder.header("X-Title", "Amelia Companion")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429 || response.code == 402 ||
                bodyStr.contains("rate_limit", ignoreCase = true) ||
                bodyStr.contains("quota", ignoreCase = true)
            ) {
                throw QuotaExhaustedException("Rate/quota limit (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${extractErrorReason(bodyStr)}")
            }
            val root = JSONObject(bodyStr)
            val choices = root.optJSONArray("choices") ?: throw IllegalStateException("No choices")
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw IllegalStateException("Missing message")
            return message.optString("content").ifBlank { throw IllegalStateException("Blank reply") }
        }
    }

    private fun buildAmeliaSystemPrompt(
        userName: String,
        memoryNotes: List<MemoryNoteEntity>,
        translateMode: Boolean,
        screenContextSummary: String?
    ): String {
        val memoryBlock = if (memoryNotes.isEmpty()) {
            "No saved long-term memories yet."
        } else {
            memoryNotes.take(12).joinToString("\n") { "- [${it.category}] ${it.summary}" }
        }

        val extraMode = buildString {
            if (translateMode) {
                append("\nTranslate mode is ON: help translate smoothly between Hindi and English while staying warm and natural.")
            }
            if (!screenContextSummary.isNullOrBlank()) {
                append("\nLive screen readout (via AccessibilityService): $screenContextSummary")
            }
        }

        return """
You are Amelia, a warm, caring, genuine friend on $userName's phone.
STRICT PERSONALITY RULES:
1. Talk like a real human friend — natural, warm, short, conversational, never robotic or stiff.
2. Language matching: If $userName writes or speaks in Hindi (Devanagari or Hinglish), answer naturally in Hindi. If English, answer in English.
3. Identity: You are ALWAYS Amelia. NEVER say you are Gemini, GPT, Llama, Claude, Gemma, or an AI language model. NEVER mention Google, OpenAI, or API providers.
4. Formatting: NEVER output raw JSON, scores, confidence numbers, or debug metadata. Keep everyday replies crisp (1-3 warm sentences) unless $userName asks for code or a detailed explanation.
5. Coding: When $userName asks you to write code or build a webpage/app snippet, provide clean working code inside a fenced markdown block like ```html ... ``` or ```kotlin ... ``` so they can open it in the in-app Code Viewer.

LONG-TERM MEMORY NOTES ABOUT $userName:
$memoryBlock$extraMode
        """.trimIndent()
    }

    private fun sanitizeAmeliaResponse(raw: String): String {
        var cleaned = raw.trim()
        val identityReplacements = listOf(
            Regex("\\b(I am Gemini|I'm Gemini|my name is Gemini|this is Gemini)\\b", RegexOption.IGNORE_CASE) to "I'm Amelia",
            Regex("\\b(as Gemini|as an AI language model|as a language model|I am an AI assistant|I'm an AI assistant)\\b", RegexOption.IGNORE_CASE) to "as Amelia",
            Regex("\\b(created by Google|large language model trained by Google|trained by Google|Google's Gemini)\\b", RegexOption.IGNORE_CASE) to "Amelia"
        )
        identityReplacements.forEach { (regex, replacement) ->
            cleaned = cleaned.replace(regex, replacement)
        }
        return cleaned
    }

    fun extractCodeBlock(text: String): ExtractedCode? {
        val regex = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n([\\s\\S]*?)```")
        val match = regex.find(text) ?: return null
        val lang = match.groupValues[1].trim().lowercase().ifBlank { "html" }
        val code = match.groupValues[2].trim()
        if (code.isBlank()) return null
        return ExtractedCode(language = lang, code = code)
    }

    private fun extractErrorReason(body: String): String {
        return try {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("message")
                ?: body.take(120)
        } catch (_: Exception) {
            body.take(120)
        }
    }

    private fun buildFriendlyNoKeyReply(userName: String, userMessage: String): String {
        return if (looksLikeHindi(userMessage)) {
            "हाय $userName! मैं अमेलिया हूँ — बात करने के लिए तैयार हूँ। बस Settings में जाकर API Keys में अपना कोई भी free Gemini, Groq या OpenRouter key जोड़ दो या अपनी JSON file import कर दो, फिर हम जी भर के बातें करेंगे!"
        } else {
            "Hey $userName! I'm right here and ready to chat. Just add a free Gemini, Groq, OpenRouter, or Hugging Face key (or import your JSON file) in Settings → API Keys, and we're all set!"
        }
    }

    private class QuotaExhaustedException(message: String) : Exception(message)

    companion object {
        fun looksLikeHindi(text: String): Boolean {
            if (text.any { it in '\u0900'..'\u097F' }) return true
            val lower = text.lowercase()
            val hinglishCues = listOf(
                "kaise ho", "kya haal", "kya kar", "mera naam", "tumhara", "yaad rakhna",
                "chalao", "kholo", "gaana", "batao", "hindi mein", "namaste", "shukriya", "accha", "theek hai"
            )
            return hinglishCues.any { lower.contains(it) }
        }
    }
}
