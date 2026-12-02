package com.amelia.ai.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.OverlayMode
import com.amelia.ai.accessibility.ScrollDirection
import com.amelia.ai.data.ai.AmeliaAiClient

sealed interface ScreenNavAction {
    data object ScrollDown : ScreenNavAction
    data object ScrollUp : ScreenNavAction
    data object DoubleScrollDown : ScreenNavAction
    data object DoubleScrollUp : ScreenNavAction
    data object MoveRight : ScreenNavAction
    data object MoveLeft : ScreenNavAction
    data object GoBack : ScreenNavAction
    data class TapNumber(val number: Int) : ScreenNavAction
    data object DescribeScreen : ScreenNavAction
    data object OpenVideoCall : ScreenNavAction
    data object OpenCodeViewer : ScreenNavAction
    data object OpenAccessibilitySetup : ScreenNavAction
}

data class VoiceCommandOutcome(
    val handled: Boolean,
    val replyText: String = "",
    val navAction: ScreenNavAction? = null,
    val needsCallPermissionForNumber: String? = null,
    val chainedSteps: List<String> = emptyList()
)

object VoiceCommandRouter {

    /**
     * Routes a spoken utterance. Automatically detects compound multi-step commands
     * like "Open YouTube and show numbers" or "Open WhatsApp and tap Search" so Amelia
     * executes the full sequence autonomously across apps.
     */
    fun route(context: Context, rawUtterance: String, userName: String): VoiceCommandOutcome {
        val clean = rawUtterance.trim()
        if (clean.isBlank()) return VoiceCommandOutcome(handled = false)

        // Check for compound multi-step commands ("Open YouTube and show numbers", "Scroll down then tap 3")
        val compoundSteps = splitCompoundCommandsIfActionable(clean)
        if (compoundSteps.size >= 2) {
            return VoiceCommandOutcome(
                handled = true,
                chainedSteps = compoundSteps
            )
        }

        return routeSingleStep(context, clean, userName)
    }

    /**
     * Executes a single voice command step across the entire phone using AmeliaAccessibilityService.
     */
    fun routeSingleStep(context: Context, rawUtterance: String, userName: String): VoiceCommandOutcome {
        val clean = rawUtterance.trim()
        val lower = clean.lowercase()
            .replace(Regex("[.,!?]+$"), "")
            .trim()
        val isHindi = AmeliaAiClient.looksLikeHindi(clean)
        val a11y = AmeliaAccessibilityService.instance
        val activeOverlay = a11y?.getCurrentOverlayMode() ?: OverlayMode.NONE

        // ---------------------------------------------------------------------
        // 1. SHOW NUMBERS / HIDE NUMBERS / SHOW GRID / HIDE GRID (Whole-Phone Overlay)
        // ---------------------------------------------------------------------
        if (isShowNumbersCommand(lower, clean)) {
            if (a11y != null) {
                val count = a11y.showNumbersOverlay()
                val msg = if (count > 0) {
                    if (isHindi) "$count नंबर दिखा दिए हैं — बस नंबर बोलो।" else "Showing $count numbers. Just say a number to tap it."
                } else {
                    if (isHindi) "नंबर ओवरले चालू है, लेकिन इस स्क्रीन पर कोई बटन नहीं दिखा।" else "Numbers overlay is on, though I don't see tappable buttons on this screen yet."
                }
                return VoiceCommandOutcome(handled = true, replyText = msg)
            }
            return needsAccessibilityOutcome(
                isHindi = isHindi,
                hindiText = "हर ऐप पर नंबर दिखाने के लिए पहले Accessibility में Amelia को चालू करो।",
                englishText = "Turn on Amelia in Accessibility Settings first so I can show numbers over every app!"
            )
        }

        if (isHideNumbersCommand(lower, clean)) {
            a11y?.hideOverlay()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "नंबर हटा दिए हैं।" else "Numbers hidden."
            )
        }

