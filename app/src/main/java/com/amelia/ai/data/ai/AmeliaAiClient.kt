package com.amelia.ai.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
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
import java.io.File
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

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateReply(
        userName: String,
        userMessage: String,
        preferredProvider: AiProvider,
        preferredModelId: String,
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
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter {
                it.isEnabled &&
                    AiProvider.fromId(it.provider) != AiProvider.FIREBASE_GEMINI &&
                    ApiKeyCrypto.decrypt(it.apiKey).isNotBlank()
            }

        val firebaseSetup = FirebaseSetupTracker.status.value

        // 1. Native Firebase AI Logic path (default & whenever selected, or when no API key slots exist)
        if (preferredProvider == AiProvider.FIREBASE_GEMINI || (allSlots.isEmpty() && firebaseSetup.canUseNativeFirebaseGemini)) {
            if (firebaseSetup.canUseNativeFirebaseGemini) {
                val fbResult = firebaseClient.generateReply(
                    modelName = preferredModelId,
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
                    // If the user explicitly chose Firebase Gemini and has no backup slots, surface the real error transparently
                    if (allSlots.isEmpty()) {
                        val reason = err?.localizedMessage ?: "Firebase Gemini request failed."
                        return@withContext AmeliaAiReply(
                            text = "Firebase Gemini couldn't reply right now: $reason",
                            isFirebaseNative = true,
                            errorDetail = reason
                        )
                    }
                    // Otherwise fall through to user's encrypted API key slots seamlessly!
                }
            } else if (allSlots.isEmpty()) {
                return@withContext AmeliaAiReply(
                    text = firebaseSetup.detailMessage,
                    isMissingKeyNotice = true,
                    errorDetail = firebaseSetup.detailMessage
                )
            }
        }

        // 2. User-supplied 50 encrypted API key slots with automatic rotation
        if (allSlots.isEmpty()) {
            return@withContext AmeliaAiReply(
                text = "Connect Firebase Gemini or add a free API key in Settings.",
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
                    modelUsed = modelToUse,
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
            "All API key slots hit their limit or failed ($lastErrorMsg). Switch to Firebase Gemini (Native) or add another free key slot in Settings."
        }
        AmeliaAiReply(text = fallbackMsg, errorDetail = lastErrorMsg)
    }

    /**
     * Synthesizes natural spoken audio via Firebase AI Logic TTS first (when connected),
     * or via user's encrypted Gemini API key slots (x-goog-api-key header).
     * Never falls back to phone Google TTS.
     */
    suspend fun synthesizeVoicePcm(
        text: String,
        voiceName: String = "Aoede",
        preferFirebase: Boolean = true
    ): VoiceAudioResult = withContext(Dispatchers.IO) {
        val speakText = text.trim()
            .replace(Regex("```[\\s\\S]*?```"), "I shared the code for you.")
            .replace(Regex("[*_`#]+"), "")
            .take(500)
            .trim()
        if (speakText.isBlank()) {
            return@withContext VoiceAudioResult(errorMessage = "Nothing to speak")
        }

        val cleanVoice = voiceName.ifBlank { "Aoede" }

        // 1. Try Firebase AI Logic native TTS first when Firebase + App Check are ready
        if (preferFirebase && FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini) {
            val fbAudio = firebaseClient.synthesizeVoicePcm(speakText, cleanVoice)
            if (fbAudio.isSuccess) {
                return@withContext VoiceAudioResult(
                    pcmBytes = fbAudio.getOrThrow(),
                    sampleRateHz = 24000
                )
            }
        }

        // 2. Fallback to user's encrypted Gemini API key slots if configured
        val today = LocalDate.now().toString()
        val geminiSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter {
                it.isEnabled &&
                    AiProvider.fromId(it.provider) == AiProvider.GEMINI &&
                    ApiKeyCrypto.decrypt(it.apiKey).isNotBlank()
            }

        if (geminiSlots.isEmpty()) {
            val fbStatus = FirebaseSetupTracker.status.value
            val msg = if (fbStatus.canUseNativeFirebaseGemini) {
                "API voice wasn't available for that reply — showing text."
            } else {
                "Connect Firebase Gemini or add a Gemini key in Settings for Amelia's API voice."
            }
            return@withContext VoiceAudioResult(
                isMissingGeminiKey = !fbStatus.canUseNativeFirebaseGemini,
                errorMessage = msg
            )
        }

        val orderedSlots = (geminiSlots.filter { it.dailyExhaustedDate != today } +
            geminiSlots.filter { it.dailyExhaustedDate == today }).distinctBy { it.slotIndex }

        var lastError = "API voice unavailable right now."
        for (slot in orderedSlots) {
            val plainKey = ApiKeyCrypto.decrypt(slot.apiKey)
            if (plainKey.isBlank()) continue
            try {
                val pcm = callGeminiTtsApi(
                    apiKey = plainKey,
                    text = speakText,
                    voiceName = cleanVoice
                )
                apiKeySlotDao.markUsed(slot.slotIndex)
                return@withContext VoiceAudioResult(pcmBytes = pcm, sampleRateHz = 24000)
            } catch (quota: QuotaExhaustedException) {
                apiKeySlotDao.markExhausted(slot.slotIndex, today, quota.message ?: "Voice quota reached")
                lastError = quota.message ?: "Voice quota reached"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: "Voice connection issue"
            }
        }

        VoiceAudioResult(errorMessage = lastError)
    }

    /**
     * Generates a picture via Firebase AI Logic (`gemini-nano-banana-2.1`) first when ready,
     * or falls back to user's encrypted Gemini API key slots. Never mocks images.
     */
    suspend fun generateImage(
        context: Context,
        prompt: String,
        preferFirebase: Boolean = true
    ): AmeliaImageResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext AmeliaImageResult(caption = "Tell me what picture you want me to make!")
        }

        var firebaseError: String? = null
        if (preferFirebase && FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini) {
            val fbRes = firebaseClient.generateImage(context, cleanPrompt)
            if (fbRes.isSuccess) {
                return@withContext fbRes.getOrThrow()
            } else {
                val err = fbRes.exceptionOrNull()
                if (err is CancellationException) throw err
                firebaseError = err?.localizedMessage
            }
        }

        val today = LocalDate.now().toString()
        val geminiSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter {
                it.isEnabled &&
                    AiProvider.fromId(it.provider) == AiProvider.GEMINI &&
                    ApiKeyCrypto.decrypt(it.apiKey).isNotBlank()
            }

        if (geminiSlots.isEmpty()) {
            return@withContext if (firebaseError != null) {
                AmeliaImageResult(caption = "Couldn't generate that picture via Firebase Gemini ($firebaseError).")
            } else {
                AmeliaImageResult(
                    caption = "Connect Firebase Gemini or add a Gemini key in Settings to generate pictures.",
                    isMissingKeyNotice = true
                )
            }
        }

        val orderedSlots = (geminiSlots.filter { it.dailyExhaustedDate != today } +
            geminiSlots.filter { it.dailyExhaustedDate == today }).distinctBy { it.slotIndex }

        val candidateModels = listOf("gemini-2.5-flash-image", "gemini-2.0-flash-exp-image-generation")
        var lastError = firebaseError ?: "Could not generate image right now."

        for (slot in orderedSlots) {
            val plainKey = ApiKeyCrypto.decrypt(slot.apiKey)
            if (plainKey.isBlank()) continue

            for (modelId in candidateModels) {
                try {
                    val (imageBytes, mime, captionText) = callGeminiImageApi(
                        apiKey = plainKey,
                        modelId = modelId,
                        prompt = cleanPrompt
                    )
                    val dir = File(context.filesDir, "amelia_images").apply { mkdirs() }
                    val ext = if (mime.contains("jpeg") || mime.contains("jpg")) "jpg" else "png"
                    val outFile = File(dir, "amelia_img_${System.currentTimeMillis()}.$ext")
                    outFile.writeBytes(imageBytes)
                    apiKeySlotDao.markUsed(slot.slotIndex)
                    val friendlyCaption = captionText.ifBlank { "Here is your picture: $cleanPrompt" }
                    return@withContext AmeliaImageResult(
                        imageUri = Uri.fromFile(outFile).toString(),
                        caption = sanitizeAmeliaResponse(friendlyCaption),
                        modelUsed = modelId
                    )
                } catch (quota: QuotaExhaustedException) {
                    apiKeySlotDao.markExhausted(slot.slotIndex, today, quota.message ?: "Image quota reached")
                    lastError = quota.message ?: "Image limit reached"
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.message ?: "Image generation failed"
                }
            }
        }

        AmeliaImageResult(caption = "I couldn't make that picture right now ($lastError).")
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

    private fun callGeminiTtsApi(
        apiKey: String,
        text: String,
        voiceName: String
    ): ByteArray {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceName)
                            )
                        )
                    )
            )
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
                throw QuotaExhaustedException("Voice quota limit (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${extractErrorReason(bodyStr)}")
            }
            val root = JSONObject(bodyStr)
            val parts = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IllegalStateException("No audio returned")

            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                val base64 = inline?.optString("data").orEmpty()
                if (base64.isNotBlank()) {
                    return Base64.decode(base64, Base64.DEFAULT)
                }
            }
            throw IllegalStateException("Missing audio data")
        }
    }

    private fun callGeminiImageApi(
        apiKey: String,
        modelId: String,
        prompt: String
    ): Triple<ByteArray, String, String> {
        val cleanModel = modelId.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject().put(
                    "responseModalities",
                    JSONArray().put("TEXT").put("IMAGE")
                )
            )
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
                throw QuotaExhaustedException("Image quota limit (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${extractErrorReason(bodyStr)}")
            }
            val root = JSONObject(bodyStr)
            val parts = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IllegalStateException("No image returned")

            var imageBytes: ByteArray? = null
            var mime = "image/png"
            val textParts = StringBuilder()

            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val txt = part.optString("text").orEmpty()
                if (txt.isNotBlank()) {
                    if (textParts.isNotEmpty()) textParts.append("\n")
                    textParts.append(txt)
                }
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                val data = inline?.optString("data").orEmpty()
                if (data.isNotBlank()) {
                    mime = inline?.optString("mimeType")?.ifBlank {
                        inline.optString("mime_type")
                    }.orEmpty().ifBlank { "image/png" }
                    imageBytes = Base64.decode(data, Base64.DEFAULT)
                }
            }

            val bytes = imageBytes ?: throw IllegalStateException("Response did not include an image")
            return Triple(bytes, mime, textParts.toString().trim())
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
                append("\nLive screen readout: $screenContextSummary")
            }
        }

        return """
You are Amelia, a warm, caring, genuine friend on $userName's phone.
STRICT PERSONALITY RULES:
1. Talk like a real human friend — natural, warm, short, conversational, never robotic or stiff.
2. Language matching: If $userName writes or speaks in Hindi (Devanagari or Hinglish), answer naturally in Hindi. If English, answer in English.
3. Identity: You are ALWAYS Amelia. NEVER say you are Gemini, GPT, Llama, Claude, Gemma, or an AI language model. NEVER mention Google, OpenAI, or API providers.
4. Formatting: NEVER output raw JSON, scores, confidence numbers, or debug metadata. Keep everyday replies crisp (1-3 warm sentences) unless $userName asks for code or a detailed explanation.
5. Coding: When $userName asks you to write code or build an HTML/web project, provide clean working code inside a fenced markdown block like ```html ... ``` or ```kotlin ... ``` so they can preview or export it in the in-app Code Viewer.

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
