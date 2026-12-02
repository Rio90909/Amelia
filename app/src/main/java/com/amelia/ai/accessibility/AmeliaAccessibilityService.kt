package com.amelia.ai.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.local.AmeliaDatabase
import com.amelia.ai.data.prefs.AmeliaPreferences
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.data.repository.AmeliaRepository
import com.amelia.ai.voice.AmeliaVoiceEngine
import com.amelia.ai.voice.ScreenNavAction
import com.amelia.ai.voice.VoiceCommandRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ScreenElementItem(
    val number: Int,
    val label: String,
    val isClickable: Boolean,
    val bounds: Rect
)

data class LiveScreenReadout(
    val packageName: String = "",
    val appDisplayName: String = "",
    val allTextItems: List<String> = emptyList(),
    val interactiveElements: List<ScreenElementItem> = emptyList(),
    val timestampMs: Long = 0L
) {
    fun buildSpokenSummary(isHindi: Boolean): String {
        val appTitle = appDisplayName.ifBlank { packageName.substringAfterLast('.').ifBlank { "this screen" } }
        if (allTextItems.isEmpty() && interactiveElements.isEmpty()) {
            return if (isHindi) {
                "मुझे अभी $appTitle की स्क्रीन पर कोई टेक्स्ट या बटन नहीं दिख रहा।"
            } else {
                "I can't see any readable text or buttons on $appTitle right now."
            }
        }
        val topTexts = allTextItems.take(8).joinToString(", ")
        val topButtons = interactiveElements.take(6).joinToString(", ") { "${it.number}: ${it.label}" }
        return if (isHindi) {
            buildString {
                append("अभी स्क्रीन पर $appTitle खुला है। ")
                if (topTexts.isNotBlank()) append("यहाँ दिख रहा है: $topTexts। ")
                if (topButtons.isNotBlank()) append("टैप करने के लिए नंबर हैं: $topButtons।")
            }
        } else {
            buildString {
                append("You're on $appTitle. ")
                if (topTexts.isNotBlank()) append("I see: $topTexts. ")
                if (topButtons.isNotBlank()) append("Tappable buttons: $topButtons.")
            }
        }
    }

    fun buildAiContextString(): String {
        val appTitle = appDisplayName.ifBlank { packageName }
        val texts = allTextItems.take(25).joinToString(" | ")
        val buttons = interactiveElements.take(20).joinToString(", ") { "#${it.number} ${it.label}" }
        return "Active app: $appTitle. Visible text: $texts. Interactive elements: $buttons."
    }
}

enum class ScrollDirection {
    DOWN,
    UP,
    RIGHT,
    LEFT
}

class AmeliaAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var overlayManager: AmeliaOverlayManager? = null
    private var globalVoiceEngine: AmeliaVoiceEngine? = null
    private var repository: AmeliaRepository? = null
    private var latestSettings: AmeliaUserSettings = AmeliaUserSettings()
    private var chainJob: Job? = null
    private var crossAppAiJob: Job? = null
    private var lastCaptureTimeMs = 0L

    private val refreshOverlayRunnable = Runnable {
        val readout = captureCurrentScreen()
        overlayManager?.updateNumbersIfVisible(readout.interactiveElements)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true

        val manager = AmeliaOverlayManager(
            serviceContext = this,
            onFloatingMicTapped = { toggleCrossAppListening() },
            onFloatingMicLongPressed = {
                hideFloatingMic()
                globalVoiceEngine?.speak("Floating mic hidden. Open Amelia anytime to bring me back.")
            }
        )
        overlayManager = manager

        val voice = AmeliaVoiceEngine(applicationContext, serviceScope)
        globalVoiceEngine = voice

        val prefs = AmeliaPreferences(applicationContext)
        val repo = AmeliaRepository(AmeliaDatabase.getInstance(applicationContext), prefs)
        repository = repo

        serviceScope.launch {
            prefs.settingsFlow.collect { s ->
                latestSettings = s
                voice.setPreferredVoice(s.selectedVoiceName)
            }
        }

        serviceScope.launch {
            manager.overlayMode.collect { mode ->
                _overlayMode.value = mode
            }
        }
        serviceScope.launch {
            manager.floatingMicVisible.collect { visible ->
                _floatingMicVisible.value = visible
            }
        }
        serviceScope.launch {
            voice.isListening.collect { listening ->
                _crossAppListening.value = listening
                overlayManager?.updateFloatingMicState(
                    isListening = listening,
                    isSpeaking = voice.isSpeaking.value
                )
            }
        }
        serviceScope.launch {
            voice.isSpeaking.collect { speaking ->
                overlayManager?.updateFloatingMicState(
                    isListening = voice.isListening.value,
                    isSpeaking = speaking
                )
            }
        }

        captureCurrentScreen()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                val now = System.currentTimeMillis()
                if (now - lastCaptureTimeMs >= 140L) {
                    lastCaptureTimeMs = now
                    val readout = captureCurrentScreen()
                    overlayManager?.updateNumbersIfVisible(readout.interactiveElements)
                } else {
                    mainHandler.removeCallbacks(refreshOverlayRunnable)
                    mainHandler.postDelayed(refreshOverlayRunnable, 160L)
                }
            }
        }
    }

    override fun onInterrupt() {
        // Service stays connected unless switched off by the user in Android Settings
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
        chainJob?.cancel()
        crossAppAiJob?.cancel()
        overlayManager?.destroyAll()
        overlayManager = null
        globalVoiceEngine?.release()
        globalVoiceEngine = null
        repository = null
        serviceScope.cancel()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _overlayMode.value = OverlayMode.NONE
        _floatingMicVisible.value = false
        _crossAppListening.value = false
    }

    // -------------------------------------------------------------------------
    // System-Wide Overlays: Show Numbers, Show Grid, Hide, Floating Amelia Orb
    // -------------------------------------------------------------------------

    fun showNumbersOverlay(): Int {
        val readout = captureCurrentScreen()
        overlayManager?.showNumbers(readout.interactiveElements)
        // Also ensure floating mic orb is available when controlling other apps
        if (readout.packageName.isNotBlank() && readout.packageName != packageName) {
            overlayManager?.showFloatingMic(isListening = _crossAppListening.value)
        }
        return readout.interactiveElements.size
    }

    fun showGridOverlay(
        columns: Int = AmeliaOverlayManager.DEFAULT_GRID_COLS,
        rows: Int = AmeliaOverlayManager.DEFAULT_GRID_ROWS
    ): Int {
        overlayManager?.showGrid(columns, rows)
        val activePkg = rootInActiveWindow?.packageName?.toString().orEmpty()
        if (activePkg.isNotBlank() && activePkg != packageName) {
            overlayManager?.showFloatingMic(isListening = _crossAppListening.value)
        }
        return columns * rows
    }

    fun hideOverlay() {
        overlayManager?.hideOverlay()
    }

    fun showFloatingMic() {
        overlayManager?.showFloatingMic(isListening = _crossAppListening.value)
    }

    fun hideFloatingMic() {
        globalVoiceEngine?.stopListening()
        overlayManager?.hideFloatingMic()
    }

    fun getCurrentOverlayMode(): OverlayMode = _overlayMode.value

    // -------------------------------------------------------------------------
    // Cross-App Hands-Free Voice Control (works in YouTube, WhatsApp, Chrome, etc.)
    // -------------------------------------------------------------------------

    fun toggleCrossAppListening(continuous: Boolean = latestSettings.alwaysListening) {
        val engine = globalVoiceEngine ?: return
        if (engine.isListening.value) {
            engine.stopListening()
        } else {
            overlayManager?.showFloatingMic(isListening = true, statusHint = "Listening…")
            engine.startListening(
                continuous = continuous,
                wakeWordOnlyMode = false
            ) { transcript, _ ->
                handleCrossAppUtterance(transcript, userName = latestSettings.userName)
            }
        }
    }

    fun handleCrossAppUtterance(utterance: String, userName: String = latestSettings.userName) {
        val clean = utterance.trim()
        if (clean.isBlank()) return
        val outcome = VoiceCommandRouter.route(applicationContext, clean, userName)
        if (outcome.handled) {
            if (outcome.chainedSteps.isNotEmpty()) {
                executeChainedCommands(outcome.chainedSteps, userName, speakResults = true)
                return
            }
            if (outcome.navAction == ScreenNavAction.DescribeScreen) {
                val isHindi = AmeliaAiClient.looksLikeHindi(clean)
                val summary = captureCurrentScreen().buildSpokenSummary(isHindi)
                globalVoiceEngine?.speak(summary, forceHindi = isHindi)
                return
            }
            if (outcome.replyText.isNotBlank()) {
                globalVoiceEngine?.speak(outcome.replyText)
            }
            return
        }

        // If the user spoke a short visible button/label name directly, tap it!
        if (clean.split(" ").size <= 3) {
            val tapped = tapByText(clean)
            if (tapped != null) {
                globalVoiceEngine?.speak("Tapped $tapped.")
                return
            }
        }

        // Otherwise answer naturally using Amelia's AI + local memory + live screen context!
        val repo = repository
        if (repo != null) {
            val screenSummary = captureCurrentScreen().buildAiContextString()
            crossAppAiJob?.cancel()
            crossAppAiJob = serviceScope.launch {
                val reply = repo.sendMessageToAmelia(
                    userMessage = clean,
                    screenContextSummary = screenSummary
                )
                globalVoiceEngine?.speak(reply.text)
            }
        } else {
            globalVoiceEngine?.speak("Say show numbers, show grid, scroll down, go back, or tap a button name.")
        }
    }

    /**
     * Executes multi-step voice commands hands-free across apps ("Open YouTube and show numbers",
     * "Open WhatsApp and tap Search", "Scroll down and show numbers", etc.).
     */
    fun executeChainedCommands(
        steps: List<String>,
        userName: String,
        speakResults: Boolean = true,
        onFinalReply: ((String) -> Unit)? = null
    ) {
        if (steps.isEmpty()) return
        chainJob?.cancel()
        chainJob = serviceScope.launch {
            val replies = mutableListOf<String>()
            for ((index, step) in steps.withIndex()) {
                val outcome = VoiceCommandRouter.routeSingleStep(applicationContext, step, userName)
                if (outcome.navAction == ScreenNavAction.DescribeScreen) {
                    val isHindi = AmeliaAiClient.looksLikeHindi(step)
                    val summary = captureCurrentScreen().buildSpokenSummary(isHindi)
                    replies.add(summary)
                } else if (outcome.replyText.isNotBlank()) {
                    replies.add(outcome.replyText)
                }

                // Wait for app launch / screen transition / scroll animation before running next step
                if (index < steps.lastIndex) {
                    val lower = step.lowercase()
                    val waitMs = when {
                        lower.startsWith("open ") || lower.contains("youtube") || lower.contains("play ") -> 1600L
                        lower.contains("back") || lower.contains("home") -> 750L
                        lower.contains("down") || lower.contains("up") || lower.contains("right") || lower.contains("left") || lower.contains("wrong") -> 650L
                        else -> 800L
                    }
                    delay(waitMs)
                    // Refresh live tree for the next step
                    captureCurrentScreen()
                }
            }

            val combined = replies.lastOrNull().orEmpty()
            if (combined.isNotBlank()) {
                onFinalReply?.invoke(combined)
                if (speakResults) {
                    globalVoiceEngine?.speak(combined)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Live Screen Capture across EVERY App (Buttons, Links, Text, Icons, Inputs)
    // -------------------------------------------------------------------------

    private fun resolveActiveAppRoot(): AccessibilityNodeInfo? {
        // Prefer an application window that isn't our own Accessibility overlay
        try {
            val allWindows = windows
            if (!allWindows.isNullOrEmpty()) {
                val activeAppWindow = allWindows.firstOrNull { win ->
                    win.type == AccessibilityWindowInfo.TYPE_APPLICATION && win.isActive && win.root != null
                } ?: allWindows.firstOrNull { win ->
                    win.type == AccessibilityWindowInfo.TYPE_APPLICATION && win.root != null
                }
                if (activeAppWindow?.root != null) {
                    return activeAppWindow.root
                }
            }
        } catch (_: Exception) {
        }
        return rootInActiveWindow
    }

    fun captureCurrentScreen(): LiveScreenReadout {
        val root = resolveActiveAppRoot() ?: return _latestReadout.value
        val pkg = root.packageName?.toString().orEmpty()
        val appLabel = resolveAppLabel(pkg)

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(720)
        val screenH = dm.heightPixels.coerceAtLeast(1280)
        val screenRect = Rect(0, 0, screenW, screenH)

        val textSeen = LinkedHashSet<String>()
        val rawInteractive = mutableListOf<Triple<String, Rect, Boolean>>()

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 30) return
            if (!node.isVisibleToUser) return

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = node.hintText?.toString()?.trim().orEmpty()
            val bestLabel = when {
                text.isNotBlank() -> text
                desc.isNotBlank() -> desc
                hint.isNotBlank() -> hint
                else -> ""
            }

            if (bestLabel.isNotBlank()) {
                textSeen.add(bestLabel.take(120))
            }

            val className = node.className?.toString().orEmpty()
            val isExplicitActionable = node.isClickable ||
                node.isCheckable ||
                node.isEditable ||
                node.actionList.any {
                    it.id == AccessibilityNodeInfo.ACTION_CLICK ||
                        it.id == AccessibilityNodeInfo.ACTION_SELECT
                }

            val isLikelyInteractiveClass = node.isEnabled && (
                className.endsWith("Button") ||
                    className.endsWith("ImageButton") ||
                    className.endsWith("Switch") ||
                    className.endsWith("CheckBox") ||
                    className.endsWith("RadioButton") ||
                    className.endsWith("EditText") ||
                    className.endsWith("Tab")
                )

            if (isExplicitActionable || isLikelyInteractiveClass) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val visibleRect = Rect(rect)
                val intersectsScreen = visibleRect.intersect(screenRect)
                val isGiantBackdrop = rect.width() > (screenW * 0.94f) &&
                    rect.height() > (screenH * 0.80f) &&
                    node.childCount > 2

                if (intersectsScreen && !isGiantBackdrop && visibleRect.width() >= 18 && visibleRect.height() >= 18) {
                    val label = bestLabel
                        .ifBlank { collectChildText(node) }
                        .ifBlank { fallbackLabelForClass(className, node.isEditable) }
                    rawInteractive.add(Triple(label.take(80), visibleRect, true))
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    traverse(child, depth + 1)
                }
            }
        }

        traverse(root, 0)

        // Sort top-to-bottom, left-to-right and spatially deduplicate nested overlapping wrappers
        val deduped = mutableListOf<Triple<String, Rect, Boolean>>()
        val sorted = rawInteractive.sortedWith(
            compareBy<Triple<String, Rect, Boolean>> { it.second.top / 36 }
                .thenBy { it.second.left }
        )
        val minCenterDistPx = (24f * dm.density).toInt().coerceAtLeast(24)

        for (candidate in sorted) {
            val (label, rect, _) = candidate
            val duplicate = deduped.any { (_, existingRect, _) ->
                val dx = kotlin.math.abs(existingRect.centerX() - rect.centerX())
                val dy = kotlin.math.abs(existingRect.centerY() - rect.centerY())
                dx < minCenterDistPx && dy < minCenterDistPx
            }
            if (!duplicate) {
                deduped.add(Triple(label, rect, true))
            }
            if (deduped.size >= MAX_NUMBERED_ELEMENTS) break
        }

        val numberedItems = deduped.mapIndexed { idx, (label, bounds, clickable) ->
            ScreenElementItem(
                number = idx + 1,
                label = label,
                isClickable = clickable,
                bounds = bounds
            )
        }

        val readout = LiveScreenReadout(
            packageName = pkg,
            appDisplayName = appLabel,
            allTextItems = textSeen.take(45),
            interactiveElements = numberedItems,
            timestampMs = System.currentTimeMillis()
        )
        _latestReadout.value = readout
        return readout
    }

    // -------------------------------------------------------------------------
    // Tap by Number, Tap by Grid Cell, Tap by Text, Type Text, Scroll, System Nav
    // -------------------------------------------------------------------------

    /**
     * Taps the Nth numbered element on the active screen (1-based) in ANY app.
     * Uses the exact displayed badge list when Numbers overlay is visible so badge #7 always taps #7.
     */
    fun tapByNumber(number: Int): String? {
        val currentDisplayed = if (_overlayMode.value == OverlayMode.NUMBERS) {
            overlayManager?.getDisplayedElements().orEmpty()
        } else {
            emptyList()
        }
        val elements = currentDisplayed.ifEmpty { captureCurrentScreen().interactiveElements }
        val item = elements.firstOrNull { it.number == number } ?: return null

        val cx = item.bounds.exactCenterX()
        val cy = item.bounds.exactCenterY()
        overlayManager?.flashTapIndicator(cx, cy)

        val tappedByNode = tapNodeMatchingBounds(resolveActiveAppRoot(), item.bounds)
        if (!tappedByNode) {
            tapAtCoordinates(cx, cy)
        }

        // Refresh badges after the tap settles
        if (_overlayMode.value == OverlayMode.NUMBERS) {
            mainHandler.postDelayed(refreshOverlayRunnable, 450L)
        }
        return item.label
    }

    /**
     * Taps the center of grid cell #N (1..32) when Show Grid is active (or on demand).
     */
    fun tapGridCell(number: Int): Boolean {
        val manager = overlayManager ?: return false
        var cell = manager.getGridCell(number)
        if (cell == null) {
            manager.showGrid()
            cell = manager.getGridCell(number)
        }
        if (cell == null) return false

        overlayManager?.flashTapIndicator(cell.centerX, cell.centerY)
        tapAtCoordinates(cell.centerX, cell.centerY)
        return true
    }

    /**
     * Taps any visible text, button, link, or icon description on screen in ANY app by voice query.
     */
    fun tapByText(query: String): String? {
        val target = query.trim().lowercase()
        if (target.isBlank()) return null

        val root = resolveActiveAppRoot() ?: return null
        val matches = mutableListOf<Pair<AccessibilityNodeInfo, Int>>()

        fun search(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 30) return
            if (!node.isVisibleToUser) return

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = node.hintText?.toString()?.trim().orEmpty()
            val label = text.ifBlank { desc }.ifBlank { hint }
            val lower = label.lowercase()

            if (lower.isNotBlank()) {
                when {
                    lower == target -> matches.add(node to 0)
                    lower.startsWith(target) -> matches.add(node to 1)
                    lower.contains(target) -> matches.add(node to 2)
                }
            }
            for (i in 0 until node.childCount) {
                search(node.getChild(i), depth + 1)
            }
        }

        search(root, 0)
        val best = matches.minByOrNull { it.second }?.first ?: return null
        val matchedLabel = best.text?.toString()?.ifBlank { null }
            ?: best.contentDescription?.toString()?.ifBlank { null }
            ?: best.hintText?.toString()?.ifBlank { null }
            ?: query

        val rect = Rect()
        best.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            overlayManager?.flashTapIndicator(rect.exactCenterX(), rect.exactCenterY())
        }

        if (clickNodeOrParent(best)) {
            if (_overlayMode.value == OverlayMode.NUMBERS) {
                mainHandler.postDelayed(refreshOverlayRunnable, 450L)
            }
            return matchedLabel
        }

        if (!rect.isEmpty) {
            tapAtCoordinates(rect.exactCenterX(), rect.exactCenterY())
            if (_overlayMode.value == OverlayMode.NUMBERS) {
                mainHandler.postDelayed(refreshOverlayRunnable, 450L)
            }
            return matchedLabel
        }
        return null
    }

    /**
     * Types text into the currently focused (or first visible) editable field in ANY app.
     */
    fun typeTextIntoFocusedField(text: String): Boolean {
        val root = resolveActiveAppRoot() ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val targetNode = if (focused != null && focused.isEditable) {
            focused
        } else {
            findFirstEditableNode(root, 0)
        } ?: return false

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /**
     * Smooth gesture scrolling across ANY app: down, up, double down, double up, right, left (wrong).
     */
    fun performScroll(direction: ScrollDirection, count: Int = 1): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(720f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(1280f)

        val (startX, startY, endX, endY) = when (direction) {
            ScrollDirection.DOWN -> Quad(w * 0.5f, h * 0.72f, w * 0.5f, h * 0.28f)
            ScrollDirection.UP -> Quad(w * 0.5f, h * 0.30f, w * 0.5f, h * 0.74f)
            ScrollDirection.RIGHT -> Quad(w * 0.80f, h * 0.50f, w * 0.20f, h * 0.50f)
            ScrollDirection.LEFT -> Quad(w * 0.20f, h * 0.50f, w * 0.80f, h * 0.50f)
        }

        val repeats = count.coerceIn(1, 3)
        for (i in 0 until repeats) {
            mainHandler.postDelayed({
                dispatchSwipe(startX, startY, endX, endY, 260L)
            }, i * 340L)
        }
        if (_overlayMode.value == OverlayMode.NUMBERS) {
            mainHandler.postDelayed(refreshOverlayRunnable, repeats * 360L + 220L)
        }
        return true
    }

    fun performSystemBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performSystemHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 25) return null
        if (node.isVisibleToUser && node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditableNode(node.getChild(i), depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 6) {
            if (current.isClickable) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
            hops++
        }
        return false
    }

    private fun tapNodeMatchingBounds(root: AccessibilityNodeInfo?, targetBounds: Rect): Boolean {
        if (root == null) return false
        val rect = Rect()
        root.getBoundsInScreen(rect)
        if (rect == targetBounds && (root.isClickable || root.isCheckable || root.isEditable)) {
            if (root.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        for (i in 0 until root.childCount) {
            if (tapNodeMatchingBounds(root.getChild(i), targetBounds)) return true
        }
        return false
    }

    private fun tapAtCoordinates(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun collectChildText(node: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 5 || sb.length > 60) return
            val t = n.text?.toString()?.trim().orEmpty()
            val d = n.contentDescription?.toString()?.trim().orEmpty()
            val piece = t.ifBlank { d }
            if (piece.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append(" ")
                sb.append(piece)
            }
            for (i in 0 until n.childCount) {
                walk(n.getChild(i), depth + 1)
            }
        }
        walk(node, 0)
        return sb.toString().trim()
    }

    private fun fallbackLabelForClass(className: String, isEditable: Boolean): String {
        return when {
            isEditable || className.endsWith("EditText") -> "Text input"
            className.endsWith("ImageButton") -> "Icon button"
            className.endsWith("ImageView") -> "Icon"
            className.endsWith("Switch") -> "Switch"
            className.endsWith("CheckBox") -> "Checkbox"
            className.endsWith("RadioButton") -> "Option"
            className.endsWith("Tab") -> "Tab"
            else -> "Button"
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isBlank()) return ""
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private data class Quad(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    companion object {
        const val MAX_NUMBERED_ELEMENTS = 60

        @Volatile
        var instance: AmeliaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _latestReadout = MutableStateFlow(LiveScreenReadout())
        val latestReadout: StateFlow<LiveScreenReadout> = _latestReadout.asStateFlow()

        private val _overlayMode = MutableStateFlow(OverlayMode.NONE)
        val overlayMode: StateFlow<OverlayMode> = _overlayMode.asStateFlow()

        private val _floatingMicVisible = MutableStateFlow(false)
        val floatingMicVisible: StateFlow<Boolean> = _floatingMicVisible.asStateFlow()

        private val _crossAppListening = MutableStateFlow(false)
        val crossAppListening: StateFlow<Boolean> = _crossAppListening.asStateFlow()

        fun isEnabledInSystemSettings(context: Context): Boolean {
            if (instance != null && _isConnected.value) return true
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expected = ComponentName(context, AmeliaAccessibilityService::class.java).flattenToString()
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = splitter.next()
                if (component.equals(expected, ignoreCase = true) ||
                    component.contains("AmeliaAccessibilityService", ignoreCase = true)
                ) {
                    return true
                }
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            try {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }
}
