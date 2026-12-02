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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.ModelJob
import com.amelia.ai.data.ai.PricingTier
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.LocalAmeliaColors

/**
 * Lightweight, GPU-accelerated Amelia glowing orb.
 * Caches all gradients and the star path once via drawWithCache and animates ONLY GPU
 * scale/opacity via graphicsLayer — zero per-frame allocations, zero lag or ANR.
 */
@Composable
fun AmeliaGlowingOrb(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    amplitude: Float = 0f,
    showLipSyncMouth: Boolean = false,
    mouthOpenness: Float = 0f,
    animate: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalAmeliaColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "amelia_orb")

    val breatheScale by if (animate) {
        infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }

    val pulseProgress by if (animate && (isListening || isSpeaking)) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "halo_pulse"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val animatedMouth by animateFloatAsState(
        targetValue = if (showLipSyncMouth) mouthOpenness.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "mouth_open"
    )

    val reactiveScale = (breatheScale + when {
        isSpeaking -> animatedMouth * 0.06f
        isListening -> 0.03f + amplitude * 0.06f
        else -> 0f
    }).coerceAtMost(1.12f)

    val containerModifier = modifier
        .size(size)
        .then(
            if (onClick != null) {
                Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            } else {
                Modifier
            }
        )
        .semantics {
            contentDescription = when {
                isSpeaking -> "Amelia is speaking"
                isListening -> "Amelia is listening"
                else -> "Amelia visual orb"
            }
        }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        // Cached ambient halo glow (GPU opacity/scale only)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = reactiveScale
                    scaleY = reactiveScale
                }
                .drawWithCache {
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            colors.accentPink.copy(alpha = 0.34f),
                            colors.accentPurple.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = this.size.minDimension * 0.50f
                    )
                    onDrawBehind {
                        drawCircle(
                            brush = haloBrush,
                            radius = this.size.minDimension * 0.50f,
                            center = center
                        )
                    }
                }
        )

        // Active listening/speaking ripple ring (GPU transform + alpha only)
        if (animate && (isListening || isSpeaking)) {
            Box(
                modifier = Modifier
                    .size(size * 0.68f)
                    .graphicsLayer {
                        val s = 0.95f + pulseProgress * 0.42f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - pulseProgress) * 0.55f
                    }
                    .border(2.5.dp, colors.accentPink, CircleShape)
            )
        }

        // Core orb + star (cached gradients and Path, animated only via GPU graphicsLayer)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = reactiveScale
                    scaleY = reactiveScale
                }
                .drawWithCache {
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val baseRadius = (this.size.minDimension / 2f) * 0.64f

                    val orbBrush = Brush.linearGradient(
                        colors = listOf(colors.accentPink, colors.accentPurple),
                        start = Offset(center.x - baseRadius, center.y - baseRadius),
                        end = Offset(center.x + baseRadius, center.y + baseRadius)
                    )
                    val specularCenter = Offset(center.x - baseRadius * 0.32f, center.y - baseRadius * 0.34f)
                    val specularBrush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                        center = specularCenter,
                        radius = baseRadius * 0.56f
                    )
                    val rimStroke = Stroke(width = 1.5.dp.toPx())

                    val starCenterY = if (showLipSyncMouth) center.y - baseRadius * 0.16f else center.y
                    val starOuter = baseRadius * (if (showLipSyncMouth) 0.28f else 0.40f)
                    val starInner = starOuter * 0.24f
                    val starPath = Path().apply {
                        moveTo(center.x, starCenterY - starOuter)
                        quadraticTo(center.x + starInner * 0.35f, starCenterY - starInner * 0.35f, center.x + starOuter, starCenterY)
                        quadraticTo(center.x + starInner * 0.35f, starCenterY + starInner * 0.35f, center.x, starCenterY + starOuter)
                        quadraticTo(center.x - starInner * 0.35f, starCenterY + starInner * 0.35f, center.x - starOuter, starCenterY)
                        quadraticTo(center.x - starInner * 0.35f, starCenterY - starInner * 0.35f, center.x, starCenterY - starOuter)
                        close()
                    }
                    val smilePath = Path().apply {
                        val mouthCenterY = center.y + baseRadius * 0.35f
                        val mouthHalfW = baseRadius * 0.21f
                        moveTo(center.x - mouthHalfW, mouthCenterY - 2.dp.toPx())
                        quadraticTo(center.x, mouthCenterY + baseRadius * 0.13f, center.x + mouthHalfW, mouthCenterY - 2.dp.toPx())
                    }
                    val smileStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    val openMouthStroke = Stroke(width = 2.2.dp.toPx())

                    onDrawBehind {
                        drawCircle(brush = orbBrush, radius = baseRadius, center = center)
                        drawCircle(brush = specularBrush, radius = baseRadius * 0.56f, center = specularCenter)
                        drawCircle(color = Color.White.copy(alpha = 0.32f), radius = baseRadius, center = center, style = rimStroke)
                        drawPath(path = starPath, color = Color.White)

                        if (showLipSyncMouth) {
                            val mouthCenterY = center.y + baseRadius * 0.35f
                            if (animatedMouth > 0.08f) {
                                val mw = baseRadius * (0.40f + animatedMouth * 0.14f)
                                val mh = baseRadius * (0.06f + animatedMouth * 0.26f)
                                drawRoundRect(
                                    color = Color(0xFF2B1038).copy(alpha = 0.88f),
                                    topLeft = Offset(center.x - mw / 2f, mouthCenterY - mh / 2f),
                                    size = Size(mw, mh),
                                    cornerRadius = CornerRadius(mh / 2f, mh / 2f)
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.90f),
                                    topLeft = Offset(center.x - mw / 2f, mouthCenterY - mh / 2f),
                                    size = Size(mw, mh),
                                    cornerRadius = CornerRadius(mh / 2f, mh / 2f),
                                    style = openMouthStroke
                                )
                            } else {
                                drawPath(path = smilePath, color = Color.White.copy(alpha = 0.92f), style = smileStroke)
                            }
                        }
                    }
                }
        )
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
        .height(52.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .shadow(
            elevation = if (enabled) 8.dp else 0.dp,
            shape = RoundedCornerShape(26.dp),
            ambientColor = colors.accentPink,
            spotColor = colors.accentPurple
        )
        .clip(RoundedCornerShape(26.dp))
        .background(
            brush = if (enabled) colors.primaryGradient else Brush.horizontalGradient(
                listOf(colors.cardBorder, colors.cardBorder)
            )
        )
        .clickable(enabled = enabled, onClick = onClick)

    Box(
        modifier = baseMod.padding(horizontal = 22.dp),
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
                color = Color.White,
                maxLines = 1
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
        shadowElevation = if (colors.isDark) 0.dp else 3.dp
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

/**
 * Equal-width 5-tab bottom navigation bar so every label (including "Settings") renders
 * completely with zero clipping on all phone widths.
 */
@Composable
fun AmeliaBottomNavBar(
    currentRoute: String,
    onSelectTab: (MainNavTab) -> Unit
) {
    val colors = LocalAmeliaColors.current
    Surface(
        color = colors.surfaceCard.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.85f)),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainNavTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_${tab.route}")
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (selected) Modifier.background(colors.primaryGradient) else Modifier
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.sp
                        ),
                        color = if (selected) colors.accentPink else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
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
    configuredProviders: Set<AiProvider> = emptySet(),
    activeTtsProvider: String = "auto",
    activeImageProvider: String = "auto",
    activeVideoProvider: String = "auto",
    onSelectModel: (AiModelOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    var selectedJobFilter by remember { mutableStateOf<ModelJob?>(null) }

    val visibleJobs = remember(selectedJobFilter) {
        if (selectedJobFilter == null) ModelJob.entries else listOf(selectedJobFilter!!)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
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
                    text = "Amelia Model Router",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Grouped by job · All chat models share the same main memory · Honest Free / Free credits / Paid labels",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal category filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterJobChip(
                    label = "All",
                    selected = selectedJobFilter == null,
                    onClick = { selectedJobFilter = null }
                )
                ModelJob.entries.forEach { job ->
                    FilterJobChip(
                        label = job.displayName.substringBefore(" "),
                        selected = selectedJobFilter == job,
                        onClick = { selectedJobFilter = job }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleJobs.forEach { job ->
                    val groupItems = models.filter { it.job == job }
                    if (groupItems.isNotEmpty()) {
                        item(key = "header_${job.name}") {
                            Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                                Text(
                                    text = job.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accentPink
                                )
                                Text(
                                    text = job.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        items(groupItems, key = { "${job.name}:${it.provider.id}:${it.modelId}" }) { option ->
                            val isSelected = when (option.job) {
                                ModelJob.TALKING, ModelJob.CODING -> option.modelId.equals(selectedModelId, ignoreCase = true)
                                ModelJob.VOICE_TTS -> activeTtsProvider.equals(option.provider.id, ignoreCase = true)
                                ModelJob.IMAGE -> activeImageProvider.equals(option.provider.id, ignoreCase = true)
                                ModelJob.VIDEO -> activeVideoProvider.equals(option.provider.id, ignoreCase = true)
                                ModelJob.GIF_MEDIA -> option.provider in configuredProviders
                            }
                            val isReady = !option.provider.requiresApiKey || option.provider in configuredProviders

                            val tierColor = when (option.pricingTier) {
                                PricingTier.FREE -> colors.onlineGreen
                                PricingTier.FREE_CREDITS -> AmeliaWarningAmber
                                PricingTier.PAID -> colors.accentPurple
                            }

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
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = tierColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = option.pricingTier.badgeText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = tierColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isReady) colors.onlineGreen.copy(alpha = 0.14f) else colors.cardBorder.copy(alpha = 0.5f)
                                        ) {
                                            Text(
                                                text = if (!option.provider.requiresApiKey) {
                                                    if (isReady) "Ready" else "Setup"
                                                } else if (isReady) {
                                                    "Key Ready"
                                                } else {
                                                    "Add Key"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                                color = if (isReady) colors.onlineGreen else colors.textSecondary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = option.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = colors.accentPink,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterJobChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.accentPink else colors.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) colors.accentPink else colors.cardBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else colors.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
