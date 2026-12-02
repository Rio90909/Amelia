package com.amelia.ai.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenElement(
    val index: Int,
    val label: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val bounds: Rect
)

data class ScreenSnapshot(
    val packageName: String,
    val appLabel: String,
    val visibleTexts: List<String>,
    val interactiveElements: List<ScreenElement>,
    val capturedAtMillis: Long = System.currentTimeMillis()
) {
    fun summarizeForAi(): String {
        val header = "Active app: ${appLabel.ifBlank { packageName }}"
        val texts = visibleTexts.take(35).joinToString(" | ")
        val buttons = interactiveElements.take(20).joinToString(", ") { it.label }
        return buildString {
            append(header)
            if (texts.isNotBlank()) append("\nVisible text: $texts")
            if (buttons.isNotBlank()) append("\nTappable items: $buttons")
        }
    }
}

enum class ScrollDirection { DOWN, UP, LEFT, RIGHT }

/**
 * Invisible background AccessibilityService for Amelia v4.
 * - Quietly reads screen content during live sessions (zero intrusive badges or floating icons).
 * - Taps buttons/videos, types or edits text (delete letter / delete word / send), scrolls, and navigates across every app.
 * - Renders only the subtle touch-transparent pink edge light while a live session is active.
 */
class AmeliaAccessibilityService : AccessibilityService() {

