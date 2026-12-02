package com.amelia.ai.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.amelia.ai.data.local.ChatMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "FirebaseAiLogicClient"

/**
 * Native Firebase AI Logic client (no raw API keys in code, APK, or GitHub).
 * Authenticates via Firebase App Check and supports:
 * - Streaming & multimodal chat (`gemini-3.8-flash`, `gemini-3.5-flash-lite`, `gemini-4-argon`)
 * - Runtime AI image generation (`gemini-nano-banana-2.1`)
 * - Native Gemini TTS voice synthesis (`gemini-3.1-flash-tts-preview`)
 */
class FirebaseAiLogicClient {

    private val imageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val ttsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    private fun createChatModel(modelName: String, systemPrompt: String): GenerativeModel {
        val safeModel = when (modelName.trim()) {
            "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon" -> modelName.trim()
            else -> DEFAULT_CHAT_MODEL
        }
        return Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = generationConfig {
                temperature = 0.85f
                maxOutputTokens = 1024
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    suspend fun generateReply(
        modelName: String,
        systemPrompt: String,
        recentMessages: List<ChatMessageEntity>,
        userMessage: String,
        imageBitmap: Bitmap? = null,
        onPartialText: ((String) -> Unit)? = null
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val setup = FirebaseSetupTracker.status.value
        if (!setup.canUseNativeFirebaseGemini) {
            return@withContext Result.failure(IllegalStateException(setup.detailMessage))
        }

        val resolvedModel = when (modelName.trim()) {
            "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon" -> modelName.trim()
            else -> DEFAULT_CHAT_MODEL
        }

        try {
            val model = createChatModel(resolvedModel, systemPrompt)
            val history = buildHistory(recentMessages)
            val promptContent = content("user") {
                if (imageBitmap != null) {
                    image(imageBitmap)
                }
                text(userMessage)
            }

            val finalText = withTimeout(60_000L) {
                val chat = model.startChat(history = history)
                if (onPartialText != null) {
                    val acc = StringBuilder()
                    chat.sendMessageStream(promptContent).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            acc.append(piece)
                            onPartialText(acc.toString())
                        }
                    }
                    acc.toString()
                } else {
                    chat.sendMessage(promptContent).text.orEmpty()
                }
            }

            if (finalText.isBlank()) {
                Result.failure(IllegalStateException("Firebase Gemini returned an empty response."))
            } else {
                Result.success(finalText to resolvedModel)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase Gemini generation timed out", e)
            Result.failure(IllegalStateException("Firebase Gemini timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Gemini generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateImage(
        context: Context,
        prompt: String
    ): Result<AmeliaImageResult> = withContext(Dispatchers.IO) {
        val setup = FirebaseSetupTracker.status.value
        if (!setup.canUseNativeFirebaseGemini) {
            return@withContext Result.failure(IllegalStateException(setup.detailMessage))
        }

        try {
            val bitmap = withTimeout(60_000L) {
                val response = imageModel.generateContent(prompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            } ?: return@withContext Result.failure(
                IllegalStateException("Firebase Gemini did not return an image for that prompt.")
            )

            val dir = File(context.filesDir, "amelia_images").apply { mkdirs() }
            val outFile = File(dir, "amelia_fb_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }

            Result.success(
                AmeliaImageResult(
                    imageUri = Uri.fromFile(outFile).toString(),
                    caption = "Here is your picture: $prompt",
                    modelUsed = DEFAULT_IMAGE_MODEL
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeVoicePcm(
        text: String,
        voiceName: String = "Aoede"
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val setup = FirebaseSetupTracker.status.value
        if (!setup.canUseNativeFirebaseGemini) {
            return@withContext Result.failure(IllegalStateException(setup.detailMessage))
        }

        try {
            val prompt = "Speak the following reply warmly and naturally as Amelia in voice style $voiceName: $text"
            val audioBytes = withTimeout(45_000L) {
                val response = ttsModel.generateContent(prompt)
                val inlinePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
                inlinePart?.inlineData
            }
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                Result.success(audioBytes)
            } else {
                Result.failure(IllegalStateException("Firebase TTS returned no audio data."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase TTS timed out", e)
            Result.failure(IllegalStateException("Voice generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase TTS failed", e)
            Result.failure(e)
        }
    }

    private fun buildHistory(recentMessages: List<ChatMessageEntity>): List<Content> {
        val result = mutableListOf<Content>()
        var lastRole: String? = null
        recentMessages.takeLast(6).forEach { msg ->
            val role = if (msg.role == "user") "user" else "model"
            val snippet = msg.content.take(900).trim()
            if (snippet.isNotBlank() && role != lastRole) {
                if (result.isEmpty() && role != "user") return@forEach
                result.add(content(role) { text(snippet) })
                lastRole = role
            }
        }
        if (lastRole == "user" && result.isNotEmpty()) {
            result.removeAt(result.lastIndex)
        }
        return result
    }

    companion object {
        const val DEFAULT_CHAT_MODEL = "gemini-3.8-flash"
        const val DEFAULT_LITE_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_PRO_MODEL = "gemini-4-argon"
        const val DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1"
        const val DEFAULT_TTS_MODEL = "gemini-3.1-flash-tts-preview"
    }
}
