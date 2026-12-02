package com.amelia.ai.data.ai

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val isOpenAiCompatible: Boolean
) {
    GEMINI(
        id = "GEMINI",
        displayName = "Gemini (Free)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        isOpenAiCompatible = false
    ),
    OPENROUTER(
        id = "OPENROUTER",
        displayName = "OpenRouter (Free)",
        defaultBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
        isOpenAiCompatible = true
    ),
    GROQ(
        id = "GROQ",
        displayName = "Groq (Free)",
        defaultBaseUrl = "https://api.groq.com/openai/v1/chat/completions",
        isOpenAiCompatible = true
    ),
    HUGGINGFACE(
        id = "HUGGINGFACE",
        displayName = "Hugging Face (Free)",
        defaultBaseUrl = "https://router.huggingface.co/v1/chat/completions",
        isOpenAiCompatible = true
    ),
    CUSTOM_OPENAI(
        id = "CUSTOM_OPENAI",
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions",
        isOpenAiCompatible = true
    );

    companion object {
        fun fromId(raw: String): AiProvider {
            val upper = raw.trim().uppercase()
            return when {
                upper.contains("GEMINI") || upper.contains("GOOGLE") || upper.contains("GEMMA") -> GEMINI
                upper.contains("OPENROUTER") || upper.contains("ROUTER") -> OPENROUTER
                upper.contains("GROQ") -> GROQ
                upper.contains("HUGGING") || upper == "HF" -> HUGGINGFACE
                upper.contains("CUSTOM") || upper.contains("OPENAI") -> CUSTOM_OPENAI
                else -> GEMINI
            }
        }

        fun detectFromKey(apiKey: String): AiProvider {
            val trimmed = apiKey.trim()
            return when {
                trimmed.startsWith("AIza") -> GEMINI
                trimmed.startsWith("sk-or-") -> OPENROUTER
                trimmed.startsWith("gsk_") -> GROQ
                trimmed.startsWith("hf_") -> HUGGINGFACE
                else -> CUSTOM_OPENAI
            }
        }
    }
}

data class AiModelOption(
    val provider: AiProvider,
    val modelId: String,
    val shortPillLabel: String,
    val displayName: String,
    val supportsVision: Boolean = false,
    val badge: String = "Free",
    val customBaseUrl: String? = null
)

object ModelCatalog {
    val builtInModels: List<AiModelOption> = listOf(
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.5-flash",
            shortPillLabel = "3.5-flash",
            displayName = "Gemini Flash (Fast & Vision)",
            supportsVision = true,
            badge = "Vision · Free"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.5-flash-lite",
            shortPillLabel = "flash-lite",
            displayName = "Gemini Flash-Lite",
            supportsVision = true,
            badge = "Ultra Fast · Free"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.0-flash",
            shortPillLabel = "2.0-flash",
            displayName = "Gemini 2.0 Flash",
            supportsVision = true,
            badge = "Vision · Free"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemma-3-27b-it",
            shortPillLabel = "gemma-3-27b",
            displayName = "Gemma 3 27B",
            supportsVision = false,
            badge = "Open · Free"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemma-3-12b-it",
            shortPillLabel = "gemma-3-12b",
            displayName = "Gemma 3 12B",
            supportsVision = false,
            badge = "Light · Free"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "google/gemma-3-27b-it:free",
            shortPillLabel = "or-gemma-27b",
            displayName = "OpenRouter · Gemma 3 27B",
            supportsVision = false,
            badge = "OpenRouter · Free"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "meta-llama/llama-3.3-70b-instruct:free",
            shortPillLabel = "or-llama-70b",
            displayName = "OpenRouter · Llama 3.3 70B",
            supportsVision = false,
            badge = "OpenRouter · Free"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "qwen/qwen-2.5-72b-instruct:free",
            shortPillLabel = "or-qwen-72b",
            displayName = "OpenRouter · Qwen 2.5 72B",
            supportsVision = false,
            badge = "OpenRouter · Free"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "deepseek/deepseek-r1:free",
            shortPillLabel = "or-deepseek",
            displayName = "OpenRouter · DeepSeek R1",
            supportsVision = false,
            badge = "OpenRouter · Free"
        ),
        AiModelOption(
            provider = AiProvider.GROQ,
            modelId = "llama-3.3-70b-versatile",
            shortPillLabel = "groq-llama-70b",
            displayName = "Groq · Llama 3.3 70B",
            supportsVision = false,
            badge = "Groq · Free"
        ),
        AiModelOption(
            provider = AiProvider.GROQ,
            modelId = "llama-3.1-8b-instant",
            shortPillLabel = "groq-8b",
            displayName = "Groq · Llama 3.1 8B Instant",
            supportsVision = false,
            badge = "Groq · Instant"
        ),
        AiModelOption(
            provider = AiProvider.GROQ,
            modelId = "gemma2-9b-it",
            shortPillLabel = "groq-gemma2",
            displayName = "Groq · Gemma 2 9B",
            supportsVision = false,
            badge = "Groq · Free"
        ),
        AiModelOption(
            provider = AiProvider.GROQ,
            modelId = "meta-llama/llama-4-scout-17b-16e-instruct",
            shortPillLabel = "groq-vision",
            displayName = "Groq · Llama 4 Scout Vision",
            supportsVision = true,
            badge = "Groq · Vision"
        ),
        AiModelOption(
            provider = AiProvider.HUGGINGFACE,
            modelId = "meta-llama/Llama-3.3-70B-Instruct",
            shortPillLabel = "hf-llama-70b",
            displayName = "Hugging Face · Llama 3.3 70B",
            supportsVision = false,
            badge = "HF · Free"
        ),
        AiModelOption(
            provider = AiProvider.HUGGINGFACE,
            modelId = "Qwen/Qwen2.5-72B-Instruct",
            shortPillLabel = "hf-qwen-72b",
            displayName = "Hugging Face · Qwen 2.5 72B",
            supportsVision = false,
            badge = "HF · Free"
        ),
        AiModelOption(
            provider = AiProvider.HUGGINGFACE,
            modelId = "google/gemma-2-27b-it",
            shortPillLabel = "hf-gemma-27b",
            displayName = "Hugging Face · Gemma 2 27B",
            supportsVision = false,
            badge = "HF · Free"
        )
    )

    fun defaultModelFor(provider: AiProvider): String =
        builtInModels.firstOrNull { it.provider == provider }?.modelId ?: "gemini-2.5-flash"

    fun shortLabelFor(modelId: String): String {
        builtInModels.firstOrNull { it.modelId.equals(modelId, ignoreCase = true) }?.let {
            return it.shortPillLabel
        }
        val clean = modelId.substringAfterLast("/").removeSuffix(":free")
        return if (clean.length > 14) clean.take(14) else clean
    }
}
