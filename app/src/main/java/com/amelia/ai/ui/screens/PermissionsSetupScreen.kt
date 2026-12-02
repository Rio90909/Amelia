package com.amelia.ai.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.LocalAmeliaColors

private data class RuntimePermGroup(
    val label: String,
    val permissions: List<String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionsSetupScreen(
    isAccessibilityEnabled: Boolean,
    onRefreshAccessibilityStatus: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = LocalAmeliaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshAccessibilityStatus()
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permGroups = remember { buildRuntimePermissionGroups() }
    val allRuntimePermissions = remember(permGroups) {
        permGroups.flatMap { it.permissions }.distinct().toTypedArray()
    }

    val multiPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }

    // Recompute live states when returning from Settings or after runtime grant dialog
    val grantedCount = remember(refreshTick) {
        permGroups.count { group -> group.permissions.all { isPermGranted(context, it) } }
    }
    val canDrawOverlay = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val batteryUnrestricted = remember(refreshTick) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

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
                .widthIn(max = 580.dp)
                .fillMaxSize()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("permissions_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Permissions & Assistant Setup",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "One-tap app permissions & guided system access",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Section 1: Standard Runtime Permissions together
                AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Permissions ($grantedCount / ${permGroups.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Request mic, camera, contacts, calendar, phone, nearby devices, audio, notifications, and location together.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            permGroups.forEach { group ->
                                val granted = remember(refreshTick) {
                                    group.permissions.all { isPermGranted(context, it) }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (granted) colors.onlineGreen.copy(alpha = 0.16f) else colors.surfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (granted) colors.onlineGreen.copy(alpha = 0.6f) else colors.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (granted) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = colors.onlineGreen,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = group.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (granted) colors.onlineGreen else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        AmeliaGradientButton(
                            text = if (grantedCount == permGroups.size) "All App Permissions Granted" else "Grant App Permissions Together",
                            onClick = { multiPermLauncher.launch(allRuntimePermissions) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "permissions_request_all_button"
                        )
                    }
                }

                // Section 2: Guided Special & System Settings
                Text(
                    text = "SPECIAL & ASSISTANT ACCESS",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentPink,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )

                SpecialPermissionCard(
                    icon = Icons.Filled.AccessibilityNew,
                    title = "Accessibility (Invisible Screen & Actions)",
                    subtitle = "Lets Amelia quietly read your screen during live sessions, tap buttons, type/edit prompts, play YouTube videos, and show the pink edge light.",
                    statusText = if (isAccessibilityEnabled) "Active" else "Off",
                    isGranted = isAccessibilityEnabled,
                    buttonLabel = if (isAccessibilityEnabled) "Manage" else "Enable",
                    testTag = "setup_accessibility_button",
                    onClick = { AmeliaAccessibilityService.openAccessibilitySettings(context) }
                )

                SpecialPermissionCard(
                    icon = Icons.Filled.Layers,
                    title = "Pink Edge Light Overlay",
                    subtitle = if (isAccessibilityEnabled) {
                        "Active automatically via Accessibility during live sessions — no floating mic icon, disappears when session ends."
                    } else {
                        "Enable Accessibility above (recommended) or grant Display Over Other Apps so the pink edge glow appears over other apps."
                    },
                    statusText = if (isAccessibilityEnabled || canDrawOverlay) "Ready" else "Optional",
                    isGranted = isAccessibilityEnabled || canDrawOverlay,
                    buttonLabel = "Settings",
                    testTag = "setup_overlay_button",
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                )

                SpecialPermissionCard(
                    icon = Icons.Filled.ScreenShare,
                    title = "Screen Reading & Photo Picker",
                    subtitle = "Screen text is read invisibly through Accessibility during live sessions. Sharing photos uses Android's zero-permission Photo Picker.",
                    statusText = if (isAccessibilityEnabled) "Ready" else "Needs Accessibility",
                    isGranted = isAccessibilityEnabled,
                    buttonLabel = "Guide",
                    testTag = "setup_screen_capture_button",
                    onClick = { AmeliaAccessibilityService.openAccessibilitySettings(context) }
                )

                SpecialPermissionCard(
                    icon = Icons.Filled.BatteryChargingFull,
                    title = "Battery & Background (Live Session)",
                    subtitle = "Keeps an active live session alive across apps without Android pausing it. Amelia never runs 24/7 when no session is active.",
                    statusText = if (batteryUnrestricted) "Unrestricted" else "Recommended",
                    isGranted = batteryUnrestricted,
                    buttonLabel = "Battery",
                    testTag = "setup_battery_button",
                    onClick = {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            val appDetails = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(appDetails)
                        }
                    }
                )

                SpecialPermissionCard(
                    icon = Icons.Filled.Assistant,
                    title = "Default Digital Assistant",
                    subtitle = "Set Amelia as your phone's default digital assistant so holding the power button or swiping the corner launches Amelia directly.",
                    statusText = "System Choice",
                    isGranted = false,
                    buttonLabel = "Choose Amelia",
                    testTag = "setup_default_assistant_button",
                    onClick = {
                        val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun SpecialPermissionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusText: String,
    isGranted: Boolean,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    AmeliaGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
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
                            if (isGranted) colors.onlineGreen.copy(alpha = 0.18f)
                            else colors.accentPink.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGranted) colors.onlineGreen else colors.accentPink,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isGranted) colors.onlineGreen else AmeliaWarningAmber
                    )
                }
                Surface(
                    modifier = Modifier
                        .testTag(testTag)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClick),
                    shape = RoundedCornerShape(999.dp),
                    color = if (isGranted) colors.surfaceElevated else colors.accentPink,
                    border = if (isGranted) BorderStroke(1.dp, colors.cardBorder) else null
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isGranted) colors.textPrimary else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

private fun buildRuntimePermissionGroups(): List<RuntimePermGroup> {
    val groups = mutableListOf(
        RuntimePermGroup("Microphone", listOf(Manifest.permission.RECORD_AUDIO)),
        RuntimePermGroup("Camera", listOf(Manifest.permission.CAMERA)),
        RuntimePermGroup("Contacts", listOf(Manifest.permission.READ_CONTACTS)),
        RuntimePermGroup("Calendar", listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)),
        RuntimePermGroup("Phone", listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)),
        RuntimePermGroup("Location", listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        groups.add(
            RuntimePermGroup(
                "Nearby Devices",
                listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            )
        )
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        groups.add(RuntimePermGroup("Notifications", listOf(Manifest.permission.POST_NOTIFICATIONS)))
        groups.add(RuntimePermGroup("Music & Audio", listOf(Manifest.permission.READ_MEDIA_AUDIO)))
    }
    return groups
}

private fun isPermGranted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