    private var edgeLightOverlay: AmeliaEdgeLightOverlay? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
        edgeLightOverlay = AmeliaEdgeLightOverlay(this)
        edgeLightOverlay?.setState(pendingEdgeState)
        refreshSnapshot()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            _currentPackageName.value = pkg
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            refreshSnapshot()
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        edgeLightOverlay?.hideImmediately()
        edgeLightOverlay = null
        if (instance === this) instance = null
        _isServiceConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        edgeLightOverlay?.hideImmediately()
        edgeLightOverlay = null
        if (instance === this) instance = null
        _isServiceConnected.value = false
        super.onDestroy()
    }

    fun refreshSnapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty().ifBlank { _currentPackageName.value }
        val appLabel = resolveAppLabel(pkg)
        val texts = LinkedHashSet<String>()
        val elements = mutableListOf<ScreenElement>()

        traverseNode(root, texts, elements)

        val snapshot = ScreenSnapshot(
            packageName = pkg,
            appLabel = appLabel,
            visibleTexts = texts.toList(),
            interactiveElements = elements
        )
        _latestSnapshot.value = snapshot
        return snapshot
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        texts: LinkedHashSet<String>,
        elements: MutableList<ScreenElement>
    ) {
        if (node == null || !node.isVisibleToUser) return

        val rawText = node.text?.toString()?.trim().orEmpty()
        val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
        val bestLabel = rawText.ifBlank { rawDesc }

        if (bestLabel.isNotBlank()) {
            texts.add(bestLabel.take(160))
        }

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        val hasSize = bounds.width() > 6 && bounds.height() > 6

        if (hasSize && (node.isClickable || node.isEditable) && bestLabel.isNotBlank()) {
            val dup = elements.any {
                it.label.equals(bestLabel, ignoreCase = true) &&
                    kotlin.math.abs(it.bounds.centerX() - bounds.centerX()) < 24 &&
                    kotlin.math.abs(it.bounds.centerY() - bounds.centerY()) < 24
            }
            if (!dup && elements.size < 80) {
                elements.add(
                    ScreenElement(
                        index = elements.size + 1,
                        label = bestLabel.take(90),
                        className = node.className?.toString().orEmpty(),
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        bounds = bounds
                    )
                )
            }
        }

        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), texts, elements)
        }
    }

    fun tapElementByText(query: String): Boolean {
        val cleaned = query.trim().lowercase()
        if (cleaned.isBlank()) return false

        val root = rootInActiveWindow ?: return false
        val matches = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
        collectTextMatches(root, cleaned, matches)
        val best = matches.maxByOrNull { it.first }?.second ?: return false

        var clickable: AccessibilityNodeInfo? = best
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        val rect = Rect()
        best.getBoundsInScreen(rect)
        return if (!rect.isEmpty) tapAtCoordinates(rect.exactCenterX(), rect.exactCenterY()) else false
    }

    private fun collectTextMatches(
        node: AccessibilityNodeInfo?,
        queryLower: String,
        out: MutableList<Pair<Int, AccessibilityNodeInfo>>
    ) {
        if (node == null || !node.isVisibleToUser) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val combined = listOf(text, desc).filter { it.isNotBlank() }.joinToString(" ").lowercase()

        if (combined.isNotBlank()) {
            val score = when {
                combined == queryLower -> 100
                combined.startsWith(queryLower) -> 85
                combined.contains(queryLower) -> 70
                else -> {
                    val tokens = queryLower.split(" ").filter { it.length >= 2 }
                    val hitCount = tokens.count { combined.contains(it) }
                    if (tokens.isNotEmpty() && hitCount == tokens.size) 60
                    else if (hitCount > 0) 30 + hitCount * 10
                    else 0
                }
            }
            if (score > 0) {
                val clickBonus = if (node.isClickable) 8 else 0
                out.add((score + clickBonus) to node)
            }
        }

        for (i in 0 until node.childCount) {
            collectTextMatches(node.getChild(i), queryLower, out)
        }
    }

    /**
     * Finds and taps the best matching playable video card on YouTube search results.
     */
    fun tapFirstYouTubeVideo(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val queryTokens = query.lowercase().split(" ").filter { it.length >= 2 }
        val candidates = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
        collectYouTubeCandidates(root, queryTokens, candidates)

        val chosen = candidates.maxByOrNull { it.first }?.second ?: return false
        var clickable: AccessibilityNodeInfo? = chosen
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        val rect = Rect()
        chosen.getBoundsInScreen(rect)
        return if (!rect.isEmpty) tapAtCoordinates(rect.exactCenterX(), rect.exactCenterY()) else false
    }

    private fun collectYouTubeCandidates(
        node: AccessibilityNodeInfo?,
        queryTokens: List<String>,
        out: MutableList<Pair<Int, AccessibilityNodeInfo>>
    ) {
        if (node == null || !node.isVisibleToUser) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val dm = resources.displayMetrics
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = desc.ifBlank { text }
        val lower = label.lowercase()

        // Skip top search bar and tiny chips; look for real video titles/cards in main feed region
        val inFeedRegion = rect.top > (dm.heightPixels * 0.14f) && rect.bottom < (dm.heightPixels * 0.88f)
        val looksLikeAd = lower.contains("sponsored") || lower.startsWith("ad ")
        val looksLikeVideo = label.length >= 12 && (
            lower.contains("minute") || lower.contains("second") || lower.contains("views") ||
                lower.contains("ago") || rect.height() >= (dm.density * 52)
            )

        if (inFeedRegion && !looksLikeAd && looksLikeVideo && (node.isClickable || node.parent?.isClickable == true)) {
            val tokenHits = queryTokens.count { lower.contains(it) }
            val positionBonus = ((dm.heightPixels - rect.top).coerceAtLeast(0) / 100)
            out.add((50 + tokenHits * 25 + positionBonus) to node)
        }

        for (i in 0 until node.childCount) {
            collectYouTubeCandidates(node.getChild(i), queryTokens, out)
        }
    }

    fun typeTextIntoFocusedField(text: String, append: Boolean = false): Boolean {
        val target = findEditableNode() ?: return false
        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val existing = target.text?.toString().orEmpty()
        val newText = if (append && existing.isNotBlank()) "$existing $text" else text
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun deleteOneLetterInFocusedField(): Boolean {
        val target = findEditableNode() ?: return false
        val existing = target.text?.toString().orEmpty()
        if (existing.isEmpty()) return false
        val updated = existing.dropLast(1)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun deleteOneWordInFocusedField(): Boolean {
        val target = findEditableNode() ?: return false
        val existing = target.text?.toString().orEmpty()
        if (existing.isEmpty()) return false
        val trimmedEnd = existing.trimEnd()
        val lastSpace = trimmedEnd.lastIndexOf(' ')
        val updated = if (lastSpace <= 0) "" else trimmedEnd.substring(0, lastSpace)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun clearFocusedField(): Boolean {
        val target = findEditableNode() ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun tapSendButton(): Boolean {
        val keywords = listOf("send", "submit", "post", "reply", "search", "go", "भेजें")
        for (kw in keywords) {
            if (tapElementByText(kw)) return true
        }
        return false
    }

    private fun findEditableNode(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isEditable) return focused
        return findFirstEditable(root)
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null || !node.isVisibleToUser) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun tapAtCoordinates(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun performScroll(direction: ScrollDirection): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val path = Path().apply {
            when (direction) {
                ScrollDirection.DOWN -> {
                    moveTo(w * 0.5f, h * 0.74f)
                    lineTo(w * 0.5f, h * 0.28f)
                }
                ScrollDirection.UP -> {
                    moveTo(w * 0.5f, h * 0.28f)
                    lineTo(w * 0.5f, h * 0.74f)
                }
                ScrollDirection.LEFT -> {
                    moveTo(w * 0.80f, h * 0.5f)
                    lineTo(w * 0.20f, h * 0.5f)
                }
                ScrollDirection.RIGHT -> {
                    moveTo(w * 0.20f, h * 0.5f)
                    lineTo(w * 0.80f, h * 0.5f)
                }
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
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

    companion object {
        @Volatile
        private var instance: AmeliaAccessibilityService? = null

        @Volatile
        private var pendingEdgeState: EdgeLightState = EdgeLightState.OFF

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _currentPackageName = MutableStateFlow("")
        val currentPackageName: StateFlow<String> = _currentPackageName.asStateFlow()

        private val _latestSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
        val latestSnapshot: StateFlow<ScreenSnapshot?> = _latestSnapshot.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (_isServiceConnected.value && instance != null) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expected = "${context.packageName}/${AmeliaAccessibilityService::class.java.name}"
            val shortExpected = "${context.packageName}/.accessibility.AmeliaAccessibilityService"
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                val entry = splitter.next()
                if (entry.equals(expected, ignoreCase = true) || entry.equals(shortExpected, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        fun setEdgeLightState(state: EdgeLightState) {
            pendingEdgeState = state
            if (state == EdgeLightState.OFF) {
                instance?.edgeLightOverlay?.updateLiveCaption("")
            }
            instance?.edgeLightOverlay?.setState(state)
        }

        fun updateEdgeLightAmplitude(amplitude: Float) {
            instance?.edgeLightOverlay?.updateSpeechAmplitude(amplitude)
        }

        fun updateLiveCaption(text: String) {
            instance?.edgeLightOverlay?.updateLiveCaption(text)
        }

        fun captureCurrentScreen(): ScreenSnapshot? = instance?.refreshSnapshot()

        fun tapByText(query: String): Boolean = instance?.tapElementByText(query) == true

        fun tapFirstYouTubeVideo(query: String): Boolean = instance?.tapFirstYouTubeVideo(query) == true

        fun typeText(text: String, append: Boolean = false): Boolean =
            instance?.typeTextIntoFocusedField(text, append) == true

        fun deleteOneLetter(): Boolean = instance?.deleteOneLetterInFocusedField() == true

        fun deleteOneWord(): Boolean = instance?.deleteOneWordInFocusedField() == true

        fun clearField(): Boolean = instance?.clearFocusedField() == true

        fun tapSend(): Boolean = instance?.tapSendButton() == true

        fun scroll(direction: ScrollDirection): Boolean = instance?.performScroll(direction) == true

        fun performBack(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) == true

        fun performHome(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) == true

        fun performRecents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true
    }
}
