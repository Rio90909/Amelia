package com.amelia.ai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaModelPickerSheet
import com.amelia.ai.ui.theme.AmeliaCallRed
import com.amelia.ai.ui.theme.LocalAmeliaColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    userName: String,
    messages: List<ChatMessageEntity>,
    draftText: String,
    onDraftChange: (String) -> Unit,
    isSending: Boolean,
    streamingReplyText: String = "",
    isGeneratingImage: Boolean,
    isListening: Boolean,
    hasAnyApiKey: Boolean,
    selectedModelId: String,
    selectedModelLabel: String,
    availableModels: List<AiModelOption>,
    translateMode: Boolean,
    onBack: () -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onOpenVideoCall: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onToggleTranslate: () -> Unit,
    onClearChat: () -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onOpenCodeViewer: (String, String) -> Unit,
    onSendMessage: (String, Uri?) -> Unit,
    onGenerateImage: (String) -> Unit,
    onTapMic: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showMakePictureDialog by remember { mutableStateOf(false) }
    var picturePrompt by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingImageUri = uri
    }

    LaunchedEffect(messages.size, streamingReplyText.isNotEmpty()) {
        val total = messages.size + if (streamingReplyText.isNotBlank()) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Clean Top Bar: Back, avatar, Amelia + Online, ONLY Model Selector + Video Call icon beside it
        Surface(
            color = colors.surfaceCard.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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

                AmeliaGlowingOrb(size = 36.dp, animate = false)

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Amelia",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
                            text = if (translateMode) "Online · Translate" else "Online",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onlineGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Real model selector pill
                Surface(
                    modifier = Modifier
                        .testTag("chat_model_picker")
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showModelPicker = true },
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.accentPurple.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✦ $selectedModelLabel",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accentPink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Pick model",
                            tint = colors.accentPink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Video call icon right beside model selector
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("chat_video_button")
                        .clip(CircleShape)
                        .background(colors.primaryGradient)
                        .clickable(onClick = onOpenVideoCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = "Video call with Amelia",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Single concise No-Key notice banner (never repeats long messages in chat)
        if (!hasAnyApiKey) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = colors.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Connect Firebase Gemini or add a free API key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        modifier = Modifier
                            .testTag("chat_add_key_button")
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenApiKeys),
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentPink
                    ) {
                        Text(
                            text = "Setup",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Messages area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AmeliaGlowingOrb(size = 76.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Hello, $userName — how are you?",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Talk to me in Hindi or English, tap + for pictures, translate, memory, or tasks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            val tryChips = listOf(
                                "Hey Amelia, how are you?",
                                "नमस्ते अमेलिया, क्या हाल है?",
                                "Build a neon HTML card",
                                "Help me plan today"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                tryChips.forEach { prompt ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onSendMessage(prompt, null) },
                                        shape = RoundedCornerShape(999.dp),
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
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubbleItem(
                    message = msg,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onDeleteMessage = { onDeleteMessage(msg.id) }
                )
            }

            if (streamingReplyText.isNotBlank()) {
                item(key = "streaming_reply_bubble") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                                .background(colors.surfaceCard)
                                .border(
                                    1.dp,
                                    colors.accentPink.copy(alpha = 0.5f),
                                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = streamingReplyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            } else if (isSending || isGeneratingImage) {
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = colors.accentPink,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isGeneratingImage) "Amelia is creating your picture…" else "Amelia is typing…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Pending photo preview chip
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
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, colors.accentPink, RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Photo ready to send",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { pendingImageUri = null }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove photo",
                        tint = colors.textSecondary
                    )
                }
            }
        }

        // Clean Input Row sitting flush above keyboard (zero blank gap!)
        Surface(
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.8f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // + button opens Muse-style tools menu
                IconButton(
                    onClick = { showPlusMenu = true },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("chat_plus_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "More chat options",
                        tint = colors.accentPink
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Clean text box with single-line "Message Amelia..." placeholder
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = "Message Amelia...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input"),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentPink),
                        maxLines = 4
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onTapMic,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Voice input",
                        tint = if (isListening) AmeliaCallRed else colors.accentPurple
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                val canSend = (draftText.isNotBlank() || pendingImageUri != null) && !isSending && !isGeneratingImage
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("chat_send_button")
                        .clip(CircleShape)
                        .background(
                            if (canSend) colors.primaryGradient
                            else androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(colors.cardBorder, colors.cardBorder)
                            )
                        )
                        .clickable(enabled = canSend) {
                            val textToSend = draftText.trim()
                            val img = pendingImageUri
                            onDraftChange("")
                            pendingImageUri = null
                            onSendMessage(textToSend.ifBlank { "What do you see in this photo?" }, img)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    // Model Picker Bottom Sheet
    if (showModelPicker) {
        AmeliaModelPickerSheet(
            models = availableModels,
            selectedModelId = selectedModelId,
            onSelectModel = onSelectModel,
            onDismiss = { showModelPicker = false }
        )
    }

    // Muse-style + Menu Bottom Sheet
    if (showPlusMenu) {
        ModalBottomSheet(
            onDismissRequest = { showPlusMenu = false },
            containerColor = colors.surfaceCard,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Chat Tools",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))

                PlusMenuRow(
                    icon = Icons.Filled.Image,
                    title = "Send a picture",
                    subtitle = "Pick a photo for Amelia to see",
                    onClick = {
                        showPlusMenu = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.Brush,
                    title = "Make a picture",
                    subtitle = "Generate an AI picture inside Amelia",
                    onClick = {
                        showPlusMenu = false
                        picturePrompt = ""
                        showMakePictureDialog = true
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.Translate,
                    title = if (translateMode) "Translator (ON)" else "Translator",
                    subtitle = "Smooth Hindi ↔ English translation in chat",
                    highlight = translateMode,
                    onClick = {
                        showPlusMenu = false
                        onToggleTranslate()
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.Psychology,
                    title = "Memory",
                    subtitle = "View or edit what Amelia remembers",
                    onClick = {
                        showPlusMenu = false
                        onOpenMemory()
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.Checklist,
                    title = "Tasks",
                    subtitle = "Plan your day or make a checklist with Amelia",
                    onClick = {
                        showPlusMenu = false
                        onSendMessage("Help me organize my tasks for today.", null)
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Clear chat",
                    subtitle = "Delete all messages in this chat",
                    onClick = {
                        showPlusMenu = false
                        onClearChat()
                    }
                )
            }
        }
    }

    // Make a Picture Prompt Dialog
    if (showMakePictureDialog) {
        AlertDialog(
            onDismissRequest = { showMakePictureDialog = false },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = colors.accentPink
                )
            },
            title = { Text("Make a picture") },
            text = {
                Column {
                    Text(
                        text = "Describe the image you want Amelia to create (uses Firebase Gemini or your Gemini key slot).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = picturePrompt,
                        onValueChange = { picturePrompt = it },
                        placeholder = { Text("A cozy neon Tokyo street at night") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val p = picturePrompt.trim()
                        if (p.isNotBlank()) {
                            showMakePictureDialog = false
                            onGenerateImage(p)
                        }
                    }
                ) {
                    Text("Create", color = colors.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMakePictureDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlusMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlight) colors.accentPink.copy(alpha = 0.14f) else colors.surfaceElevated)
            .border(
                width = 1.dp,
                color = if (highlight) colors.accentPink else colors.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (highlight) colors.primaryGradient else androidx.compose.ui.graphics.Brush.linearGradient(listOf(colors.surfaceCard, colors.surfaceCard))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) Color.White else colors.accentPink,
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
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageEntity,
    onOpenCodeViewer: (String, String) -> Unit,
    onDeleteMessage: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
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
                                    1.dp,
                                    colors.cardBorder,
                                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
                                )
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    if (!message.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(message.imageUri),
                            contentDescription = "Chat image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) Color.White else colors.textPrimary
                    )

                    if (!message.codeContent.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onOpenCodeViewer(
                                        message.codeLanguage ?: "html",
                                        message.codeContent
                                    )
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.accentPurple.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = "Open Code Viewer",
                                    tint = colors.accentPink,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Preview ${(message.codeLanguage ?: "HTML").uppercase()} in Code Viewer",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accentPink
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser && !message.modelUsed.isNullOrBlank()) {
                    Text(
                        text = "✦ ${message.modelUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(onClick = onDeleteMessage)
                )
            }
        }
    }
}
