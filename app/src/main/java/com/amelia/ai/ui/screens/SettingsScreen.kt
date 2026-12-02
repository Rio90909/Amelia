package com.amelia.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.local.ApiKeySlotEntity
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.AmeliaAccentTheme
import com.amelia.ai.ui.theme.AmeliaWarningAmber
import com.amelia.ai.ui.theme.JetBrainsMonoFont
import com.amelia.ai.ui.theme.LocalAmeliaColors
import com.amelia.ai.voice.DeviceVoiceOption
import java.time.LocalDate

@Composable
fun SettingsScreen(
    settings: AmeliaUserSettings,
    apiKeySlots: List<ApiKeySlotEntity>,
    availableVoices: List<DeviceVoiceOption>,
    savedSnippetsCount: Int,
    isAccessibilityEnabled: Boolean,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    onUpdateUserName: (String) -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onSelectAccentTheme: (String) -> Unit,
    onSelectVoice: (String) -> Unit,
    onTestVoice: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleAlwaysListening: (Boolean) -> Unit,
    onToggleLongTermMemory: (Boolean) -> Unit,
    onSaveApiKeySlot: (Int, String, AiProvider, String, String, String) -> Unit,
    onDeleteApiKeySlot: (Int) -> Unit,
    onResetKeyLimits: () -> Unit,
    onImportJsonFile: () -> Unit,
    onImportJsonText: (String) -> Unit,
    onOpenCodeViewer: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit,
    onClearAllMemory: () -> Unit,
    onRegisterScreenItems: (List<String>) -> Unit
) {
    val colors = LocalAmeliaColors.current
    var showAddKeyDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<ApiKeySlotEntity?>(null) }
    var showVoicePickerDialog by remember { mutableStateOf(false) }
    var showPasteJsonDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showAllSlotsDialog by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now().toString() }

    LaunchedEffect(Unit) {
        onRegisterScreenItems(listOf("Dark mode", "Test voice", "Screen Control", "Add a key", "Import JSON", "Code Viewer"))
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
                .widthIn(max = 580.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            // 1. Profile card (Amelia, Version 1.0)
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmeliaGlowingOrb(size = 64.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Amelia",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Version 1.0 · Friend to ${settings.userName}",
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

            // 2. Appearance (Dark mode switch, Theme colour)
            SettingsSectionTitle("Appearance")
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
                                text = if (settings.isDarkMode) "Deep purple-black night theme" else "Clean white & light grey day theme",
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

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.accentPurple, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Theme colour", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AmeliaAccentTheme.entries.forEach { preset ->
                                val selected = settings.accentThemeId == preset.id
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(preset.primaryPink, preset.secondaryPurple)))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) colors.textPrimary else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectAccentTheme(preset.id) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Screen Control (AccessibilityService Setup)
            SettingsSectionTitle("Screen Control (Accessibility)")
            AmeliaGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_accessibility_setup"),
                onClick = onOpenAccessibilitySetup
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
                                if (isAccessibilityEnabled) colors.onlineGreen.copy(alpha = 0.2f)
                                else AmeliaWarningAmber.copy(alpha = 0.2f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccessibilityNew,
                            contentDescription = "Screen Control",
                            tint = if (isAccessibilityEnabled) colors.onlineGreen else AmeliaWarningAmber
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "See Screen & Tap by Voice",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isAccessibilityEnabled) "Active across all apps" else "Off — tap to open Accessibility setup",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAccessibilityEnabled) colors.onlineGreen else colors.textSecondary
                        )
                    }
                    Text(
                        text = if (isAccessibilityEnabled) "ON" else "Setup",
                        color = if (isAccessibilityEnabled) colors.onlineGreen else colors.accentPink,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // 4. Voice (voice picker, Test voice, wake word "Hey Amelia" switch)
            SettingsSectionTitle("Voice")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            Text("Voice picker", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(
                                text = availableVoices.firstOrNull { it.name == settings.selectedVoiceName }?.label
                                    ?: "Auto (Natural English & Hindi)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        TextButton(
                            onClick = onTestVoice,
                            modifier = Modifier.testTag("settings_test_voice_button")
                        ) {
                            Text("Test voice", color = colors.accentPink, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = colors.accentPurple)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wake word \"Hey Amelia\"", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Hands-free voice wake activation", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = onToggleWakeWord,
                            modifier = Modifier.testTag("settings_wake_word_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentPink
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.width(36.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Always listening (optional)", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Continuous mic loop while Amelia is open", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.alwaysListening,
                            onCheckedChange = onToggleAlwaysListening,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentPink
                            )
                        )
                    }
                }
            }

            // 5. API Keys (50 slots + Auto-rotation + JSON import + Add a key)
            SettingsSectionTitle("API Keys · 50 Free Slots & Auto-Rotation")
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
                                text = "${apiKeySlots.size} / 50 key slots filled",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Auto-rotates to the next free key when one hits its daily limit.",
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
                                .height(54.dp)
                                .testTag("settings_import_json_button"),
                            shape = RoundedCornerShape(28.dp),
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
                            Text("Paste JSON / View format", color = colors.accentPurple)
                        }
                        TextButton(onClick = { showAllSlotsDialog = true }) {
                            Text("View all 50 slots", color = colors.accentPink)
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
                                text = "+ ${apiKeySlots.size - 6} more key slots configured (tap \"View all 50 slots\")",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // 6. Code Viewer (separate option in Settings)
            SettingsSectionTitle("Coding & HTML Preview")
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
                            text = "$savedSnippetsCount saved snippet${if (savedSnippetsCount == 1) "" else "s"} · Live HTML preview inside Amelia",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Text("Open", color = colors.accentPink, style = MaterialTheme.typography.labelLarge)
                }
            }

            // 7. Memory (long-term memory switch)
            SettingsSectionTitle("Memory")
            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = colors.accentPink)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Long-term memory", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Saved privately on your phone (up to 30 MB)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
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

            // 8. About ("About Amelia… Made for Rio")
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
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Version 1.0 · 100% Free · Local memory · No subscriptions",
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
            (1..50).firstOrNull { it !in used } ?: 1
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
            title = { Text("Choose Amelia's Voice", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectVoice("")
                                showVoicePickerDialog = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (settings.selectedVoiceName.isBlank()) colors.accentPink.copy(alpha = 0.2f) else colors.surfaceElevated
                    ) {
                        Text(
                            text = "Auto (Switches English & Hindi naturally)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    availableVoices.forEach { voice ->
                        val active = voice.name == settings.selectedVoiceName
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectVoice(voice.name)
                                    showVoicePickerDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.accentPink.copy(alpha = 0.2f) else colors.surfaceElevated
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(voice.label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text(voice.name, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        text = "Paste your JSON or use \"Import JSON\" to load a .json file from your phone. Supports Gemini, OpenRouter, Groq, Hugging Face & custom OpenAI-compatible endpoints.",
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
            title = { Text("All 50 API Key Slots", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..50).forEach { idx ->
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
    val maskedKey = if (slot.apiKey.length > 10) {
        "${slot.apiKey.take(5)}••••${slot.apiKey.takeLast(4)}"
    } else {
        "••••••••"
    }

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
                text = "${slot.label} · ${slot.provider}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$maskedKey · ${slot.modelName}",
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
        mutableStateOf(
            initialSlot?.let { AiProvider.fromId(it.provider) } ?: AiProvider.GEMINI
        )
    }
    var label by remember { mutableStateOf(initialSlot?.label ?: "") }
    var apiKey by remember { mutableStateOf(initialSlot?.apiKey ?: "") }
    var baseUrl by remember { mutableStateOf(initialSlot?.baseUrl ?: selectedProvider.defaultBaseUrl) }
    var modelName by remember { mutableStateOf(initialSlot?.modelName ?: ModelCatalog.defaultModelFor(selectedProvider)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        title = {
            Text(
                text = "API Key Slot #$slotIndex (1–50)",
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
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
                            color = if (active) colors.accentPink else colors.surfaceElevated
                        ) {
                            Text(
                                text = provider.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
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
                    label = { Text("API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedProvider.isOpenAiCompatible) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Endpoint URL (saved once)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model name") },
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
