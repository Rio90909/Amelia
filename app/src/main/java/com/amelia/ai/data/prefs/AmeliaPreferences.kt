package com.amelia.ai.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
    val liveVoiceReplyInChat: Boolean = true,
    val translateModeEnabled: Boolean = false
)

class AmeliaPreferences(private val context: Context) {

    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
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
        val LIVE_VOICE_CHAT = booleanPreferencesKey("live_voice_chat")
        val TRANSLATE_MODE = booleanPreferencesKey("translate_mode")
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
            liveVoiceReplyInChat = prefs[Keys.LIVE_VOICE_CHAT] ?: true,
            translateModeEnabled = prefs[Keys.TRANSLATE_MODE] ?: false
        )
    }

    suspend fun saveLogin(name: String, email: String) {
        context.ameliaDataStore.edit {
            it[Keys.IS_LOGGED_IN] = true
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

    suspend fun setLiveVoiceReplyInChat(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.LIVE_VOICE_CHAT] = enabled }
    }

    suspend fun setTranslateMode(enabled: Boolean) {
        context.ameliaDataStore.edit { it[Keys.TRANSLATE_MODE] = enabled }
    }
}
