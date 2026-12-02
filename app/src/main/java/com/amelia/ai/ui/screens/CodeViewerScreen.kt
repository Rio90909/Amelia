package com.amelia.ai.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.ui.components.AmeliaGlassCard
import com.amelia.ai.ui.theme.LocalAmeliaColors
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodeViewerScreen(
    initialLanguage: String,
    initialCode: String,
    savedSnippets: List<CodeSnippetEntity>,
    onSaveNewProject: (title: String, language: String, code: String) -> Unit,
    onUpdateProject: (CodeSnippetEntity) -> Unit,
    onDeleteSnippet: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = LocalAmeliaColors.current
    val context = LocalContext.current

    var activeSnippetId by remember { mutableStateOf<Long?>(null) }
    var activeTitle by remember { mutableStateOf("HTML Project") }
    var activeLanguage by remember(initialLanguage) { mutableStateOf(initialLanguage.ifBlank { "html" }) }
    var activeCode by remember(initialCode) {
        mutableStateOf(
            initialCode.ifBlank {
                savedSnippets.firstOrNull()?.code ?: DEFAULT_STARTER_HTML
            }
        )
    }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Preview, 1 = Code/Edit, 2 = Projects
    var isEditingCode by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf("") }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var newProjectTitle by remember { mutableStateOf("") }

    val htmlDoc = remember(activeLanguage, activeCode) {
        buildHtmlDocumentForPreview(activeLanguage, activeCode)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Surface(
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("code_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${activeLanguage.uppercase()} · Live Preview & Export",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentPink
                    )
                }

                IconButton(
                    onClick = {
                        newProjectTitle = ""
                        showNewProjectDialog = true
                    },
                    modifier = Modifier.testTag("code_new_project_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New HTML Project",
                        tint = colors.accentPink
                    )
                }

                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Amelia Code", activeCode))
                        statusNotice = "Copied code to clipboard."
                    },
                    modifier = Modifier.testTag("code_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy code",
                        tint = colors.textPrimary
                    )
                }

                IconButton(
                    onClick = {
                        val exportedPath = exportHtmlProject(context, activeTitle, htmlDoc)
                        statusNotice = "Saved to $exportedPath & opened share sheet."
                    },
                    modifier = Modifier.testTag("code_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Export HTML Project",
                        tint = colors.accentPurple
                    )
                }
            }
        }

        // Mode Tabs (Preview / Code / Projects)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CodeTabChip(
                label = "Preview",
                icon = Icons.Filled.PlayArrow,
                selected = selectedTab == 0,
                modifier = Modifier.weight(1f),
                onClick = { selectedTab = 0 }
            )
            CodeTabChip(
                label = "Code",
                icon = Icons.Filled.Code,
                selected = selectedTab == 1,
                modifier = Modifier.weight(1f),
                onClick = { selectedTab = 1 }
            )
            CodeTabChip(
                label = "Projects (${savedSnippets.size})",
                icon = Icons.Filled.FolderOpen,
                selected = selectedTab == 2,
                modifier = Modifier.weight(1f),
                onClick = { selectedTab = 2 }
            )
        }

        if (statusNotice.isNotBlank()) {
            Text(
                text = statusNotice,
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentPink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Main content fills all remaining height — zero huge empty white area!
        when (selectedTab) {
            0 -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0B0B12))
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.parseColor("#0B0B12"))
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                webViewClient = WebViewClient()
                                tag = htmlDoc
                                loadDataWithBaseURL(
                                    "https://amelia.local/",
                                    htmlDoc,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        update = { webView ->
                            // Reload ONLY when the HTML content actually changes — never on normal Compose recomposition!
                            if (webView.tag != htmlDoc) {
                                webView.tag = htmlDoc
                                webView.loadDataWithBaseURL(
                                    "https://amelia.local/",
                                    htmlDoc,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        }
                    )
                }
            }

            1 -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEditingCode) "Editing HTML/Code" else "Read-only Source",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isEditingCode = !isEditingCode },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceCard,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = colors.accentPink,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isEditingCode) "Done" else "Edit",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val existing = savedSnippets.firstOrNull { it.id == activeSnippetId }
                                        if (existing != null) {
                                            onUpdateProject(existing.copy(code = activeCode, language = activeLanguage))
                                            statusNotice = "Updated project \"${existing.title}\"."
                                        } else {
                                            onSaveNewProject(activeTitle, activeLanguage, activeCode)
                                            statusNotice = "Saved project \"$activeTitle\"."
                                        }
                                        isEditingCode = false
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.accentPink
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Save,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Save",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (isEditingCode) {
                        OutlinedTextField(
                            value = activeCode,
                            onValueChange = { activeCode = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF100D1B))
                                .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp)
                        ) {
                            Text(
                                text = activeCode,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                ),
                                color = Color(0xFFF3E8FF)
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (savedSnippets.isEmpty()) {
                        item {
                            AmeliaGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No saved HTML projects yet. Tap + above to start one or ask Amelia in Chat to build an HTML page!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    items(savedSnippets, key = { it.id }) { snippet ->
                        AmeliaGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                activeSnippetId = snippet.id
                                activeTitle = snippet.title
                                activeLanguage = snippet.language
                                activeCode = snippet.code
                                selectedTab = 0
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snippet.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${snippet.language.uppercase()} · ${snippet.code.length} chars",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentPink
                                    )
                                }
                                IconButton(onClick = { onDeleteSnippet(snippet.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete project",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            title = { Text("New HTML Project") },
            text = {
                OutlinedTextField(
                    value = newProjectTitle,
                    onValueChange = { newProjectTitle = it },
                    label = { Text("Project name") },
                    placeholder = { Text("My Mini App") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val title = newProjectTitle.trim().ifBlank { "New HTML Project" }
                        val starter = DEFAULT_STARTER_HTML.replace("Hello, Rio!", title)
                        onSaveNewProject(title, "html", starter)
                        activeSnippetId = null
                        activeTitle = title
                        activeLanguage = "html"
                        activeCode = starter
                        selectedTab = 0
                        showNewProjectDialog = false
                        statusNotice = "Created \"$title\"."
                    }
                ) {
                    Text("Create", color = colors.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewProjectDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun CodeTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.accentPink else colors.surfaceCard,
        border = BorderStroke(1.dp, if (selected) colors.accentPink else colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else colors.accentPink,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun exportHtmlProject(context: Context, title: String, htmlDoc: String): String {
    val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "amelia_project" }
    val dir = File(context.filesDir, "amelia_projects").apply { mkdirs() }
    val file = File(dir, "$slug.html")
    file.writeText(htmlDoc)

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/html"
        putExtra(Intent.EXTRA_SUBJECT, "$title.html")
        putExtra(Intent.EXTRA_TEXT, htmlDoc)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(Intent.createChooser(shareIntent, "Export HTML project"))
    } catch (_: Exception) {
        // File is still saved locally in filesDir/amelia_projects/
    }
    return "amelia_projects/$slug.html"
}

private fun buildHtmlDocumentForPreview(language: String, code: String): String {
    val lang = language.lowercase()
    return when {
        lang == "html" || lang == "htm" || code.trimStart().startsWith("<", ignoreCase = true) -> {
            if (code.contains("<html", ignoreCase = true)) code
            else """
                <!DOCTYPE html>
                <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                <style>body{margin:0;padding:16px;background:#0B0B12;color:#fff;font-family:system-ui,sans-serif;}</style>
                </head><body>$code</body></html>
            """.trimIndent()
        }
        lang == "css" -> """
            <!DOCTYPE html>
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
            <style>body{margin:0;padding:24px;background:#0B0B12;color:#fff;font-family:system-ui,sans-serif;}$code</style>
            </head><body><div class="card"><h2>CSS Preview</h2><p>Styled live inside Amelia.</p></div></body></html>
        """.trimIndent()
        else -> {
            val escaped = code
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            """
                <!DOCTYPE html>
                <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                <style>
                  body{margin:0;padding:16px;background:#0B0B12;color:#F3E8FF;font-family:monospace;}
                  pre{white-space:pre-wrap;word-break:break-word;font-size:13px;line-height:1.5;}
                </style></head><body><pre>$escaped</pre></body></html>
            """.trimIndent()
        }
    }
}

private val DEFAULT_STARTER_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<style>
  body {
    margin: 0; min-height: 100vh; display: grid; place-items: center;
    background: linear-gradient(160deg, #0B0B12, #14101F);
    font-family: system-ui, sans-serif; color: #fff;
  }
  .card {
    padding: 28px; border-radius: 24px; text-align: center;
    background: rgba(255,255,255,0.06);
    border: 1px solid rgba(244,114,182,0.4);
    max-width: 300px;
  }
  button {
    margin-top: 14px; border: 0; border-radius: 999px; padding: 10px 22px;
    background: linear-gradient(90deg, #F472B6, #A855F7); color: #fff; font-weight: 700;
  }
</style>
</head>
<body>
  <div class="card">
    <h2>Hello, Rio!</h2>
    <p id="msg">Your HTML project is live inside Amelia.</p>
    <button onclick="document.getElementById('msg').innerText='Ready to build! ✨'">Tap Me</button>
  </div>
</body>
</html>
""".trimIndent()
