package com.amelia.ai.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.LockOpen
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.amelia.ai.data.ai.AiModelOption
import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaGifItem
import com.amelia.ai.data.local.ChatMessageEntity
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaModelPickerSheet
import com.amelia.ai.ui.theme.AmeliaCallRed
import com.amelia.ai.ui.theme.AmeliaWarningAmber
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
    isGeneratingVideo: Boolean = false,
    isListening: Boolean,
    hasAnyApiKey: Boolean,
    selectedModelId: String,
    selectedModelLabel: String,
    availableModels: List<AiModelOption>,
    configuredProviders: Set<AiProvider> = emptySet(),
    activeTtsProvider: String = "auto",
    activeImageProvider: String = "auto",
    activeVideoProvider: String = "auto",
    translateMode: Boolean,
    privateMemoryEnabled: Boolean = false,
    gifResults: List<AmeliaGifItem> = emptyList(),
    isSearchingGifs: Boolean = false,
    onBack: () -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onOpenVoiceCall: () -> Unit = {},
    onOpenVideoCall: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onToggleTranslate: () -> Unit,
    onTogglePrivateMemory: () -> Unit = {},
    onClearChat: () -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onOpenCodeViewer: (String, String) -> Unit,
    onSendMessage: (String, Uri?) -> Unit,
    onGenerateImage: (String) -> Unit,
    onGenerateVideo: (String) -> Unit = {},
    onSearchGifs: (String) -> Unit = {},
    onSendGif: (AmeliaGifItem) -> Unit = {},
    onSpeakMessage: (String) -> Unit = {},
    onTapMic: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    val context = LocalContext.current
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showMakePictureDialog by remember { mutableStateOf(false) }
    var showMakeVideoDialog by remember { mutableStateOf(false) }
    var showGifSheet by remember { mutableStateOf(false) }
    var picturePrompt by remember { mutableStateOf("") }
    var videoPrompt by remember { mutableStateOf("") }
    var gifQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Dedicated Coil ImageLoader with animated GIF support (API 28+ ImageDecoder, API 26-27 GifDecoder)
    val gifImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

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
        // v5 Top Bar: ONLY Call options (Voice Call + Video Call) + Private Memory toggle. NO model selector here!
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
                                .background(if (privateMemoryEnabled) AmeliaWarningAmber else colors.onlineGreen)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        val subtitle = when {
                            privateMemoryEnabled && translateMode -> "Private · Translate"
                            privateMemoryEnabled -> "Private chat · Not saved"
                            translateMode -> "Online · Translate"
                            else -> "Online · Shared memory"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (privateMemoryEnabled) AmeliaWarningAmber else colors.onlineGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Private memory quick toggle
                IconButton(
                    onClick = onTogglePrivateMemory,
                    modifier = Modifier.testTag("chat_private_memory_toggle")
                ) {
                    Icon(
                        imageVector = if (privateMemoryEnabled) Icons.Filled.Lock else Icons.Outlined.LockOpen,
                        contentDescription = if (privateMemoryEnabled) "Private memory ON" else "Shared memory ON",
                        tint = if (privateMemoryEnabled) AmeliaWarningAmber else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Voice Call button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("chat_voice_call_button")
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .clickable(onClick = onOpenVoiceCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Voice call with Amelia",
                        tint = colors.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Video Call button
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

        // Private Memory indicator banner
        if (privateMemoryEnabled) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clickable(onClick = onTogglePrivateMemory),
                shape = RoundedCornerShape(12.dp),
                color = AmeliaWarningAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmeliaWarningAmber.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = AmeliaWarningAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Private Memory ON · Nothing in this chat is saved to main memory",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                }
            }
        }

        // Single concise No-Key notice banner
        if (!hasAnyApiKey) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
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
                        text = "Connect Firebase Gemini or add any API key (free Pollinations images already ready).",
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
                            AmeliaGlowingOrb(size = 72.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Hello, $userName — how are you?",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Switch models anytime beside + below. All chat models share the same main memory unless Private Memory is ON.",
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
                    imageLoader = gifImageLoader,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onSpeakMessage = { onSpeakMessage(msg.content) },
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
            } else if (isSending || isGeneratingImage || isGeneratingVideo) {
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
                        val statusLabel = when {
                            isGeneratingVideo -> "Amelia is submitting your AI video…"
                            isGeneratingImage -> "Amelia is creating your picture…"
                            else -> "Amelia is typing…"
                        }
                        Text(
                            text = statusLabel,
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
                    imageLoader = gifImageLoader,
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

        // v5 Bottom Input Bar: + button, Model Selector button right beside +, single-line input, Mic, Send (zero keyboard gap)
        Surface(
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.8f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // + button opens tools menu
                IconButton(
                    onClick = { showPlusMenu = true },
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("chat_plus_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "More chat options",
                        tint = colors.accentPink
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                // Model Selector button right beside + at the bottom
                Surface(
                    modifier = Modifier
                        .testTag("chat_model_picker")
                        .widthIn(max = 112.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showModelPicker = true },
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.accentPurple.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✦ $selectedModelLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = colors.accentPink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Pick AI model",
                            tint = colors.accentPink,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Clean text box with single-line "Message Amelia..." placeholder
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onTapMic,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Voice input",
                        tint = if (isListening) AmeliaCallRed else colors.accentPurple
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                val canSend = (draftText.isNotBlank() || pendingImageUri != null) && !isSending && !isGeneratingImage && !isGeneratingVideo
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("chat_send_button")
                        .clip(CircleShape)
                        .background(
                            if (canSend) colors.primaryGradient
                            else Brush.linearGradient(listOf(colors.cardBorder, colors.cardBorder))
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
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }

    // Grouped Universal Model Picker Bottom Sheet
    if (showModelPicker) {
        AmeliaModelPickerSheet(
            models = availableModels,
            selectedModelId = selectedModelId,
            configuredProviders = configuredProviders,
            activeTtsProvider = activeTtsProvider,
            activeImageProvider = activeImageProvider,
            activeVideoProvider = activeVideoProvider,
            onSelectModel = onSelectModel,
            onDismiss = { showModelPicker = false }
        )
    }

    // + Tools Bottom Sheet
    if (showPlusMenu) {
        ModalBottomSheet(
            onDismissRequest = { showPlusMenu = false },
            containerColor = colors.surfaceCard,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Chat Tools & Media",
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
                    subtitle = "Free Pollinations (no key) · Firebase · Cloudflare · HF · fal · Stability",
                    onClick = {
                        showPlusMenu = false
                        picturePrompt = ""
                        showMakePictureDialog = true
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.MovieCreation,
                    title = "Generate a video",
                    subtitle = "Luma · Hailuo · fal.ai · Replicate · Kling (Free credits / Paid)",
                    onClick = {
                        showPlusMenu = false
                        videoPrompt = ""
                        showMakeVideoDialog = true
                    }
                )
                PlusMenuRow(
                    icon = Icons.Filled.GifBox,
                    title = "Send a GIF",
                    subtitle = "Search GIPHY / Tenor or free animated reactions",
                    onClick = {
                        showPlusMenu = false
                        showGifSheet = true
                        if (gifResults.isEmpty()) {
                            onSearchGifs("happy")
                        }
                    }
                )
                PlusMenuRow(
                    icon = if (privateMemoryEnabled) Icons.Filled.Lock else Icons.Outlined.LockOpen,
                    title = if (privateMemoryEnabled) "Private Memory (ON)" else "Private Memory (OFF)",
                    subtitle = if (privateMemoryEnabled) "Nothing here is saved to main memory" else "Turn ON for private chat with zero memory saving",
                    highlight = privateMemoryEnabled,
                    onClick = {
                        showPlusMenu = false
                        onTogglePrivateMemory()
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
                    subtitle = "View or edit shared main memory",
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

    // GIF Picker Bottom Sheet
    if (showGifSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGifSheet = false },
            containerColor = colors.surfaceCard,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Send an Animated GIF",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = gifQuery,
                        onValueChange = { gifQuery = it },
                        placeholder = { Text("Search happy, hug, hi, funny...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSearchGifs(gifQuery.ifBlank { "happy" }) },
                        shape = CircleShape,
                        color = colors.accentPink
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Search, contentDescription = "Search GIFs", tint = Color.White)
                        }
                    }
                }

                // Quick reaction chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("happy", "wave hi", "excited", "heart", "laughing", "coding").forEach { tag ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    gifQuery = tag
                                    onSearchGifs(tag)
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (isSearchingGifs) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accentPink)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(gifResults) { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(115.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceElevated)
                                    .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        showGifSheet = false
                                        onSendGif(item)
                                    }
                            ) {
                                AsyncImage(
                                    model = item.previewUrl,
                                    imageLoader = gifImageLoader,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.52f))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${item.title} · ${item.source}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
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
                        text = "Uses your active image provider or Pollinations (Free, no key needed).",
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

    // Make a Video Prompt Dialog (honest Free credits / Paid notice)
    if (showMakeVideoDialog) {
        AlertDialog(
            onDismissRequest = { showMakeVideoDialog = false },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Filled.MovieCreation,
                    contentDescription = null,
                    tint = colors.accentPurple
                )
            },
            title = { Text("Generate AI Video") },
            text = {
                Column {
                    Text(
                        text = "Uses Luma, Hailuo, fal.ai, Replicate, or Kling via your encrypted key slots. Video APIs use free credits or paid billing (not unlimited free).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = videoPrompt,
                        onValueChange = { videoPrompt = it },
                        placeholder = { Text("A glowing cherry blossom street in slow motion") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val p = videoPrompt.trim()
                        if (p.isNotBlank()) {
                            showMakeVideoDialog = false
                            onGenerateVideo(p)
                        }
                    }
                ) {
                    Text("Generate", color = colors.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMakeVideoDialog = false }) {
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
                .background(
                    if (highlight) colors.primaryGradient
                    else Brush.linearGradient(listOf(colors.surfaceCard, colors.surfaceCard))
                ),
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
    imageLoader: ImageLoader,
    onOpenCodeViewer: (String, String) -> Unit,
    onSpeakMessage: () -> Unit,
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
                            model = if (message.imageUri.startsWith("http", ignoreCase = true)) {
                                message.imageUri
                            } else {
                                Uri.parse(message.imageUri)
                            },
                            imageLoader = imageLoader,
                            contentDescription = "Chat media",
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
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isUser && !message.modelUsed.isNullOrBlank()) {
                    Text(
                        text = "✦ ${message.modelUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                if (!isUser && message.content.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onSpeakMessage)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Listen to message",
                            tint = colors.accentPink,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Listen",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accentPink
                        )
                    }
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
