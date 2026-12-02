package com.amelia.ai.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.amelia.ai.data.local.CodeSnippetEntity
import com.amelia.ai.ui.theme.JetBrainsMonoFont
import com.amelia.ai.ui.theme.LocalAmeliaColors
import com.amelia.ai.viewmodel.ActiveCodePreview

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodeViewerScreen(
    activeCode: ActiveCodePreview?,
    savedSnippets: List<CodeSnippetEntity>,
    onSelectSnippet: (CodeSnippetEntity) -> Unit,
    onBack: () -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val colors = LocalAmeliaColors.current
    val context = LocalContext.current

    BackHandler { onBack() }

    val resolvedTitle = activeCode?.title ?: savedSnippets.firstOrNull()?.title ?: "Amelia Code Viewer"
    val resolvedLang = activeCode?.language ?: savedSnippets.firstOrNull()?.language ?: "html"
    val resolvedCode = activeCode?.code ?: savedSnippets.firstOrNull()?.code ?: "<!-- Ask Amelia to write HTML or any code in Chat! -->"

    var showHtmlPreview by remember(resolvedCode) {
        mutableStateOf(resolvedLang.equals("html", ignoreCase = true) || resolvedCode.contains("<html", ignoreCase = true))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("code_viewer_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = resolvedLang.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentPink
                )
            }
            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Amelia Code", resolvedCode))
                    onCopiedNotice("Code copied to clipboard")
                },
                modifier = Modifier.testTag("code_viewer_copy_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code", tint = colors.accentPink)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ViewerModeTab(
                label = "Code",
                icon = Icons.Filled.Code,
                selected = !showHtmlPreview,
                onClick = { showHtmlPreview = false },
                modifier = Modifier.weight(1f),
                testTag = "code_viewer_tab_code"
            )
            ViewerModeTab(
                label = "HTML Preview",
                icon = Icons.Filled.Preview,
                selected = showHtmlPreview,
                onClick = { showHtmlPreview = true },
                modifier = Modifier.weight(1f),
                testTag = "code_viewer_tab_preview"
            )
        }

        if (savedSnippets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedSnippets.forEach { snippet ->
                    val isCurrent = snippet.code == resolvedCode
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSnippet(snippet) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) colors.accentPurple.copy(alpha = 0.22f) else colors.surfaceCard,
                        border = BorderStroke(1.dp, if (isCurrent) colors.accentPink else colors.cardBorder)
                    ) {
                        Text(
                            text = snippet.title.take(24),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (showHtmlPreview) Color.White else Color(0xFF0E0C18))
        ) {
            if (showHtmlPreview) {
                val htmlDoc = remember(resolvedCode, resolvedLang) {
                    buildHtmlDocument(resolvedCode, resolvedLang)
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = WebViewClient()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        webView.loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                    }
                )
            } else {
                val lines = remember(resolvedCode) { resolvedCode.lines() }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    lines.forEachIndexed { idx, line ->
                        Row {
                            Text(
                                text = String.format("%3d  ", idx + 1),
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 13.sp,
                                color = Color(0xFF7B6F99)
                            )
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 13.sp,
                                color = Color(0xFFF3ECFF)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerModeTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val colors = LocalAmeliaColors.current
    Box(
        modifier = modifier
            .height(44.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (selected) Modifier.background(colors.primaryGradient)
                else Modifier.background(colors.surfaceCard)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else colors.textSecondary
            )
        }
    }
}

private fun buildHtmlDocument(code: String, language: String): String {
    val lower = code.lowercase()
    return if (language.equals("html", ignoreCase = true) || lower.contains("<html") || lower.contains("<body") || lower.contains("<div")) {
        if (lower.contains("<html")) code else "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head><body>$code</body></html>"
    } else {
        val escaped = code
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
        <style>
          body { margin: 0; padding: 18px; background: #0B0B12; color: #F8FAFC; font-family: monospace; }
          .badge { display: inline-block; padding: 4px 10px; border-radius: 999px; background: linear-gradient(90deg,#F472B6,#A855F7); font-family: system-ui; font-size: 12px; font-weight: 700; margin-bottom: 12px; }
          pre { white-space: pre-wrap; word-break: break-word; line-height: 1.5; background: #1A1528; padding: 14px; border-radius: 14px; border: 1px solid #33294D; }
        </style>
        </head>
        <body>
          <div class="badge">${language.uppercase()} PREVIEW</div>
          <pre>$escaped</pre>
        </body>
        </html>
        """.trimIndent()
    }
}
