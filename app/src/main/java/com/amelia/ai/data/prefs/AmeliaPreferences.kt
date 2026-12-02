package com.amelia.ai.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.FirebaseAiLogicClient
import com.amelia.ai.data.ai.ModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ameliaDataStore: DataStore<Preferences> by preferencesDataStore(name = "amelia_prefs")

data class AmeliaUserSettings(
    val isLoggedIn: Boolean = false,
    val authMode: String = "none", // "google", "email", "guest", "none"
    val hasCompletedWelcome: Boolean = false,
    val userName: String = "Rio",
    val userEmail: String = "",
    val isDarkMode: Boolean = true,
    val accentThemeId: String = "amelia_pink",
    val selectedProvider: String = AiProvider.FIREBASE_GEMINI.id,
    val selectedModel: String = FirebaseAiLogicClient.DEFAULT_CHAT_MODEL,
    val selectedModelLabel: String = "3.8-flash",
    val selectedVoiceName: String = "Aoede",
    val longTermMemoryEnabled: Boolean = true,
    val privateMemoryChatEnabled: Boolean = false,
    val liveVoiceReplyInChat: Boolean = true,
    val translateModeEnabled: Boolean = false,
    // v5 provider routing & media choices
    val providerRoutingMode: String = "universal", // "universal", "gemini_only", "custom_keys"
    val preferredTtsProvider: String = "auto", // "auto", "FIREBASE_GEMINI", "GEMINI", "ELEVENLABS", "CARTESIA", "FISH_AUDIO"
    val preferredImageProvider: String = "auto", // "auto", "POLLINATIONS", "FIREBASE_GEMINI", "GEMINI", "CLOUDFLARE_AI", "HUGGINGFACE", "STABILITY", "REPLICATE", "FAL_AI"
    val preferredVideoProvider: String = "auto", // "auto", "LUMA", "HAILUO", "FAL_AI", "REPLICATE", "KLING"
    // v5 proactive caring notifications
    val caringNotificationsEnabled: Boolean = false,
    val caringIntervalHours: Int = 12,
    val lastInteractionAtMillis: Long = 0L
)

