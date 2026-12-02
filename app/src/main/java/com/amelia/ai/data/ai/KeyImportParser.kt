package com.amelia.ai.data.ai

import com.amelia.ai.data.local.ApiKeySlotEntity
import org.json.JSONArray
import org.json.JSONObject

data class KeyImportResult(
    val slots: List<ApiKeySlotEntity>,
    val summary: String
)

object KeyImportParser {
    const val MAX_SLOTS = 60

    fun parseJson(rawJson: String, startSlotIndex: Int = 1): KeyImportResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return KeyImportResult(emptyList(), "The file was empty.")
        }

        val collected = mutableListOf<ApiKeySlotEntity>()
        var nextSlot = startSlotIndex.coerceIn(1, MAX_SLOTS)

        fun addEntry(
            apiKey: String,
            providerRaw: String?,
            modelRaw: String?,
            baseUrlRaw: String?,
            labelRaw: String?
        ) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank() || nextSlot > MAX_SLOTS) return

            val provider = if (!providerRaw.isNullOrBlank()) {
                AiProvider.fromId(providerRaw)
            } else {
                AiProvider.detectFromKey(cleanKey)
            }

            val baseUrl = baseUrlRaw?.trim()?.takeIf { it.isNotBlank() } ?: provider.defaultBaseUrl
            val modelName = modelRaw?.trim()?.takeIf { it.isNotBlank() } ?: ModelCatalog.defaultModelFor(provider)
            val label = labelRaw?.trim()?.takeIf { it.isNotBlank() } ?: "${provider.displayName.substringBefore(" ")} #$nextSlot"

            collected.add(
                ApiKeySlotEntity(
                    slotIndex = nextSlot,
                    label = label,
                    provider = provider.id,
                    apiKey = cleanKey,
                    baseUrl = baseUrl,
                    modelName = modelName,
                    dailyExhaustedDate = "",
                    usageCount = 0,
                    lastError = "",
                    isEnabled = true
                )
            )
            nextSlot++
        }

        fun parseObjectItem(obj: JSONObject, fallbackProvider: String? = null) {
            val key = obj.optString("apiKey")
                .ifBlank { obj.optString("api_key") }
                .ifBlank { obj.optString("key") }
                .ifBlank { obj.optString("token") }
            val provider = obj.optString("provider")
                .ifBlank { obj.optString("service") }
                .ifBlank { fallbackProvider ?: "" }
            val model = obj.optString("model")
                .ifBlank { obj.optString("modelName") }
                .ifBlank { obj.optString("model_name") }
            val baseUrl = obj.optString("baseUrl")
                .ifBlank { obj.optString("base_url") }
                .ifBlank { obj.optString("endpoint") }
                .ifBlank { obj.optString("url") }
            val label = obj.optString("label")
                .ifBlank { obj.optString("name") }
            addEntry(key, provider, model, baseUrl, label)
        }

        fun parseArray(arr: JSONArray, fallbackProvider: String? = null) {
            for (i in 0 until arr.length()) {
                if (nextSlot > MAX_SLOTS) break
                val item = arr.opt(i)
                when (item) {
                    is String -> addEntry(item, fallbackProvider, null, null, null)
                    is JSONObject -> parseObjectItem(item, fallbackProvider)
                }
            }
        }

        if (trimmed.startsWith("[")) {
            parseArray(JSONArray(trimmed))
        } else {
            val root = JSONObject(trimmed)
            val keysArray = root.optJSONArray("keys")
                ?: root.optJSONArray("apiKeys")
                ?: root.optJSONArray("slots")
                ?: root.optJSONArray("providers")

            if (keysArray != null) {
                parseArray(keysArray)
            } else {
                val iter = root.keys()
                while (iter.hasNext() && nextSlot <= MAX_SLOTS) {
                    val keyName = iter.next()
                    val value = root.opt(keyName)
                    when (value) {
                        is JSONArray -> parseArray(value, fallbackProvider = keyName)
                        is JSONObject -> {
                            val nestedKeys = value.optJSONArray("keys") ?: value.optJSONArray("apiKeys")
                            val nestedModel = value.optString("model").ifBlank { value.optString("modelName") }
                            val nestedUrl = value.optString("baseUrl").ifBlank { value.optString("endpoint") }.ifBlank { value.optString("url") }
                            if (nestedKeys != null) {
                                for (j in 0 until nestedKeys.length()) {
                                    if (nextSlot > MAX_SLOTS) break
                                    val entry = nestedKeys.opt(j)
                                    if (entry is String) {
                                        addEntry(entry, keyName, nestedModel, nestedUrl, "$keyName #${j + 1}")
                                    } else if (entry is JSONObject) {
                                        parseObjectItem(entry, fallbackProvider = keyName)
                                    }
                                }
                            } else {
                                parseObjectItem(value, fallbackProvider = keyName)
                            }
                        }
                        is String -> addEntry(value, keyName, null, null, keyName)
                    }
                }
            }
        }

        val providerCount = collected.map { it.provider }.distinct().size
        val summary = if (collected.isEmpty()) {
            "No valid API keys were found in that JSON file."
        } else {
            "Imported ${collected.size} key slot${if (collected.size == 1) "" else "s"} across $providerCount provider${if (providerCount == 1) "" else "s"}."
        }
        return KeyImportResult(collected, summary)
    }

    val sampleJsonGuide: String = """
{
  "keys": [
    {
      "label": "Gemini Main",
      "provider": "gemini",
      "key": "AIzaYourFreeGeminiKey1",
      "model": "gemini-2.5-flash"
    },
    {
      "label": "Groq Fast",
      "provider": "groq",
      "key": "gsk_YourFreeGroqKey",
      "baseUrl": "https://api.groq.com/openai/v1/chat/completions",
      "model": "llama-3.3-70b-versatile"
    },
    {
      "label": "OpenRouter Free",
      "provider": "openrouter",
      "key": "sk-or-YourFreeKey",
      "baseUrl": "https://openrouter.ai/api/v1/chat/completions",
      "model": "google/gemma-3-27b-it:free"
    },
    {
      "label": "Hugging Face",
      "provider": "huggingface",
      "key": "hf_YourFreeToken",
      "baseUrl": "https://router.huggingface.co/v1/chat/completions",
      "model": "meta-llama/Llama-3.3-70B-Instruct"
    }
  ]
}
    """.trimIndent()
}
