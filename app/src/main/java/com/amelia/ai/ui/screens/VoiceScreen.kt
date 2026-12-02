package com.amelia.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.amelia.ai.accessibility.OverlayMode
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.LocalAmeliaColors

@Composable
fun VoiceScreen(
    settings: AmeliaUserSettings,
    isListening: Boolean,
    isSpeaking: Boolean,
    isAccessibilityEnabled: Boolean,
    overlayMode: OverlayMode = OverlayMode.NONE,
    floatingMicVisible: Boolean = false,
    voiceAmplitude: Float,
    partialTranscript: String,
    lastAmeliaSpeech: String,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    onTapTalk: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleAlwaysListening: (Boolean) -> Unit,
    onRunCommand: (String) -> Unit,
    onToggleNumbersOverlay: () -> Unit = {},
    onToggleGridOverlay: () -> Unit = {},
    onToggleFloatingMic: () -> Unit = {},
    onOpenVideoCall: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit,
    onRegisterScreenItems: (List<String>) -> Unit
) {
    val colors = LocalAmeliaColors.current
    var showCallDialog by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }

    val numberedActions = listOf(
        Triple(1, "Open YouTube", "Open YouTube"),
        Triple(2, "Play trending songs", "Play trending songs on YouTube"),
        Triple(3, "Play music", "Play music"),
        Triple(4, "What's on my screen?", "What's on my screen?"),
        Triple(5, "Start Video Call", "Start video call"),
        Triple(6, "Call a phone number", "__CALL_DIALOG__")
    )

    LaunchedEffect(Unit) {
        onRegisterScreenItems(numberedActions.map { it.second })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Voice & Commands",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Hindi & English · Natural voice control",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                Surface(
                    modifier = Modifier
                        .testTag("voice_video_call_pill")
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenVideoCall),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .background(colors.primaryGradient)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Video", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Cross-App Screen Control (AccessibilityService + Show Numbers / Show Grid) Card
            AmeliaGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_accessibility_card"),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenAccessibilitySetup
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isAccessibilityEnabled) colors.onlineGreen.copy(alpha = 0.2f)
                                    else AmeliaWarningAmber.copy(alpha = 0.2f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessibilityNew,
                                contentDescription = "Screen control status",
                                tint = if (isAccessibilityEnabled) colors.onlineGreen else AmeliaWarningAmber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAccessibilityEnabled) "Whole-Phone Control Active" else "Enable Whole-Phone Control",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (isAccessibilityEnabled) "Say \"show numbers\", \"show grid\", or any number in every app" else "Tap to switch on Amelia in Accessibility Settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = if (isAccessibilityEnabled) "ON" else "Setup",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isAccessibilityEnabled) colors.onlineGreen else colors.accentPink
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OverlayQuickPill(
                            label = if (overlayMode == OverlayMode.NUMBERS) "Hide Numbers" else "Show Numbers",
                            icon = Icons.Filled.Pin,
                            active = overlayMode == OverlayMode.NUMBERS,
                            onClick = onToggleNumbersOverlay,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_toggle_numbers_pill")
                        )
                        OverlayQuickPill(
                            label = if (overlayMode == OverlayMode.GRID) "Hide Grid" else "Show Grid",
                            icon = Icons.Filled.GridOn,
                            active = overlayMode == OverlayMode.GRID,
                            onClick = onToggleGridOverlay,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_toggle_grid_pill")
                        )
                        OverlayQuickPill(
                            label = if (floatingMicVisible) "Orb ON" else "Float Orb",
                            icon = Icons.Filled.Mic,
                            active = floatingMicVisible,
                            onClick = onToggleFloatingMic,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("voice_toggle_floating_mic_pill")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AmeliaGlowingOrb(
                size = 168.dp,
                isListening = isListening,
                isSpeaking = isSpeaking,
                amplitude = voiceAmplitude,
                onClick = onTapTalk
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = when {
                    isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    isListening -> "Listening — speak in English or Hindi…"
                    isSpeaking -> "Amelia is speaking…"
                    else -> lastAmeliaSpeech
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isListening || isSpeaking) colors.accentPink else colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            AmeliaGradientButton(
                text = if (isListening) "Stop Listening" else "Tap to Talk",
                icon = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                onClick = onTapTalk,
                modifier = Modifier.fillMaxWidth(),
                testTag = "voice_tap_to_talk_button"
            )

            Spacer(modifier = Modifier.height(16.dp))

            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VoiceToggleRow(
                        icon = Icons.Filled.RecordVoiceOver,
                        title = "Wake word \"Hey Amelia\"",
                        subtitle = "Respond automatically when you say Hey Amelia",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord,
                        testTag = "voice_wake_word_switch"
                    )
                    VoiceToggleRow(
                        icon = Icons.Filled.Hearing,
                        title = "Always-listening mode",
                        subtitle = "Keep listening continuously while Amelia is open",
                        checked = settings.alwaysListening,
                        onCheckedChange = onToggleAlwaysListening,
                        testTag = "voice_always_listening_switch"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Tap by Number (say \"tap 1\" – \"tap 6\")",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            val icons = listOf(
                Icons.Filled.PlayCircle,
                Icons.Filled.MusicNote,
                Icons.Filled.MusicNote,
                Icons.Filled.Visibility,
                Icons.Filled.Videocam,
                Icons.Filled.Call
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                numberedActions.forEachIndexed { idx, (num, label, command) ->
                    AmeliaGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = {
                            if (command == "__CALL_DIALOG__") {
                                showCallDialog = true
                            } else {
                                onRunCommand(command)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$num",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = icons[idx],
                                contentDescription = null,
                                tint = colors.accentPink,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "Built-in Voice Navigation Commands",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accentPink
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Show Numbers (any app): \"show numbers\", \"hide numbers\", say \"7\" or \"seven\" or \"tap 7\"\n" +
                            "• Show Grid (any app): \"show grid\", \"hide grid\", say \"14\" or \"grid 14\"\n" +
                            "• Scroll & navigate: \"down\", \"up\", \"double down\", \"double up\", \"double\" (= up), \"right\", \"wrong\" (= left), \"go back\", \"go home\"\n" +
                            "• Tap & type: \"tap Search\", \"tap Play\", \"type hello\", \"search lofi songs\"\n" +
                            "• Multi-step: \"open YouTube and show numbers\", \"open WhatsApp and tap Search\"\n" +
                            "• Launch & read: \"open YouTube\", \"play trending songs\", \"call 9876543210\", \"what's on my screen?\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCallDialog) {
        AlertDialog(
            onDismissRequest = { showCallDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("Voice / Quick Call", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = phoneInput.trim()
                        showCallDialog = false
                        if (cleaned.isNotBlank()) {
                            onRunCommand("call $cleaned")
                        }
                    }
                ) {
                    Text("Call", color = colors.accentPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCallDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun VoiceToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = LocalAmeliaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentPink,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentPink
            )
        )
    }
}

@Composable
private fun OverlayQuickPill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmeliaColors.current
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (active) Color.Transparent else colors.surfaceElevated
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (active) Modifier.background(colors.primaryGradient)
                    else Modifier
                )
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else colors.accentPink,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) Color.White else colors.textPrimary,
                maxLines = 1
            )
        }
    }
}
