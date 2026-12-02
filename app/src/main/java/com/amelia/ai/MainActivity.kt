package com.amelia.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amelia.ai.ui.components.AmeliaBottomNavBar
import com.amelia.ai.ui.components.MainNavTab
import com.amelia.ai.ui.screens.AccessibilitySetupScreen
import com.amelia.ai.ui.screens.ChatScreen
import com.amelia.ai.ui.screens.CodeViewerScreen
import com.amelia.ai.ui.screens.HomeScreen
import com.amelia.ai.ui.screens.LoginScreen
import com.amelia.ai.ui.screens.MemoryScreen
import com.amelia.ai.ui.screens.SettingsScreen
import com.amelia.ai.ui.screens.VideoCallScreen
import com.amelia.ai.ui.screens.VoiceScreen
import com.amelia.ai.ui.screens.WelcomeScreen
import com.amelia.ai.ui.theme.AmeliaAccentTheme
import com.amelia.ai.ui.theme.AmeliaTheme
import com.amelia.ai.viewmodel.AmeliaViewModel
import com.amelia.ai.voice.ScreenNavAction
import kotlinx.coroutines.launch

object AmeliaRoutes {
    const val LOGIN = "login"
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val CHAT = "chat"
    const val VOICE = "voice"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val VIDEO_CALL = "video_call"
    const val CODE_VIEWER = "code_viewer"
    const val ACCESSIBILITY_SETUP = "accessibility_setup"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            AmeliaApp()
        }
    }
}

