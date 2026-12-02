package com.amelia.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amelia.ai.data.ai.configureAppCheck
import com.amelia.ai.notifications.AmeliaCaringScheduler
import com.amelia.ai.ui.components.AmeliaBottomNavBar
import com.amelia.ai.ui.components.MainNavTab
import com.amelia.ai.ui.screens.AmeliaLoginOverlay
import com.amelia.ai.ui.screens.ChatScreen
import com.amelia.ai.ui.screens.CodeViewerScreen
import com.amelia.ai.ui.screens.HomeScreen
import com.amelia.ai.ui.screens.MemoryScreen
import com.amelia.ai.ui.screens.PermissionsSetupScreen
import com.amelia.ai.ui.screens.SettingsScreen
import com.amelia.ai.ui.screens.VideoCallScreen
import com.amelia.ai.ui.screens.VoiceScreen
import com.amelia.ai.ui.screens.WelcomeScreen
import com.amelia.ai.ui.theme.AmeliaAccentTheme
import com.amelia.ai.ui.theme.AmeliaTheme
import com.amelia.ai.viewmodel.AmeliaViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: AmeliaViewModel by viewModels()
    private val assistantLaunchTrigger = MutableStateFlow(false)
    private val caringNotificationTrigger = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE UI, ViewModels, or any Firebase.ai call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleAssistantIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val accentTheme = remember(settings.accentThemeId) {
                AmeliaAccentTheme.fromId(settings.accentThemeId)
            }

            SideEffect {
                val style = if (settings.isDarkMode) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            AmeliaTheme(
                darkTheme = settings.isDarkMode,
                accentTheme = accentTheme
            ) {
                AmeliaAppRoot(
                    viewModel = viewModel,
                    assistantLaunchTrigger = assistantLaunchTrigger,
                    caringNotificationTrigger = caringNotificationTrigger
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAssistantIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessibilityStatus()
    }

    override fun onDestroy() {
        if (isFinishing) {
            // Hard guarantee: closing the app stops live listening, releases mic, and turns off pink edge light.
            viewModel.endLiveSession()
        }
        super.onDestroy()
    }

    private fun handleAssistantIntent(intent: Intent?) {
        val isAssist = intent?.action == Intent.ACTION_ASSIST ||
            intent?.getBooleanExtra(EXTRA_START_LIVE_SESSION, false) == true
        if (isAssist) {
            assistantLaunchTrigger.value = true
        }

        val fromCaring = intent?.getBooleanExtra(AmeliaCaringScheduler.EXTRA_OPEN_CHAT_FROM_CARING, false) == true
        if (fromCaring) {
            val msg = intent?.getStringExtra(AmeliaCaringScheduler.EXTRA_CARING_MESSAGE).orEmpty()
            caringNotificationTrigger.value = msg.ifBlank { "I was missing talking to you! How are you doing?" }
        }
    }

    companion object {
        const val EXTRA_START_LIVE_SESSION = "com.amelia.ai.EXTRA_START_LIVE_SESSION"
    }
}

@Composable
private fun AmeliaAppRoot(
    viewModel: AmeliaViewModel,
    assistantLaunchTrigger: MutableStateFlow<Boolean>,
    caringNotificationTrigger: MutableStateFlow<String?>
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val settingsScrollState = rememberScrollState()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memoryNotes by viewModel.memoryNotes.collectAsStateWithLifecycle()
    val apiKeySlots by viewModel.apiKeySlots.collectAsStateWithLifecycle()
    val configuredProviders by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val firebaseSetupStatus by viewModel.firebaseSetupStatus.collectAsStateWithLifecycle()
    val isAiReady by viewModel.isAiReady.collectAsStateWithLifecycle()
    val codeSnippets by viewModel.codeSnippets.collectAsStateWithLifecycle()
    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val localStorageBytes by viewModel.localStorageBytes.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isLiveSessionActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val mouthOpenness by viewModel.mouthOpenness.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val streamingReplyText by viewModel.streamingReplyText.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val isGeneratingVideo by viewModel.isGeneratingVideo.collectAsStateWithLifecycle()
    val gifResults by viewModel.gifResults.collectAsStateWithLifecycle()
    val isSearchingGifs by viewModel.isSearchingGifs.collectAsStateWithLifecycle()
    val chatDraftText by viewModel.chatDraftText.collectAsStateWithLifecycle()
    val lastSpokenText by viewModel.lastSpokenText.collectAsStateWithLifecycle()
    val lastAmeliaReply by viewModel.lastAmeliaReply.collectAsStateWithLifecycle()
    val voiceNotice by viewModel.voiceNotice.collectAsStateWithLifecycle()
    val codePayload by viewModel.codeViewerPayload.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled.collectAsStateWithLifecycle()
    val assistTriggered by assistantLaunchTrigger.collectAsStateWithLifecycle()
    val caringMessage by caringNotificationTrigger.collectAsStateWithLifecycle()

    var guestDismissed by rememberSaveable { mutableStateOf(false) }
    var pendingActionAfterMicPerm by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingActionAfterMicPerm?.invoke()
        }
        pendingActionAfterMicPerm = null
    }

    val jsonFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importKeysFromUri(uri)
        }
    }

    fun requireMicThen(action: () -> Unit) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            action()
        } else {
            pendingActionAfterMicPerm = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { route ->
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    // Launched as Android's Default Digital Assistant -> jump straight to Voice Live Session
    LaunchedEffect(assistTriggered) {
        if (assistTriggered) {
            assistantLaunchTrigger.value = false
            navController.navigate("voice") { launchSingleTop = true }
            requireMicThen { viewModel.startLiveSession() }
        }
    }

    // Tapped a Proactive Caring Check-in Notification -> open Chat directly with Amelia's warm message
    LaunchedEffect(caringMessage) {
        val msg = caringMessage
        if (!msg.isNullOrBlank()) {
            caringNotificationTrigger.value = null
            guestDismissed = true
            viewModel.handleCaringNotificationTap(msg)
        }
    }

    // v5: App opens straight to Home (NO stuck full login page!). Floating login card overlays smoothly if not logged in.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val mainRoutes = setOf("home", "chat", "voice", "memory", "settings")

    // Fix Chat keyboard gap: hide bottom nav bar when keyboard is visible on Chat so insets never double-count!
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showBottomBar = currentRoute in mainRoutes && !(currentRoute == "chat" && isImeVisible)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    AmeliaBottomNavBar(
                        currentRoute = currentRoute,
                        onSelectTab = { tab ->
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                NavHost(
                    navController = navController,
                    startDestination = "home"
                ) {
                    composable("welcome") {
                        WelcomeScreen(
                            onGetStarted = {
                                navController.navigate("home") {
                                    popUpTo("welcome") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("home") {
                        HomeScreen(
                            userName = settings.userName,
                            isDarkMode = settings.isDarkMode,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isLiveSessionActive = isLiveSessionActive,
                            hasAnyApiKey = isAiReady,
                            partialTranscript = partialTranscript,
                            statusText = voiceNotice,
                            onToggleTheme = { viewModel.toggleDarkMode() },
                            onTapMic = { requireMicThen { viewModel.startOrStopSingleTapMic() } },
                            onChipClick = { label ->
                                if (label == "Talk to Amelia") {
                                    requireMicThen { viewModel.handleHomeChip(label) }
                                } else {
                                    viewModel.handleHomeChip(label)
                                }
                            },
                            onAddKeyClick = {
                                navController.navigate(MainNavTab.SETTINGS.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable("chat") {
                        ChatScreen(
                            userName = settings.userName,
                            messages = messages,
                            draftText = chatDraftText,
                            onDraftChange = { viewModel.updateChatDraft(it) },
                            isSending = isSending,
                            streamingReplyText = streamingReplyText,
                            isGeneratingImage = isGeneratingImage,
                            isGeneratingVideo = isGeneratingVideo,
                            isListening = isListening,
                            hasAnyApiKey = isAiReady,
                            selectedModelId = settings.selectedModel,
                            selectedModelLabel = settings.selectedModelLabel,
                            availableModels = availableModels,
                            configuredProviders = configuredProviders,
                            activeTtsProvider = settings.preferredTtsProvider,
                            activeImageProvider = settings.preferredImageProvider,
                            activeVideoProvider = settings.preferredVideoProvider,
                            translateMode = settings.translateModeEnabled,
                            privateMemoryEnabled = settings.privateMemoryChatEnabled,
                            gifResults = gifResults,
                            isSearchingGifs = isSearchingGifs,
                            onBack = {
                                navController.navigate("home") {
                                    popUpTo("home") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onSelectModel = { viewModel.selectModel(it) },
                            onOpenVoiceCall = {
                                requireMicThen {
                                    navController.navigate(MainNavTab.VOICE.route) { launchSingleTop = true }
                                    viewModel.startLiveSession()
                                }
                            },
                            onOpenVideoCall = {
                                requireMicThen {
                                    navController.navigate("video_call") { launchSingleTop = true }
                                }
                            },
                            onOpenMemory = {
                                navController.navigate(MainNavTab.MEMORY.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenApiKeys = {
                                navController.navigate(MainNavTab.SETTINGS.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onToggleTranslate = { viewModel.toggleTranslateMode() },
                            onTogglePrivateMemory = { viewModel.togglePrivateMemoryChat() },
                            onClearChat = { viewModel.clearChatHistory() },
                            onDeleteMessage = { viewModel.deleteMessageById(it) },
                            onOpenCodeViewer = { lang, code -> viewModel.openCodeInViewer(lang, code) },
                            onSendMessage = { txt, uri -> viewModel.sendMessage(txt, uri) },
                            onGenerateImage = { prompt -> viewModel.generateImage(prompt) },
                            onGenerateVideo = { prompt -> viewModel.generateVideo(prompt) },
                            onSearchGifs = { query -> viewModel.searchGifs(query) },
                            onSendGif = { gif -> viewModel.sendGif(gif) },
                            onSpeakMessage = { text -> viewModel.replayMessageVoice(text) },
                            onTapMic = { requireMicThen { viewModel.startOrStopSingleTapMic() } }
                        )
                    }

                    composable("voice") {
                        VoiceScreen(
                            userName = settings.userName,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isLiveSessionActive = isLiveSessionActive,
                            isAccessibilityEnabled = isAccessibilityEnabled,
                            hasAnyApiKey = isAiReady,
                            partialTranscript = partialTranscript,
                            lastSpokenText = lastSpokenText,
                            lastAmeliaReply = lastAmeliaReply,
                            voiceNotice = voiceNotice,
                            onToggleLiveSession = {
                                if (isLiveSessionActive) {
                                    viewModel.endLiveSession()
                                } else {
                                    requireMicThen { viewModel.startLiveSession() }
                                }
                            },
                            onTapMic = { requireMicThen { viewModel.startOrStopSingleTapMic() } },
                            onOpenPermissionsSetup = {
                                navController.navigate("permissions_setup") { launchSingleTop = true }
                            },
                            onOpenApiKeys = {
                                navController.navigate(MainNavTab.SETTINGS.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onQuickVoiceAction = { cmd -> viewModel.handleSpokenInput(cmd) }
                        )
                    }

                    composable("video_call") {
                        VideoCallScreen(
                            userName = settings.userName,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            hasAnyApiKey = isAiReady,
                            mouthOpenness = mouthOpenness,
                            partialTranscript = partialTranscript,
                            lastAmeliaReply = lastAmeliaReply,
                            onStartCallSession = { requireMicThen { viewModel.startLiveSession() } },
                            onTapMic = { requireMicThen { viewModel.startOrStopSingleTapMic() } },
                            onStopVoice = { viewModel.stopVoicePlayback() },
                            onOpenApiKeys = {
                                viewModel.endLiveSession()
                                navController.navigate(MainNavTab.SETTINGS.route) { launchSingleTop = true }
                            },
                            onEndCall = {
                                viewModel.endLiveSession()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable("memory") {
                        MemoryScreen(
                            memoryNotes = memoryNotes,
                            usedStorageBytes = localStorageBytes,
                            onAddMemory = { cat, summary -> viewModel.addMemoryNote(cat, summary) },
                            onTogglePin = { viewModel.toggleMemoryPin(it) },
                            onDeleteMemory = { viewModel.deleteMemoryNote(it) },
                            onClearAllMemories = { viewModel.clearAllMemories() },
                            onClearAllChats = { viewModel.clearChatHistory() }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            settings = settings,
                            apiKeySlots = apiKeySlots,
                            firebaseSetupStatus = firebaseSetupStatus,
                            savedSnippetsCount = codeSnippets.size,
                            isAccessibilityEnabled = isAccessibilityEnabled,
                            scrollState = settingsScrollState,
                            onUseFirebaseGemini = { viewModel.switchToNativeFirebaseGemini() },
                            onUpdateUserName = { viewModel.updateUserName(it) },
                            onSetDarkMode = { viewModel.setDarkMode(it) },
                            onSelectAccentTheme = { viewModel.selectAccentTheme(it) },
                            onSelectVoice = { viewModel.selectVoice(it) },
                            onTestApiVoice = { viewModel.testApiVoice() },
                            onSetProviderRoutingMode = { viewModel.setProviderRoutingMode(it) },
                            onSetPreferredTtsProvider = { viewModel.setPreferredTtsProvider(it) },
                            onSetPreferredImageProvider = { viewModel.setPreferredImageProvider(it) },
                            onSetPreferredVideoProvider = { viewModel.setPreferredVideoProvider(it) },
                            onSetCaringNotifications = { enabled, hours ->
                                viewModel.setCaringNotifications(enabled, hours)
                            },
                            onSendTestCaringNotification = { viewModel.sendTestCaringNotification() },
                            onToggleLongTermMemory = { viewModel.toggleLongTermMemory(it) },
                            onSaveApiKeySlot = { idx, label, prov, key, url, model ->
                                viewModel.saveApiKeySlot(idx, label, prov, key, url, model)
                            },
                            onDeleteApiKeySlot = { viewModel.deleteApiKeySlot(it) },
                            onResetKeyLimits = { viewModel.resetKeyLimits() },
                            onImportJsonFile = {
                                jsonFilePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onImportJsonText = { viewModel.importKeysFromJsonText(it) },
                            onOpenCodeViewer = {
                                val latest = codeSnippets.firstOrNull()
                                viewModel.openCodeInViewer(latest?.language ?: "html", latest?.code ?: "")
                            },
                            onOpenPermissionsSetup = {
                                navController.navigate("permissions_setup") { launchSingleTop = true }
                            },
                            onClearAllMemory = { viewModel.clearAllMemories() }
                        )
                    }

                    composable("permissions_setup") {
                        PermissionsSetupScreen(
                            isAccessibilityEnabled = isAccessibilityEnabled,
                            onRefreshAccessibilityStatus = { viewModel.refreshAccessibilityStatus() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("code_viewer") {
                        CodeViewerScreen(
                            initialLanguage = codePayload.first,
                            initialCode = codePayload.second,
                            savedSnippets = codeSnippets,
                            onSaveNewProject = { title, lang, code ->
                                viewModel.saveNewCodeProject(title, lang, code)
                            },
                            onUpdateProject = { viewModel.updateCodeProject(it) },
                            onDeleteSnippet = { viewModel.deleteCodeSnippet(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        // v5 Floating Center-Card Login Overlay (smoothly floats over Home/Chat with zero stuck screen or gap)
        AmeliaLoginOverlay(
            visible = !settings.isLoggedIn && !guestDismissed,
            initialName = settings.userName,
            initialEmail = settings.userEmail,
            onContinueWithGoogle = { name, email ->
                guestDismissed = true
                viewModel.completeLogin(name = name, email = email, authMode = "google")
            },
            onContinueWithEmail = { name, email ->
                guestDismissed = true
                viewModel.completeLogin(name = name, email = email, authMode = "email")
            },
            onContinueAsGuest = {
                guestDismissed = true
                viewModel.completeLogin(name = settings.userName.ifBlank { "Rio" }, email = "", authMode = "guest")
            }
        )
    }
}
