package com.amelia.ai.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.LiveScreenReadout
import com.amelia.ai.accessibility.OverlayMode
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.local.AmeliaDatabase
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.data.local.MemoryNoteEntity
import com.amelia.ai.data.prefs.AmeliaPreferences
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.data.repository.AmeliaRepository
import com.amelia.ai.voice.AmeliaVoiceEngine
import com.amelia.ai.voice.DeviceVoiceOption
import com.amelia.ai.voice.ScreenNavAction
import com.amelia.ai.voice.VoiceCommandRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class ActiveCodePreview(
    val title: String,
    val language: String,
    val code: String
)

data class AmeliaScreenSnapshot(
    val screenName: String = "Home",
    val visibleItems: List<String> = emptyList()
)

class AmeliaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AmeliaDatabase.getInstance(appContext)
    private val preferences = AmeliaPreferences(appContext)
    private val repository = AmeliaRepository(database, preferences)
    val voiceEngine = AmeliaVoiceEngine(appContext, viewModelScope)

    val settings: StateFlow<AmeliaUserSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AmeliaUserSettings()
    )

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messagesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> = repository.memoryNotesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val apiKeySlots: StateFlow<List<ApiKeySlotEntity>> = repository.apiKeySlotsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val codeSnippets: StateFlow<List<CodeSnippetEntity>> = repository.codeSnippetsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val availableModels: StateFlow<List<AiModelOption>> = repository.availableModelsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val localStorageBytes: StateFlow<Long> = repository.localStorageBytesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0L
    )

    // Live AccessibilityService state across all apps
    val accessibilityConnected: StateFlow<Boolean> = AmeliaAccessibilityService.isConnected
    val liveScreenReadout: StateFlow<LiveScreenReadout> = AmeliaAccessibilityService.latestReadout
    val overlayMode: StateFlow<OverlayMode> = AmeliaAccessibilityService.overlayMode
    val floatingMicVisible: StateFlow<Boolean> = AmeliaAccessibilityService.floatingMicVisible

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val voiceAmplitude: StateFlow<Float> = voiceEngine.voiceAmplitude
    val mouthOpenness: StateFlow<Float> = voiceEngine.mouthOpenness
    val availableVoices: StateFlow<List<DeviceVoiceOption>> = voiceEngine.availableVoices

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _lastAmeliaSpeech = MutableStateFlow("I'm listening — just talk to me")
    val lastAmeliaSpeech: StateFlow<String> = _lastAmeliaSpeech.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingImageUri = MutableStateFlow<Uri?>(null)
    val pendingImageUri: StateFlow<Uri?> = _pendingImageUri.asStateFlow()

    private val _pendingCallNumber = MutableStateFlow<String?>(null)
    val pendingCallNumber: StateFlow<String?> = _pendingCallNumber.asStateFlow()

    private val _activeCodePreview = MutableStateFlow<ActiveCodePreview?>(null)
    val activeCodePreview: StateFlow<ActiveCodePreview?> = _activeCodePreview.asStateFlow()

    private val _screenSnapshot = MutableStateFlow(AmeliaScreenSnapshot())
    val screenSnapshot: StateFlow<AmeliaScreenSnapshot> = _screenSnapshot.asStateFlow()

    private val _navEvents = MutableSharedFlow<ScreenNavAction>(extraBufferCapacity = 8)
    val navEvents: SharedFlow<ScreenNavAction> = _navEvents.asSharedFlow()

    private val _callDurationSeconds = MutableStateFlow(0)
    val callDurationSeconds: StateFlow<Int> = _callDurationSeconds.asStateFlow()

    private val _callMuted = MutableStateFlow(false)
    val callMuted: StateFlow<Boolean> = _callMuted.asStateFlow()

    private val _callSpeakerOn = MutableStateFlow(true)
    val callSpeakerOn: StateFlow<Boolean> = _callSpeakerOn.asStateFlow()

    private var callTimerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.seedStarterSnippetIfEmpty()
        }
        viewModelScope.launch {
            settings.collect { s ->
                voiceEngine.setPreferredVoice(s.selectedVoiceName)
            }
        }
    }

    fun updateScreenSnapshot(screenName: String, visibleItems: List<String>) {
        _screenSnapshot.value = AmeliaScreenSnapshot(screenName, visibleItems)
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun completeLogin(name: String, email: String) {
        viewModelScope.launch { preferences.saveLogin(name, email) }
    }

    fun completeWelcome() {
        viewModelScope.launch { preferences.setWelcomeCompleted(true) }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch { preferences.setUserName(name) }
    }

    fun toggleDarkMode() {
        viewModelScope.launch { preferences.setDarkMode(!settings.value.isDarkMode) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(dark) }
    }

    fun setAccentTheme(themeId: String) {
        viewModelScope.launch { preferences.setAccentTheme(themeId) }
    }

    fun selectModel(option: AiModelOption) {
        viewModelScope.launch {
            preferences.setSelectedModel(
                provider = option.provider.id,
                modelId = option.modelId,
                displayLabel = option.shortPillLabel
            )
            _statusBanner.value = "Switched model to ${option.shortPillLabel}"
        }
    }

    fun selectVoice(voiceName: String) {
        viewModelScope.launch {
            preferences.setSelectedVoice(voiceName)
            voiceEngine.setPreferredVoice(voiceName)
        }
    }

    fun testVoice() {
        val name = settings.value.userName
        voiceEngine.speak("Hey $name! It's Amelia — I'm right here whenever you want to talk.")
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setWakeWordEnabled(enabled)
            if (!enabled) voiceEngine.stopListening()
        }
    }

    fun setAlwaysListening(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAlwaysListening(enabled)
            if (!enabled) voiceEngine.stopListening()
        }
    }

    fun setLongTermMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setLongTermMemoryEnabled(enabled) }
    }

    fun toggleLiveVoiceChat() {
        viewModelScope.launch {
            val next = !settings.value.liveVoiceReplyInChat
            preferences.setLiveVoiceReplyInChat(next)
            _statusBanner.value = if (next) "Live voice replies ON" else "Live voice replies muted"
        }
    }

    fun toggleTranslateMode() {
        viewModelScope.launch {
            val next = !settings.value.translateModeEnabled
            preferences.setTranslateMode(next)
            _statusBanner.value = if (next) "Hindi ↔ English Translate helper ON" else "Translate helper OFF"
        }
    }

    fun attachImage(uri: Uri?) {
        _pendingImageUri.value = uri
    }

    fun handleUserInput(
        rawText: String,
        speakReply: Boolean = settings.value.liveVoiceReplyInChat,
        fromVoice: Boolean = false
    ) {
        val text = rawText.trim()
        val attachedUri = _pendingImageUri.value
        if (text.isBlank() && attachedUri == null) return

        val effectiveText = text.ifBlank { "What is in this picture?" }
        _pendingImageUri.value = null

        val commandOutcome = VoiceCommandRouter.route(appContext, effectiveText, settings.value.userName)
        if (commandOutcome.handled) {
            if (commandOutcome.chainedSteps.isNotEmpty()) {
                val a11y = AmeliaAccessibilityService.instance
                if (a11y != null) {
                    val ack = "On it — doing that step by step."
                    _lastAmeliaSpeech.value = ack
                    a11y.executeChainedCommands(
                        steps = commandOutcome.chainedSteps,
                        userName = settings.value.userName,
                        speakResults = speakReply || fromVoice,
                        onFinalReply = { finalReply ->
                            _lastAmeliaSpeech.value = finalReply
                            viewModelScope.launch {
                                repository.insertDirectExchange(effectiveText, finalReply)
                            }
                        }
                    )
                } else {
                    val firstOutcome = VoiceCommandRouter.routeSingleStep(
                        appContext,
                        commandOutcome.chainedSteps.first(),
                        settings.value.userName
                    )
                    val msg = firstOutcome.replyText.ifBlank {
                        "Turn on Amelia in Accessibility Settings so I can control every app step by step!"
                    }
                    _lastAmeliaSpeech.value = msg
                    if (speakReply || fromVoice) voiceEngine.speak(msg)
                    _navEvents.tryEmit(ScreenNavAction.OpenAccessibilitySetup)
                }
                return
            }

            if (commandOutcome.needsCallPermissionForNumber != null) {
                _pendingCallNumber.value = commandOutcome.needsCallPermissionForNumber
            }

            if (commandOutcome.navAction == ScreenNavAction.DescribeScreen) {
                val isHindi = AmeliaAiClient.looksLikeHindi(effectiveText)
                val a11y = AmeliaAccessibilityService.instance
                if (a11y != null) {
                    val readout = a11y.captureCurrentScreen()
                    val summary = readout.buildSpokenSummary(isHindi)
                    _lastAmeliaSpeech.value = summary
                    viewModelScope.launch {
                        repository.insertDirectExchange(effectiveText, summary)
                    }
                    if (speakReply || fromVoice) voiceEngine.speak(summary, forceHindi = isHindi)
                } else {
                    val guideMsg = if (isHindi) {
                        "किसी भी ऐप की स्क्रीन पढ़ने के लिए Settings → Accessibility → Installed apps → Amelia को ON कर दो! मैं अभी सेटअप स्क्रीन खोल रही हूँ।"
                    } else {
                        "Turn on Amelia in Accessibility Settings so I can read every app on your screen! Opening the setup screen now."
                    }
                    _lastAmeliaSpeech.value = guideMsg
                    viewModelScope.launch {
                        repository.insertDirectExchange(effectiveText, guideMsg)
                    }
                    if (speakReply || fromVoice) voiceEngine.speak(guideMsg, forceHindi = isHindi)
                    _navEvents.tryEmit(ScreenNavAction.OpenAccessibilitySetup)
                }
                return
            }

            commandOutcome.navAction?.let { action ->
                _navEvents.tryEmit(action)
            }

            if (commandOutcome.replyText.isNotBlank()) {
                _lastAmeliaSpeech.value = commandOutcome.replyText
                viewModelScope.launch {
                    repository.insertDirectExchange(effectiveText, commandOutcome.replyText)
                }
                if (speakReply || fromVoice) {
                    voiceEngine.speak(commandOutcome.replyText)
                }
            }
            return
        }

        viewModelScope.launch {
            _isThinking.value = true
            try {
                val encodedImage = attachedUri?.let { encodeImageToBase64(it) }
                val a11y = AmeliaAccessibilityService.instance
                val screenSummary = if (a11y != null) {
                    a11y.captureCurrentScreen().buildAiContextString()
                } else {
                    val snap = _screenSnapshot.value
                    "${snap.screenName} screen (${snap.visibleItems.take(6).joinToString(", ")})"
                }

                val reply = repository.sendMessageToAmelia(
                    userMessage = effectiveText,
                    imageUri = attachedUri?.toString(),
                    imageBase64 = encodedImage,
                    screenContextSummary = screenSummary
                )

                _lastAmeliaSpeech.value = reply.text
                if (reply.rotatedFromSlot != null && reply.activeSlotIndex != null) {
                    _statusBanner.value = "Auto-rotated key from Slot #${reply.rotatedFromSlot} → Slot #${reply.activeSlotIndex}"
                }
                if (speakReply || fromVoice) {
                    voiceEngine.speak(reply.text)
                }
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun onCallPermissionResult(granted: Boolean) {
        val number = _pendingCallNumber.value ?: return
        _pendingCallNumber.value = null
        if (granted) {
            VoiceCommandRouter.placeDirectCall(appContext, number)
            val msg = "Calling $number now."
            _lastAmeliaSpeech.value = msg
            voiceEngine.speak(msg)
        } else {
            VoiceCommandRouter.openDialer(appContext, number)
            _statusBanner.value = "Opened dialer with $number"
        }
    }

    fun toggleTapToTalk(continuous: Boolean = false, wakeWordOnly: Boolean = false) {
        if (isListening.value) {
            voiceEngine.stopListening()
        } else {
            voiceEngine.startListening(
                continuous = continuous,
                wakeWordOnlyMode = wakeWordOnly
            ) { transcript, _ ->
                handleUserInput(transcript, speakReply = true, fromVoice = true)
            }
        }
    }

    fun toggleShowNumbersOverlay() {
        val a11y = AmeliaAccessibilityService.instance
        if (a11y == null) {
            _navEvents.tryEmit(ScreenNavAction.OpenAccessibilitySetup)
            return
        }
        if (overlayMode.value == OverlayMode.NUMBERS) {
            a11y.hideOverlay()
            _statusBanner.value = "Numbers overlay hidden"
        } else {
            val count = a11y.showNumbersOverlay()
            _statusBanner.value = "Showing $count numbers across every app — say a number to tap"
        }
    }

    fun toggleShowGridOverlay() {
        val a11y = AmeliaAccessibilityService.instance
        if (a11y == null) {
            _navEvents.tryEmit(ScreenNavAction.OpenAccessibilitySetup)
            return
        }
        if (overlayMode.value == OverlayMode.GRID) {
            a11y.hideOverlay()
            _statusBanner.value = "Grid overlay hidden"
        } else {
            val cells = a11y.showGridOverlay()
            _statusBanner.value = "Grid overlay ON (1–$cells) — say a number to tap"
        }
    }

    fun toggleFloatingMicOverlay() {
        val a11y = AmeliaAccessibilityService.instance
        if (a11y == null) {
            _navEvents.tryEmit(ScreenNavAction.OpenAccessibilitySetup)
            return
        }
        if (floatingMicVisible.value) {
            a11y.hideFloatingMic()
            _statusBanner.value = "Floating mic orb hidden"
        } else {
            a11y.showFloatingMic()
            _statusBanner.value = "Floating Amelia mic ON — tap it inside any app"
        }
    }

    fun startVideoCallSession() {
        _callDurationSeconds.value = 0
        _callMuted.value = false
        _callSpeakerOn.value = true
        voiceEngine.setMuted(false)
        voiceEngine.setSpeakerphone(true)

        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _callDurationSeconds.value += 1
            }
        }

        val greeting = "Hey ${settings.value.userName}! So good to see you. Talk to me — I'm right here."
        _lastAmeliaSpeech.value = greeting
        voiceEngine.speak(greeting)
    }

    fun toggleCallMute() {
        val next = !_callMuted.value
        _callMuted.value = next
        voiceEngine.setMuted(next)
    }

    fun toggleCallSpeaker() {
        val next = !_callSpeakerOn.value
        _callSpeakerOn.value = next
        voiceEngine.setSpeakerphone(next)
    }

    fun endVideoCallSession() {
        callTimerJob?.cancel()
        callTimerJob = null
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        voiceEngine.setSpeakerphone(false)
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChatHistory()
            _statusBanner.value = "Chat cleared — your long-term memories are safe"
        }
    }

    fun addManualMemory(category: String, summary: String) {
        viewModelScope.launch {
            repository.addMemoryNote(category, summary)
            _statusBanner.value = "Saved to Amelia's phone memory"
        }
    }

    fun toggleMemoryPin(note: MemoryNoteEntity) {
        viewModelScope.launch { repository.toggleMemoryPin(note) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemoryNote(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            repository.clearAllMemories()
            _statusBanner.value = "All local memories cleared"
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
            val cleanUrl = baseUrl.trim().ifBlank { provider.defaultBaseUrl }
            val cleanModel = modelName.trim().ifBlank {
                com.amelia.ai.data.ai.ModelCatalog.defaultModelFor(provider)
            }
            repository.saveApiKeySlot(
                ApiKeySlotEntity(
                    slotIndex = slotIndex.coerceIn(1, 50),
                    label = label.trim().ifBlank { "${provider.displayName.substringBefore(" ")} #$slotIndex" },
                    provider = provider.id,
                    apiKey = apiKey.trim(),
                    baseUrl = cleanUrl,
                    modelName = cleanModel,
                    dailyExhaustedDate = "",
                    usageCount = 0,
                    lastError = "",
                    isEnabled = true
                )
            )
            _statusBanner.value = "Saved API key in Slot #$slotIndex"
        }
    }

    fun deleteApiKeySlot(slotIndex: Int) {
        viewModelScope.launch {
            repository.deleteApiKeySlot(slotIndex)
            _statusBanner.value = "Removed Slot #$slotIndex"
        }
    }

    fun resetAllKeyLimits() {
        viewModelScope.launch {
            repository.resetAllExhaustedSlots()
            _statusBanner.value = "Reset daily limits on all 50 key slots"
        }
    }

    fun importKeysJsonFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                val result = repository.importKeysFromJson(raw)
                _statusBanner.value = result.summary
            } catch (e: Exception) {
                _statusBanner.value = "Couldn't read JSON file: ${e.message}"
            }
        }
    }

    fun importKeysJsonText(rawJson: String) {
        viewModelScope.launch {
            try {
                val result = repository.importKeysFromJson(rawJson)
                _statusBanner.value = result.summary
            } catch (e: Exception) {
                _statusBanner.value = "Invalid JSON format: ${e.message}"
            }
        }
    }

    fun openCodeInViewer(title: String, language: String, code: String) {
        _activeCodePreview.value = ActiveCodePreview(title, language, code)
    }

    private suspend fun encodeImageToBase64(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val input = appContext.contentResolver.openInputStream(uri) ?: return@withContext null
            val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val maxDim = 1024
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        callTimerJob?.cancel()
        voiceEngine.release()
    }
}