@Composable
fun AmeliaApp(
    viewModel: AmeliaViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memoryNotes by viewModel.memoryNotes.collectAsStateWithLifecycle()
    val apiKeySlots by viewModel.apiKeySlots.collectAsStateWithLifecycle()
    val codeSnippets by viewModel.codeSnippets.collectAsStateWithLifecycle()
    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val localStorageBytes by viewModel.localStorageBytes.collectAsStateWithLifecycle()

    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val liveScreenReadout by viewModel.liveScreenReadout.collectAsStateWithLifecycle()
    val overlayMode by viewModel.overlayMode.collectAsStateWithLifecycle()
    val floatingMicVisible by viewModel.floatingMicVisible.collectAsStateWithLifecycle()

    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val mouthOpenness by viewModel.mouthOpenness.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val lastAmeliaSpeech by viewModel.lastAmeliaSpeech.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingImageUri by viewModel.pendingImageUri.collectAsStateWithLifecycle()
    val pendingCallNumber by viewModel.pendingCallNumber.collectAsStateWithLifecycle()
    val activeCodePreview by viewModel.activeCodePreview.collectAsStateWithLifecycle()

    val callDurationSeconds by viewModel.callDurationSeconds.collectAsStateWithLifecycle()
    val callMuted by viewModel.callMuted.collectAsStateWithLifecycle()
    val callSpeakerOn by viewModel.callSpeakerOn.collectAsStateWithLifecycle()

    val homeScrollState = rememberScrollState()
    val voiceScrollState = rememberScrollState()
    val settingsScrollState = rememberScrollState()
    val chatListState = rememberLazyListState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AmeliaRoutes.LOGIN

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleTapToTalk(
                continuous = settings.alwaysListening,
                wakeWordOnly = false
            )
        } else {
            viewModel.showBanner("Microphone permission is needed so Amelia can hear you.")
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCallPermissionResult(granted)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImage(uri)
            viewModel.showBanner("Photo attached — send a message to ask Amelia about it!")
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importKeysJsonFromUri(uri)
        }
    }

    val requestMicAndListen: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.toggleTapToTalk(
                continuous = settings.alwaysListening,
                wakeWordOnly = false
            )
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handleToggleWakeWord: (Boolean) -> Unit = { enabled ->
        viewModel.setWakeWordEnabled(enabled)
        if (enabled) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.toggleTapToTalk(continuous = true, wakeWordOnly = true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val handleToggleAlwaysListening: (Boolean) -> Unit = { enabled ->
        viewModel.setAlwaysListening(enabled)
        if (enabled) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.toggleTapToTalk(continuous = true, wakeWordOnly = false)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(pendingCallNumber) {
        if (!pendingCallNumber.isNullOrBlank()) {
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissBanner()
    }

    LaunchedEffect(Unit) {
        viewModel.navEvents.collect { action ->
            val tabs = MainNavTab.entries
            val activeTabIdx = tabs.indexOfFirst { it.route == navController.currentDestination?.route }
            when (action) {
                ScreenNavAction.ScrollDown -> scope.launch {
                    when (navController.currentDestination?.route) {
                        AmeliaRoutes.HOME -> homeScrollState.animateScrollTo(homeScrollState.value + 380)
                        AmeliaRoutes.VOICE -> voiceScrollState.animateScrollTo(voiceScrollState.value + 380)
                        AmeliaRoutes.SETTINGS -> settingsScrollState.animateScrollTo(settingsScrollState.value + 380)
                        AmeliaRoutes.CHAT -> if (messages.isNotEmpty()) {
                            chatListState.animateScrollToItem((chatListState.firstVisibleItemIndex + 2).coerceAtMost(messages.lastIndex))
                        }
                    }
                }
                ScreenNavAction.DoubleScrollDown -> scope.launch {
                    when (navController.currentDestination?.route) {
                        AmeliaRoutes.HOME -> homeScrollState.animateScrollTo(homeScrollState.value + 820)
                        AmeliaRoutes.VOICE -> voiceScrollState.animateScrollTo(voiceScrollState.value + 820)
                        AmeliaRoutes.SETTINGS -> settingsScrollState.animateScrollTo(settingsScrollState.value + 820)
                        AmeliaRoutes.CHAT -> if (messages.isNotEmpty()) {
                            chatListState.animateScrollToItem(messages.lastIndex)
                        }
                    }
                }
                ScreenNavAction.ScrollUp -> scope.launch {
                    when (navController.currentDestination?.route) {
                        AmeliaRoutes.HOME -> homeScrollState.animateScrollTo((homeScrollState.value - 380).coerceAtLeast(0))
                        AmeliaRoutes.VOICE -> voiceScrollState.animateScrollTo((voiceScrollState.value - 380).coerceAtLeast(0))
                        AmeliaRoutes.SETTINGS -> settingsScrollState.animateScrollTo((settingsScrollState.value - 380).coerceAtLeast(0))
                        AmeliaRoutes.CHAT -> chatListState.animateScrollToItem((chatListState.firstVisibleItemIndex - 2).coerceAtLeast(0))
                    }
                }
                ScreenNavAction.DoubleScrollUp -> scope.launch {
                    when (navController.currentDestination?.route) {
                        AmeliaRoutes.HOME -> homeScrollState.animateScrollTo((homeScrollState.value - 820).coerceAtLeast(0))
                        AmeliaRoutes.VOICE -> voiceScrollState.animateScrollTo((voiceScrollState.value - 820).coerceAtLeast(0))
                        AmeliaRoutes.SETTINGS -> settingsScrollState.animateScrollTo((settingsScrollState.value - 820).coerceAtLeast(0))
                        AmeliaRoutes.CHAT -> chatListState.animateScrollToItem(0)
                    }
                }
                ScreenNavAction.MoveRight -> {
                    if (activeTabIdx >= 0) {
                        val nextTab = tabs[(activeTabIdx + 1) % tabs.size]
                        navController.navigate(nextTab.route) { launchSingleTop = true }
                    }
                }
                ScreenNavAction.MoveLeft -> {
                    if (activeTabIdx >= 0) {
                        val prevTab = tabs[(activeTabIdx - 1 + tabs.size) % tabs.size]
                        navController.navigate(prevTab.route) { launchSingleTop = true }
                    }
                }
                ScreenNavAction.GoBack -> {
                    navController.popBackStack()
                }
                is ScreenNavAction.TapNumber -> {
                    val items = viewModel.screenSnapshot.value.visibleItems
                    val chosen = items.getOrNull(action.number - 1)
                    if (chosen != null) {
                        when {
                            chosen.contains("Video", ignoreCase = true) -> navController.navigate(AmeliaRoutes.VIDEO_CALL)
                            chosen.contains("Memory", ignoreCase = true) -> navController.navigate(AmeliaRoutes.MEMORY)
                            chosen.contains("Code", ignoreCase = true) -> navController.navigate(AmeliaRoutes.CODE_VIEWER)
                            chosen.contains("Screen Control", ignoreCase = true) -> navController.navigate(AmeliaRoutes.ACCESSIBILITY_SETUP)
                            chosen.contains("Talk to Amelia", ignoreCase = true) -> requestMicAndListen()
                            else -> viewModel.handleUserInput(chosen, speakReply = true, fromVoice = true)
                        }
                    }
                }
                ScreenNavAction.OpenVideoCall -> {
                    navController.navigate(AmeliaRoutes.VIDEO_CALL) { launchSingleTop = true }
                }
                ScreenNavAction.OpenCodeViewer -> {
                    navController.navigate(AmeliaRoutes.CODE_VIEWER) { launchSingleTop = true }
                }
                ScreenNavAction.OpenAccessibilitySetup -> {
                    navController.navigate(AmeliaRoutes.ACCESSIBILITY_SETUP) { launchSingleTop = true }
                }
                ScreenNavAction.DescribeScreen -> Unit
            }
        }
    }

    val showBottomBar = currentRoute in setOf(
        AmeliaRoutes.HOME,
        AmeliaRoutes.CHAT,
        AmeliaRoutes.VOICE,
        AmeliaRoutes.MEMORY,
        AmeliaRoutes.SETTINGS
    )

    val startDestination = remember(settings.isLoggedIn, settings.hasCompletedWelcome) {
        when {
            !settings.isLoggedIn -> AmeliaRoutes.LOGIN
            !settings.hasCompletedWelcome -> AmeliaRoutes.WELCOME
            else -> AmeliaRoutes.HOME
        }
    }

    AmeliaTheme(
        darkTheme = settings.isDarkMode,
        accentTheme = AmeliaAccentTheme.fromId(settings.accentThemeId)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    AmeliaBottomNavBar(
                        currentRoute = currentRoute,
                        onSelectTab = { tab ->
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(AmeliaRoutes.HOME) { saveState = true }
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
                    .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else Dp.Hairline)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable(AmeliaRoutes.LOGIN) {
                        LoginScreen(
                            initialName = settings.userName,
                            initialEmail = settings.userEmail,
                            onContinue = { name, email ->
                                viewModel.completeLogin(name, email)
                                navController.navigate(AmeliaRoutes.WELCOME)
                            }
                        )
                    }

                    composable(AmeliaRoutes.WELCOME) {
                        WelcomeScreen(
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navController.navigate(AmeliaRoutes.LOGIN)
                                }
                            },
                            onGetStarted = {
                                viewModel.completeWelcome()
                                navController.navigate(AmeliaRoutes.HOME) {
                                    popUpTo(AmeliaRoutes.LOGIN) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(AmeliaRoutes.HOME) {
                        HomeScreen(
                            settings = settings,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isThinking = isThinking,
                            voiceAmplitude = voiceAmplitude,
                            partialTranscript = partialTranscript,
                            lastAmeliaSpeech = lastAmeliaSpeech,
                            scrollState = homeScrollState,
                            onToggleTheme = { viewModel.toggleDarkMode() },
                            onMicClick = requestMicAndListen,
                            onChipClick = { chip ->
                                when (chip) {
                                    "Talk to Amelia" -> requestMicAndListen()
                                    else -> viewModel.handleUserInput(chip, speakReply = true, fromVoice = true)
                                }
                            },
                            onOpenChat = {
                                navController.navigate(AmeliaRoutes.CHAT) { launchSingleTop = true }
                            },
                            onOpenVideoCall = {
                                navController.navigate(AmeliaRoutes.VIDEO_CALL) { launchSingleTop = true }
                            },
                            onRegisterScreenItems = { items ->
                                viewModel.updateScreenSnapshot("Home", items)
                            }
                        )
                    }

                    composable(AmeliaRoutes.CHAT) {
                        ChatScreen(
                            settings = settings,
                            messages = messages,
                            availableModels = availableModels,
                            isThinking = isThinking,
                            isListening = isListening,
                            pendingImageUri = pendingImageUri,
                            listState = chatListState,
                            onBack = {
                                navController.navigate(AmeliaRoutes.HOME) {
                                    popUpTo(AmeliaRoutes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onSelectModel = { viewModel.selectModel(it) },
                            onToggleLive = { viewModel.toggleLiveVoiceChat() },
                            onClearChat = { viewModel.clearChat() },
                            onOpenMemory = {
                                navController.navigate(AmeliaRoutes.MEMORY) { launchSingleTop = true }
                            },
                            onToggleTranslate = { viewModel.toggleTranslateMode() },
                            onOpenVideoCall = {
                                navController.navigate(AmeliaRoutes.VIDEO_CALL) { launchSingleTop = true }
                            },
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearPhoto = { viewModel.attachImage(null) },
                            onSendMessage = { text -> viewModel.handleUserInput(text) },
                            onMicClick = requestMicAndListen,
                            onSpeakMessage = { viewModel.voiceEngine.speak(it) },
                            onViewCode = { title, lang, code ->
                                viewModel.openCodeInViewer(title, lang, code)
                                navController.navigate(AmeliaRoutes.CODE_VIEWER) { launchSingleTop = true }
                            },
                            onRegisterScreenItems = { items ->
                                viewModel.updateScreenSnapshot("Chat", items)
                            }
                        )
                    }

                    composable(AmeliaRoutes.VOICE) {
                        VoiceScreen(
                            settings = settings,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isAccessibilityEnabled = accessibilityConnected,
                            overlayMode = overlayMode,
                            floatingMicVisible = floatingMicVisible,
                            voiceAmplitude = voiceAmplitude,
                            partialTranscript = partialTranscript,
                            lastAmeliaSpeech = lastAmeliaSpeech,
                            scrollState = voiceScrollState,
                            onTapTalk = requestMicAndListen,
                            onToggleWakeWord = handleToggleWakeWord,
                            onToggleAlwaysListening = handleToggleAlwaysListening,
                            onRunCommand = { cmd ->
                                viewModel.handleUserInput(cmd, speakReply = true, fromVoice = true)
                            },
                            onToggleNumbersOverlay = { viewModel.toggleShowNumbersOverlay() },
                            onToggleGridOverlay = { viewModel.toggleShowGridOverlay() },
                            onToggleFloatingMic = { viewModel.toggleFloatingMicOverlay() },
                            onOpenVideoCall = {
                                navController.navigate(AmeliaRoutes.VIDEO_CALL) { launchSingleTop = true }
                            },
                            onOpenAccessibilitySetup = {
                                navController.navigate(AmeliaRoutes.ACCESSIBILITY_SETUP) { launchSingleTop = true }
                            },
                            onRegisterScreenItems = { items ->
                                viewModel.updateScreenSnapshot("Voice", items)
                            }
                        )
                    }

                    composable(AmeliaRoutes.MEMORY) {
                        MemoryScreen(
                            notes = memoryNotes,
                            localStorageBytes = localStorageBytes,
                            longTermMemoryEnabled = settings.longTermMemoryEnabled,
                            onAddMemory = { cat, summary -> viewModel.addManualMemory(cat, summary) },
                            onTogglePin = { viewModel.toggleMemoryPin(it) },
                            onDeleteMemory = { viewModel.deleteMemory(it) },
                            onRegisterScreenItems = { items ->
                                viewModel.updateScreenSnapshot("Memory", items)
                            }
                        )
                    }

                    composable(AmeliaRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            apiKeySlots = apiKeySlots,
                            availableVoices = availableVoices,
                            savedSnippetsCount = codeSnippets.size,
                            isAccessibilityEnabled = accessibilityConnected,
                            scrollState = settingsScrollState,
                            onUpdateUserName = { viewModel.updateUserName(it) },
                            onSetDarkMode = { viewModel.setDarkMode(it) },
                            onSelectAccentTheme = { viewModel.setAccentTheme(it) },
                            onSelectVoice = { viewModel.selectVoice(it) },
                            onTestVoice = { viewModel.testVoice() },
                            onToggleWakeWord = handleToggleWakeWord,
                            onToggleAlwaysListening = handleToggleAlwaysListening,
                            onToggleLongTermMemory = { viewModel.setLongTermMemoryEnabled(it) },
                            onSaveApiKeySlot = { idx, lbl, prov, key, url, model ->
                                viewModel.saveApiKeySlot(idx, lbl, prov, key, url, model)
                            },
                            onDeleteApiKeySlot = { viewModel.deleteApiKeySlot(it) },
                            onResetKeyLimits = { viewModel.resetAllKeyLimits() },
                            onImportJsonFile = {
                                jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onImportJsonText = { raw -> viewModel.importKeysJsonText(raw) },
                            onOpenCodeViewer = {
                                navController.navigate(AmeliaRoutes.CODE_VIEWER) { launchSingleTop = true }
                            },
                            onOpenAccessibilitySetup = {
                                navController.navigate(AmeliaRoutes.ACCESSIBILITY_SETUP) { launchSingleTop = true }
                            },
                            onClearAllMemory = { viewModel.clearAllMemories() },
                            onRegisterScreenItems = { items ->
                                viewModel.updateScreenSnapshot("Settings", items)
                            }
                        )
                    }

                    composable(AmeliaRoutes.VIDEO_CALL) {
                        VideoCallScreen(
                            callDurationSeconds = callDurationSeconds,
                            isMuted = callMuted,
                            isSpeakerOn = callSpeakerOn,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            voiceAmplitude = voiceAmplitude,
                            mouthOpenness = mouthOpenness,
                            partialTranscript = partialTranscript,
                            lastAmeliaSpeech = lastAmeliaSpeech,
                            modelLabel = settings.selectedModelLabel,
                            onStartSession = { viewModel.startVideoCallSession() },
                            onToggleMute = { viewModel.toggleCallMute() },
                            onToggleSpeaker = { viewModel.toggleCallSpeaker() },
                            onTapTalk = requestMicAndListen,
                            onDisposeSession = { viewModel.endVideoCallSession() },
                            onEndCall = {
                                viewModel.endVideoCallSession()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(AmeliaRoutes.CODE_VIEWER) {
                        CodeViewerScreen(
                            activeCode = activeCodePreview,
                            savedSnippets = codeSnippets,
                            onSelectSnippet = { snippet ->
                                viewModel.openCodeInViewer(snippet.title, snippet.language, snippet.code)
                            },
                            onBack = { navController.popBackStack() },
                            onCopiedNotice = { viewModel.showBanner(it) }
                        )
                    }

                    composable(AmeliaRoutes.ACCESSIBILITY_SETUP) {
                        AccessibilitySetupScreen(
                            isServiceConnected = accessibilityConnected,
                            latestReadout = liveScreenReadout,
                            overlayMode = overlayMode,
                            floatingMicVisible = floatingMicVisible,
                            onBack = { navController.popBackStack() },
                            onReadScreenNow = {
                                viewModel.handleUserInput("What's on my screen?", speakReply = true, fromVoice = true)
                            },
                            onToggleNumbersOverlay = { viewModel.toggleShowNumbersOverlay() },
                            onToggleGridOverlay = { viewModel.toggleShowGridOverlay() },
                            onToggleFloatingMic = { viewModel.toggleFloatingMicOverlay() }
                        )
                    }
                }
            }
        }
    }
}
