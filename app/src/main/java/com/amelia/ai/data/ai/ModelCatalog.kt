package com.amelia.ai.data.ai

enum class ProviderCategory(val label: String) {
    CHAT("Chat / Brain"),
    VOICE_TTS("Voice / TTS"),
    IMAGE("Image"),
    VIDEO("Video"),
    GIF_MEDIA("GIFs & Media")
}

enum class ModelJob(val displayName: String, val subtitle: String) {
    TALKING("Chat & Talking", "Warm everyday conversation · shares main memory"),
    CODING("Coding & Logic", "HTML, Kotlin, debugging & deep reasoning"),
    VOICE_TTS("Voice & TTS", "Natural spoken voice messages & live calls"),
    IMAGE("Image Generating", "Create pictures from text prompts"),
    VIDEO("Video Generating", "Short AI video clips (free credits or paid APIs)"),
    GIF_MEDIA("GIFs & Media", "Animated GIFs & expressive reactions")
}

enum class PricingTier(val badgeText: String) {
    FREE("Free"),
    FREE_CREDITS("Free credits"),
    PAID("Paid")
}

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val isOpenAiCompatible: Boolean,
    val category: ProviderCategory,
    val pricingTier: PricingTier,
    val requiresApiKey: Boolean = true
) {
    FIREBASE_GEMINI(
        id = "FIREBASE_GEMINI",
        displayName = "Firebase Gemini (Native)",
        defaultBaseUrl = "firebase://ai-logic",
        isOpenAiCompatible = false,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE,
        requiresApiKey = false
    ),
    GEMINI(
        id = "GEMINI",
        displayName = "Gemini API Key",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        isOpenAiCompatible = false,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE
    ),
    OPENROUTER(
        id = "OPENROUTER",
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE
    ),
    DEEPSEEK(
        id = "DEEPSEEK",
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    GROQ(
        id = "GROQ",
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE
    ),
    MISTRAL(
        id = "MISTRAL",
        displayName = "Mistral AI",
        defaultBaseUrl = "https://api.mistral.ai/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE
    ),
    TOGETHER(
        id = "TOGETHER",
        displayName = "Together AI",
        defaultBaseUrl = "https://api.together.xyz/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    HUGGINGFACE(
        id = "HUGGINGFACE",
        displayName = "Hugging Face",
        defaultBaseUrl = "https://router.huggingface.co/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE
    ),
    CUSTOM_OPENAI(
        id = "CUSTOM_OPENAI",
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions",
        isOpenAiCompatible = true,
        category = ProviderCategory.CHAT,
        pricingTier = PricingTier.FREE_CREDITS
    ),

    // Voice / TTS providers
    ELEVENLABS(
        id = "ELEVENLABS",
        displayName = "ElevenLabs TTS",
        defaultBaseUrl = "https://api.elevenlabs.io/v1/text-to-speech",
        isOpenAiCompatible = false,
        category = ProviderCategory.VOICE_TTS,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    CARTESIA(
        id = "CARTESIA",
        displayName = "Cartesia Sonic TTS",
        defaultBaseUrl = "https://api.cartesia.ai/tts/bytes",
        isOpenAiCompatible = false,
        category = ProviderCategory.VOICE_TTS,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    FISH_AUDIO(
        id = "FISH_AUDIO",
        displayName = "Fish Audio TTS",
        defaultBaseUrl = "https://api.fish.audio/v1/tts",
        isOpenAiCompatible = false,
        category = ProviderCategory.VOICE_TTS,
        pricingTier = PricingTier.FREE_CREDITS
    ),

    // Image providers
    POLLINATIONS(
        id = "POLLINATIONS",
        displayName = "Pollinations (Free Pictures)",
        defaultBaseUrl = "https://image.pollinations.ai/prompt",
        isOpenAiCompatible = false,
        category = ProviderCategory.IMAGE,
        pricingTier = PricingTier.FREE,
        requiresApiKey = false
    ),
    CLOUDFLARE_AI(
        id = "CLOUDFLARE_AI",
        displayName = "Cloudflare Workers AI",
        defaultBaseUrl = "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/run/@cf/black-forest-labs/flux-1-schnell",
        isOpenAiCompatible = false,
        category = ProviderCategory.IMAGE,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    STABILITY(
        id = "STABILITY",
        displayName = "Stability AI",
        defaultBaseUrl = "https://api.stability.ai/v2beta/stable-image/generate/core",
        isOpenAiCompatible = false,
        category = ProviderCategory.IMAGE,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    REPLICATE(
        id = "REPLICATE",
        displayName = "Replicate",
        defaultBaseUrl = "https://api.replicate.com/v1/models",
        isOpenAiCompatible = false,
        category = ProviderCategory.IMAGE,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    FAL_AI(
        id = "FAL_AI",
        displayName = "fal.ai",
        defaultBaseUrl = "https://queue.fal.run/fal-ai/flux/schnell",
        isOpenAiCompatible = false,
        category = ProviderCategory.IMAGE,
        pricingTier = PricingTier.FREE_CREDITS
    ),

    // Video providers (honestly labeled Free credits / Paid — never unlimited free)
    KLING(
        id = "KLING",
        displayName = "Kling AI Video",
        defaultBaseUrl = "https://api.klingai.com/v1/videos/text2video",
        isOpenAiCompatible = false,
        category = ProviderCategory.VIDEO,
        pricingTier = PricingTier.PAID
    ),
    LUMA(
        id = "LUMA",
        displayName = "Luma Dream Machine",
        defaultBaseUrl = "https://api.lumalabs.ai/dream-machine/v1/generations",
        isOpenAiCompatible = false,
        category = ProviderCategory.VIDEO,
        pricingTier = PricingTier.FREE_CREDITS
    ),
    HAILUO(
        id = "HAILUO",
        displayName = "Hailuo / MiniMax Video",
        defaultBaseUrl = "https://api.minimaxi.chat/v1/video_generation",
        isOpenAiCompatible = false,
        category = ProviderCategory.VIDEO,
        pricingTier = PricingTier.FREE_CREDITS
    ),

    // GIF & Media providers
    GIPHY(
        id = "GIPHY",
        displayName = "GIPHY GIFs",
        defaultBaseUrl = "https://api.giphy.com/v1/gifs/search",
        isOpenAiCompatible = false,
        category = ProviderCategory.GIF_MEDIA,
        pricingTier = PricingTier.FREE
    ),
    TENOR(
        id = "TENOR",
        displayName = "Tenor GIFs",
        defaultBaseUrl = "https://tenor.googleapis.com/v2/search",
        isOpenAiCompatible = false,
        category = ProviderCategory.GIF_MEDIA,
        pricingTier = PricingTier.FREE
    );

    companion object {
        val keySlotProviders: List<AiProvider>
            get() = entries.filter { it != FIREBASE_GEMINI && it != POLLINATIONS }

        fun fromId(raw: String): AiProvider {
            val upper = raw.trim().uppercase().replace("-", "_").replace(" ", "_")
            return when {
                upper == "FIREBASE_GEMINI" || upper.contains("FIREBASE") -> FIREBASE_GEMINI
                upper.contains("GEMINI") || upper.contains("GOOGLE") || upper.contains("GEMMA") -> GEMINI
                upper.contains("OPENROUTER") || upper.contains("ROUTER") -> OPENROUTER
                upper.contains("DEEPSEEK") -> DEEPSEEK
                upper.contains("GROQ") -> GROQ
                upper.contains("MISTRAL") -> MISTRAL
                upper.contains("TOGETHER") -> TOGETHER
                upper.contains("HUGGING") || upper == "HF" -> HUGGINGFACE
                upper.contains("ELEVEN") -> ELEVENLABS
                upper.contains("CARTESIA") -> CARTESIA
                upper.contains("FISH") -> FISH_AUDIO
                upper.contains("POLLINATION") -> POLLINATIONS
                upper.contains("CLOUDFLARE") || upper == "CF" -> CLOUDFLARE_AI
                upper.contains("STABILITY") || upper == "SD" -> STABILITY
                upper.contains("REPLICATE") -> REPLICATE
                upper.contains("FAL") -> FAL_AI
                upper.contains("KLING") -> KLING
                upper.contains("LUMA") -> LUMA
                upper.contains("HAILUO") || upper.contains("MINIMAX") -> HAILUO
                upper.contains("GIPHY") -> GIPHY
                upper.contains("TENOR") -> TENOR
                upper.contains("CUSTOM") || upper.contains("OPENAI") -> CUSTOM_OPENAI
                else -> CUSTOM_OPENAI
            }
        }

        fun detectFromKey(apiKey: String): AiProvider {
            val trimmed = apiKey.trim()
            return when {
                trimmed.startsWith("AIza") -> GEMINI
                trimmed.startsWith("sk-or-") -> OPENROUTER
                trimmed.startsWith("gsk_") -> GROQ
                trimmed.startsWith("hf_") -> HUGGINGFACE
                trimmed.startsWith("r8_") -> REPLICATE
                trimmed.startsWith("sk_") && trimmed.length >= 40 -> ELEVENLABS
                trimmed.startsWith("sk-ant-") || trimmed.startsWith("sk-") -> DEEPSEEK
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
    val job: ModelJob = ModelJob.TALKING,
    val pricingTier: PricingTier = provider.pricingTier,
    val supportsVision: Boolean = false,
    val badge: String = pricingTier.badgeText,
    val customBaseUrl: String? = null
)

data class ApiVoiceOption(
    val voiceId: String,
    val displayName: String,
    val style: String,
    val elevenLabsVoiceId: String = "EXAVITQu4vr4xnSDxMaL"
)

object ModelCatalog {
    val apiVoices: List<ApiVoiceOption> = listOf(
        ApiVoiceOption("Aoede", "Aoede", "Warm & friendly (Default)", "EXAVITQu4vr4xnSDxMaL"),
        ApiVoiceOption("Kore", "Kore", "Clear & expressive", "21m00Tcm4TlvDq8ikWAM"),
        ApiVoiceOption("Leda", "Leda", "Gentle & calm", "AZnzlk1XvdvUeBnXmlld"),
        ApiVoiceOption("Zephyr", "Zephyr", "Bright & lively", "MF3mGyEYCl7XYWbV9V6O"),
        ApiVoiceOption("Puck", "Puck", "Upbeat & casual", "TxGEqnHWrfWFTfGW9XjX"),
        ApiVoiceOption("Charon", "Charon", "Deep & steady", "VR6AewLTigWG4xSOukaG")
    )

    val builtInModels: List<AiModelOption> = listOf(
        // === CHAT & TALKING ===
        AiModelOption(
            provider = AiProvider.FIREBASE_GEMINI,
            modelId = "gemini-3.8-flash",
            shortPillLabel = "3.8-flash",
            displayName = "Firebase Gemini 3.8 Flash",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            supportsVision = true,
            badge = "Firebase · Native"
        ),
        AiModelOption(
            provider = AiProvider.FIREBASE_GEMINI,
            modelId = "gemini-3.5-flash-lite",
            shortPillLabel = "3.5-flash-lite",
            displayName = "Firebase Gemini 3.5 Flash-Lite",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            supportsVision = true,
            badge = "Firebase · Fast"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.5-flash",
            shortPillLabel = "2.5-flash",
            displayName = "Gemini 2.5 Flash (Key Slot)",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            supportsVision = true,
            badge = "Vision · Key Slot"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.5-flash-lite",
            shortPillLabel = "2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite (Key Slot)",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            supportsVision = true,
            badge = "Fast · Key Slot"
        ),
        AiModelOption(
            provider = AiProvider.GROQ,
            modelId = "llama-3.3-70b-versatile",
            shortPillLabel = "groq-70b",
            displayName = "Groq · Llama 3.3 70B",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            badge = "Ultra Fast"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "google/gemma-3-27b-it:free",
            shortPillLabel = "or-gemma-27b",
            displayName = "OpenRouter · Gemma 3 27B",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            badge = "OpenRouter"
        ),
        AiModelOption(
            provider = AiProvider.MISTRAL,
            modelId = "mistral-small-latest",
            shortPillLabel = "mistral-small",
            displayName = "Mistral Small",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            badge = "Mistral"
        ),
        AiModelOption(
            provider = AiProvider.TOGETHER,
            modelId = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            shortPillLabel = "together-70b",
            displayName = "Together · Llama 3.3 70B Turbo",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Together AI"
        ),
        AiModelOption(
            provider = AiProvider.HUGGINGFACE,
            modelId = "meta-llama/Llama-3.3-70B-Instruct",
            shortPillLabel = "hf-llama-70b",
            displayName = "Hugging Face · Llama 3.3 70B",
            job = ModelJob.TALKING,
            pricingTier = PricingTier.FREE,
            badge = "HF Router"
        ),

        // === CODING & LOGIC ===
        AiModelOption(
            provider = AiProvider.FIREBASE_GEMINI,
            modelId = "gemini-4-argon",
            shortPillLabel = "4-argon",
            displayName = "Firebase Gemini 4 Argon",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE,
            supportsVision = true,
            badge = "Deep Reasoning"
        ),
        AiModelOption(
            provider = AiProvider.DEEPSEEK,
            modelId = "deepseek-chat",
            shortPillLabel = "deepseek-v3",
            displayName = "DeepSeek V3 Chat",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Coding Pro"
        ),
        AiModelOption(
            provider = AiProvider.DEEPSEEK,
            modelId = "deepseek-reasoner",
            shortPillLabel = "deepseek-r1",
            displayName = "DeepSeek R1 Reasoner",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Logic & Math"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "deepseek/deepseek-r1:free",
            shortPillLabel = "or-deepseek-r1",
            displayName = "OpenRouter · DeepSeek R1",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE,
            badge = "Free Tier"
        ),
        AiModelOption(
            provider = AiProvider.OPENROUTER,
            modelId = "qwen/qwen-2.5-coder-32b-instruct:free",
            shortPillLabel = "qwen-coder",
            displayName = "OpenRouter · Qwen 2.5 Coder 32B",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE,
            badge = "HTML & Code"
        ),
        AiModelOption(
            provider = AiProvider.MISTRAL,
            modelId = "codestral-latest",
            shortPillLabel = "codestral",
            displayName = "Mistral Codestral",
            job = ModelJob.CODING,
            pricingTier = PricingTier.FREE,
            badge = "Code Specialist"
        ),

        // === VOICE & TTS ===
        AiModelOption(
            provider = AiProvider.FIREBASE_GEMINI,
            modelId = "gemini-3.1-flash-tts-preview",
            shortPillLabel = "fb-voice",
            displayName = "Firebase Gemini Native Voice",
            job = ModelJob.VOICE_TTS,
            pricingTier = PricingTier.FREE,
            badge = "Built-in · Native"
        ),
        AiModelOption(
            provider = AiProvider.GEMINI,
            modelId = "gemini-2.5-flash-preview-tts",
            shortPillLabel = "gemini-tts",
            displayName = "Gemini TTS (Key Slot)",
            job = ModelJob.VOICE_TTS,
            pricingTier = PricingTier.FREE,
            badge = "Hindi & English"
        ),
        AiModelOption(
            provider = AiProvider.ELEVENLABS,
            modelId = "eleven_multilingual_v2",
            shortPillLabel = "elevenlabs",
            displayName = "ElevenLabs Multilingual v2",
            job = ModelJob.VOICE_TTS,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Ultra-Natural"
        ),
        AiModelOption(
            provider = AiProvider.CARTESIA,
            modelId = "sonic-2",
            shortPillLabel = "cartesia-sonic",
            displayName = "Cartesia Sonic 2",
            job = ModelJob.VOICE_TTS,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Low-Latency"
        ),
        AiModelOption(
            provider = AiProvider.FISH_AUDIO,
            modelId = "speech-1.6",
            shortPillLabel = "fish-audio",
            displayName = "Fish Audio Speech 1.6",
            job = ModelJob.VOICE_TTS,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Expressive"
        ),

        // === IMAGE GENERATING ===
        AiModelOption(
            provider = AiProvider.POLLINATIONS,
            modelId = "pollinations-flux",
            shortPillLabel = "pollinations",
            displayName = "Pollinations · Flux Pictures",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE,
            badge = "No Key Needed"
        ),
        AiModelOption(
            provider = AiProvider.FIREBASE_GEMINI,
            modelId = "gemini-nano-banana-2.1",
            shortPillLabel = "nano-banana",
            displayName = "Firebase Gemini Nano Banana",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE,
            badge = "Firebase · Native"
        ),
        AiModelOption(
            provider = AiProvider.CLOUDFLARE_AI,
            modelId = "@cf/black-forest-labs/flux-1-schnell",
            shortPillLabel = "cf-flux",
            displayName = "Cloudflare Workers AI · Flux",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Daily Free Tier"
        ),
        AiModelOption(
            provider = AiProvider.HUGGINGFACE,
            modelId = "black-forest-labs/FLUX.1-schnell",
            shortPillLabel = "hf-flux",
            displayName = "Hugging Face · FLUX.1 Schnell",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "HF Inference"
        ),
        AiModelOption(
            provider = AiProvider.FAL_AI,
            modelId = "fal-ai/flux/schnell",
            shortPillLabel = "fal-flux",
            displayName = "fal.ai · Flux Schnell",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Fast Render"
        ),
        AiModelOption(
            provider = AiProvider.STABILITY,
            modelId = "sd3.5-large-turbo",
            shortPillLabel = "stability-sd3",
            displayName = "Stability AI · SD 3.5",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Starter Credits"
        ),
        AiModelOption(
            provider = AiProvider.REPLICATE,
            modelId = "black-forest-labs/flux-schnell",
            shortPillLabel = "rep-flux",
            displayName = "Replicate · Flux Schnell",
            job = ModelJob.IMAGE,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Trial / Paid"
        ),

        // === VIDEO GENERATING (Honest pricing — never unlimited free!) ===
        AiModelOption(
            provider = AiProvider.LUMA,
            modelId = "ray-2",
            shortPillLabel = "luma-ray2",
            displayName = "Luma Dream Machine Ray 2",
            job = ModelJob.VIDEO,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Limited Credits"
        ),
        AiModelOption(
            provider = AiProvider.HAILUO,
            modelId = "video-01",
            shortPillLabel = "hailuo-v1",
            displayName = "Hailuo / MiniMax Video-01",
            job = ModelJob.VIDEO,
            pricingTier = PricingTier.FREE_CREDITS,
            badge = "Starter Credits"
        ),
        AiModelOption(
            provider = AiProvider.FAL_AI,
            modelId = "fal-ai/kling-video/v1.6/standard/text-to-video",
            shortPillLabel = "fal-kling",
            displayName = "fal.ai · Kling Video",
            job = ModelJob.VIDEO,
            pricingTier = PricingTier.PAID,
            badge = "Pay-Per-Clip"
        ),
        AiModelOption(
            provider = AiProvider.REPLICATE,
            modelId = "minimax/video-01",
            shortPillLabel = "rep-video",
            displayName = "Replicate · Video Generation",
            job = ModelJob.VIDEO,
            pricingTier = PricingTier.PAID,
            badge = "Pay-Per-Run"
        ),
        AiModelOption(
            provider = AiProvider.KLING,
            modelId = "kling-v1-6",
            shortPillLabel = "kling-1.6",
            displayName = "Kling AI Direct Video",
            job = ModelJob.VIDEO,
            pricingTier = PricingTier.PAID,
            badge = "API Credits"
        ),

        // === GIFs & MEDIA ===
        AiModelOption(
            provider = AiProvider.GIPHY,
            modelId = "giphy-search",
            shortPillLabel = "giphy",
            displayName = "GIPHY Animated GIFs",
            job = ModelJob.GIF_MEDIA,
            pricingTier = PricingTier.FREE,
            badge = "Free API Key"
        ),
        AiModelOption(
            provider = AiProvider.TENOR,
            modelId = "tenor-v2",
            shortPillLabel = "tenor",
            displayName = "Tenor Animated GIFs",
            job = ModelJob.GIF_MEDIA,
            pricingTier = PricingTier.FREE,
            badge = "Free API Key"
        )
    )

    fun defaultModelFor(provider: AiProvider): String =
        builtInModels.firstOrNull { it.provider == provider }?.modelId ?: "gemini-3.8-flash"

    fun shortLabelFor(modelId: String): String {
        builtInModels.firstOrNull { it.modelId.equals(modelId, ignoreCase = true) }?.let {
            return it.shortPillLabel
        }
        val clean = modelId.substringAfterLast("/").removeSuffix(":free").removePrefix("gemini-")
        return if (clean.length > 16) clean.take(16) else clean
    }
}
