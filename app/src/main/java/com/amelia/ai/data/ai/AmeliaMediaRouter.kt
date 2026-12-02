package com.amelia.ai.data.ai

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.amelia.ai.data.local.ApiKeySlotDao
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.security.ApiKeyCrypto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.time.LocalDate

data class AmeliaVideoResult(
    val videoUrl: String? = null,
    val statusText: String,
    val modelUsed: String = "",
    val isMissingKeyNotice: Boolean = false
)

data class AmeliaGifItem(
    val title: String,
    val previewUrl: String,
    val fullUrl: String,
    val source: String
)

/**
 * Universal Multi-Provider Media Router for Amelia v5:
 * - Voice / TTS: Firebase Gemini Native, Gemini TTS, ElevenLabs, Cartesia Sonic, Fish Audio
 * - Images: Pollinations (Free, zero key!), Firebase Gemini Nano Banana, Gemini Image, Cloudflare Workers AI, Hugging Face, Stability AI, fal.ai, Replicate
 * - Video: Luma Dream Machine, Hailuo / MiniMax, fal.ai, Replicate, Kling (honest Free credits / Paid labeling)
 * - GIFs: GIPHY, Tenor (with encrypted key slots) + free zero-key fallback
 */
class AmeliaMediaRouter(
    private val apiKeySlotDao: ApiKeySlotDao,
    private val httpClient: OkHttpClient,
    private val firebaseClient: FirebaseAiLogicClient
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun synthesizeVoice(
        text: String,
        voiceName: String,
        routingMode: String,
        preferredTtsProvider: String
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
        val voiceOption = ModelCatalog.apiVoices.firstOrNull {
            it.voiceId.equals(cleanVoice, ignoreCase = true)
        } ?: ModelCatalog.apiVoices.first()

        val today = LocalDate.now().toString()
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }

        val geminiOnly = routingMode == "gemini_only"

        // 1. If user picked a specific non-Gemini TTS provider (ElevenLabs / Cartesia / Fish Audio), try it first
        if (!geminiOnly && preferredTtsProvider in listOf("ELEVENLABS", "CARTESIA", "FISH_AUDIO")) {
            val chosenProv = AiProvider.fromId(preferredTtsProvider)
            tryTtsSlots(allSlots, chosenProv, speakText, voiceOption, today)?.let { return@withContext it }
        }

        // 2. If user prefers Firebase Gemini or auto and Firebase AI Logic is ready
        if (preferredTtsProvider in listOf("auto", "FIREBASE_GEMINI") &&
            routingMode != "custom_keys" &&
            FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini
        ) {
            val fbAudio = firebaseClient.synthesizeVoicePcm(speakText, cleanVoice)
            if (fbAudio.isSuccess) {
                return@withContext VoiceAudioResult(
                    pcmBytes = fbAudio.getOrThrow(),
                    sampleRateHz = 24000,
                    providerUsed = "Firebase Gemini Voice"
                )
            }
        }

        // 3. In universal mode, try any configured ElevenLabs -> Cartesia -> Fish Audio slots
        if (!geminiOnly) {
            for (prov in listOf(AiProvider.ELEVENLABS, AiProvider.CARTESIA, AiProvider.FISH_AUDIO)) {
                tryTtsSlots(allSlots, prov, speakText, voiceOption, today)?.let { return@withContext it }
            }
        }

        // 4. Try Gemini TTS API key slots
        val geminiSlots = orderSlots(allSlots.filter { AiProvider.fromId(it.provider) == AiProvider.GEMINI }, today)
        var lastError = ""
        for (slot in geminiSlots) {
            val key = ApiKeyCrypto.decrypt(slot.apiKey)
            try {
                val pcm = callGeminiTtsApi(key, speakText, cleanVoice)
                apiKeySlotDao.markUsed(slot.slotIndex)
                return@withContext VoiceAudioResult(
                    pcmBytes = pcm,
                    sampleRateHz = 24000,
                    providerUsed = "Gemini TTS · Slot #${slot.slotIndex}"
                )
            } catch (q: QuotaLimitException) {
                apiKeySlotDao.markExhausted(slot.slotIndex, today, q.message ?: "Voice quota reached")
                lastError = q.message ?: "Voice quota reached"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: "Gemini voice error"
            }
        }

        val fbReady = FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini
        VoiceAudioResult(
            isMissingGeminiKey = !fbReady && allSlots.none {
                AiProvider.fromId(it.provider) in listOf(AiProvider.GEMINI, AiProvider.ELEVENLABS, AiProvider.CARTESIA, AiProvider.FISH_AUDIO)
            },
            errorMessage = lastError.ifBlank {
                if (fbReady) "API voice wasn't available for that reply — showing text."
                else "Connect Firebase Gemini or add a Gemini / ElevenLabs / Cartesia / Fish Audio key in Settings."
            }
        )
    }

    private suspend fun tryTtsSlots(
        allSlots: List<ApiKeySlotEntity>,
        provider: AiProvider,
        speakText: String,
        voiceOption: ApiVoiceOption,
        today: String
    ): VoiceAudioResult? {
        val slots = orderSlots(allSlots.filter { AiProvider.fromId(it.provider) == provider }, today)
        for (slot in slots) {
            val key = ApiKeyCrypto.decrypt(slot.apiKey)
            try {
                val (bytes, mime) = when (provider) {
                    AiProvider.ELEVENLABS -> callElevenLabsTts(
                        apiKey = key,
                        baseUrl = slot.baseUrl.ifBlank { provider.defaultBaseUrl },
                        modelId = slot.modelName.ifBlank { "eleven_multilingual_v2" },
                        voiceId = voiceOption.elevenLabsVoiceId,
                        text = speakText
                    )
                    AiProvider.CARTESIA -> callCartesiaTts(
                        apiKey = key,
                        baseUrl = slot.baseUrl.ifBlank { provider.defaultBaseUrl },
                        modelId = slot.modelName.ifBlank { "sonic-2" },
                        text = speakText
                    )
                    AiProvider.FISH_AUDIO -> callFishAudioTts(
                        apiKey = key,
                        baseUrl = slot.baseUrl.ifBlank { provider.defaultBaseUrl },
                        text = speakText
                    )
                    else -> continue
                }
                apiKeySlotDao.markUsed(slot.slotIndex)
                return VoiceAudioResult(
                    encodedAudioBytes = bytes,
                    encodedMimeType = mime,
                    providerUsed = "${provider.displayName} · Slot #${slot.slotIndex}"
                )
            } catch (q: QuotaLimitException) {
                apiKeySlotDao.markExhausted(slot.slotIndex, today, q.message ?: "TTS limit")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Continue rotating to next slot or fallback provider
            }
        }
        return null
    }

    suspend fun generateImage(
        context: Context,
        prompt: String,
        routingMode: String,
        preferredImageProvider: String
    ): AmeliaImageResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext AmeliaImageResult(caption = "Tell me what picture you want me to make!")
        }

        val today = LocalDate.now().toString()
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }

        val geminiOnly = routingMode == "gemini_only"

        // 1. Explicit Pollinations (100% Free, zero key needed!)
        if (!geminiOnly && preferredImageProvider == AiProvider.POLLINATIONS.id) {
            downloadPollinationsImage(context, cleanPrompt)?.let { return@withContext it }
        }

        // 2. Explicit user-selected key-based image provider (Cloudflare / HF / Stability / fal / Replicate)
        if (!geminiOnly && preferredImageProvider in listOf(
                AiProvider.CLOUDFLARE_AI.id,
                AiProvider.HUGGINGFACE.id,
                AiProvider.STABILITY.id,
                AiProvider.FAL_AI.id,
                AiProvider.REPLICATE.id
            )
        ) {
            val prov = AiProvider.fromId(preferredImageProvider)
            tryKeyBasedImageSlots(context, allSlots, prov, cleanPrompt, today)?.let { return@withContext it }
        }

        // 3. Firebase AI Logic native image generation (when auto or FIREBASE_GEMINI)
        if (preferredImageProvider in listOf("auto", AiProvider.FIREBASE_GEMINI.id) &&
            routingMode != "custom_keys" &&
            FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini
        ) {
            val fbRes = firebaseClient.generateImage(context, cleanPrompt)
            if (fbRes.isSuccess) return@withContext fbRes.getOrThrow()
            val err = fbRes.exceptionOrNull()
            if (err is CancellationException) throw err
        }

        // 4. Gemini Image API key slots
        val geminiSlots = orderSlots(allSlots.filter { AiProvider.fromId(it.provider) == AiProvider.GEMINI }, today)
        for (slot in geminiSlots) {
            val key = ApiKeyCrypto.decrypt(slot.apiKey)
            for (modelId in listOf("gemini-2.5-flash-image", "gemini-2.0-flash-exp-image-generation")) {
                try {
                    val (bytes, mime, captionText) = callGeminiImageApi(key, modelId, cleanPrompt)
                    val uri = saveLocalImage(context, bytes, mime)
                    apiKeySlotDao.markUsed(slot.slotIndex)
                    return@withContext AmeliaImageResult(
                        imageUri = uri,
                        caption = captionText.ifBlank { "Here is your picture: $cleanPrompt" },
                        modelUsed = "$modelId · Slot #${slot.slotIndex}"
                    )
                } catch (q: QuotaLimitException) {
                    apiKeySlotDao.markExhausted(slot.slotIndex, today, q.message ?: "Image limit")
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Try next model or slot
                }
            }
        }

        // 5. Try other configured image key slots (Cloudflare -> HF -> fal -> Stability -> Replicate)
        if (!geminiOnly) {
            for (prov in listOf(
                AiProvider.CLOUDFLARE_AI,
                AiProvider.HUGGINGFACE,
                AiProvider.FAL_AI,
                AiProvider.STABILITY,
                AiProvider.REPLICATE
            )) {
                tryKeyBasedImageSlots(context, allSlots, prov, cleanPrompt, today)?.let { return@withContext it }
            }

            // 6. Universal zero-key Free fallback: Pollinations.ai!
            downloadPollinationsImage(context, cleanPrompt)?.let { return@withContext it }
        }

        AmeliaImageResult(
            caption = "I couldn't generate that picture right now. Try switching Image Provider to Pollinations (Free) or adding an image API key in Settings.",
            isMissingKeyNotice = geminiOnly && geminiSlots.isEmpty()
        )
    }

    private suspend fun tryKeyBasedImageSlots(
        context: Context,
        allSlots: List<ApiKeySlotEntity>,
        provider: AiProvider,
        prompt: String,
        today: String
    ): AmeliaImageResult? {
        val slots = orderSlots(allSlots.filter { AiProvider.fromId(it.provider) == provider }, today)
        for (slot in slots) {
            val key = ApiKeyCrypto.decrypt(slot.apiKey)
            try {
                val (bytes, mime) = when (provider) {
                    AiProvider.CLOUDFLARE_AI -> callCloudflareImage(key, slot.baseUrl, prompt)
                    AiProvider.HUGGINGFACE -> callHuggingFaceImage(key, slot.modelName.ifBlank { "black-forest-labs/FLUX.1-schnell" }, prompt)
                    AiProvider.STABILITY -> callStabilityImage(key, slot.baseUrl.ifBlank { provider.defaultBaseUrl }, prompt)
                    AiProvider.FAL_AI -> callFalImage(key, slot.baseUrl.ifBlank { provider.defaultBaseUrl }, prompt)
                    AiProvider.REPLICATE -> callReplicateImage(key, slot.modelName.ifBlank { "black-forest-labs/flux-schnell" }, prompt)
                    else -> continue
                }
                val uri = saveLocalImage(context, bytes, mime)
                apiKeySlotDao.markUsed(slot.slotIndex)
                return AmeliaImageResult(
                    imageUri = uri,
                    caption = "Here is your picture: $prompt",
                    modelUsed = "${provider.displayName} · Slot #${slot.slotIndex}"
                )
            } catch (q: QuotaLimitException) {
                apiKeySlotDao.markExhausted(slot.slotIndex, today, q.message ?: "Quota limit")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Continue rotation
            }
        }
        return null
    }

    /**
     * Routes video generation across Luma / Hailuo / fal.ai / Replicate / Kling where user keys exist.
     * Transparent about Free credits / Paid requirements — never claims unlimited free video.
     */
    suspend fun generateVideo(
        prompt: String,
        preferredVideoProvider: String
    ): AmeliaVideoResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext AmeliaVideoResult(statusText = "Tell me what video scene you want to create.")
        }

        val today = LocalDate.now().toString()
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }

        val videoProviders = listOf(
            AiProvider.LUMA,
            AiProvider.HAILUO,
            AiProvider.FAL_AI,
            AiProvider.REPLICATE,
            AiProvider.KLING
        )

        val orderedProviders = if (preferredVideoProvider != "auto") {
            val pref = AiProvider.fromId(preferredVideoProvider)
            listOf(pref) + videoProviders.filter { it != pref }
        } else {
            videoProviders
        }

        val matchingSlots = orderedProviders.flatMap { prov ->
            orderSlots(allSlots.filter { AiProvider.fromId(it.provider) == prov }, today)
        }

        if (matchingSlots.isEmpty()) {
            return@withContext AmeliaVideoResult(
                statusText = "AI video generation uses Free Credits or Paid API keys (not unlimited free). Add a Luma, Hailuo, fal.ai, Replicate, or Kling key in Settings → 60 API Key Slots.",
                isMissingKeyNotice = true
            )
        }

        var lastError = ""
        for (slot in matchingSlots) {
            val prov = AiProvider.fromId(slot.provider)
            val key = ApiKeyCrypto.decrypt(slot.apiKey)
            try {
                val result = submitVideoGeneration(prov, slot, key, cleanPrompt)
                apiKeySlotDao.markUsed(slot.slotIndex)
                return@withContext result
            } catch (q: QuotaLimitException) {
                apiKeySlotDao.markExhausted(slot.slotIndex, today, q.message ?: "Video credit limit")
                lastError = q.message ?: "Credit limit reached"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: "Video request failed"
            }
        }

        AmeliaVideoResult(
            statusText = "Couldn't start video generation right now ($lastError). Check your video API credits or key slot in Settings."
        )
    }

    /**
     * Searches animated GIFs using GIPHY or Tenor API key slots, or falls back to
     * free animated sticker/image search via Pollinations when no GIF key is stored.
     */
    suspend fun searchGifs(query: String): List<AmeliaGifItem> = withContext(Dispatchers.IO) {
        val clean = query.trim().ifBlank { "happy cute wave" }
        val allSlots = apiKeySlotDao.getAllSlotsOnce()
            .filter { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }

        // 1. Try GIPHY key slots
        val giphySlot = allSlots.firstOrNull { AiProvider.fromId(it.provider) == AiProvider.GIPHY }
        if (giphySlot != null) {
            val key = ApiKeyCrypto.decrypt(giphySlot.apiKey)
            val items = runCatching { fetchGiphyGifs(key, clean) }.getOrDefault(emptyList())
            if (items.isNotEmpty()) {
                apiKeySlotDao.markUsed(giphySlot.slotIndex)
                return@withContext items
            }
        }

        // 2. Try Tenor key slots
        val tenorSlot = allSlots.firstOrNull { AiProvider.fromId(it.provider) == AiProvider.TENOR }
        if (tenorSlot != null) {
            val key = ApiKeyCrypto.decrypt(tenorSlot.apiKey)
            val items = runCatching { fetchTenorGifs(key, clean) }.getOrDefault(emptyList())
            if (items.isNotEmpty()) {
                apiKeySlotDao.markUsed(tenorSlot.slotIndex)
                return@withContext items
            }
        }

        // 3. Zero-key free sticker/visual reaction cards via Pollinations so GIF picker is always useful!
        val encodedBase = URLEncoder.encode(clean, "UTF-8")
        listOf(
            "cute animated sticker style",
            "anime chibi expression",
            "neon glowing reaction art",
            "pastel kawaii illustration"
        ).mapIndexed { idx, style ->
            val fullPrompt = URLEncoder.encode("$clean, $style", "UTF-8")
            val url = "https://image.pollinations.ai/prompt/$fullPrompt?width=384&height=384&nologo=true&seed=${100 + idx}"
            AmeliaGifItem(
                title = "$clean · Reaction #${idx + 1}",
                previewUrl = url,
                fullUrl = url,
                source = "Pollinations Free (Add GIPHY/Tenor key for GIFs)"
            )
        }
    }

    private fun downloadPollinationsImage(context: Context, prompt: String): AmeliaImageResult? {
        return try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val seed = (System.currentTimeMillis() % 100_000L).toInt()
            val url = "https://image.pollinations.ai/prompt/$encoded?width=768&height=768&nologo=true&seed=$seed"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AmeliaAndroid/5.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size < 1024) return null
                val mime = resp.header("Content-Type") ?: "image/jpeg"
                val uri = saveLocalImage(context, bytes, mime)
                AmeliaImageResult(
                    imageUri = uri,
                    caption = "Here is your free picture: $prompt",
                    modelUsed = "Pollinations · Free"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun callElevenLabsTts(
        apiKey: String,
        baseUrl: String,
        modelId: String,
        voiceId: String,
        text: String
    ): Pair<ByteArray, String> {
        val cleanBase = baseUrl.trimEnd('/')
        val url = if (cleanBase.endsWith(voiceId)) cleanBase else "$cleanBase/$voiceId"
        val body = JSONObject()
            .put("text", text)
            .put("model_id", modelId)
            .put(
                "voice_settings",
                JSONObject().put("stability", 0.5).put("similarity_boost", 0.75)
            )
        val req = Request.Builder()
            .url(url)
            .header("xi-api-key", apiKey)
            .header("Accept", "audio/mpeg")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("ElevenLabs credits limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("ElevenLabs HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty audio")
            return bytes to "audio/mpeg"
        }
    }

    private fun callCartesiaTts(
        apiKey: String,
        baseUrl: String,
        modelId: String,
        text: String
    ): Pair<ByteArray, String> {
        val body = JSONObject()
            .put("model_id", modelId)
            .put("transcript", text)
            .put("voice", JSONObject().put("mode", "id").put("id", "a0e99841-438c-4a64-b679-ae501e7d6091"))
            .put(
                "output_format",
                JSONObject().put("container", "mp3").put("bit_rate", 128000).put("sample_rate", 44100)
            )
        val req = Request.Builder()
            .url(baseUrl)
            .header("X-API-Key", apiKey)
            .header("Cartesia-Version", "2024-06-10")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("Cartesia limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("Cartesia HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty audio")
            return bytes to "audio/mpeg"
        }
    }

    private fun callFishAudioTts(
        apiKey: String,
        baseUrl: String,
        text: String
    ): Pair<ByteArray, String> {
        val body = JSONObject()
            .put("text", text)
            .put("format", "mp3")
        val req = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("Fish Audio limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("Fish Audio HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty audio")
            return bytes to "audio/mpeg"
        }
    }

    private fun callCloudflareImage(apiKey: String, baseUrl: String, prompt: String): Pair<ByteArray, String> {
        if (baseUrl.contains("ACCOUNT_ID") || baseUrl.isBlank()) {
            throw IllegalStateException("Set your Cloudflare Account ID in the endpoint URL")
        }
        val body = JSONObject().put("prompt", prompt)
        val req = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("Cloudflare limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("Cloudflare HTTP ${resp.code}")
            val contentType = resp.header("Content-Type").orEmpty()
            return if (contentType.contains("application/json")) {
                val obj = JSONObject(resp.body?.string().orEmpty())
                val b64 = obj.optJSONObject("result")?.optString("image").orEmpty()
                Base64.decode(b64, Base64.DEFAULT) to "image/jpeg"
            } else {
                (resp.body?.bytes() ?: throw IllegalStateException("Empty image")) to "image/png"
            }
        }
    }

    private fun callHuggingFaceImage(apiKey: String, modelId: String, prompt: String): Pair<ByteArray, String> {
        val url = "https://router.huggingface.co/hf-inference/models/$modelId"
        val body = JSONObject().put("inputs", prompt)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("HF image limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("HF HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty image")
            return bytes to (resp.header("Content-Type") ?: "image/jpeg")
        }
    }

    private fun callStabilityImage(apiKey: String, baseUrl: String, prompt: String): Pair<ByteArray, String> {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("prompt", prompt)
            .addFormDataPart("output_format", "jpeg")
            .build()
        val req = Request.Builder()
            .url(baseUrl)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "image/*")
            .post(multipart)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("Stability credits limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("Stability HTTP ${resp.code}")
            return (resp.body?.bytes() ?: throw IllegalStateException("Empty image")) to "image/jpeg"
        }
    }

    private fun callFalImage(apiKey: String, baseUrl: String, prompt: String): Pair<ByteArray, String> {
        val syncUrl = baseUrl.replace("https://queue.fal.run/", "https://fal.run/")
        val body = JSONObject().put("prompt", prompt)
        val req = Request.Builder()
            .url(syncUrl)
            .header("Authorization", "Key $apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("fal.ai limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("fal.ai HTTP ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val imgUrl = obj.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
            if (imgUrl.isBlank()) throw IllegalStateException("No image URL returned")
            val dl = Request.Builder().url(imgUrl).get().build()
            httpClient.newCall(dl).execute().use { imgResp ->
                val bytes = imgResp.body?.bytes() ?: throw IllegalStateException("Empty image")
                return bytes to (imgResp.header("Content-Type") ?: "image/jpeg")
            }
        }
    }

    private fun callReplicateImage(apiKey: String, modelId: String, prompt: String): Pair<ByteArray, String> {
        val url = "https://api.replicate.com/v1/models/$modelId/predictions"
        val body = JSONObject().put("input", JSONObject().put("prompt", prompt))
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("Prefer", "wait")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 429 || resp.code == 402) throw QuotaLimitException("Replicate limit (${resp.code})")
            if (!resp.isSuccessful) throw IllegalStateException("Replicate HTTP ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val output = obj.opt("output")
            val imgUrl = when (output) {
                is JSONArray -> output.optString(0)
                is String -> output
                else -> ""
            }
            if (imgUrl.isBlank()) throw IllegalStateException("Replicate returned pending job")
            httpClient.newCall(Request.Builder().url(imgUrl).get().build()).execute().use { imgResp ->
                val bytes = imgResp.body?.bytes() ?: throw IllegalStateException("Empty image")
                return bytes to (imgResp.header("Content-Type") ?: "image/png")
            }
        }
    }

    private fun submitVideoGeneration(
        provider: AiProvider,
        slot: ApiKeySlotEntity,
        apiKey: String,
        prompt: String
    ): AmeliaVideoResult {
        val url = slot.baseUrl.ifBlank { provider.defaultBaseUrl }
        val payload = when (provider) {
            AiProvider.LUMA -> JSONObject().put("prompt", prompt).put("model", slot.modelName.ifBlank { "ray-2" })
            AiProvider.HAILUO -> JSONObject().put("prompt", prompt).put("model", slot.modelName.ifBlank { "video-01" })
            AiProvider.KLING -> JSONObject().put("prompt", prompt).put("model_name", slot.modelName.ifBlank { "kling-v1-6" })
            AiProvider.REPLICATE -> JSONObject().put("input", JSONObject().put("prompt", prompt))
            else -> JSONObject().put("prompt", prompt)
        }
        val finalUrl = if (provider == AiProvider.REPLICATE && !url.endsWith("/predictions")) {
            val m = slot.modelName.ifBlank { "minimax/video-01" }
            "https://api.replicate.com/v1/models/$m/predictions"
        } else {
            url
        }
        val authHeader = if (provider == AiProvider.FAL_AI) "Key $apiKey" else "Bearer $apiKey"
        val req = Request.Builder()
            .url(finalUrl)
            .header("Authorization", authHeader)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 429 || resp.code == 402) {
                throw QuotaLimitException("${provider.displayName} credit limit (${resp.code})")
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("${provider.displayName} HTTP ${resp.code}: ${raw.take(100)}")
            }
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            val directVideoUrl = obj?.optJSONObject("video")?.optString("url")
                ?.ifBlank { obj.optJSONObject("assets")?.optString("video") }
                ?.ifBlank { obj.optString("video_url") }
                ?.takeIf { it.startsWith("http") }
            val jobId = obj?.optString("id")
                ?.ifBlank { obj.optString("request_id") }
                ?.ifBlank { obj.optString("task_id") }
                .orEmpty()

            val msg = if (directVideoUrl != null) {
                "Your video is ready via ${provider.displayName}!"
            } else {
                "Video job submitted to ${provider.displayName} (${provider.pricingTier.badgeText})${if (jobId.isNotBlank()) " · ID: $jobId" else ""}. Render takes 30–90s on the provider dashboard."
            }
            return AmeliaVideoResult(
                videoUrl = directVideoUrl,
                statusText = msg,
                modelUsed = "${provider.displayName} · Slot #${slot.slotIndex}"
            )
        }
    }

    private fun fetchGiphyGifs(apiKey: String, query: String): List<AmeliaGifItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.giphy.com/v1/gifs/search?api_key=$apiKey&q=$q&limit=8&rating=pg"
        httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return emptyList()
            val out = mutableListOf<AmeliaGifItem>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val images = item.optJSONObject("images") ?: continue
                val preview = images.optJSONObject("fixed_width")?.optString("url").orEmpty()
                val full = images.optJSONObject("downsized_medium")?.optString("url").orEmpty().ifBlank { preview }
                if (preview.isNotBlank()) {
                    out.add(AmeliaGifItem(item.optString("title").ifBlank { query }, preview, full, "GIPHY"))
                }
            }
            return out
        }
    }

    private fun fetchTenorGifs(apiKey: String, query: String): List<AmeliaGifItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://tenor.googleapis.com/v2/search?q=$q&key=$apiKey&limit=8&contentfilter=medium"
        httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<AmeliaGifItem>()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val formats = item.optJSONObject("media_formats") ?: continue
                val preview = formats.optJSONObject("tinygif")?.optString("url").orEmpty()
                val full = formats.optJSONObject("gif")?.optString("url").orEmpty().ifBlank { preview }
                if (preview.isNotBlank()) {
                    out.add(AmeliaGifItem(item.optString("content_description").ifBlank { query }, preview, full, "Tenor"))
                }
            }
            return out
        }
    }

    private fun callGeminiTtsApi(apiKey: String, text: String, voiceName: String): ByteArray {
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
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429 || response.code == 402 ||
                (response.code == 403 && bodyStr.contains("quota", ignoreCase = true))
            ) {
                throw QuotaLimitException("Voice quota limit (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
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

    private fun callGeminiImageApi(apiKey: String, modelId: String, prompt: String): Triple<ByteArray, String, String> {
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
                JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
            )
        }

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429 || response.code == 402 ||
                (response.code == 403 && bodyStr.contains("quota", ignoreCase = true))
            ) {
                throw QuotaLimitException("Image quota limit (${response.code})")
            }
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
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

    private fun saveLocalImage(context: Context, bytes: ByteArray, mime: String): String {
        val dir = File(context.filesDir, "amelia_images").apply { mkdirs() }
        val ext = when {
            mime.contains("gif") -> "gif"
            mime.contains("webp") -> "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> "png"
        }
        val outFile = File(dir, "amelia_img_${System.currentTimeMillis()}.$ext")
        outFile.writeBytes(bytes)
        return Uri.fromFile(outFile).toString()
    }

    private fun orderSlots(slots: List<ApiKeySlotEntity>, today: String): List<ApiKeySlotEntity> {
        return (slots.filter { it.dailyExhaustedDate != today } +
            slots.filter { it.dailyExhaustedDate == today }).distinctBy { it.slotIndex }
    }

    private class QuotaLimitException(message: String) : Exception(message)
}
