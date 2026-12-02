package com.amelia.ai.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.ScrollDirection
import kotlinx.coroutines.delay

data class VoiceActionResult(
    val handled: Boolean,
    val ameliaReply: String = "",
    val navigateToRoute: String? = null,
    val shouldAskAiWithScreenContext: Boolean = false,
    val screenContextSummary: String? = null,
    val requiresAccessibilitySetup: Boolean = false,
    val endLiveSession: Boolean = false,
    val clearWholeChat: Boolean = false,
    val deleteLastMessage: Boolean = false,
    val deleteOneWordInApp: Boolean = false,
    val deleteOneLetterInApp: Boolean = false,
    val generateImagePrompt: String? = null,
    val generateVideoPrompt: String? = null,
    val gifQuery: String? = null
)

/**
 * Full v4 Voice Command Router:
 * Executes cross-app voice actions seamlessly (tap, open apps & coding IDEs, call contacts,
 * search & play exact YouTube video, type & send AI prompts, delete letter/word/message/whole chat,
 * send messages to contacts, make pictures, scroll, go back, read screen).
 */
class VoiceCommandRouter(private val context: Context) {

    suspend fun handleVoiceCommand(rawText: String, userName: String): VoiceActionResult {
        val text = rawText.trim()
        val lower = text.lowercase()
        if (lower.isBlank()) return VoiceActionResult(handled = false)

        // 0. End active live session (including "okay bye bye" & all bye-bye phrases!)
        if (isByeByeStopPhrase(lower)) {
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Bye bye $userName! Stopping live listening now — tap the mic anytime.",
                endLiveSession = true
            )
        }

        // 1. Multi-step chained commands ("open Acode and type hello", "open YouTube and scroll down")
        val chainedParts = splitChainedCommand(text)
        if (chainedParts.size > 1) {
            return executeChainedSteps(chainedParts, userName)
        }

