package com.amelia.ai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.ui.theme.LocalAmeliaColors

@Composable
fun AmeliaGlowingOrb(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    amplitude: Float = 0f,
    showLipSyncMouth: Boolean = false,
    mouthOpenness: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalAmeliaColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "amelia_orb")

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isSpeaking) 950 else 2800),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )

    val animatedMouth by animateFloatAsState(
        targetValue = if (showLipSyncMouth) mouthOpenness.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "mouth_open"
    )

    val activeBoost = when {
        isListening -> 0.08f + amplitude * 0.14f
        isSpeaking -> 0.06f + animatedMouth * 0.10f
        else -> 0f
    }

    val clickableModifier = if (onClick != null) {
        modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    } else {
        modifier.size(size)
    }

    Box(
        modifier = clickableModifier.semantics {
            contentDescription = if (isSpeaking) "Amelia is speaking" else if (isListening) "Amelia is listening" else "Amelia glowing orb"
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.64f * (breathe + activeBoost).coerceAtMost(1.16f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accentPink.copy(alpha = if (isListening || isSpeaking) 0.42f else 0.28f),
                        colors.accentPurple.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = this.size.minDimension * 0.50f
                ),
                radius = this.size.minDimension * 0.50f,
                center = center
            )

            if (isListening || isSpeaking) {
                val haloRadius = baseRadius * ringPulse
                val haloAlpha = (1.26f - ringPulse).coerceIn(0f, 0.55f)
                drawCircle(
                    color = colors.accentPink.copy(alpha = haloAlpha),
                    radius = haloRadius,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(colors.accentPink, colors.accentPurple),
                    start = Offset(center.x - baseRadius, center.y - baseRadius),
                    end = Offset(center.x + baseRadius, center.y + baseRadius)
                ),
                radius = baseRadius,
                center = center
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - baseRadius * 0.34f, center.y - baseRadius * 0.36f),
                    radius = baseRadius * 0.58f
                ),
                radius = baseRadius * 0.58f,
                center = Offset(center.x - baseRadius * 0.34f, center.y - baseRadius * 0.36f)
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.32f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            val starCenterY = if (showLipSyncMouth) center.y - baseRadius * 0.16f else center.y
            val starOuter = baseRadius * (if (showLipSyncMouth) 0.30f else 0.42f)
            val starInner = starOuter * 0.24f
            val starPath = Path().apply {
                moveTo(center.x, starCenterY - starOuter)
                quadraticTo(center.x + starInner * 0.35f, starCenterY - starInner * 0.35f, center.x + starOuter, starCenterY)
                quadraticTo(center.x + starInner * 0.35f, starCenterY + starInner * 0.35f, center.x, starCenterY + starOuter)
                quadraticTo(center.x - starInner * 0.35f, starCenterY + starInner * 0.35f, center.x - starOuter, starCenterY)
                quadraticTo(center.x - starInner * 0.35f, starCenterY - starInner * 0.35f, center.x, starCenterY - starOuter)
                close()
            }
            drawPath(path = starPath, color = Color.White)

            if (showLipSyncMouth) {
                val mouthCenterY = center.y + baseRadius * 0.36f
                val mouthWidth = baseRadius * (0.42f + animatedMouth * 0.14f)
                val mouthHeight = baseRadius * (0.06f + animatedMouth * 0.28f)

                if (animatedMouth > 0.08f) {
                    drawRoundRect(
                        color = Color(0xFF2B1038).copy(alpha = 0.88f),
                        topLeft = Offset(center.x - mouthWidth / 2f, mouthCenterY - mouthHeight / 2f),
                        size = Size(mouthWidth, mouthHeight),
                        cornerRadius = CornerRadius(mouthHeight / 2f, mouthHeight / 2f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f),
                        topLeft = Offset(center.x - mouthWidth / 2f, mouthCenterY - mouthHeight / 2f),
                        size = Size(mouthWidth, mouthHeight),
                        cornerRadius = CornerRadius(mouthHeight / 2f, mouthHeight / 2f),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                } else {
                    val smilePath = Path().apply {
                        moveTo(center.x - mouthWidth * 0.48f, mouthCenterY - 2.dp.toPx())
                        quadraticTo(
                            center.x,
                            mouthCenterY + baseRadius * 0.13f,
                            center.x + mouthWidth * 0.48f,
                            mouthCenterY - 2.dp.toPx()
                        )
                    }
                    drawPath(
                        path = smilePath,
                        color = Color.White.copy(alpha = 0.92f),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun AmeliaGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val colors = LocalAmeliaColors.current
    val baseMod = modifier
        .height(54.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .shadow(
            elevation = if (enabled) 10.dp else 0.dp,
            shape = RoundedCornerShape(28.dp),
            ambientColor = colors.accentPink,
            spotColor = colors.accentPurple
        )
        .clip(RoundedCornerShape(28.dp))
        .background(
            brush = if (enabled) colors.primaryGradient else Brush.horizontalGradient(
                listOf(colors.cardBorder, colors.cardBorder)
            )
        )
        .clickable(enabled = enabled, onClick = onClick)

    Box(
        modifier = baseMod.padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

@Composable
fun AmeliaGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalAmeliaColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.cardBorder),
        tonalElevation = if (colors.isDark) 2.dp else 1.dp,
        shadowElevation = if (colors.isDark) 0.dp else 2.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

enum class MainNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    CHAT("chat", "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    VOICE("voice", "Voice", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    MEMORY("memory", "Memory", Icons.Filled.Psychology, Icons.Outlined.Psychology),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun AmeliaBottomNavBar(
    currentRoute: String,
    onSelectTab: (MainNavTab) -> Unit
) {
    val colors = LocalAmeliaColors.current
    Surface(
        color = colors.surfaceCard.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.7f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainNavTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                Column(
                    modifier = Modifier
                        .testTag("nav_${tab.route}")
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (selected) {
                                    Modifier.background(colors.primaryGradient)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.accentPink else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmeliaModelPickerSheet(
    models: List<AiModelOption>,
    selectedModelId: String,
    onSelectModel: (AiModelOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = colors.accentPink,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Choose Amelia's Free Model",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "100% free providers · auto-rotates across your 50 key slots",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(models, key = { "${it.provider.id}:${it.modelId}" }) { option ->
                    val isSelected = option.modelId.equals(selectedModelId, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) colors.accentPurple.copy(alpha = 0.16f)
                                else colors.surfaceElevated
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) colors.accentPink else colors.cardBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onSelectModel(option)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${option.modelId} · ${option.badge}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = colors.accentPink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
