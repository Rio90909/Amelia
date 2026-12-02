package com.amelia.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.theme.AmeliaCallRed
import com.amelia.ai.ui.theme.LocalAmeliaColors
import kotlinx.coroutines.delay

@Composable
fun VideoCallScreen(
    userName: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    hasAnyApiKey: Boolean,
    mouthOpenness: Float,
    partialTranscript: String,
    lastAmeliaReply: String,
    onStartCallSession: () -> Unit,
    onTapMic: () -> Unit,
    onStopVoice: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onEndCall: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    var speakerMuted by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    BackHandler {
        onEndCall()
    }

    LaunchedEffect(Unit) {
        onStartCallSession()
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopVoice()
        }
    }

    val timerText = String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top call header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.onlineGreen)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Amelia Live Video · $timerText",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                    }
                }

                if (!hasAnyApiKey) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenApiKeys),
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.accentPink)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add free Gemini key for API voice",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentPink
                            )
                        }
                    }
                }
            }

            // Center animated orb with real-time API audio lip-sync mouth
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AmeliaGlowingOrb(
                    size = 210.dp,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    showLipSyncMouth = true,
                    mouthOpenness = if (speakerMuted) 0f else mouthOpenness
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Amelia",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = when {
                        isSpeaking -> "Speaking with you…"
                        isListening -> "Listening to $userName…"
                        else -> "Live session active"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accentPink
                )

                Spacer(modifier = Modifier.height(14.dp))

                val caption = when {
                    partialTranscript.isNotBlank() -> "“$partialTranscript”"
                    lastAmeliaReply.isNotBlank() -> lastAmeliaReply
                    else -> "Just speak naturally in Hindi or English."
                }

                AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Say \"okay bye bye\" or tap red button to stop completely",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            // Bottom Call Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Speaker mute toggle
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("video_speaker_button")
                        .clip(CircleShape)
                        .background(colors.surfaceCard)
                        .clickable {
                            speakerMuted = !speakerMuted
                            if (speakerMuted) onStopVoice()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (speakerMuted) "Unmute Amelia" else "Mute Amelia",
                        tint = colors.textPrimary
                    )
                }

                // End call button
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("video_end_call_button")
                        .clip(CircleShape)
                        .background(AmeliaCallRed)
                        .clickable(onClick = onEndCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "End video call",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Mic button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("video_mic_button")
                        .clip(CircleShape)
                        .background(
                            if (isListening) colors.primaryGradient
                            else androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(colors.surfaceCard, colors.surfaceCard)
                            )
                        )
                        .clickable(onClick = onTapMic),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = if (isListening) "Listening" else "Tap to talk",
                        tint = if (isListening) Color.White else colors.textPrimary
                    )
                }
            }
        }
    }
}
