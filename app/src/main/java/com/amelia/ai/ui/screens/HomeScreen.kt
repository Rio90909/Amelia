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
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.theme.LocalAmeliaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: AmeliaUserSettings,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    voiceAmplitude: Float,
    partialTranscript: String,
    lastAmeliaSpeech: String,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    onToggleTheme: () -> Unit,
    onMicClick: () -> Unit,
    onChipClick: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenVideoCall: () -> Unit,
    onRegisterScreenItems: (List<String>) -> Unit
) {
    val colors = LocalAmeliaColors.current

    val chipItems = listOf(
        Triple(1, "Talk to Amelia", Icons.Filled.RecordVoiceOver),
        Triple(2, "Open YouTube", Icons.Filled.PlayCircle),
        Triple(3, "Play music", Icons.Filled.MusicNote),
        Triple(4, "What's on my screen?", Icons.Filled.Visibility)
    )

    LaunchedEffect(Unit) {
        onRegisterScreenItems(chipItems.map { it.second })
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
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                            text = "Amelia · ✦ ${settings.selectedModelLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.accentPink.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.45f))
                    ) {
                        IconButton(
                            onClick = onOpenVideoCall,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("home_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Start Video Call",
                                tint = colors.accentPink,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("home_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (settings.isDarkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = if (settings.isDarkMode) "Switch to light mode" else "Switch to dark mode",
                                tint = colors.accentPink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            AmeliaGlowingOrb(
                size = 216.dp,
                isListening = isListening,
                isSpeaking = isSpeaking,
                amplitude = voiceAmplitude,
                onClick = onMicClick
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Hello, ${settings.userName}",
                style = MaterialTheme.typography.displaySmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            val statusSubtitle = when {
                isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                isListening -> "Listening to you…"
                isThinking -> "Thinking…"
                isSpeaking -> "Amelia is talking…"
                else -> "I'm listening — just talk to me"
            }

            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isListening || isSpeaking) colors.accentPink else colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (lastAmeliaSpeech.isNotBlank() && lastAmeliaSpeech != "I'm listening — just talk to me") {
                Spacer(modifier = Modifier.height(14.dp))
                AmeliaGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenChat
                ) {
                    Text(
                        text = lastAmeliaSpeech,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                chipItems.forEach { (num, label, icon) ->
                    HomeQuickChip(
                        number = num,
                        label = label,
                        icon = icon,
                        onClick = { onChipClick(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .testTag("home_mic_button")
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = colors.accentPink,
                        spotColor = colors.accentPurple
                    )
                    .clip(CircleShape)
                    .background(colors.primaryGradient)
                    .clickable(onClick = onMicClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Talk to Amelia",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (settings.wakeWordEnabled) {
                    "Tap mic or say \"Hey Amelia\""
                } else {
                    "Tap mic to talk"
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HomeQuickChip(
    number: Int,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    Surface(
        modifier = Modifier
            .testTag("home_chip_$number")
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentPink,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary
            )
        }
    }
}