        // 2a. Make a video
        extractVideoPrompt(text)?.let { prompt ->
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Checking your video provider to create that clip, $userName!",
                generateVideoPrompt = prompt
            )
        }

        // 2b. Send a GIF
        extractGifQuery(text)?.let { q ->
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Finding a $q GIF for you, $userName!",
                gifQuery = q
            )
        }

        // 2c. Make a picture / image generation
        extractImagePrompt(text)?.let { prompt ->
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Creating your picture now, $userName!",
                generateImagePrompt = prompt
            )
        }

        // 3. Delete whole chat
        if (Regex("\\b(delete|clear|erase)\\s+(the\\s+)?(whole|all|entire|full)\\s+chat\\b|\\bclear\\s+chat\\b|pura\\s+chat\\s+delete").containsMatchIn(lower)) {
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Done, $userName — I cleared the whole chat.",
                clearWholeChat = true
            )
        }

        // 4. Delete one letter / backspace
        if (Regex("\\b(delete|remove|erase)\\s+(one|a|last)\\s+(letter|character)\\b|\\bbackspace\\b|ek\\s+akshar\\s+(hatao|delete)").containsMatchIn(lower)) {
            val externalOk = AmeliaAccessibilityService.deleteOneLetter()
            return if (externalOk) {
                VoiceActionResult(handled = true, ameliaReply = "Deleted one letter.")
            } else {
                VoiceActionResult(handled = true, ameliaReply = "Deleted one letter.", deleteOneLetterInApp = true)
            }
        }

        // 5. Delete one word
        if (Regex("\\b(delete|remove|erase)\\s+(one|a|last)\\s+word\\b|ek\\s+shabd\\s+(hatao|delete)").containsMatchIn(lower)) {
            val externalOk = AmeliaAccessibilityService.deleteOneWord()
            return if (externalOk) {
                VoiceActionResult(handled = true, ameliaReply = "Deleted one word.")
            } else {
                VoiceActionResult(handled = true, ameliaReply = "Deleted one word.", deleteOneWordInApp = true)
            }
        }

        // 6. Delete last message
        if (Regex("\\b(delete|remove)\\s+(the\\s+)?(last\\s+|this\\s+|that\\s+)?message\\b|message\\s+delete").containsMatchIn(lower)) {
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Deleted the last message.",
                deleteLastMessage = true
            )
        }

        // 7. Send message to someone ("send message to Rahul saying hello")
        parseSendMessageCommand(text)?.let { (recipient, body) ->
            return sendMessageToContact(recipient, body, userName)
        }

        // 8. Type and/or send AI prompt into current app
        parseTypeAndSendCommand(text)?.let { (content, shouldSend) ->
            return typeAndOptionallySend(content, shouldSend)
        }

        // 9. Screen awareness ("What's on my screen?")
        if (lower.contains("what's on my screen") ||
            lower.contains("whats on my screen") ||
            lower.contains("what is on my screen") ||
            lower.contains("read my screen") ||
            lower.contains("screen par kya hai") ||
            lower.contains("screen pe kya hai")
        ) {
            val snapshot = AmeliaAccessibilityService.captureCurrentScreen()
            return if (snapshot != null) {
                VoiceActionResult(
                    handled = true,
                    shouldAskAiWithScreenContext = true,
                    screenContextSummary = snapshot.summarizeForAi()
                )
            } else {
                VoiceActionResult(
                    handled = true,
                    ameliaReply = "Turn on Amelia's Accessibility access in Permissions Setup so I can see what's on your screen, $userName.",
                    requiresAccessibilitySetup = true
                )
            }
        }

        // 10. Search YouTube & play exact video
        parseYouTubePlayQuery(text)?.let { query ->
            return searchAndPlayYouTubeVideo(query, userName)
        }

        // 11. Play music
        if (lower.startsWith("play music") || lower.contains("play a song") || lower.contains("gaana chalao") || lower.contains("music chalao")) {
            val song = lower
                .removePrefix("play music")
                .removePrefix("play a song")
                .replace("gaana chalao", "")
                .replace("music chalao", "")
                .trim()
            return if (song.isNotBlank()) {
                searchAndPlayYouTubeVideo(song, userName)
            } else {
                launchMusicPlayer(userName)
            }
        }

        // 12. Phone call by contact name or number
        parseCallCommand(text)?.let { target ->
            return placeCallToTarget(target, userName)
        }

        // 13. System navigation (Back, Home, Recents, Scroll)
        if (lower in listOf("go back", "back", "wapas jao", "peeche jao")) {
            val ok = AmeliaAccessibilityService.performBack()
            return if (ok) {
                VoiceActionResult(handled = true, ameliaReply = "Going back.")
            } else {
                VoiceActionResult(
                    handled = true,
                    ameliaReply = "Enable Accessibility access in Permissions Setup so I can go back across apps.",
                    requiresAccessibilitySetup = true
                )
            }
        }
        if (lower in listOf("go home", "home screen", "home pe jao")) {
            val ok = AmeliaAccessibilityService.performHome()
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Back to home screen.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access to control system navigation.", requiresAccessibilitySetup = true)
        }
        if (lower.contains("recent apps") || lower == "recents") {
            val ok = AmeliaAccessibilityService.performRecents()
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Showing recent apps.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access to open recent apps.", requiresAccessibilitySetup = true)
        }
        if (lower.contains("scroll down") || lower.contains("neeche scroll") || lower.contains("niche karo")) {
            val ok = AmeliaAccessibilityService.scroll(ScrollDirection.DOWN)
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Scrolled down.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access so I can scroll for you.", requiresAccessibilitySetup = true)
        }
        if (lower.contains("scroll up") || lower.contains("upar scroll") || lower.contains("upar karo")) {
            val ok = AmeliaAccessibilityService.scroll(ScrollDirection.UP)
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Scrolled up.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access so I can scroll for you.", requiresAccessibilitySetup = true)
        }
        if (lower.contains("scroll left") || lower.contains("swipe left")) {
            val ok = AmeliaAccessibilityService.scroll(ScrollDirection.LEFT)
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Swiped left.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access to swipe.", requiresAccessibilitySetup = true)
        }
        if (lower.contains("scroll right") || lower.contains("swipe right")) {
            val ok = AmeliaAccessibilityService.scroll(ScrollDirection.RIGHT)
            return if (ok) VoiceActionResult(handled = true, ameliaReply = "Swiped right.")
            else VoiceActionResult(handled = true, ameliaReply = "Enable Accessibility access to swipe.", requiresAccessibilitySetup = true)
        }

        // 14. Tap / touch anything on screen by voice
        parseTapTarget(text)?.let { target ->
            val ok = AmeliaAccessibilityService.tapByText(target)
            return if (ok) {
                VoiceActionResult(handled = true, ameliaReply = "Tapped $target.")
            } else if (!AmeliaAccessibilityService.isEnabledInSettings(context)) {
                VoiceActionResult(
                    handled = true,
                    ameliaReply = "Turn on Accessibility access in Permissions Setup so I can tap \"$target\" for you.",
                    requiresAccessibilitySetup = true
                )
            } else {
                VoiceActionResult(handled = true, ameliaReply = "I couldn't see \"$target\" on the screen right now.")
            }
        }

        // 15. Open in-app sections or any Android app (including coding apps!)
        parseOpenTarget(text)?.let { target ->
            return openTargetAppOrScreen(target, userName)
        }

        return VoiceActionResult(handled = false)
    }

    private suspend fun executeChainedSteps(steps: List<String>, userName: String): VoiceActionResult {
        val replies = mutableListOf<String>()
        var anyHandled = false
        for ((idx, step) in steps.withIndex()) {
            val res = handleVoiceCommand(step, userName)
            if (res.handled) {
                anyHandled = true
                if (res.ameliaReply.isNotBlank()) replies.add(res.ameliaReply)
                if (idx < steps.lastIndex) delay(1200L)
            }
        }
        return if (anyHandled) {
            VoiceActionResult(handled = true, ameliaReply = replies.joinToString(" "))
        } else {
            VoiceActionResult(handled = false)
        }
    }

    private fun splitChainedCommand(text: String): List<String> {
        val parts = text.split(Regex("\\s+(?:and then|then|aur phir|aur fir|and)\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (parts.size <= 1) return listOf(text)
        // Only treat as chained if the second part starts with a clear action verb
        val actionLead = Regex("^(open|tap|click|touch|press|scroll|type|send|play|search|go|delete|call|kholo|dabao|chalao)", RegexOption.IGNORE_CASE)
        return if (parts.drop(1).all { actionLead.containsMatchIn(it) }) parts else listOf(text)
    }

    private fun extractImagePrompt(text: String): String? {
        val patterns = listOf(
            Regex("^(?:make|generate|create|draw)\\s+(?:me\\s+)?(?:a\\s+|an\\s+)?(?:picture|image|photo|drawing|illustration)\\s+(?:of\\s+)?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:draw|paint)\\s+(?:me\\s+)?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:ki|ka)\\s+(?:photo|picture|tasveer)\\s+banao$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val prompt = m.groupValues[1].trim()
                if (prompt.length >= 2) return prompt
            }
        }
        return null
    }

    private fun extractVideoPrompt(text: String): String? {
        val match = Regex(
            "^(?:make|generate|create)\\s+(?:me\\s+)?(?:a\\s+)?video\\s+(?:of\\s+)?(.+)$",
            RegexOption.IGNORE_CASE
        ).find(text.trim()) ?: return null
        return match.groupValues[1].trim().takeIf { it.length >= 2 }
    }

    private fun extractGifQuery(text: String): String? {
        val match = Regex(
            "^(?:send|find|show)\\s+(?:me\\s+)?(?:a\\s+)?gif\\s+(?:of\\s+|for\\s+)?(.+)$",
            RegexOption.IGNORE_CASE
        ).find(text.trim()) ?: return null
        return match.groupValues[1].trim().takeIf { it.length >= 2 }
    }

    companion object {
        fun isByeByeStopPhrase(raw: String): Boolean {
            val clean = raw.trim().lowercase().replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()
            if (clean in setOf(
                    "end session", "stop session", "stop live session", "end live session",
                    "stop listening", "bye", "bye bye", "ok bye", "okay bye",
                    "ok bye bye", "okay bye bye", "bye amelia", "bye bye amelia",
                    "okay bye amelia", "ok bye amelia", "goodbye", "good bye",
                    "goodbye amelia", "good bye amelia", "alvida", "alvida amelia",
                    "session band karo", "live band karo"
                )
            ) return true
            return Regex("\\b(okay|ok)?\\s*bye\\s+bye\\b|\\bgood\\s*bye\\s+amelia\\b|\\balvida\\s+amelia\\b|\\bstop\\s+listening\\b")
                .containsMatchIn(clean)
        }
    }

    private fun parseSendMessageCommand(text: String): Pair<String, String>? {
        val patterns = listOf(
            Regex("^(?:send\\s+(?:a\\s+)?)?(?:message|text|sms|whatsapp)\\s+to\\s+(.+?)\\s+(?:saying|that|:)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:message|text|whatsapp)\\s+([a-zA-Z0-9_ ]{2,28})\\s+saying\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+ko\\s+message\\s+bhejo\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val recipient = m.groupValues[1].trim()
                val body = m.groupValues[2].trim()
                if (recipient.isNotBlank() && body.isNotBlank()) return recipient to body
            }
        }
        return null
    }

    private suspend fun sendMessageToContact(recipient: String, body: String, userName: String): VoiceActionResult {
        val phone = lookupContactPhone(recipient) ?: recipient.filter { it.isDigit() || it == '+' }
        return if (phone.length >= 6) {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(smsIntent)
                if (AmeliaAccessibilityService.isEnabledInSettings(context)) {
                    delay(1200L)
                    AmeliaAccessibilityService.tapSend()
                }
                VoiceActionResult(handled = true, ameliaReply = "Opening your message to $recipient: \"$body\".")
            } catch (_: Exception) {
                VoiceActionResult(handled = true, ameliaReply = "I couldn't open the messaging app right now, $userName.")
            }
        } else {
            VoiceActionResult(
                handled = true,
                ameliaReply = "I couldn't find $recipient's number. Make sure Contacts permission is granted in Permissions Setup."
            )
        }
    }

    private fun parseTypeAndSendCommand(text: String): Pair<String, Boolean>? {
        val typeAndSend = Regex("^(?:type\\s+and\\s+send|send\\s+prompt|write\\s+and\\s+send)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(text.trim())
        if (typeAndSend != null) return typeAndSend.groupValues[1].trim() to true

        val typeOnly = Regex("^(?:type|write|likho)\\s+(.+)$", RegexOption.IGNORE_CASE).find(text.trim())
        if (typeOnly != null) return typeOnly.groupValues[1].trim() to false

        return null
    }

    private suspend fun typeAndOptionallySend(content: String, shouldSend: Boolean): VoiceActionResult {
        if (!AmeliaAccessibilityService.isEnabledInSettings(context)) {
            return VoiceActionResult(
                handled = true,
                ameliaReply = "Enable Accessibility access in Permissions Setup so I can type into apps for you.",
                requiresAccessibilitySetup = true
            )
        }
        val typed = AmeliaAccessibilityService.typeText(content, append = false)
        if (!typed) {
            return VoiceActionResult(handled = true, ameliaReply = "I didn't find an active text box on the screen to type into.")
        }
        if (shouldSend) {
            delay(350L)
            AmeliaAccessibilityService.tapSend()
            return VoiceActionResult(handled = true, ameliaReply = "Typed and sent your prompt.")
        }
        return VoiceActionResult(handled = true, ameliaReply = "Typed \"$content\".")
    }

    private fun parseYouTubePlayQuery(text: String): String? {
        val patterns = listOf(
            Regex("^(?:search\\s+)?youtube\\s+(?:for|and\\s+play|par|pe)?\\s*(.+?)(?:\\s+and\\s+play|\\s+chalao)?$", RegexOption.IGNORE_CASE),
            Regex("^play\\s+(.+?)\\s+on\\s+youtube$", RegexOption.IGNORE_CASE),
            Regex("^open\\s+youtube\\s+(?:and\\s+)?(?:search|play)\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val q = m.groupValues[1].trim()
                if (q.isNotBlank() && q.lowercase() != "youtube") return q
            }
        }
        return null
    }

    private suspend fun searchAndPlayYouTubeVideo(query: String, userName: String): VoiceActionResult {
        val encoded = Uri.encode(query)
        val ytAppIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webFallback = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        val launched = try {
            if (ytAppIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(ytAppIntent)
            } else {
                context.startActivity(webFallback)
            }
            true
        } catch (_: Exception) {
            false
        }

        if (!launched) {
            return VoiceActionResult(handled = true, ameliaReply = "Couldn't open YouTube right now, $userName.")
        }

        if (AmeliaAccessibilityService.isEnabledInSettings(context)) {
            delay(1800L)
            val tapped = AmeliaAccessibilityService.tapFirstYouTubeVideo(query)
            return if (tapped) {
                VoiceActionResult(handled = true, ameliaReply = "Playing \"$query\" on YouTube for you, $userName!")
            } else {
                VoiceActionResult(handled = true, ameliaReply = "Opened YouTube results for \"$query\".")
            }
        }

        return VoiceActionResult(handled = true, ameliaReply = "Searching YouTube for \"$query\", $userName.")
    }

    private fun parseCallCommand(text: String): String? {
        val patterns = listOf(
            Regex("^(?:please\\s+)?(?:call|phone|dial)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+ko\\s+(?:call|phone)\\s+karo$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val target = m.groupValues[1].trim()
                if (target.isNotBlank() && !target.equals("video", ignoreCase = true) && !target.equals("amelia", ignoreCase = true)) {
                    return target
                }
            }
        }
        return null
    }

    private fun placeCallToTarget(target: String, userName: String): VoiceActionResult {
        val digitsOnly = target.filter { it.isDigit() || it == '+' }
        val resolvedNumber = if (digitsOnly.length >= 6) digitsOnly else lookupContactPhone(target)

        if (resolvedNumber.isNullOrBlank()) {
            return VoiceActionResult(
                handled = true,
                ameliaReply = "I couldn't find $target in your contacts, $userName. Check Contacts permission in Permissions Setup."
            )
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(resolvedNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            VoiceActionResult(handled = true, ameliaReply = "Calling $target now, $userName.")
        } catch (_: Exception) {
            VoiceActionResult(handled = true, ameliaReply = "Couldn't start the call to $target.")
        }
    }

    private fun lookupContactPhone(queryName: String): String? {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        val targetLower = queryName.trim().lowercase()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                var partialMatch: String? = null
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty().lowercase()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    if (num.isBlank()) continue
                    if (name == targetLower) return num
                    if (partialMatch == null && (name.contains(targetLower) || targetLower.contains(name))) {
                        partialMatch = num
                    }
                }
                partialMatch
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTapTarget(text: String): String? {
        val patterns = listOf(
            Regex("^(?:please\\s+)?(?:tap|click|press|touch|select)\\s+(?:on\\s+)?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:dabao|pe\\s+click\\s+karo|par\\s+tap\\s+karo)$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val t = m.groupValues[1].trim()
                if (t.isNotBlank()) return t
            }
        }
        return null
    }

    private fun parseOpenTarget(text: String): String? {
        val patterns = listOf(
            Regex("^(?:please\\s+)?(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:kholo|open\\s+karo)$", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text.trim())
            if (m != null) {
                val target = m.groupValues[1].trim()
                if (target.isNotBlank()) return target
            }
        }
        return null
    }

    private fun openTargetAppOrScreen(rawTarget: String, userName: String): VoiceActionResult {
        val lower = rawTarget.lowercase().trim()

        // In-app Amelia destinations
        when {
            lower == "chat" || lower == "amelia chat" ->
                return VoiceActionResult(handled = true, ameliaReply = "Opening Chat.", navigateToRoute = "chat")
            lower == "memory" || lower == "memories" ->
                return VoiceActionResult(handled = true, ameliaReply = "Opening Memory.", navigateToRoute = "memory")
            lower == "voice" || lower == "voice mode" ->
                return VoiceActionResult(handled = true, ameliaReply = "Opening Voice.", navigateToRoute = "voice")
            lower == "video" || lower == "video call" ->
                return VoiceActionResult(handled = true, ameliaReply = "Starting Video Call.", navigateToRoute = "video_call")
            lower == "code viewer" || lower == "html preview" ->
                return VoiceActionResult(handled = true, ameliaReply = "Opening Code Viewer.", navigateToRoute = "code_viewer")
            lower == "permissions" || lower == "assistant setup" ->
                return VoiceActionResult(handled = true, ameliaReply = "Opening Permissions Setup.", navigateToRoute = "permissions_setup")
            lower == "phone settings" || lower == "android settings" -> {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return VoiceActionResult(handled = true, ameliaReply = "Opening Phone Settings.")
            }
        }

        // Known apps + coding apps map
        val knownPackages = mapOf(
            "youtube" to listOf("com.google.android.youtube"),
            "youtube music" to listOf("com.google.android.apps.youtube.music"),
            "spotify" to listOf("com.spotify.music"),
            "whatsapp" to listOf("com.whatsapp"),
            "messages" to listOf("com.google.android.apps.messaging"),
            "telegram" to listOf("org.telegram.messenger"),
            "instagram" to listOf("com.instagram.android"),
            "chrome" to listOf("com.android.chrome"),
            "maps" to listOf("com.google.android.apps.maps"),
            "gmail" to listOf("com.google.android.gm"),
            "settings" to listOf("com.android.settings"),
            // Coding apps
            "acode" to listOf("com.foxdebug.acodefree", "com.foxdebug.acode"),
            "termux" to listOf("com.termux"),
            "hopweb" to listOf("com.venter.hopweb"),
            "spck" to listOf("io.spck"),
            "spck editor" to listOf("io.spck"),
            "replit" to listOf("com.replit.app"),
            "quickedit" to listOf("com.rhmsoft.edit", "com.rhmsoft.code"),
            "code editor" to listOf("com.rhmsoft.code", "com.foxdebug.acodefree", "com.foxdebug.acode")
        )

        knownPackages[lower]?.let { pkgs ->
            for (pkg in pkgs) {
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    return VoiceActionResult(handled = true, ameliaReply = "Opening $rawTarget for you, $userName.")
                }
            }
        }

        // Dynamic search across ALL installed launcher apps
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = context.packageManager.queryIntentActivities(mainIntent, 0)
        val matched = installed.firstOrNull { ri ->
            val label = ri.loadLabel(context.packageManager).toString().lowercase()
            label == lower || label.contains(lower) || lower.contains(label)
        }
        if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                val appLabel = matched.loadLabel(context.packageManager).toString()
                return VoiceActionResult(handled = true, ameliaReply = "Opening $appLabel for you, $userName.")
            }
        }

        // If not an app, maybe it's an on-screen item to tap!
        if (AmeliaAccessibilityService.tapByText(rawTarget)) {
            return VoiceActionResult(handled = true, ameliaReply = "Opened $rawTarget on your screen.")
        }

        return VoiceActionResult(
            handled = true,
            ameliaReply = "I couldn't find \"$rawTarget\" installed on your phone, $userName."
        )
    }

    private fun launchMusicPlayer(userName: String): VoiceActionResult {
        val candidates = listOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.google.android.youtube")
        for (pkg in candidates) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return VoiceActionResult(handled = true, ameliaReply = "Opening your music app, $userName.")
            }
        }
        return VoiceActionResult(handled = true, ameliaReply = "Tell me a song name and I'll play it on YouTube for you, $userName!")
    }
}
