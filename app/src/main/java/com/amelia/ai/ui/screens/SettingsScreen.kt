package com.amelia.ai.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.FirebaseAiSetupStatus
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.data.security.ApiKeyCrypto
import com.amelia.ai.notifications.AmeliaCaringScheduler
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaAccentTheme
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.JetBrainsMonoFont
import com.amelia.ai.ui.theme.LocalAmeliaColors
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AmeliaUserSettings,
    apiKeySlots: List<ApiKeySlotEntity>,
    firebaseSetupStatus: FirebaseAiSetupStatus = FirebaseAiSetupStatus(),
    savedSnippetsCount: Int,
    isAccessibilityEnabled: Boolean,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    onUseFirebaseGemini: () -> Unit = {},
    onUpdateUserName: (String) -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onSelectAccentTheme: (String) -> Unit,
    onSelectVoice: (String) -> Unit,
    onTestApiVoice: () -> Unit,
    onSetProviderRoutingMode: (String) -> Unit = {},
    onSetPreferredTtsProvider: (String) -> Unit = {},
    onSetPreferredImageProvider: (String) -> Unit = {},
    onSetPreferredVideoProvider: (String) -> Unit = {},
    onSetCaringNotifications: (Boolean, Int?) -> Unit = { _, _ -> },
    onSendTestCaringNotification: () -> Unit = {},
    onToggleLongTermMemory: (Boolean) -> Unit,
    onSaveApiKeySlot: (Int, String, AiProvider, String, String, String) -> Unit,
    onDeleteApiKeySlot: (Int) -> Unit,
    onResetKeyLimits: () -> Unit,
    onImportJsonFile: () -> Unit,
    onImportJsonText: (String) -> Unit,
    onOpenCodeViewer: () -> Unit,
    onOpenPermissionsSetup: () -> Unit,
    onClearAllMemory: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    val context = LocalContext.current
    var showAddKeyDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<ApiKeySlotEntity?>(null) }
    var showVoicePickerDialog by remember { mutableStateOf(false) }
    var showPasteJsonDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showAllSlotsDialog by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetCaringNotifications(true, settings.caringIntervalHours)
        } else {
            onSetCaringNotifications(false, settings.caringIntervalHours)
        }
    }

    val today = remember { LocalDate.now().toString() }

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
                .widthIn(max = 580.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )

            // 1. Profile card (Amelia v5.0)
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmeliaGlowingOrb(size = 58.dp, animate = false)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Amelia",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        val modeTag = when (settings.authMode) {
                            "guest" -> "Guest mode"
                            "email" -> "Email profile"
                            else -> "Google profile"
                        }
                        Text(
                            text = "Version 5.0 · Friend to ${settings.userName} · $modeTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        if (settings.userEmail.isNotBlank()) {
                            Text(
                                text = settings.userEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentPink
                            )
                        }
                    }
                    IconButton(
                        onClick = { showEditNameDialog = true },
                        modifier = Modifier.testTag("settings_edit_name_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit name", tint = colors.accentPink)
                    }
                }
            }

            // 2. Appearance (Dark/Light + 6 labeled colour themes)
            SettingsSectionTitle("Appearance & Themes")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = colors.accentPink)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark mode", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(
                                text = if (settings.isDarkMode) "Deep purple-black night theme" else "High-contrast crisp light theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.isDarkMode,
                            onCheckedChange = onSetDarkMode,
                            modifier = Modifier.testTag("settings_dark_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentPink
                            )
                        )
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.accentPurple, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Colour theme", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AmeliaAccentTheme.entries.forEach { preset ->
                                val selected = AmeliaAccentTheme.fromId(settings.accentThemeId) == preset
                                Surface(
                                    modifier = Modifier
                                        .testTag("theme_chip_${preset.id}")
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectAccentTheme(preset.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) colors.accentPink.copy(alpha = 0.16f) else colors.surfaceElevated,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.accentPink else colors.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(preset.primaryPink, preset.secondaryPurple)
                                                    )
                                                )
                                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Proactive Caring Check-ins (v5)
            SettingsSectionTitle("Proactive Caring Check-ins")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = colors.accentPink
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Amelia caring messages",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Gentle check-ins like \"I was missing talking to you\" when you've been away.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.caringNotificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !AmeliaCaringScheduler.hasNotificationPermission(context)
                                ) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetCaringNotifications(enable, settings.caringIntervalHours)
                                }
                            },
                            modifier = Modifier.testTag("settings_caring_notifications_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentPink
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(6 to "Every 6h", 12 to "Every 12h", 24 to "Once a day").forEach { (hours, label) ->
                            val selected = settings.caringIntervalHours == hours
                            ChoicePill(
                                label = label,
                                selected = selected,
                                onClick = { onSetCaringNotifications(settings.caringNotificationsEnabled, hours) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quiet hours: 10 PM – 8 AM · Never spams",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !AmeliaCaringScheduler.hasNotificationPermission(context)
                                ) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestCaringNotification()
                                }
                            },
                            modifier = Modifier.testTag("settings_test_caring_button")
                        ) {
                            Text("Test check-in", color = colors.accentPink, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Permissions & Default Digital Assistant
            SettingsSectionTitle("Permissions & Default Assistant")
            AmeliaGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_permissions_setup"),
                onClick = onOpenPermissionsSetup
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAccessibilityEnabled) colors.onlineGreen.copy(alpha = 0.18f)
                                else AmeliaWarningAmber.copy(alpha = 0.18f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Permissions Setup",
                            tint = if (isAccessibilityEnabled) colors.onlineGreen else AmeliaWarningAmber
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Permissions, Accessibility & Assistant",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isAccessibilityEnabled) {
                                "Accessibility & pink edge light active · Tap to manage"
                            } else {
                                "Set up permissions, Accessibility & Default Assistant"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAccessibilityEnabled) colors.onlineGreen else colors.textSecondary
                        )
                    }
                    Text(
                        text = "Open",
                        color = colors.accentPink,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // 5. Optional AI Provider Choices & Routing (v5)
            SettingsSectionTitle("AI Provider Choices & Routing")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Hub, contentDescription = null, tint = colors.accentPurple, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Routing Mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "universal" to "Universal Router",
                            "gemini_only" to "Gemini-Only Voice & Keys",
                            "custom_keys" to "Custom Key Slots"
                        ).forEach { (id, label) ->
                            ChoicePill(
                                label = label,
                                selected = settings.providerRoutingMode == id,
                                onClick = { onSetProviderRoutingMode(id) }
                            )
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    // Preferred Voice / TTS provider
                    Text(
                        text = "Preferred Voice / TTS Provider",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "auto" to "Auto",
                            AiProvider.FIREBASE_GEMINI.id to "Firebase",
                            AiProvider.GEMINI.id to "Gemini",
                            AiProvider.ELEVENLABS.id to "ElevenLabs",
                            AiProvider.CARTESIA.id to "Cartesia",
                            AiProvider.FISH_AUDIO.id to "Fish Audio"
                        ).forEach { (id, label) ->
                            ChoicePill(
                                label = label,
                                selected = settings.preferredTtsProvider.equals(id, ignoreCase = true),
                                onClick = { onSetPreferredTtsProvider(id) }
                            )
                        }
                    }

                    // Preferred Image provider
                    Text(
                        text = "Preferred Image Provider",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "auto" to "Auto",
                            AiProvider.POLLINATIONS.id to "Pollinations (Free)",
                            AiProvider.FIREBASE_GEMINI.id to "Firebase",
                            AiProvider.CLOUDFLARE_AI.id to "Cloudflare",
                            AiProvider.HUGGINGFACE.id to "Hugging Face",
                            AiProvider.FAL_AI.id to "fal.ai",
                            AiProvider.STABILITY.id to "Stability",
                            AiProvider.REPLICATE.id to "Replicate"
                        ).forEach { (id, label) ->
                            ChoicePill(
                                label = label,
                                selected = settings.preferredImageProvider.equals(id, ignoreCase = true),
                                onClick = { onSetPreferredImageProvider(id) }
                            )
                        }
                    }

                    // Preferred Video provider
                    Text(
                        text = "Preferred Video Provider",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "auto" to "Auto",
                            AiProvider.LUMA.id to "Luma",
                            AiProvider.HAILUO.id to "Hailuo",
                            AiProvider.FAL_AI.id to "fal.ai",
                            AiProvider.REPLICATE.id to "Replicate",
                            AiProvider.KLING.id to "Kling"
                        ).forEach { (id, label) ->
                            ChoicePill(
                                label = label,
                                selected = settings.preferredVideoProvider.equals(id, ignoreCase = true),
                                onClick = { onSetPreferredVideoProvider(id) }
                            )
                        }
                    }
                    Text(
                        text = "Honest billing note: Video APIs use free credits or paid billing — not unlimited free.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            // 6. API Voice
            SettingsSectionTitle("API Voice")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showVoicePickerDialog = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = colors.accentPink)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Amelia API voice", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        val selectedVoice = ModelCatalog.apiVoices.firstOrNull {
                            it.voiceId.equals(settings.selectedVoiceName, ignoreCase = true)
                        } ?: ModelCatalog.apiVoices.first()
                        Text(
                            text = "${selectedVoice.displayName} · ${selectedVoice.style}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    TextButton(
                        onClick = onTestApiVoice,
                        modifier = Modifier.testTag("settings_test_voice_button")
                    ) {
                        Text("Test voice", color = colors.accentPink, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 7. Native Firebase AI Logic (Gemini without raw API keys) + App Check status
            val usingFirebaseNative = settings.selectedProvider.equals(AiProvider.FIREBASE_GEMINI.id, ignoreCase = true)
            SettingsSectionTitle("Firebase Gemini (Native)")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (firebaseSetupStatus.canUseNativeFirebaseGemini) {
                                        colors.onlineGreen.copy(alpha = 0.18f)
                                    } else {
                                        AmeliaWarningAmber.copy(alpha = 0.18f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (firebaseSetupStatus.canUseNativeFirebaseGemini) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.AutoAwesome
                                },
                                contentDescription = "Firebase Gemini status",
                                tint = if (firebaseSetupStatus.canUseNativeFirebaseGemini) {
                                    colors.onlineGreen
                                } else {
                                    AmeliaWarningAmber
                                }
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase AI Logic · ${firebaseSetupStatus.modeLabel}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = firebaseSetupStatus.detailMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (firebaseSetupStatus.projectId.isNotBlank()) {
                                "Project: ${firebaseSetupStatus.projectId} · Memory stays local"
                            } else {
                                "No raw Gemini key in APK · Memory stays local"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .testTag("settings_use_firebase_gemini_button")
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !usingFirebaseNative) { onUseFirebaseGemini() },
                            shape = RoundedCornerShape(999.dp),
                            color = if (usingFirebaseNative) {
                                colors.onlineGreen.copy(alpha = 0.2f)
                            } else {
                                colors.accentPink
                            },
                            border = if (usingFirebaseNative) {
                                BorderStroke(1.dp, colors.onlineGreen)
                            } else {
                                null
                            }
                        ) {
                            Text(
                                text = if (usingFirebaseNative) "Active" else "Use Firebase",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (usingFirebaseNative) colors.onlineGreen else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 8. API Keys (60 encrypted universal slots + Auto-rotation + JSON import)
            SettingsSectionTitle("API Keys · ${KeyImportParser.MAX_SLOTS} Encrypted Universal Slots")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = colors.accentPink)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${apiKeySlots.size} / ${KeyImportParser.MAX_SLOTS} universal key slots filled",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Supports Chat, Voice TTS, Image, Video & GIF providers · Android Keystore encrypted · Never pushed to GitHub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        IconButton(onClick = onResetKeyLimits) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset daily limits", tint = colors.accentPurple)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AmeliaGradientButton(
                            text = "Add a key",
                            icon = Icons.Filled.Add,
                            onClick = {
                                editingSlot = null
                                showAddKeyDialog = true
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_add_key_button"
                        )
                        OutlinedButton(
                            onClick = onImportJsonFile,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("settings_import_json_button"),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(1.2.dp, colors.accentPink)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import JSON", color = colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showPasteJsonDialog = true }) {
                            Text("Paste JSON / format", color = colors.accentPurple)
                        }
                        TextButton(onClick = { showAllSlotsDialog = true }) {
                            Text("View all ${KeyImportParser.MAX_SLOTS} slots", color = colors.accentPink)
                        }
                    }

                    if (apiKeySlots.isNotEmpty()) {
                        HorizontalDivider(color = colors.cardBorder)
                        apiKeySlots.take(6).forEach { slot ->
                            KeySlotRow(
                                slot = slot,
                                today = today,
                                onEdit = {
                                    editingSlot = slot
                                    showAddKeyDialog = true
                                },
                                onDelete = { onDeleteApiKeySlot(slot.slotIndex) }
                            )
                        }
                        if (apiKeySlots.size > 6) {
                            Text(
                                text = "+ ${apiKeySlots.size - 6} more encrypted key slots (tap \"View all ${KeyImportParser.MAX_SLOTS} slots\")",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // 9. Code Viewer & HTML Projects
            SettingsSectionTitle("Coding & HTML Projects")
            AmeliaGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_code_viewer"),
                onClick = onOpenCodeViewer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.primaryGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = "Code Viewer", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Code Viewer & HTML Preview", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            text = "$savedSnippetsCount saved project${if (savedSnippetsCount == 1) "" else "s"} · Live preview & HTML export",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Text("Open", color = colors.accentPink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }

            // 10. Memory (up to 300 MB local)
            SettingsSectionTitle("Memory")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = colors.accentPink)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Shared long-term memory", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("All chat models share private on-device memory (up to 300 MB)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.longTermMemoryEnabled,
                            onCheckedChange = onToggleLongTermMemory,
                            modifier = Modifier.testTag("settings_memory_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentPink
                            )
                        )
                    }
                    TextButton(onClick = onClearAllMemory) {
                        Text("Clear saved long-term memories", color = colors.textSecondary)
                    }
                }
            }

            // 11. About
            SettingsSectionTitle("About")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "About Amelia… Made for Rio",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Version 5.0 · Universal AI Router · ${KeyImportParser.MAX_SLOTS} encrypted slots · Local 300 MB memory",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAddKeyDialog) {
        val nextFreeSlot = remember(apiKeySlots) {
            val used = apiKeySlots.map { it.slotIndex }.toSet()
            (1..KeyImportParser.MAX_SLOTS).firstOrNull { it !in used } ?: 1
        }
        AddOrEditKeySlotDialog(
            initialSlot = editingSlot,
            defaultSlotIndex = nextFreeSlot,
            onDismiss = { showAddKeyDialog = false },
            onSave = { slotIdx, label, provider, key, url, model ->
                onSaveApiKeySlot(slotIdx, label, provider, key, url, model)
                showAddKeyDialog = false
            }
        )
    }

    if (showVoicePickerDialog) {
        AlertDialog(
            onDismissRequest = { showVoicePickerDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("Choose Amelia's API Voice", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModelCatalog.apiVoices.forEach { voice ->
                        val active = voice.voiceId.equals(settings.selectedVoiceName, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectVoice(voice.voiceId)
                                    showVoicePickerDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.accentPink.copy(alpha = 0.2f) else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) colors.accentPink else colors.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(voice.displayName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(voice.style, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoicePickerDialog = false }) {
                    Text("Done", color = colors.accentPink)
                }
            }
        )
    }

    if (showPasteJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteJsonDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("Import API Keys JSON", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Paste your JSON or use \"Import JSON\" to load a .json file. Keys are encrypted locally with Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        placeholder = { Text(KeyImportParser.sampleJsonGuide, fontFamily = JetBrainsMonoFont, style = MaterialTheme.typography.bodySmall) },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (jsonInput.isNotBlank()) {
                            onImportJsonText(jsonInput)
                            showPasteJsonDialog = false
                        }
                    }
                ) {
                    Text("Import", color = colors.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteJsonDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showAllSlotsDialog) {
        val slotsMap = remember(apiKeySlots) { apiKeySlots.associateBy { it.slotIndex } }
        AlertDialog(
            onDismissRequest = { showAllSlotsDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("All ${KeyImportParser.MAX_SLOTS} Encrypted API Key Slots", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..KeyImportParser.MAX_SLOTS).forEach { idx ->
                        val slot = slotsMap[idx]
                        if (slot != null) {
                            KeySlotRow(
                                slot = slot,
                                today = today,
                                onEdit = {
                                    showAllSlotsDialog = false
                                    editingSlot = slot
                                    showAddKeyDialog = true
                                },
                                onDelete = { onDeleteApiKeySlot(slot.slotIndex) }
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceElevated)
                                    .clickable {
                                        showAllSlotsDialog = false
                                        editingSlot = ApiKeySlotEntity(
                                            slotIndex = idx,
                                            label = "Key #$idx",
                                            provider = AiProvider.GEMINI.id,
                                            apiKey = "",
                                            baseUrl = AiProvider.GEMINI.defaultBaseUrl,
                                            modelName = "gemini-2.5-flash"
                                        )
                                        showAddKeyDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Slot #$idx · Empty", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                Text("+ Add", style = MaterialTheme.typography.labelMedium, color = colors.accentPink)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllSlotsDialog = false }) {
                    Text("Close", color = colors.accentPink)
                }
            }
        )
    }

    if (showEditNameDialog) {
        var newName by remember { mutableStateOf(settings.userName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("What should Amelia call you?", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateUserName(newName)
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = colors.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChoicePill(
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
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else colors.textPrimary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    val colors = LocalAmeliaColors.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = colors.accentPink,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun KeySlotRow(
    slot: ApiKeySlotEntity,
    today: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    val exhausted = slot.dailyExhaustedDate == today
    val maskedKey = remember(slot.apiKey) {
        ApiKeyCrypto.maskForDisplay(slot.apiKey).ifBlank { "••••••••" }
    }
    val providerObj = remember(slot.provider) { AiProvider.fromId(slot.provider) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .clickable(onClick = onEdit)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .then(
                    if (exhausted) Modifier.background(AmeliaWarningAmber.copy(alpha = 0.25f))
                    else Modifier.background(colors.primaryGradient)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${slot.slotIndex}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (exhausted) AmeliaWarningAmber else Color.White
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${slot.label} · ${providerObj.displayName}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$maskedKey · ${providerObj.category.label} · ${slot.modelName}",
                style = MaterialTheme.typography.labelSmall,
                color = if (exhausted) AmeliaWarningAmber else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete key slot", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AddOrEditKeySlotDialog(
    initialSlot: ApiKeySlotEntity?,
    defaultSlotIndex: Int,
    onDismiss: () -> Unit,
    onSave: (Int, String, AiProvider, String, String, String) -> Unit
) {
    val colors = LocalAmeliaColors.current
    var slotIndex by remember { mutableIntStateOf(initialSlot?.slotIndex ?: defaultSlotIndex) }
    var selectedProvider by remember {
        val initial = initialSlot?.let { AiProvider.fromId(it.provider) } ?: AiProvider.GEMINI
        mutableStateOf(
            if (initial == AiProvider.FIREBASE_GEMINI || initial == AiProvider.POLLINATIONS) AiProvider.GEMINI else initial
        )
    }
    var label by remember { mutableStateOf(initialSlot?.label ?: "") }
    var apiKey by remember {
        mutableStateOf(initialSlot?.let { ApiKeyCrypto.decrypt(it.apiKey) } ?: "")
    }
    var baseUrl by remember { mutableStateOf(initialSlot?.baseUrl ?: selectedProvider.defaultBaseUrl) }
    var modelName by remember { mutableStateOf(initialSlot?.modelName ?: ModelCatalog.defaultModelFor(selectedProvider)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        title = {
            Text(
                text = "Universal Key Slot #$slotIndex (1–${KeyImportParser.MAX_SLOTS})",
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${selectedProvider.displayName} · ${selectedProvider.category.label} (${selectedProvider.pricingTier.badgeText})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accentPink
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiProvider.keySlotProviders.forEach { provider ->
                        val active = selectedProvider == provider
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedProvider = provider
                                    baseUrl = provider.defaultBaseUrl
                                    modelName = ModelCatalog.defaultModelFor(provider)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) colors.accentPink else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) colors.accentPink else colors.cardBorder)
                        ) {
                            Text(
                                text = provider.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (active) Color.White else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Slot label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key (stored encrypted)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model / Voice ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (apiKey.isNotBlank()) {
                        onSave(slotIndex, label, selectedProvider, apiKey, baseUrl, modelName)
                    }
                }
            ) {
                Text("Save Slot", color = colors.accentPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}
