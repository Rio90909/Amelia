package com.amelia.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.theme.AmeliaCallRed
import com.amelia.ai.ui.theme.LocalAmeliaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    userName: String,
    isDarkMode: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    isLiveSessionActive: Boolean,
    hasAnyApiKey: Boolean,
    partialTranscript: String,
    statusText: String,
    onToggleTheme: () -> Unit,
    onTapMic: () -> Unit,
    onChipClick: (String) -> Unit,
    onAddKeyClick: () -> Unit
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
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Amelia brand badge + Moon/Sun dark/light switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isLiveSessionActive) colors.accentPink else colors.onlineGreen)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveSessionActive) "Live session" else "Amelia",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasAnyApiKey) {
                        Surface(
                            modifier = Modifier
                                .testTag("home_add_key_pill")
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onAddKeyClick),
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = "Add API key",
                                    tint = colors.accentPink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add key",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accentPink
                                )
                            }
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
                                .testTag("home_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = if (isDarkMode) "Switch to light mode" else "Switch to dark mode",
                                tint = colors.accentPink
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Big upper orb: VISUAL ANIMATION ONLY (onClick = null, never acts as mic)
            AmeliaGlowingOrb(
                size = 156.dp,
                isListening = isListening,
                isSpeaking = isSpeaking,
                onClick = null
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Hello, $userName",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            val subtitleText = when {
                partialTranscript.isNotBlank() -> "“$partialTranscript”"
                isListening -> "Listening to you, $userName…"
                isSpeaking -> "Amelia is speaking…"
                statusText.isNotBlank() && statusText.length <= 72 -> statusText
                else -> "I'm listening — just talk to me"
            }

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isListening || isSpeaking) colors.accentPink else colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.weight(0.45f))

            // 4 Quick action chips
            val chips = listOf(
                "Talk to Amelia",
                "Open YouTube",
                "Play music",
                "What's on my screen?"
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chips.forEach { label ->
                    Surface(
                        modifier = Modifier
                            .testTag("home_chip_${label.lowercase().replace(" ", "_").replace("?", "").replace("'", "")}")
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onChipClick(label) },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // The ONLY real working mic on Home — always visible without scrolling!
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .testTag("home_mic_button")
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = colors.accentPink,
                        spotColor = colors.accentPurple
                    )
                    .clip(CircleShape)
                    .background(
                        if (isListening) {
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(AmeliaCallRed, colors.accentPink)
                            )
                        } else {
                            colors.primaryGradient
                        }
                    )
                    .clickable(onClick = onTapMic),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Talk to Amelia",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isListening) "Tap to stop" else "Tap to talk",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
