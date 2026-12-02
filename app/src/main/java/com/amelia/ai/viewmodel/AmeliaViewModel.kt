package com.amelia.ai.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.EdgeLightState
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaGifItem
import com.amelia.ai.data.ai.FirebaseAiLogicClient
import com.amelia.ai.data.ai.FirebaseAiSetupStatus
import com.amelia.ai.data.ai.FirebaseSetupTracker
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.ai.ModelJob
import com.amelia.ai.data.local.AmeliaDatabase
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import com.amelia.ai.data.prefs.AmeliaPreferences
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.data.repository.AmeliaRepository
import com.amelia.ai.data.security.ApiKeyCrypto
import com.amelia.ai.notifications.AmeliaCaringScheduler
import com.amelia.ai.voice.AmeliaLiveSessionService
import com.amelia.ai.voice.AmeliaVoiceEngine
import com.amelia.ai.voice.VoiceCommandRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class AmeliaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AmeliaDatabase.getInstance(appContext)
    private val preferences = AmeliaPreferences(appContext)
    private val repository = AmeliaRepository(database, preferences)
    private val commandRouter = VoiceCommandRouter(appContext)

    val voiceEngine = AmeliaVoiceEngine(
        context = appContext,
        onRecognizedText = { spoken -> handleSpokenInput(spoken) },
        onStatusUpdate = { status -> _voiceNotice.value = status },
        onAmplitudeChanged = { amp ->
            if (_isLiveSessionActive.value) {
                AmeliaAccessibilityService.updateEdgeLightAmplitude(amp)
            }
        },
        onPartialWordsChanged = { words ->
            if (_isLiveSessionActive.value) {
                AmeliaAccessibilityService.updateLiveCaption(words)
            }
        }
    )

    val firebaseSetupStatus: StateFlow<FirebaseAiSetupStatus> = FirebaseSetupTracker.status

    val settings: StateFlow<AmeliaUserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AmeliaUserSettings())

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> = repository.memoryNotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val apiKeySlots: StateFlow<List<ApiKeySlotEntity>> = repository.apiKeySlotsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val configuredProviders: StateFlow<Set<AiProvider>> = combine(
        apiKeySlots,
        firebaseSetupStatus
    ) { slots, fb ->
        val set = slots
            .filter { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() }
            .map { AiProvider.fromId(it.provider) }
            .toMutableSet()
        if (fb.canUseNativeFirebaseGemini) set.add(AiProvider.FIREBASE_GEMINI)
        set.add(AiProvider.POLLINATIONS) // Always ready, zero key needed
        set
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), setOf(AiProvider.POLLINATIONS))

    val hasAnyApiKey: StateFlow<Boolean> = apiKeySlots
        .map { slots -> slots.any { it.isEnabled && ApiKeyCrypto.decrypt(it.apiKey).isNotBlank() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isAiReady: StateFlow<Boolean> = combine(
        firebaseSetupStatus,
        hasAnyApiKey
    ) { fb, hasKey -> fb.canUseNativeFirebaseGemini || hasKey }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FirebaseSetupTracker.status.value.canUseNativeFirebaseGemini)

    val codeSnippets: StateFlow<List<CodeSnippetEntity>> = repository.codeSnippetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableModels: StateFlow<List<AiModelOption>> = repository.availableModelsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ModelCatalog.builtInModels)

    private val _imageFilesBytes = MutableStateFlow(repository.getGeneratedImagesByteSize(appContext))
    val localStorageBytes: StateFlow<Long> = combine(
        repository.localStorageBytesFlow,
        _imageFilesBytes
    ) { dbBytes, imgBytes -> dbBytes + imgBytes }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val mouthOpenness: StateFlow<Float> = voiceEngine.mouthOpenness

    private val _isLiveSessionActive = MutableStateFlow(false)
    val isLiveSessionActive: StateFlow<Boolean> = _isLiveSessionActive.asStateFlow()

    private val _isAccessibilityEnabled = MutableStateFlow(AmeliaAccessibilityService.isEnabledInSettings(appContext))
    val isAccessibilityEnabled: StateFlow<Boolean> = _isAccessibilityEnabled.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _streamingReplyText = MutableStateFlow("")
    val streamingReplyText: StateFlow<String> = _streamingReplyText.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _isGeneratingVideo = MutableStateFlow(false)
    val isGeneratingVideo: StateFlow<Boolean> = _isGeneratingVideo.asStateFlow()

    private val _gifResults = MutableStateFlow<List<AmeliaGifItem>>(emptyList())
    val gifResults: StateFlow<List<AmeliaGifItem>> = _gifResults.asStateFlow()

    private val _isSearchingGifs = MutableStateFlow(false)
    val isSearchingGifs: StateFlow<Boolean> = _isSearchingGifs.asStateFlow()

    private val _chatDraftText = MutableStateFlow("")
    val chatDraftText: StateFlow<String> = _chatDraftText.asStateFlow()

    private val _lastSpokenText = MutableStateFlow("")
    val lastSpokenText: StateFlow<String> = _lastSpokenText.asStateFlow()

    private val _lastAmeliaReply = MutableStateFlow("")
    val lastAmeliaReply: StateFlow<String> = _lastAmeliaReply.asStateFlow()

    private val _voiceNotice = MutableStateFlow("")
    val voiceNotice: StateFlow<String> = _voiceNotice.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _navigationEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navigationEvents = _navigationEvents.asSharedFlow()

    private val _codeViewerPayload = MutableStateFlow(Pair("html", ""))
    val codeViewerPayload: StateFlow<Pair<String, String>> = _codeViewerPayload.asStateFlow()

    init {
        AmeliaLiveSessionService.onSessionEndedExternally = {
            endLiveSession()
        }
        viewModelScope.launch {
            repository.seedStarterSnippetIfEmpty()
        }
        viewModelScope.launch {
            AmeliaAccessibilityService.isServiceConnected.collect { connected ->
                _isAccessibilityEnabled.value = connected || AmeliaAccessibilityService.isEnabledInSettings(appContext)
            }
        }
        viewModelScope.launch {
            combine(_isLiveSessionActive, isSpeaking) { live, speaking -> live to speaking }
                .collect { (live, speaking) ->
                    if (!live) {
                        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
                    } else if (speaking) {
                        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.SPEAKING)
                    } else {
                        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.LISTENING)
                    }
                }
        }
    }

    fun refreshAccessibilityStatus() {
        _isAccessibilityEnabled.value = AmeliaAccessibilityService.isEnabledInSettings(appContext)
    }

    fun updateChatDraft(text: String) {
        _chatDraftText.value = text
    }

    fun completeLogin(name: String, email: String, authMode: String = "google") {
        viewModelScope.launch {
            preferences.saveLogin(name, email, authMode)
            val label = when (authMode) {
                "google" -> "Welcome, ${name.ifBlank { "Rio" }}!"
                "guest" -> "Continuing as Guest"
                else -> "Signed in as ${name.ifBlank { "Rio" }}"
            }
            _snackbarMessage.tryEmit(label)
        }
    }

    fun handleCaringNotificationTap(message: String?) {
        viewModelScope.launch {
            if (!message.isNullOrBlank()) {
                repository.insertCaringCheckInMessage(message)
            }
            _navigationEvents.tryEmit("chat")
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            preferences.setUserName(name)
            _snackbarMessage.tryEmit("Updated your name to ${name.trim().ifBlank { "Rio" }}.")
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch { preferences.setDarkMode(!settings.value.isDarkMode) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(dark) }
    }

    fun selectAccentTheme(themeId: String) {
        viewModelScope.launch { preferences.setAccentTheme(themeId) }
    }

    fun selectModel(option: AiModelOption) {
        viewModelScope.launch {
            when (option.job) {
                ModelJob.TALKING, ModelJob.CODING -> {
                    preferences.setSelectedModel(
                        provider = option.provider.id,
                        modelId = option.modelId,
                        displayLabel = option.shortPillLabel
                    )
                    _snackbarMessage.tryEmit("Chat model: ${option.displayName} (shared main memory)")
                }
                ModelJob.VOICE_TTS -> {
                    preferences.setPreferredTtsProvider(option.provider.id)
                    _snackbarMessage.tryEmit("Voice / TTS set to ${option.displayName}")
                }
                ModelJob.IMAGE -> {
                    preferences.setPreferredImageProvider(option.provider.id)
                    _snackbarMessage.tryEmit("Image generator set to ${option.displayName}")
                }
                ModelJob.VIDEO -> {
                    preferences.setPreferredVideoProvider(option.provider.id)
                    _snackbarMessage.tryEmit("Video provider set to ${option.displayName} (${option.pricingTier.badgeText})")
                }
                ModelJob.GIF_MEDIA -> {
                    _snackbarMessage.tryEmit("GIF provider ready: ${option.displayName}")
                }
            }
        }
    }

    fun switchToNativeFirebaseGemini() {
        viewModelScope.launch {
            preferences.setSelectedModel(
                provider = AiProvider.FIREBASE_GEMINI.id,
                modelId = FirebaseAiLogicClient.DEFAULT_CHAT_MODEL,
                displayLabel = ModelCatalog.shortLabelFor(FirebaseAiLogicClient.DEFAULT_CHAT_MODEL)
            )
            _snackbarMessage.tryEmit("Using native Firebase Gemini (3.8-flash)")
        }
    }

    fun setProviderRoutingMode(mode: String) {
        viewModelScope.launch {
            preferences.setProviderRoutingMode(mode)
            val label = when (mode) {
                "gemini_only" -> "Gemini-only voice & keys mode enabled"
                "custom_keys" -> "Custom API key slots preferred"
                else -> "Universal AI Router active (all providers)"
            }
            _snackbarMessage.tryEmit(label)
        }
    }

    fun setPreferredTtsProvider(providerId: String) {
        viewModelScope.launch {
            preferences.setPreferredTtsProvider(providerId)
            _snackbarMessage.tryEmit("Voice TTS provider updated")
        }
    }

    fun setPreferredImageProvider(providerId: String) {
        viewModelScope.launch {
            preferences.setPreferredImageProvider(providerId)
            _snackbarMessage.tryEmit("Image provider updated")
        }
    }

    fun setPreferredVideoProvider(providerId: String) {
        viewModelScope.launch {
            preferences.setPreferredVideoProvider(providerId)
            _snackbarMessage.tryEmit("Video provider updated")
        }
    }

    fun setCaringNotifications(enabled: Boolean, intervalHours: Int? = null) {
        viewModelScope.launch {
            val hours = intervalHours ?: settings.value.caringIntervalHours
            preferences.setCaringNotifications(enabled, hours)
            AmeliaCaringScheduler.syncSchedule(appContext, enabled, hours)
            _snackbarMessage.tryEmit(
                if (enabled) "Proactive caring check-ins ON (every ${hours}h, quiet at night)"
                else "Proactive caring check-ins OFF"
            )
        }
    }

    fun sendTestCaringNotification() {
        val msg = AmeliaCaringScheduler.pickWarmMessage(settings.value.userName)
        val posted = AmeliaCaringScheduler.postCaringNotification(appContext, msg)
        _snackbarMessage.tryEmit(
            if (posted) "Sent a caring check-in notification!"
            else "Allow Notification permission first so Amelia can check in."
        )
    }

    fun selectVoice(voiceId: String) {
        viewModelScope.launch {
            preferences.setSelectedVoice(voiceId)
            _snackbarMessage.tryEmit("API voice set to $voiceId")
        }
    }

    fun testApiVoice() {
        val name = settings.value.userName
        speakWithApiVoice("Hi $name, I'm Amelia! Ready whenever you want to talk.")
    }

    fun replayMessageVoice(text: String) {
        speakWithApiVoice(text)
    }

    fun toggleLongTermMemory(enabled: Boolean) {
        viewModelScope.launch { preferences.setLongTermMemoryEnabled(enabled) }
    }

    fun togglePrivateMemoryChat() {
        viewModelScope.launch {
            val next = !settings.value.privateMemoryChatEnabled
            preferences.setPrivateMemoryChatEnabled(next)
            _snackbarMessage.tryEmit(
                if (next) "Private Memory ON · Nothing here saves to main memory"
                else "Shared Main Memory ON · All models remember together"
            )
        }
    }

    fun toggleTranslateMode() {
        viewModelScope.launch {
            val next = !settings.value.translateModeEnabled
            preferences.setTranslateMode(next)
            _snackbarMessage.tryEmit(if (next) "Translator ON (Hindi ↔ English)" else "Translator OFF")
        }
    }

    fun startLiveSession() {
        if (_isLiveSessionActive.value) return
        _isLiveSessionActive.value = true
        _voiceNotice.value = "Live listening active — say \"okay bye bye\" to stop"
        voiceEngine.setLiveSessionActive(true)
        AmeliaLiveSessionService.start(appContext)
        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.LISTENING)
        voiceEngine.startListening(preferHindi = false)
    }

    fun endLiveSession() {
        _isLiveSessionActive.value = false
        _voiceNotice.value = ""
        voiceEngine.setLiveSessionActive(false)
        voiceEngine.releaseMicrophoneImmediately()
        AmeliaLiveSessionService.stop(appContext)
        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
    }

    fun toggleLiveSession() {
        if (_isLiveSessionActive.value) endLiveSession() else startLiveSession()
    }

    fun startOrStopSingleTapMic() {
        if (voiceEngine.isListening.value) {
            voiceEngine.stopListening()
        } else {
            _voiceNotice.value = ""
            voiceEngine.startListening(preferHindi = false)
        }
    }

    fun stopVoicePlayback() {
        voiceEngine.stopPlayback()
    }

    fun handleHomeChip(chipLabel: String) {
        when (chipLabel) {
            "Talk to Amelia" -> startOrStopSingleTapMic()
            "Open YouTube" -> handleSpokenInput("open youtube")
            "Play music" -> handleSpokenInput("play music")
            "What's on my screen?" -> handleSpokenInput("what's on my screen?")
            else -> handleSpokenInput(chipLabel)
        }
    }

    fun handleSpokenInput(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isBlank()) return
        _lastSpokenText.value = cleaned
        _voiceNotice.value = ""

        viewModelScope.launch {
            val userName = settings.value.userName
            val action = commandRouter.handleVoiceCommand(cleaned, userName)

            if (action.endLiveSession) {
                _lastAmeliaReply.value = action.ameliaReply
                endLiveSession()
                _snackbarMessage.tryEmit(action.ameliaReply)
                return@launch
            }

            if (action.generateVideoPrompt != null) {
                _navigationEvents.tryEmit("chat")
                generateVideo(action.generateVideoPrompt)
                return@launch
            }

            if (action.gifQuery != null) {
                _navigationEvents.tryEmit("chat")
                searchGifs(action.gifQuery)
                return@launch
            }

            if (action.generateImagePrompt != null) {
                _navigationEvents.tryEmit("chat")
                generateImage(action.generateImagePrompt)
                return@launch
            }

            if (action.clearWholeChat) {
                repository.clearChatHistory()
                _lastAmeliaReply.value = action.ameliaReply
                _snackbarMessage.tryEmit(action.ameliaReply)
                speakWithApiVoice(action.ameliaReply)
                return@launch
            }

            if (action.deleteLastMessage) {
                repository.deleteLastMessage()
                _lastAmeliaReply.value = action.ameliaReply
                _snackbarMessage.tryEmit(action.ameliaReply)
                speakWithApiVoice(action.ameliaReply)
                return@launch
            }

            if (action.deleteOneLetterInApp) {
                _chatDraftText.value = _chatDraftText.value.dropLast(1)
                _lastAmeliaReply.value = action.ameliaReply
                _snackbarMessage.tryEmit(action.ameliaReply)
                return@launch
            }

            if (action.deleteOneWordInApp) {
                val trimmed = _chatDraftText.value.trimEnd()
                val idx = trimmed.lastIndexOf(' ')
                _chatDraftText.value = if (idx <= 0) "" else trimmed.substring(0, idx)
                _lastAmeliaReply.value = action.ameliaReply
                _snackbarMessage.tryEmit(action.ameliaReply)
                return@launch
            }

            if (action.handled && !action.shouldAskAiWithScreenContext) {
                if (action.ameliaReply.isNotBlank()) {
                    _lastAmeliaReply.value = action.ameliaReply
                    _snackbarMessage.tryEmit(action.ameliaReply)
                    speakWithApiVoice(action.ameliaReply)
                }
                if (action.requiresAccessibilitySetup) {
                    _navigationEvents.tryEmit("permissions_setup")
                } else if (action.navigateToRoute != null) {
                    _navigationEvents.tryEmit(action.navigateToRoute)
                }
                return@launch
            }

            val liveScreenSummary = action.screenContextSummary
                ?: if (_isLiveSessionActive.value) AmeliaAccessibilityService.captureCurrentScreen()?.summarizeForAi() else null

            sendMessage(
                text = cleaned,
                imageUri = null,
                speakReply = true,
                screenContextSummary = liveScreenSummary
            )
        }
    }

    fun sendMessage(
        text: String,
        imageUri: Uri? = null,
        speakReply: Boolean = false,
        screenContextSummary: String? = null
    ) {
        val trimmed = text.trim()
        if (trimmed.isBlank() && imageUri == null) return

        viewModelScope.launch {
            _isSending.value = true
            _streamingReplyText.value = ""
            try {
                val (bitmap, b64, mime) = if (imageUri != null) {
                    decodeAndEncodeImageUri(imageUri)
                } else {
                    Triple(null, null, "image/jpeg")
                }

                val reply = repository.sendMessageToAmelia(
                    userMessage = trimmed.ifBlank { "What do you see in this photo?" },
                    imageUri = imageUri?.toString(),
                    imageBitmap = bitmap,
                    imageBase64 = b64,
                    imageMimeType = mime,
                    screenContextSummary = screenContextSummary,
                    onPartialText = { partial -> _streamingReplyText.value = partial }
                )

                _streamingReplyText.value = ""

                if (reply.isMissingKeyNotice) {
                    _voiceNotice.value = reply.text
                    _snackbarMessage.tryEmit(reply.text)
                    return@launch
                }

                _lastAmeliaReply.value = reply.text
                if (reply.rotatedFromSlot != null && reply.activeSlotIndex != null) {
                    _snackbarMessage.tryEmit("Auto-rotated API key slot #${reply.rotatedFromSlot} → #${reply.activeSlotIndex}")
                }
                if (speakReply || _isLiveSessionActive.value) {
                    speakWithApiVoice(reply.text)
                }
            } finally {
                _streamingReplyText.value = ""
                _isSending.value = false
            }
        }
    }

    fun generateImage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isGeneratingImage.value = true
            try {
                val result = repository.generateImageWithAmelia(appContext, clean)
                _imageFilesBytes.value = repository.getGeneratedImagesByteSize(appContext)
                if (result.isMissingKeyNotice) {
                    _snackbarMessage.tryEmit(result.caption)
                } else {
                    _lastAmeliaReply.value = result.caption
                    if (_isLiveSessionActive.value) {
                        speakWithApiVoice(result.caption)
                    }
                }
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun generateVideo(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isGeneratingVideo.value = true
            try {
                val result = repository.generateVideoWithAmelia(clean)
                _lastAmeliaReply.value = result.statusText
                _snackbarMessage.tryEmit(result.statusText)
            } finally {
                _isGeneratingVideo.value = false
            }
        }
    }

    fun searchGifs(query: String) {
        viewModelScope.launch {
            _isSearchingGifs.value = true
            try {
                _gifResults.value = repository.searchGifs(query)
            } finally {
                _isSearchingGifs.value = false
            }
        }
    }

    fun sendGif(gif: AmeliaGifItem) {
        viewModelScope.launch {
            repository.insertGifMessage(gif, fromUser = true)
        }
    }

    private fun speakWithApiVoice(text: String) {
        viewModelScope.launch {
            val audio = repository.synthesizeVoice(text)
            when {
                audio.pcmBytes != null && audio.pcmBytes.isNotEmpty() -> {
                    voiceEngine.playPcmAudio(audio.pcmBytes, audio.sampleRateHz)
                }
                audio.encodedAudioBytes != null && audio.encodedAudioBytes.isNotEmpty() -> {
                    voiceEngine.playEncodedAudio(audio.encodedAudioBytes, audio.encodedMimeType)
                }
                else -> {
                    val notice = audio.errorMessage ?: "API voice unavailable — showing text reply."
                    _voiceNotice.value = notice
                    if (audio.isMissingGeminiKey) {
                        _snackbarMessage.tryEmit(notice)
                    }
                    if (_isLiveSessionActive.value) {
                        voiceEngine.startListening(preferHindi = false)
                    }
                }
            }
        }
    }

    fun deleteMessageById(id: Long) {
        viewModelScope.launch { repository.deleteMessageById(id) }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
            repository.clearGeneratedImages(appContext)
            _imageFilesBytes.value = 0L
            _snackbarMessage.tryEmit("Chat history cleared.")
        }
    }

    fun addMemoryNote(category: String, summary: String) {
        viewModelScope.launch {
            repository.addMemoryNote(category, summary)
            _snackbarMessage.tryEmit("Saved to Amelia's local memory.")
        }
    }

    fun toggleMemoryPin(note: MemoryNoteEntity) {
        viewModelScope.launch { repository.toggleMemoryPin(note) }
    }

    fun deleteMemoryNote(id: Long) {
        viewModelScope.launch { repository.deleteMemoryNote(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            repository.clearAllMemories()
            _snackbarMessage.tryEmit("Cleared saved long-term memories.")
        }
    }

    fun saveApiKeySlot(
        slotIndex: Int,
        label: String,
        provider: AiProvider,
        apiKey: String,
        baseUrl: String,
        modelName: String
    ) {
        viewModelScope.launch {
            val cleanModel = modelName.trim().ifBlank { ModelCatalog.defaultModelFor(provider) }
            val slot = ApiKeySlotEntity(
                slotIndex = slotIndex.coerceIn(1, KeyImportParser.MAX_SLOTS),
                label = label.trim().ifBlank { "${provider.displayName.substringBefore(" ")} #$slotIndex" },
                provider = provider.id,
                apiKey = apiKey.trim(),
                baseUrl = baseUrl.trim().ifBlank { provider.defaultBaseUrl },
                modelName = cleanModel
            )
            repository.saveApiKeySlot(slot)
            _snackbarMessage.tryEmit("Encrypted & saved API key in slot #$slotIndex.")
        }
    }

    fun deleteApiKeySlot(slotIndex: Int) {
        viewModelScope.launch {
            repository.deleteApiKeySlot(slotIndex)
            _snackbarMessage.tryEmit("Removed slot #$slotIndex.")
        }
    }

    fun resetKeyLimits() {
        viewModelScope.launch {
            repository.resetAllExhaustedSlots()
            _snackbarMessage.tryEmit("Reset daily key limits.")
        }
    }

    fun importKeysFromJsonText(rawJson: String) {
        viewModelScope.launch {
            val result = repository.importKeysFromJson(rawJson)
            _snackbarMessage.tryEmit(result.summary)
        }
    }

    fun importKeysFromUri(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (content.isNullOrBlank()) {
                _snackbarMessage.tryEmit("Could not read that JSON file.")
            } else {
                val result = repository.importKeysFromJson(content)
                _snackbarMessage.tryEmit(result.summary)
            }
        }
    }

    fun openCodeInViewer(language: String, code: String) {
        _codeViewerPayload.value = language to code
        _navigationEvents.tryEmit("code_viewer")
    }

    fun saveNewCodeProject(title: String, language: String, code: String) {
        viewModelScope.launch {
            repository.saveCodeSnippet(title, language, code)
            _snackbarMessage.tryEmit("Saved HTML project \"$title\".")
        }
    }

    fun updateCodeProject(snippet: CodeSnippetEntity) {
        viewModelScope.launch {
            repository.updateCodeSnippet(snippet)
            _snackbarMessage.tryEmit("Updated \"${snippet.title}\".")
        }
    }

    fun deleteCodeSnippet(id: Long) {
        viewModelScope.launch { repository.deleteCodeSnippet(id) }
    }

    private suspend fun decodeAndEncodeImageUri(uri: Uri): Triple<Bitmap?, String?, String> = withContext(Dispatchers.IO) {
        try {
            val mime = appContext.contentResolver.getType(uri) ?: "image/jpeg"
            val stream = appContext.contentResolver.openInputStream(uri) ?: return@withContext Triple(null, null, mime)
            val decoded = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext Triple(null, null, mime)

            val maxDim = 1024
            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
            val bitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            Triple(bitmap, b64, "image/jpeg")
        } catch (_: Exception) {
            Triple(null, null, "image/jpeg")
        }
    }

    override fun onCleared() {
        AmeliaLiveSessionService.onSessionEndedExternally = null
        endLiveSession()
        voiceEngine.destroy()
        super.onCleared()
    }
}