        if (isShowGridCommand(lower, clean)) {
            if (a11y != null) {
                val totalCells = a11y.showGridOverlay()
                val msg = if (isHindi) {
                    "1 से $totalCells तक ग्रिड दिखा दिया है — टैप करने के लिए कोई भी नंबर बोलो।"
                } else {
                    "Grid is on with numbers 1 to $totalCells. Say any number to tap that spot."
                }
                return VoiceCommandOutcome(handled = true, replyText = msg)
            }
            return needsAccessibilityOutcome(
                isHindi = isHindi,
                hindiText = "स्क्रीन पर ग्रिड दिखाने के लिए पहले Accessibility में Amelia को चालू करो।",
                englishText = "Turn on Amelia in Accessibility Settings first so I can draw the grid on every app!"
            )
        }

        if (isHideGridCommand(lower, clean) || isHideOverlayCommand(lower, clean)) {
            a11y?.hideOverlay()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "ग्रिड हटा दिया है।" else "Grid hidden."
            )
        }

        if (lower == "show amelia button" || lower == "show floating mic" || lower == "show mic button") {
            if (a11y != null) {
                a11y.showFloatingMic()
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "फ्लोटिंग माइक बटन चालू कर दिया है।" else "Floating Amelia mic is on — tap it from any app!"
                )
            }
            return needsAccessibilityOutcome(
                isHindi = isHindi,
                hindiText = "फ्लोटिंग माइक के लिए Accessibility में Amelia चालू करो।",
                englishText = "Turn on Amelia in Accessibility Settings to show the floating mic across apps."
            )
        }

        if (lower == "hide amelia button" || lower == "hide floating mic" || lower == "hide mic button") {
            a11y?.hideFloatingMic()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "फ्लोटिंग माइक हटा दिया है।" else "Floating mic hidden."
            )
        }

        // ---------------------------------------------------------------------
        // 2. TAP BY NUMBER / SPOKEN NUMBER ("tap 7", "tap seven", "seven", "7", "grid 14", "सात")
        // ---------------------------------------------------------------------
        val explicitGridMatch = Regex("(?i)^(?:tap\\s+)?(?:grid|cell|box|square)\\s+(.+)$").find(lower)
        if (explicitGridMatch != null) {
            val num = SpokenNumberParser.parseNumber(explicitGridMatch.groupValues[1], allowHomophones = true, maxValue = 60)
            if (num != null) {
                return handleNumberTap(a11y, num, preferGrid = true, isHindi = isHindi)
            }
        }

        val explicitTapNumMatch = Regex("(?i)^(?:tap|press|click|select|touch|hit|number|open number)\\s+(.+)$").find(lower)
            ?: Regex("^(.+?)\\s*(?:दबाओ|खोलो|टैप करो)$").find(clean)
        if (explicitTapNumMatch != null) {
            val token = explicitTapNumMatch.groupValues[1].trim()
            val num = SpokenNumberParser.parseNumber(token, allowHomophones = true, maxValue = 60)
            if (num != null) {
                return handleNumberTap(
                    a11y = a11y,
                    number = num,
                    preferGrid = (activeOverlay == OverlayMode.GRID),
                    isHindi = isHindi
                )
            }
        }

        // Bare spoken number ("7", "seven", "twelve", "twenty four", "सात")
        val allowBareHomophones = (activeOverlay != OverlayMode.NONE)
        val bareNumber = SpokenNumberParser.parseNumber(clean, allowHomophones = allowBareHomophones, maxValue = 60)
        if (bareNumber != null && (activeOverlay != OverlayMode.NONE || a11y != null)) {
            return handleNumberTap(
                a11y = a11y,
                number = bareNumber,
                preferGrid = (activeOverlay == OverlayMode.GRID),
                isHindi = isHindi
            )
        }

        // ---------------------------------------------------------------------
        // 3. CROSS-APP SCROLLING & SYSTEM NAVIGATION
        // ---------------------------------------------------------------------
        when {
            lower == "double down" || lower == "scroll double down" || lower == "दो बार नीचे" -> {
                a11y?.performScroll(ScrollDirection.DOWN, count = 2)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "दो बार नीचे स्क्रॉल कर दिया।" else "Scrolled double down.",
                    navAction = if (a11y == null) ScreenNavAction.DoubleScrollDown else null
                )
            }
            lower == "double up" || lower == "double" || lower == "scroll double up" || lower == "दो बार ऊपर" -> {
                a11y?.performScroll(ScrollDirection.UP, count = 2)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "दो बार ऊपर स्क्रॉल कर दिया।" else "Scrolled up twice.",
                    navAction = if (a11y == null) ScreenNavAction.DoubleScrollUp else null
                )
            }
            lower == "down" || lower == "scroll down" || lower == "नीचे" || lower == "niche" -> {
                a11y?.performScroll(ScrollDirection.DOWN, count = 1)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "नीचे स्क्रॉल किया।" else "Scrolling down.",
                    navAction = if (a11y == null) ScreenNavAction.ScrollDown else null
                )
            }
            lower == "up" || lower == "scroll up" || lower == "ऊपर" || lower == "upar" -> {
                a11y?.performScroll(ScrollDirection.UP, count = 1)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "ऊपर स्क्रॉल किया।" else "Scrolling up.",
                    navAction = if (a11y == null) ScreenNavAction.ScrollUp else null
                )
            }
            lower == "right" || lower == "swipe right" || lower == "next" || lower == "दाएँ" -> {
                a11y?.performScroll(ScrollDirection.RIGHT, count = 1)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "दाएँ जा रही हूँ।" else "Swiping right.",
                    navAction = if (a11y == null) ScreenNavAction.MoveRight else null
                )
            }
            lower == "wrong" || lower == "left" || lower == "swipe left" || lower == "बाएँ" -> {
                a11y?.performScroll(ScrollDirection.LEFT, count = 1)
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "बाएँ जा रही हूँ।" else "Swiping left.",
                    navAction = if (a11y == null) ScreenNavAction.MoveLeft else null
                )
            }
            lower == "go back" || lower == "back" || lower == "वापस जाओ" || lower == "piche jao" -> {
                val systemBacked = a11y?.performSystemBack() == true
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "वापस जा रही हूँ।" else "Going back.",
                    navAction = if (!systemBacked) ScreenNavAction.GoBack else null
                )
            }
            lower == "go home" || lower == "home screen" || lower == "go to home screen" || lower == "होम स्क्रीन" -> {
                if (a11y != null) {
                    a11y.performSystemHome()
                    a11y.showFloatingMic()
                    return VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "होम स्क्रीन पर जा रही हूँ।" else "Going to your home screen."
                    )
                }
            }
            lower == "recent apps" || lower == "show recent apps" || lower == "recents" -> {
                if (a11y != null) {
                    a11y.performRecents()
                    return VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "रीसेंट ऐप्स खोल दिए।" else "Opening recent apps."
                    )
                }
            }
            lower == "open notifications" || lower == "show notifications" || lower == "notifications" -> {
                if (a11y != null) {
                    a11y.openNotifications()
                    return VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "नोटिफिकेशन खोल दिए।" else "Opening notifications."
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 4. TYPE TEXT INTO ANY APP'S INPUT FIELD ("type hello", "write good morning")
        // ---------------------------------------------------------------------
        val typeMatch = Regex("(?i)^(?:type|write|enter|input)\\s+(.+)$").find(clean)
        if (typeMatch != null) {
            val toType = typeMatch.groupValues[1].trim()
            if (toType.isNotBlank()) {
                if (a11y != null) {
                    val typed = a11y.typeTextIntoFocusedField(toType)
                    val msg = if (typed) {
                        if (isHindi) "\"$toType\" टाइप कर दिया।" else "Typed \"$toType\"."
                    } else {
                        if (isHindi) "इस स्क्रीन पर कोई टाइप करने वाला बॉक्स नहीं मिला। पहले उस पर टैप करो।" else "I couldn't find a text box on this screen — tap an input box first."
                    }
                    return VoiceCommandOutcome(handled = true, replyText = msg)
                }
                return needsAccessibilityOutcome(
                    isHindi = isHindi,
                    hindiText = "किसी भी ऐप में टाइप करने के लिए पहले Accessibility में Amelia को चालू करो।",
                    englishText = "Turn on Amelia in Accessibility Settings first so I can type in any app!"
                )
            }
        }

        // ---------------------------------------------------------------------
        // 5. TAP ANY ON-SCREEN TEXT OR BUTTON BY VOICE ("tap Search", "click Subscribe")
        // ---------------------------------------------------------------------
        val tapTextMatch = Regex("(?i)^(?:tap|click|press|touch|select)\\s+(.+)$").find(clean)
        if (tapTextMatch != null) {
            val targetText = tapTextMatch.groupValues[1].trim()
            if (targetText.isNotBlank() && SpokenNumberParser.parseNumber(targetText, allowHomophones = true) == null) {
                if (a11y != null) {
                    val matched = a11y.tapByText(targetText)
                    val reply = if (matched != null) {
                        if (isHindi) "\"$matched\" पर टैप कर दिया।" else "Tapped \"$matched\"."
                    } else {
                        if (isHindi) "स्क्रीन पर \"$targetText\" नहीं मिला। \"show numbers\" बोलकर नंबर से टैप करो।" else "I couldn't find \"$targetText\" on screen. Say \"show numbers\" to tap by number!"
                    }
                    return VoiceCommandOutcome(handled = true, replyText = reply)
                } else {
                    return needsAccessibilityOutcome(
                        isHindi = isHindi,
                        hindiText = "किसी भी ऐप में बटन टैप करने के लिए पहले Accessibility में Amelia को चालू करो।",
                        englishText = "Turn on Amelia in Accessibility Settings first so I can tap \"$targetText\" in any app!"
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 6. WHAT'S ON MY SCREEN?
        // ---------------------------------------------------------------------
        if (lower.contains("what's on my screen") || lower.contains("whats on my screen") ||
            lower.contains("what is on my screen") || lower.contains("read my screen") ||
            lower.contains("see my screen") || lower.contains("read screen") ||
            lower.contains("screen pe kya") || lower.contains("स्क्रीन पर क्या")
        ) {
            return VoiceCommandOutcome(
                handled = true,
                replyText = "",
                navAction = ScreenNavAction.DescribeScreen
            )
        }

        // ---------------------------------------------------------------------
        // 7. OPEN VIDEO CALL / CODE VIEWER / ACCESSIBILITY SETUP
        // ---------------------------------------------------------------------
        if (lower.contains("video call") || lower.contains("वीडियो कॉल")) {
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "वीडियो कॉल शुरू कर रही हूँ $userName!" else "Starting our video call, $userName!",
                navAction = ScreenNavAction.OpenVideoCall
            )
        }
        if (lower.contains("view code") || lower.contains("open code viewer")) {
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "कोड व्यूअर खोल रही हूँ।" else "Opening the code viewer.",
                navAction = ScreenNavAction.OpenCodeViewer
            )
        }
        if (lower.contains("accessibility setup") || lower.contains("turn on screen control")) {
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "स्क्रीन कंट्रोल सेटअप खोल रही हूँ।" else "Opening screen control setup.",
                navAction = ScreenNavAction.OpenAccessibilitySetup
            )
        }

        // ---------------------------------------------------------------------
        // 8. YOUTUBE, SEARCH & PLAY MUSIC
        // ---------------------------------------------------------------------
        if (lower.contains("trending") && (lower.contains("song") || lower.contains("music") || lower.contains("youtube") || lower.contains("gaane"))) {
            openUrl(context, "https://www.youtube.com/results?search_query=trending+songs+2026")
            a11y?.showFloatingMic()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "YouTube पर ट्रेंडिंग गाने खोल रही हूँ, एन्जॉय करो $userName!" else "Opening trending songs on YouTube for you, $userName!"
            )
        }
        if (lower == "open youtube" || lower == "youtube" || lower.contains("यूट्यूब खोलो")) {
            val launched = launchPackageOrUrl(
                context = context,
                packageName = "com.google.android.youtube",
                fallbackUrl = "https://www.youtube.com/feed/trending?bp=4gINGgt5dG1hX2NoYXJ0cw%3D%3D"
            )
            a11y?.showFloatingMic()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (launched) {
                    if (isHindi) "YouTube खोल दिया $userName!" else "Opened YouTube for you, $userName!"
                } else {
                    "Opening YouTube in your browser."
                }
            )
        }

        val searchMatch = Regex("(?i)^search\\s+(?:for\\s+)?(.+)$").find(clean)
        if (searchMatch != null) {
            val query = searchMatch.groupValues[1].trim()
            if (query.isNotBlank()) {
                // If an editable search box is already on screen in another app, type directly into it!
                if (a11y != null && a11y.typeTextIntoFocusedField(query)) {
                    return VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "\"$query\" सर्च बॉक्स में लिख दिया।" else "Typed \"$query\" in the search box."
                    )
                }
                // Otherwise search on YouTube if user is in YouTube, or Google search
                val currentPkg = a11y?.captureCurrentScreen()?.packageName.orEmpty()
                val encoded = Uri.encode(query)
                val url = if (currentPkg.contains("youtube")) {
                    "https://www.youtube.com/results?search_query=$encoded"
                } else {
                    "https://www.google.com/search?q=$encoded"
                }
                openUrl(context, url)
                a11y?.showFloatingMic()
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "\"$query\" सर्च कर रही हूँ।" else "Searching for \"$query\"."
                )
            }
        }

        if (lower.startsWith("play ") || lower.contains("play music") || lower.contains("गाना चलाओ") || lower.contains("gaana chalao")) {
            val query = clean
                .replace(Regex("(?i)^(please\\s+)?play\\s+"), "")
                .replace(Regex("(?i)(on youtube|music|songs?)"), "")
                .trim()
                .ifBlank { "trending songs" }
            val encoded = Uri.encode(query)
            openUrl(context, "https://www.youtube.com/results?search_query=$encoded")
            a11y?.showFloatingMic()
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "\"$query\" चला रही हूँ $userName!" else "Playing $query for you, $userName!"
            )
        }

        // ---------------------------------------------------------------------
        // 9. PHONE CALLS
        // ---------------------------------------------------------------------
        if (lower.startsWith("call ") || lower.startsWith("dial ") || lower.contains("phone karo") || lower.contains("कॉल करो")) {
            val digits = clean.filter { it.isDigit() || it == '+' }
            if (digits.length >= 3) {
                val hasCallPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                return if (hasCallPerm) {
                    placeDirectCall(context, digits)
                    VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "$digits पर कॉल लगा रही हूँ।" else "Calling $digits now."
                    )
                } else {
                    VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "$digits पर कॉल करने के लिए फोन permission चाहिए — या डायलर खोल रही हूँ।" else "Grant phone call permission to dial $digits directly, or tap to call in your dialer.",
                        needsCallPermissionForNumber = digits
                    )
                }
            } else {
                openDialer(context, "")
                return VoiceCommandOutcome(
                    handled = true,
                    replyText = if (isHindi) "डायलर खोल दिया है, किस नंबर पर कॉल करना है?" else "I opened your phone dialer — tell me the number whenever you're ready."
                )
            }
        }

        // ---------------------------------------------------------------------
        // 10. OPEN ANY APP BY NAME ("open whatsapp", "open instagram", "open settings", etc.)
        // ---------------------------------------------------------------------
        if (lower.startsWith("open ") || lower.endsWith(" kholo") || lower.endsWith(" खोलो")) {
            val appTarget = lower
                .removePrefix("open ")
                .removeSuffix(" kholo")
                .removeSuffix(" खोलो")
                .trim()
            if (appTarget.isNotBlank() && appTarget != "memory" && appTarget != "settings in amelia") {
                val opened = openAppByName(context, appTarget)
                if (opened) {
                    a11y?.showFloatingMic()
                    return VoiceCommandOutcome(
                        handled = true,
                        replyText = if (isHindi) "$appTarget खोल दिया $userName!" else "Opening $appTarget for you, $userName!"
                    )
                }
            }
        }

        return VoiceCommandOutcome(handled = false)
    }

    private fun handleNumberTap(
        a11y: AmeliaAccessibilityService?,
        number: Int,
        preferGrid: Boolean,
        isHindi: Boolean
    ): VoiceCommandOutcome {
        if (a11y == null) {
            return VoiceCommandOutcome(
                handled = true,
                replyText = if (isHindi) "नंबर $number पर टैप कर दिया।" else "Tapped number $number.",
                navAction = ScreenNavAction.TapNumber(number)
            )
        }

        if (preferGrid) {
            val tappedGrid = a11y.tapGridCell(number)
            val msg = if (tappedGrid) {
                if (isHindi) "ग्रिड नंबर $number पर टैप कर दिया।" else "Tapped grid $number."
            } else {
                if (isHindi) "ग्रिड नंबर $number नहीं मिला।" else "Grid number $number is out of range."
            }
            return VoiceCommandOutcome(handled = true, replyText = msg)
        }

        val tappedLabel = a11y.tapByNumber(number)
        val msg = if (tappedLabel != null) {
            if (isHindi) "नंबर $number, $tappedLabel पर टैप कर दिया।" else "Tapped $number: $tappedLabel."
        } else {
            if (isHindi) "नंबर $number स्क्रीन पर नहीं मिला। \"show numbers\" बोलकर नंबर देखो।" else "I couldn't find number $number on this screen. Say \"show numbers\" to see all badges."
        }
        return VoiceCommandOutcome(handled = true, replyText = msg)
    }

    private fun needsAccessibilityOutcome(
        isHindi: Boolean,
        hindiText: String,
        englishText: String
    ): VoiceCommandOutcome = VoiceCommandOutcome(
        handled = true,
        replyText = if (isHindi) hindiText else englishText,
        navAction = ScreenNavAction.OpenAccessibilitySetup
    )

    private fun isShowNumbersCommand(lower: String, raw: String): Boolean {
        return lower == "show numbers" ||
            lower == "show number" ||
            lower == "numbers" ||
            lower == "number mode" ||
            lower == "display numbers" ||
            lower == "show labels" ||
            lower == "turn on numbers" ||
            lower == "numbers on" ||
            lower == "number dikhao" ||
            raw.contains("नंबर दिखाओ") ||
            raw.contains("नंबर चालू")
    }

    private fun isHideNumbersCommand(lower: String, raw: String): Boolean {
        return lower == "hide numbers" ||
            lower == "hide number" ||
            lower == "clear numbers" ||
            lower == "remove numbers" ||
            lower == "close numbers" ||
            lower == "numbers off" ||
            lower == "turn off numbers" ||
            lower == "number hatao" ||
            raw.contains("नंबर हटाओ") ||
            raw.contains("नंबर बंद")
    }

    private fun isShowGridCommand(lower: String, raw: String): Boolean {
        return lower == "show grid" ||
            lower == "grid" ||
            lower == "grid mode" ||
            lower == "show number grid" ||
            lower == "display grid" ||
            lower == "turn on grid" ||
            lower == "grid on" ||
            lower == "grid dikhao" ||
            raw.contains("ग्रिड दिखाओ") ||
            raw.contains("ग्रिड चालू")
    }

    private fun isHideGridCommand(lower: String, raw: String): Boolean {
        return lower == "hide grid" ||
            lower == "clear grid" ||
            lower == "remove grid" ||
            lower == "close grid" ||
            lower == "grid off" ||
            lower == "turn off grid" ||
            lower == "grid hatao" ||
            raw.contains("ग्रिड हटाओ") ||
            raw.contains("ग्रिड बंद")
    }

    private fun isHideOverlayCommand(lower: String, raw: String): Boolean {
        return lower == "hide overlay" ||
            lower == "clear overlay" ||
            lower == "hide all overlays" ||
            raw.contains("ओवरले हटाओ")
    }

    /**
     * Splits compound voice instructions like "Open YouTube and show numbers" or
     * "Open WhatsApp then tap Search" ONLY when every segment is a recognizable phone action.
     * Never splits regular conversation like "Tell me about cats and dogs".
     */
    private fun splitCompoundCommandsIfActionable(utterance: String): List<String> {
        val parts = utterance.split(Regex("(?i)\\s+(?:and\\s+then|then|and|aur|फिर|और)\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (parts.size < 2 || parts.size > 4) return emptyList()

        // Avoid splitting "open youtube and play trending songs" unnecessarily? Actually chaining
        // "open youtube" + "play trending songs" or handling "play trending songs" directly both work,
        // so keep "open youtube and play trending songs" smooth by only splitting when every segment looks like a command.
        val allLookLikeCommands = parts.all { looksLikeVoiceAction(it) }
        return if (allLookLikeCommands) parts else emptyList()
    }

    private fun looksLikeVoiceAction(segment: String): Boolean {
        val lower = segment.lowercase().replace(Regex("[.,!?]+$"), "").trim()
        if (lower.isBlank()) return false
        return isShowNumbersCommand(lower, segment) ||
            isHideNumbersCommand(lower, segment) ||
            isShowGridCommand(lower, segment) ||
            isHideGridCommand(lower, segment) ||
            isHideOverlayCommand(lower, segment) ||
            lower.startsWith("open ") ||
            lower.startsWith("tap ") ||
            lower.startsWith("click ") ||
            lower.startsWith("press ") ||
            lower.startsWith("touch ") ||
            lower.startsWith("select ") ||
            lower.startsWith("grid ") ||
            lower.startsWith("cell ") ||
            lower.startsWith("type ") ||
            lower.startsWith("write ") ||
            lower.startsWith("search ") ||
            lower.startsWith("play ") ||
            lower.startsWith("call ") ||
            lower in setOf(
                "down", "scroll down", "up", "scroll up", "double", "double up", "double down",
                "right", "swipe right", "left", "wrong", "swipe left", "back", "go back",
                "go home", "home screen", "recent apps", "notifications", "open notifications"
            ) ||
            lower.contains("what's on my screen") ||
            lower.contains("whats on my screen") ||
            lower.contains("read my screen") ||
            SpokenNumberParser.parseNumber(lower, allowHomophones = false) != null
    }

    fun placeDirectCall(context: Context, phoneNumber: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$phoneNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: SecurityException) {
            openDialer(context, phoneNumber)
        } catch (_: Exception) {
            openDialer(context, phoneNumber)
        }
    }

    fun openDialer(context: Context, phoneNumber: String) {
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openAppByName(context: Context, target: String): Boolean {
        val knownPackages = mapOf(
            "youtube" to ("com.google.android.youtube" to "https://www.youtube.com"),
            "youtube music" to ("com.google.android.apps.youtube.music" to "https://music.youtube.com"),
            "spotify" to ("com.spotify.music" to "https://open.spotify.com"),
            "whatsapp" to ("com.whatsapp" to "https://web.whatsapp.com"),
            "instagram" to ("com.instagram.android" to "https://www.instagram.com"),
            "chrome" to ("com.android.chrome" to "https://www.google.com"),
            "browser" to ("com.android.chrome" to "https://www.google.com"),
            "maps" to ("com.google.android.apps.maps" to "https://maps.google.com"),
            "google maps" to ("com.google.android.apps.maps" to "https://maps.google.com"),
            "gmail" to ("com.google.android.gm" to "https://mail.google.com"),
            "email" to ("com.google.android.gm" to "https://mail.google.com")
        )

        if (target == "settings" || target == "phone settings") {
            return try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        }

        if (target == "camera") {
            return try {
                context.startActivity(
                    Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (_: Exception) {
                false
            }
        }

        knownPackages[target]?.let { (pkg, fallbackUrl) ->
            return launchPackageOrUrl(context, pkg, fallbackUrl)
        }

        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val activities = pm.queryIntentActivities(mainIntent, 0)
            val match = activities.firstOrNull { info ->
                info.loadLabel(pm).toString().lowercase().contains(target)
            }
            if (match != null) {
                val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun launchPackageOrUrl(context: Context, packageName: String, fallbackUrl: String): Boolean {
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                true
            } else {
                openUrl(context, fallbackUrl)
                true
            }
        } catch (_: Exception) {
            openUrl(context, fallbackUrl)
            false
        }
    }

    private fun openUrl(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
