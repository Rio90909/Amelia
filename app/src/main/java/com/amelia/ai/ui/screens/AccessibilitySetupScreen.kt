package com.amelia.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.LiveScreenReadout
import com.amelia.ai.accessibility.OverlayMode
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.LocalAmeliaColors

@Composable
fun AccessibilitySetupScreen(
    isServiceConnected: Boolean,
    latestReadout: LiveScreenReadout,
    overlayMode: OverlayMode = OverlayMode.NONE,
    floatingMicVisible: Boolean = false,
    onBack: () -> Unit,
    onReadScreenNow: () -> Unit,
    onToggleNumbersOverlay: () -> Unit = {},
    onToggleGridOverlay: () -> Unit = {},
    onToggleFloatingMic: () -> Unit = {}
) {
    val colors = LocalAmeliaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var enabledInSettings by remember {
        mutableStateOf(AmeliaAccessibilityService.isEnabledInSystemSettings(context))
    }

    // Re-check status automatically when user returns from Android Accessibility Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabledInSettings = AmeliaAccessibilityService.isEnabledInSystemSettings(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val active = isServiceConnected || enabledInSettings

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Plain BACK header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("accessibility_setup_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                Text(
                    text = "Screen Control Setup",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
            }

            AmeliaGlowingOrb(size = 126.dp, isSpeaking = active)

            // Live Status Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (active) colors.onlineGreen.copy(alpha = 0.16f) else AmeliaWarningAmber.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    if (active) colors.onlineGreen else AmeliaWarningAmber
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (active) Icons.Filled.CheckCircle else Icons.Filled.AccessibilityNew,
                        contentDescription = null,
                        tint = if (active) colors.onlineGreen else AmeliaWarningAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (active) "Amelia Screen Control is ON" else "Screen Control is OFF",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) colors.onlineGreen else AmeliaWarningAmber
                    )
                }
            }

            Text(
                text = "Turn on Amelia in Android Accessibility Settings so she can see every app on your screen, tap any button or text by voice, scroll, go back, and answer \"What's on my screen?\".",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            // Step-by-step instructions card
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "How to turn it on (takes 10 seconds)",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accentPink
                    )
                    SetupStepRow(1, "Tap \"Open Accessibility Settings\" below.")
                    SetupStepRow(2, "Tap \"Installed apps\" (or \"Downloaded apps\").")
                    SetupStepRow(3, "Choose \"Amelia Voice & Screen Control\" and switch it ON.")
                    SetupStepRow(4, "Come right back — Amelia can now see and control every app by voice!")
                }
            }

            // Primary CTA: Opens Android system Accessibility Settings
            AmeliaGradientButton(
                text = if (active) "Open Accessibility Settings" else "Open Accessibility Settings to Turn ON",
                icon = Icons.Filled.OpenInNew,
                onClick = { AmeliaAccessibilityService.openAccessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "open_accessibility_settings_button"
            )

            if (active) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleNumbersOverlay,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("setup_toggle_numbers_button"),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (overlayMode == OverlayMode.NUMBERS) colors.onlineGreen else colors.accentPink
                        )
                    ) {
                        Icon(
                            Icons.Filled.Pin,
                            contentDescription = null,
                            tint = if (overlayMode == OverlayMode.NUMBERS) colors.onlineGreen else colors.accentPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (overlayMode == OverlayMode.NUMBERS) "Hide Numbers" else "Show Numbers",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleGridOverlay,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("setup_toggle_grid_button"),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (overlayMode == OverlayMode.GRID) colors.onlineGreen else colors.accentPurple
                        )
                    ) {
                        Icon(
                            Icons.Filled.GridOn,
                            contentDescription = null,
                            tint = if (overlayMode == OverlayMode.GRID) colors.onlineGreen else colors.accentPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (overlayMode == OverlayMode.GRID) "Hide Grid" else "Show Grid",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                OutlinedButton(
                    onClick = onToggleFloatingMic,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setup_toggle_floating_mic_button"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (floatingMicVisible) colors.onlineGreen else colors.cardBorder
                    )
                ) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = null,
                        tint = if (floatingMicVisible) colors.onlineGreen else colors.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (floatingMicVisible) "Hide Floating Voice Orb" else "Show Floating Voice Orb in Every App",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onReadScreenNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("test_read_screen_button"),
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.2.dp, colors.accentPink)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test: What's on my screen?", color = colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = {
                        enabledInSettings = AmeliaAccessibilityService.isEnabledInSystemSettings(context)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Refresh Status", color = colors.textSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Supported Cross-App Voice Commands Card
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, tint = colors.accentPurple, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Works across every app once ON",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "• Show Numbers (any app): \"show numbers\", \"hide numbers\" — then say \"7\", \"seven\", or \"tap 7\"\n" +
                            "• Show Grid (any app): \"show grid\", \"hide grid\" — then say any grid number (1–32)\n" +
                            "• Read screen: \"What's on my screen?\" / \"स्क्रीन पर क्या है?\"\n" +
                            "• Tap & type: \"Tap Search\", \"Tap Subscribe\", \"Type hello\", \"Search trending songs\"\n" +
                            "• Scroll & navigate: \"down\", \"up\", \"double down\", \"double up\", \"double\" (= up), \"right\", \"wrong\" (= left), \"go back\", \"go home\"\n" +
                            "• Multi-step: \"Open YouTube and show numbers\", \"Open WhatsApp and tap Search\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            // Live Preview of detected elements when connected
            if (active && latestReadout.interactiveElements.isNotEmpty()) {
                AmeliaGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Live Screen Readout (${latestReadout.appDisplayName.ifBlank { "Active App" }})",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accentPink
                        )
                        latestReadout.interactiveElements.take(8).forEach { elem ->
                            Text(
                                text = "${elem.number}. ${elem.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SetupStepRow(stepNumber: Int, description: String) {
    val colors = LocalAmeliaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(colors.primaryGradient),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$stepNumber",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