class AmeliaPreferences(private val context: Context) {

    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val AUTH_MODE = stringPreferencesKey("auth_mode")
        val HAS_COMPLETED_WELCOME = booleanPreferencesKey("has_completed_welcome")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val ACCENT_THEME_ID = stringPreferencesKey("accent_theme_id")
        val SELECTED_PROVIDER = stringPreferencesKey("selected_provider")
        val SELECTED_MODEL = stringPreferencesKey("selected_model")
        val SELECTED_MODEL_LABEL = stringPreferencesKey("selected_model_label")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val LONG_TERM_MEMORY = booleanPreferencesKey("long_term_memory")
        val PRIVATE_MEMORY_CHAT = booleanPreferencesKey("private_memory_chat")
        val LIVE_VOICE_CHAT = booleanPreferencesKey("live_voice_chat")
        val TRANSLATE_MODE = booleanPreferencesKey("translate_mode")
        val PROVIDER_ROUTING_MODE = stringPreferencesKey("provider_routing_mode")
        val PREFERRED_TTS_PROVIDER = stringPreferencesKey("preferred_tts_provider")
        val PREFERRED_IMAGE_PROVIDER = stringPreferencesKey("preferred_image_provider")
        val PREFERRED_VIDEO_PROVIDER = stringPreferencesKey("preferred_video_provider")
        val CARING_NOTIFICATIONS = booleanPreferencesKey("caring_notifications")
        val CARING_INTERVAL_HOURS = intPreferencesKey("caring_interval_hours")
        val LAST_INTERACTION_MS = longPreferencesKey("last_interaction_ms")
    }

    val settingsFlow: Flow<AmeliaUserSettings> = context.ameliaDataStore.data.map { prefs ->
        val rawProvider = prefs[Keys.SELECTED_PROVIDER]?.ifBlank { AiProvider.FIREBASE_GEMINI.id }
            ?: AiProvider.FIREBASE_GEMINI.id
        val rawModel = prefs[Keys.SELECTED_MODEL]?.ifBlank { FirebaseAiLogicClient.DEFAULT_CHAT_MODEL }
            ?: FirebaseAiLogicClient.DEFAULT_CHAT_MODEL
        val rawLabel = prefs[Keys.SELECTED_MODEL_LABEL].orEmpty()
        val realLabel = if (rawLabel.isBlank() || rawLabel == "3.5-flash") {
            ModelCatalog.shortLabelFor(rawModel)
        } else {
            rawLabel
        }
        val rawTheme = prefs[Keys.ACCENT_THEME_ID].orEmpty()
        val normalizedTheme = when (rawTheme) {
            "", "rose_violet" -> "amelia_pink"
            "midnight_orchid" -> "orchid_berry"
            "sunset_peach" -> "sunset_coral"
            "aurora_cyan" -> "ocean_cyan"
            else -> rawTheme
        }

        AmeliaUserSettings(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            authMode = prefs[Keys.AUTH_MODE] ?: "none",
            hasCompletedWelcome = prefs[Keys.HAS_COMPLETED_WELCOME] ?: false,
            userName = prefs[Keys.USER_NAME]?.ifBlank { "Rio" } ?: "Rio",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            isDarkMode = prefs[Keys.IS_DARK_MODE] ?: true,
            accentThemeId = normalizedTheme,
            selectedProvider = rawProvider,
            selectedModel = rawModel,
            selectedModelLabel = realLabel,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME]?.ifBlank { "Aoede" } ?: "Aoede",
            longTermMemoryEnabled = prefs[Keys.LONG_TERM_MEMORY] ?: true,
            privateMemoryChatEnabled = prefs[Keys.PRIVATE_MEMORY_CHAT] ?: false,
            liveVoiceReplyInChat = prefs[Keys.LIVE_VOICE_CHAT] ?: true,
            translateModeEnabled = prefs[Keys.TRANSLATE_MODE] ?: false,
            providerRoutingMode = prefs[Keys.PROVIDER_ROUTING_MODE] ?: "universal",
            preferredTtsProvider = prefs[Keys.PREFERRED_TTS_PROVIDER] ?: "auto",
            preferredImageProvider = prefs[Keys.PREFERRED_IMAGE_PROVIDER] ?: "auto",
            preferredVideoProvider = prefs[Keys.PREFERRED_VIDEO_PROVIDER] ?: "auto",
            caringNotificationsEnabled = prefs[Keys.CARING_NOTIFICATIONS] ?: false,
            caringIntervalHours = prefs[Keys.CARING_INTERVAL_HOURS] ?: 12,
            lastInteractionAtMillis = prefs[Keys.LAST_INTERACTION_MS] ?: 0L
        )
    }

    suspend fun saveLogin(name: String, email: String, authMode: String = "google") {
        context.ameliaDataStore.edit {
            it[Keys.IS_LOGGED_IN] = true
            it[Keys.AUTH_MODE] = authMode
            it[Keys.HAS_COMPLETED_WELCOME] = true
            it[Keys.USER_NAME] = name.trim().ifBlank { "Rio" }
            it[Keys.USER_EMAIL] = email.trim()
        }
    }

    suspend fun setWelcomeCompleted(completed: Boolean) {
        context.ameliaDataStore.edit { it[Keys.HAS_COMPLETED_WELCOME] = completed }
    }

    suspend fun setUserName(name: String) {
        context.ameliaDataStore.edit { it[Keys.USER_NAME] = name.trim().ifBlank { "Rio" } }
    }

    suspend fun setDarkMode(dark: Boolean) {
        context.ameliaDataStore.edit { it[Keys.IS_DARK_MODE] = dark }
    }

    suspend fun setAccentTheme(themeId: String) {
        context.ameliaDataStore.edit { it[Keys.ACCENT_THEME_ID] = themeId }
    }

    suspend fun setSelectedModel(provider: String, modelId: String, displayLabel: String) {
        context.ameliaDataStore.edit {
            it[Keys.SELECTED_PROVIDER] = provider
            it[Keys.SELECTED_MODEL] = modelId
            it[Keys.SELECTED_MODEL_LABEL] = ModelCatalog.shortLabelFor(modelId).ifBlank { displayLabel }
        }
    }

    suspend fun setSelectedVoice(voiceName: String) {
        context.ameliaDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName.ifBlank { "Aoede" } }
    }

    suspend fun setLongTermMemoryEnabled(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.LONG_TERM_MEMORY] = enabled }
    }

    suspend fun setPrivateMemoryChatEnabled(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.PRIVATE_MEMORY_CHAT] = enabled }
    }

    suspend fun setLiveVoiceReplyInChat(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.LIVE_VOICE_CHAT] = enabled }
    }

    suspend fun setTranslateMode(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.TRANSLATE_MODE] = enabled }
    }

    suspend fun setProviderRoutingMode(mode: String) {
        context.ameliaDataStore.edit { it[Keys.PROVIDER_ROUTING_MODE] = mode }
    }

    suspend fun setPreferredTtsProvider(providerId: String) {
        context.ameliaDataStore.edit { it[Keys.PREFERRED_TTS_PROVIDER] = providerId }
    }

    suspend fun setPreferredImageProvider(providerId: String) {
        context.ameliaDataStore.edit { it[Keys.PREFERRED_IMAGE_PROVIDER] = providerId }
    }

    suspend fun setPreferredVideoProvider(providerId: String) {
        context.ameliaDataStore.edit { it[Keys.PREFERRED_VIDEO_PROVIDER] = providerId }
    }

    suspend fun setCaringNotifications(enabled: Boolean, intervalHours: Int? = null) {
        context.ameliaDataStore.edit {
            it[Keys.CARING_NOTIFICATIONS] = enabled
            if (intervalHours != null) {
                it[Keys.CARING_INTERVAL_HOURS] = intervalHours.coerceIn(6, 24)
            }
        }
    }

    suspend fun markLastInteraction(timestampMs: Long = System.currentTimeMillis()) {
        context.ameliaDataStore.edit { it[Keys.LAST_INTERACTION_MS] = timestampMs }
    }
}
