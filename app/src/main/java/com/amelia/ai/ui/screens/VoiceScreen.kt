package com.amelia.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaCallRed
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.LocalAmeliaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceScreen(
    userName: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isLiveSessionActive: Boolean,
    isAccessibilityEnabled: Boolean,
    hasAnyApiKey: Boolean,
    partialTranscript: String,
    lastSpokenText: String,
    lastAmeliaReply: String,
    voiceNotice: String,
    onToggleLiveSession: () -> Unit,
    onTapMic: () -> Unit,
    onOpenPermissionsSetup: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onQuickVoiceAction: (String) -> Unit
) {
    val colors = LocalAmeliaColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Voice & Live Session",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Live Voice Access · Hindi & English · Say \"okay bye bye\" to stop",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            // Concise no-key banner if user hasn't added a key yet
            if (!hasAnyApiKey) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add a free Gemini key for Amelia's API voice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenApiKeys),
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accentPink
                        ) {
                            Text(
                                text = "Add key",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Live Session Card (Active-only background service + pink edge light)
            AmeliaGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AmeliaGlowingOrb(
                        size = 128.dp,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        onClick = null
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val liveLabel = when {
                        isLiveSessionActive && isSpeaking -> "Live session · Amelia is speaking"
                        isLiveSessionActive && isListening -> "Live session · Listening across apps…"
                        isLiveSessionActive -> "Live session active · Pink edge light ON"
                        isListening -> "Listening to you, $userName…"
                        isSpeaking -> "Amelia is speaking…"
                        else -> "Start a live session or tap to talk once"
                    }

                    Text(
                        text = liveLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isLiveSessionActive || isListening || isSpeaking) colors.accentPink else colors.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (partialTranscript.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "“$partialTranscript”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                    } else if (voiceNotice.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = voiceNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLiveSessionActive) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("voice_end_live_session_button")
                                    .clip(RoundedCornerShape(25.dp))
                                    .background(Brush.horizontalGradient(listOf(AmeliaCallRed, Color(0xFFDC2626))))
                                    .clickable(onClick = onToggleLiveSession),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "End Live Session",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            AmeliaGradientButton(
                                text = "Start Live Session",
                                icon = Icons.Filled.GraphicEq,
                                onClick = onToggleLiveSession,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_start_live_session_button"
                            )
                        }

                        // Single tap-to-talk mic button
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("voice_mic_button")
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    if (isListening) Brush.linearGradient(listOf(AmeliaCallRed, colors.accentPink))
                                    else colors.primaryGradient
                                )
                                .clickable(onClick = onTapMic),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = if (isListening) "Stop listening" else "Tap to talk once",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Amelia listens only while a live session is active or when you tap the mic — never 24/7.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Transcript & Reply card
            if (lastSpokenText.isNotBlank() || lastAmeliaReply.isNotBlank()) {
                AmeliaGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (lastSpokenText.isNotBlank()) {
                            Text(
                                text = "$userName: $lastSpokenText",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        if (lastAmeliaReply.isNotBlank()) {
                            Text(
                                text = "Amelia: $lastAmeliaReply",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Guided Permissions & Default Assistant Status Card
            AmeliaGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_permissions_setup_card"),
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenPermissionsSetup
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAccessibilityEnabled) colors.onlineGreen.copy(alpha = 0.18f)
                                else AmeliaWarningAmber.copy(alpha = 0.18f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = if (isAccessibilityEnabled) colors.onlineGreen else AmeliaWarningAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Permissions & Default Assistant",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isAccessibilityEnabled) {
                                "Invisible screen control & pink edge light ready"
                            } else {
                                "Tap to enable Accessibility, Default Assistant & permissions"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAccessibilityEnabled) colors.onlineGreen else colors.textSecondary
                        )
                    }
                    Text(
                        text = "Setup",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.accentPink
                    )
                }
            }

            // Quick voice action examples
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Try saying to Amelia",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    val quickCommands = listOf(
                        "What's on my screen?",
                        "Open YouTube",
                        "Open Acode",
                        "Open Termux",
                        "Scroll down",
                        "Delete one word",
                        "Delete last message",
                        "Clear chat"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickCommands.forEach { cmd ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onQuickVoiceAction(cmd) },
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Text(
                                    text = cmd,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Also supports: \"Call <name>\", \"Play <song> on YouTube\", \"Type and send <prompt>\", \"Send message to <name> saying <text>\", \"Delete one letter\", \"Make a picture of <idea>\".",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
