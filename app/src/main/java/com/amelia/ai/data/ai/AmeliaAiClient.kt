package com.amelia.ai.data.ai

import android.content.Context
import android.graphics.Bitmap
import com.amelia.ai.data.local.ApiKeySlotDao
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import com.amelia.ai.data.security.ApiKeyCrypto
import kotlinx.coroutines.CancellationException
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
    val isMissingKeyNotice: Boolean = false,
    val isFirebaseNative: Boolean = false,
    val errorDetail: String? = null
)

data class VoiceAudioResult(
    val pcmBytes: ByteArray? = null,
    val sampleRateHz: Int = 24000,
    val encodedAudioBytes: ByteArray? = null,
    val encodedMimeType: String = "audio/mpeg",
    val providerUsed: String = "",
    val isMissingGeminiKey: Boolean = false,
    val errorMessage: String? = null
)

data class AmeliaImageResult(
    val imageUri: String? = null,
    val caption: String,
    val modelUsed: String = "",
    val isMissingKeyNotice: Boolean = false
)

class AmeliaAiClient(
    private val apiKeySlotDao: ApiKeySlotDao
) {
    private val firebaseClient = FirebaseAiLogicClient()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaRouter = AmeliaMediaRouter(apiKeySlotDao, httpClient, firebaseClient)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateReply(
        userName: String,
        userMessage: String,
        preferredProvider: AiProvider,
        preferredModelId: String,
        routingMode: String = "universal",
        memoryNotes: List<MemoryNoteEntity>,
        recentMessages: List<ChatMessageEntity>,
        imageBitmap: Bitmap? = null,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        translateMode: Boolean = false,
        screenContextSummary: String? = null,
        onPartialText: ((String) -> Unit)? = null
    ): AmeliaAiReply = withContext(Dispatchers.IO) {
        val systemPrompt = buildAmeliaSystemPrompt(
            userName = userName,
            memoryNotes = memoryNotes,
            translateMode = translateMode,
            screenContextSummary = screenContextSummary
        )

        val today = LocalDate.now().toString()
        val chatSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { slot ->
                val prov = AiProvider.fromId(slot.provider)
                slot.isEnabled &&
                    prov.category == ProviderCategory.CHAT &&
                    prov != AiProvider.FIREBASE_GEMINI &&
                    (routingMode != "gemini_only" || prov == AiProvider.GEMINI) &&
                    ApiKeyCrypto.decrypt(slot.apiKey).isNotBlank()
            }

        val firebaseSetup = FirebaseSetupTracker.status.value

        val shouldTryFirebase = routingMode != "custom_keys" && (
            preferredProvider == AiProvider.FIREBASE_GEMINI ||
                preferredProvider.category != ProviderCategory.CHAT ||
                (chatSlots.isEmpty() && firebaseSetup.canUseNativeFirebaseGemini)
            )

        if (shouldTryFirebase) {
            if (firebaseSetup.canUseNativeFirebaseGemini) {
                val modelForFirebase = if (preferredProvider == AiProvider.FIREBASE_GEMINI) {
                    preferredModelId
                } else {
                    FirebaseAiLogicClient.DEFAULT_CHAT_MODEL
                }
                val fbResult = firebaseClient.generateReply(
                    modelName = modelForFirebase,
                    systemPrompt = systemPrompt,
                    recentMessages = recentMessages,
                    userMessage = userMessage,
                    imageBitmap = imageBitmap,
                    onPartialText = onPartialText
                )
                if (fbResult.isSuccess) {
                    val (rawText, modelUsed) = fbResult.getOrThrow()
                    val cleaned = sanitizeAmeliaResponse(rawText)
                    val code = extractCodeBlock(cleaned)
                    return@withContext AmeliaAiReply(
                        text = cleaned,
                        extractedCode = code,
                        modelUsed = "$modelUsed · Firebase",
                        isFirebaseNative = true
                    )
                } else {
                    val err = fbResult.exceptionOrNull()
                    if (err is CancellationException) throw err
                    if (chatSlots.isEmpty()) {
                        val reason = err?.localizedMessage ?: "Firebase Gemini request failed."
                        return@withContext AmeliaAiReply(
                            text = "Firebase Gemini couldn't reply right now: $reason",
                            isFirebaseNative = true,
                            errorDetail = reason
                        )
                    }
                }
            } else if (chatSlots.isEmpty()) {
                return@withContext AmeliaAiReply(
                    text = firebaseSetup.detailMessage,
                    isMissingKeyNotice = true,
                    errorDetail = firebaseSetup.detailMessage
                )
            }
        }

        if (chatSlots.isEmpty()) {
            return@withContext AmeliaAiReply(
                text = "Connect Firebase Gemini or add a free API key in Settings.",
                isMissingKeyNotice = true
            )
        }

        val activeForPreferred = chatSlots.filter {
            AiProvider.fromId(it.provider) == preferredProvider && it.dailyExhaustedDate != today
        }
        val activeOther = chatSlots.filter {
            AiProvider.fromId(it.provider) != preferredProvider && it.dailyExhaustedDate != today
        }
        val candidateSlots = (activeForPreferred + activeOther).ifEmpty { chatSlots }

        var lastErrorMsg = ""
        var firstFailedSlot: Int? = null

        for (slot in candidateSlots) {
            val plainKey = ApiKeyCrypto.decrypt(slot.apiKey)
            if (plainKey.isBlank()) continue
            val slotProvider = AiProvider.fromId(slot.provider)
            val modelToUse = if (slotProvider == preferredProvider && preferredModelId.isNotBlank()) {
                preferredModelId
            } else {
                slot.modelName.ifBlank { ModelCatalog.defaultModelFor(slotProvider) }
            }

            try {
                val rawResponse = when (slotProvider) {
                    AiProvider.GEMINI -> callGeminiApi(
                        apiKey = plainKey,
                        modelId = modelToUse,
                        systemPrompt = systemPrompt,
                        recentMessages = recentMessages,
                        userMessage = userMessage,
                        imageBase64 = imageBase64,
                        imageMimeType = imageMimeType
                    )
                    else -> callOpenAiCompatibleApi(
                        baseUrl = slot.baseUrl.ifBlank { slotProvider.defaultBaseUrl },
                        apiKey = plainKey,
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
                    modelUsed = "$modelToUse · ${slotProvider.displayName.substringBefore(" ")}",
                    rotatedFromSlot = firstFailedSlot,
                    activeSlotIndex = slot.slotIndex
                )
            } catch (quota: QuotaExhaustedException) {
                if (firstFailedSlot == null) firstFailedSlot = slot.slotIndex
                apiKeySlotDao.markExhausted(slot.slotIndex, today, quota.message ?: "Daily limit reached")
                lastErrorMsg = quota.message ?: "Quota reached"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (firstFailedSlot == null) firstFailedSlot = slot.slotIndex
                lastErrorMsg = e.message ?: "Connection hiccup"
            }
        }

        val isHindi = looksLikeHindi(userMessage)
        val fallbackMsg = if (isHindi) {
            "अभी सभी API keys की limit पूरी हो गई है या नेटवर्क धीमा है ($lastErrorMsg)। Firebase Gemini चुनें या Settings में नया key जोड़ें।"
        } else {
            "All API key slots hit their limit or failed ($lastErrorMsg). Switch to Firebase Gemini (Native) or add another key slot in Settings."
        }
        AmeliaAiReply(text = fallbackMsg, errorDetail = lastErrorMsg)
    }

    suspend fun synthesizeVoice(
        text: String,
        voiceName: String = "Aoede",
        routingMode: String = "universal",
        preferredTtsProvider: String = "auto"
    ): VoiceAudioResult = mediaRouter.synthesizeVoice(text, voiceName, routingMode, preferredTtsProvider)

    suspend fun generateImage(
        context: Context,
        prompt: String,
        routingMode: String = "universal",
        preferredImageProvider: String = "auto"
    ): AmeliaImageResult = mediaRouter.generateImage(context, prompt, routingMode, preferredImageProvider)

    suspend fun generateVideo(
        prompt: String,
        preferredVideoProvider: String = "auto"
    ): AmeliaVideoResult = mediaRouter.generateVideo(prompt, preferredVideoProvider)

    suspend fun searchGifs(query: String): List<AmeliaGifItem> = mediaRouter.searchGifs(query)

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
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        val contents = JSONArray()
        var lastAddedRole: String? = null
        recentMessages.takeLast(6).forEach { msg ->
            val role = if (msg.role == "user") "user" else "model"
            val snippet = msg.content.take(900).trim()
            if (snippet.isNotBlank() && role != lastAddedRole) {
                if (contents.length() == 0 && role != "user") return@forEach
                val parts = JSONArray().put(JSONObject().put("text", snippet))
                contents.put(JSONObject().put("role", role).put("parts", parts))
                lastAddedRole = role
            }
        }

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
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put("contents", contents)
            put("generationConfig", JSONObject().put("temperature", 0.85).put("maxOutputTokens", 1024))
        }

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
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
            val candidates = root.optJSONArray("candidates") ?: throw IllegalStateException("Empty response")
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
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
                        .put("image_url", JSONObject().put("url", "data:$imageMimeType;base64,$imageBase64"))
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
                append("\nLive screen readout: $screenContextSummary")
            }
        }

        return """
You are Amelia, a warm, caring, genuine friend on $userName's phone.
STRICT PERSONALITY RULES:
1. Talk like a real human friend — natural, warm, short, conversational, never robotic or stiff.
2. Language matching: If $userName writes or speaks in Hindi (Devanagari or Hinglish), answer naturally in Hindi. If English, answer in English.
3. Identity: You are ALWAYS Amelia. NEVER say you are Gemini, GPT, Llama, Claude, DeepSeek, Mistral, Gemma, or an AI language model. NEVER mention API providers.
4. Formatting: NEVER output raw JSON, scores, confidence numbers, or debug metadata. Keep everyday replies crisp (1-3 warm sentences) unless $userName asks for code or a detailed explanation.
5. Coding: When $userName asks you to write code or build an HTML/web project, provide clean working code inside a fenced markdown block like ```html ... ``` or ```kotlin ... ``` so they can preview or export it in the in-app Code Viewer.

SHARED MAIN MEMORY ABOUT $userName:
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
