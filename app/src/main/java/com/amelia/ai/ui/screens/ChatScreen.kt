package com.amelia.ai.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.data.prefs.AmeliaUserSettings
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaModelPickerSheet
import com.amelia.ai.ui.theme.LocalAmeliaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    settings: AmeliaUserSettings,
    messages: List<ChatMessageEntity>,
    availableModels: List<AiModelOption>,
    isThinking: Boolean,
    isListening: Boolean,
    pendingImageUri: Uri?,
    listState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onToggleLive: () -> Unit,
    onClearChat: () -> Unit,
    onOpenMemory: () -> Unit,
    onToggleTranslate: () -> Unit,
    onOpenVideoCall: () -> Unit,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onSendMessage: (String) -> Unit,
    onMicClick: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onViewCode: (title: String, language: String, code: String) -> Unit,
    onRegisterScreenItems: (List<String>) -> Unit
) {
    val colors = LocalAmeliaColors.current
    var inputText by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }
    var showTasksDialog by remember { mutableStateOf(false) }

    val tryItChips = listOf(
        "Hey Amelia, kaise ho?",
        "Build a glowing HTML music player",
        "Play trending songs on YouTube",
        "Remember my favorite color is purple"
    )

    LaunchedEffect(Unit) {
        onRegisterScreenItems(listOf("Live", "Clear", "Memory", "Translate", "Tasks", "Video Call"))
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("chat_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }

            AmeliaGlowingOrb(size = 40.dp, isSpeaking = isThinking)

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Amelia",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.onlineGreen)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isThinking) "Typing…" else "Online",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onlineGreen
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .testTag("chat_model_picker")
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showModelPicker = true },
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.accentPurple.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "✦ ${settings.selectedModelLabel} ▾",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accentPink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatToolPill(
                label = "Live",
                icon = Icons.Filled.GraphicEq,
                isActive = settings.liveVoiceReplyInChat,
                onClick = onToggleLive,
                testTag = "chat_tool_live"
            )
            ChatToolPill(
                label = "Clear",
                icon = Icons.Filled.DeleteSweep,
                isActive = false,
                onClick = onClearChat,
                testTag = "chat_tool_clear"
            )
            ChatToolPill(
                label = "Memory",
                icon = Icons.Filled.Psychology,
                isActive = settings.longTermMemoryEnabled,
                onClick = onOpenMemory,
                testTag = "chat_tool_memory"
            )
            ChatToolPill(
                label = "Translate",
                icon = Icons.Filled.Translate,
                isActive = settings.translateModeEnabled,
                onClick = onToggleTranslate,
                testTag = "chat_tool_translate"
            )
            ChatToolPill(
                label = "Tasks",
                icon = Icons.Filled.TaskAlt,
                isActive = false,
                onClick = { showTasksDialog = true },
                testTag = "chat_tool_tasks"
            )
            Row(
                modifier = Modifier
                    .testTag("chat_tool_video")
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.primaryGradient)
                    .clickable(onClick = onOpenVideoCall)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = "Start Video Call",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Video",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    AmeliaGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        cornerRadius = 24.dp,
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AmeliaGlowingOrb(size = 86.dp)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Hello, ${settings.userName} — how are you?",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Speak or type in Hindi or English, share a photo with +, or try one of these:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                tryItChips.forEach { prompt ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onSendMessage(prompt) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = colors.surfaceElevated,
                                        border = BorderStroke(1.dp, colors.cardBorder)
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onSpeak = { onSpeakMessage(msg.content) },
                        onViewCode = { lang, code ->
                            onViewCode("Amelia ${lang.uppercase()} Code", lang, code)
                        }
                    )
                }
            }

            if (isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        AmeliaGlowingOrb(size = 26.dp, isSpeaking = true)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Amelia is thinking…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accentPink
                        )
                    }
                }
            }
        }

        if (pendingImageUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = pendingImageUri,
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, colors.accentPink, RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Photo attached for Amelia Vision",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClearPhoto) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = colors.textSecondary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                IconButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("chat_attach_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Attach photo or screenshot",
                        tint = colors.accentPink
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (settings.translateModeEnabled) "Type to chat or translate…" else "Message Amelia…",
                        color = colors.textSecondary
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceCard,
                    unfocusedContainerColor = colors.surfaceCard,
                    focusedBorderColor = colors.accentPink,
                    unfocusedBorderColor = colors.cardBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = colors.accentPink
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )

            Surface(
                shape = CircleShape,
                color = if (isListening) colors.accentPink else colors.surfaceCard,
                border = BorderStroke(1.dp, if (isListening) colors.accentPink else colors.cardBorder)
            ) {
                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Stop voice input" else "Voice input",
                        tint = if (isListening) Color.White else colors.accentPink
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
                    .clip(CircleShape)
                    .background(colors.primaryGradient)
                    .clickable {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotBlank() || pendingImageUri != null) {
                            onSendMessage(trimmed)
                            inputText = ""
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showModelPicker) {
        AmeliaModelPickerSheet(
            models = availableModels,
            selectedModelId = settings.selectedModel,
            onSelectModel = onSelectModel,
            onDismiss = { showModelPicker = false }
        )
    }

    if (showTasksDialog) {
        AlertDialog(
            onDismissRequest = { showTasksDialog = false },
            containerColor = colors.surfaceCard,
            title = {
                Text("Quick Tasks & Commands", color = colors.textPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val quickTasks = listOf(
                        "Show numbers on screen" to "Show numbers",
                        "Show grid on screen" to "Show grid",
                        "Open YouTube & play trending songs" to "Play trending songs on YouTube",
                        "Play music" to "Play music",
                        "What's on my screen?" to "What's on my screen?",
                        "Open phone dialer" to "Call",
                        "Write an interactive HTML clock" to "Write a glowing neon HTML digital clock I can preview"
                    )
                    quickTasks.forEach { (label, cmd) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showTasksDialog = false
                                    onSendMessage(cmd)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTasksDialog = false }) {
                    Text("Close", color = colors.accentPink)
                }
            }
        )
    }
}

@Composable
private fun ChatToolPill(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalAmeliaColors.current
    Surface(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) colors.accentPurple.copy(alpha = 0.22f) else colors.surfaceCard,
        border = BorderStroke(1.dp, if (isActive) colors.accentPink else colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) colors.accentPink else colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) colors.textPrimary else colors.textSecondary
            )
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onViewCode: (language: String, code: String) -> Unit
) {
    val colors = LocalAmeliaColors.current
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            AmeliaGlowingOrb(size = 30.dp)
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .clip(
                        RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (isUser) 20.dp else 6.dp,
                            bottomEnd = if (isUser) 6.dp else 20.dp
                        )
                    )
                    .then(
                        if (isUser) {
                            Modifier.background(colors.primaryGradient)
                        } else {
                            Modifier
                                .background(colors.surfaceCard)
                                .border(
                                    width = 1.dp,
                                    color = colors.cardBorder,
                                    shape = RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 20.dp,
                                        bottomStart = 6.dp,
                                        bottomEnd = 20.dp
                                    )
                                )
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Column {
                    if (!message.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(message.imageUri),
                            contentDescription = "Attached image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) Color.White else colors.textPrimary
                    )

                    if (!isUser) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!message.codeContent.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .testTag("chat_view_code_button")
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.primaryGradient)
                                        .clickable {
                                            onViewCode(
                                                message.codeLanguage ?: "html",
                                                message.codeContent
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = "View code",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "View code",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onSpeak),
                                shape = CircleShape,
                                color = colors.surfaceElevated
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Read aloud",
                                    tint = colors.accentPink,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
