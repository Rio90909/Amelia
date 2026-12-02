package com.amelia.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amelia.ai.ui.components.AmeliaGlowingOrb
import com.amelia.ai.ui.components.AmeliaGradientButton
import com.amelia.ai.ui.theme.LocalAmeliaColors

/**
 * Amelia v5 Floating Center-Card Login Overlay:
 * - Never blocks the app on a stuck full login page; floats smoothly over Home/Chat.
 * - Dark mode: premium center-card glass style. Light mode: crisp clean white style.
 * - Real 4-color Google logo on "Continue with Google" primary action.
 * - "Use Gmail / Email" compact inline backup.
 * - "Continue as Guest" is very small text at the bottom only (never a big button).
 * - Keyboard-safe, zero clipped text, zero wasted blank gaps on Tecno Pova 5 Pro 5G.
 */
@Composable
fun AmeliaLoginOverlay(
    visible: Boolean,
    initialName: String,
    initialEmail: String,
    onContinueWithGoogle: (name: String, email: String) -> Unit,
    onContinueWithEmail: (name: String, email: String) -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val colors = LocalAmeliaColors.current
    var showEmailForm by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf(initialName.ifBlank { "Rio" }) }
    var email by rememberSaveable { mutableStateOf(initialEmail) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (colors.isDark) Color.Black.copy(alpha = 0.64f)
                    else Color(0xFF141022).copy(alpha = 0.36f)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Intercept taps cleanly while modal is open
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.94f, animationSpec = tween(160)) + fadeOut(tween(150))
            ) {
                val cardContainerColor = if (colors.isDark) colors.surfaceCard else Color.White
                val cardBorderColor = if (colors.isDark) {
                    colors.accentPink.copy(alpha = 0.38f)
                } else {
                    Color(0xFFE4DFEE)
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .testTag("login_floating_card"),
                    shape = RoundedCornerShape(26.dp),
                    color = cardContainerColor,
                    border = BorderStroke(1.2.dp, cardBorderColor),
                    shadowElevation = if (colors.isDark) 14.dp else 10.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AmeliaGlowingOrb(size = 64.dp, animate = true)

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Welcome to Amelia",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Sign in to personalize your companion. Memory stays private on your phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Main button: Continue with Google (real 4-color Google G logo)
                        val googleBg = if (colors.isDark) Color.White else Color(0xFF161322)
                        val googleText = if (colors.isDark) Color(0xFF1A1A22) else Color.White
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_google_button")
                                .clip(RoundedCornerShape(25.dp))
                                .clickable {
                                    val cleanName = name.trim().ifBlank { "Rio" }
                                    val cleanEmail = email.trim().ifBlank { "rio@gmail.com" }
                                    onContinueWithGoogle(cleanName, cleanEmail)
                                },
                            shape = RoundedCornerShape(25.dp),
                            color = googleBg,
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                GoogleGLogo(size = 20.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Continue with Google",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = googleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Backup button: Use Gmail / Email
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("login_email_toggle_button")
                                .clip(RoundedCornerShape(23.dp))
                                .clickable { showEmailForm = !showEmailForm },
                            shape = RoundedCornerShape(23.dp),
                            color = if (colors.isDark) colors.surfaceElevated else Color(0xFFF6F4FA),
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Email,
                                    contentDescription = null,
                                    tint = colors.accentPink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Use Gmail / Email",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        // Compact expandable Gmail / Email form (keyboard-safe inside card)
                        AnimatedVisibility(
                            visible = showEmailForm,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_name_input"),
                                    label = { Text("Your name") },
                                    placeholder = { Text("Rio") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = colors.accentPink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.accentPink,
                                        unfocusedBorderColor = colors.cardBorder,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary,
                                        focusedLabelColor = colors.accentPink,
                                        unfocusedLabelColor = colors.textSecondary
                                    )
                                )

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_input"),
                                    label = { Text("Gmail or Email") },
                                    placeholder = { Text("rio@gmail.com") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Email,
                                            contentDescription = null,
                                            tint = colors.accentPurple,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.accentPink,
                                        unfocusedBorderColor = colors.cardBorder,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary,
                                        focusedLabelColor = colors.accentPink,
                                        unfocusedLabelColor = colors.textSecondary
                                    )
                                )

                                AmeliaGradientButton(
                                    text = "Continue",
                                    onClick = {
                                        onContinueWithEmail(
                                            name.trim().ifBlank { "Rio" },
                                            email.trim()
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "login_continue_button"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Very small subtle bottom text only (NOT a big button)
                        Text(
                            text = "Continue as Guest",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = colors.textSecondary.copy(alpha = 0.78f),
                            modifier = Modifier
                                .testTag("login_guest_text")
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onContinueAsGuest)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Crisp vector-drawn 4-color Google "G" emblem using exact Google brand palette.
 */
@Composable
fun GoogleGLogo(
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val strokeW = this.size.minDimension * 0.21f
        val inset = strokeW / 2f
        val arcSize = Size(this.size.width - strokeW, this.size.height - strokeW)
        val topLeft = Offset(inset, inset)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Blue (right curve)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Blue horizontal bar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.52f, this.size.height * 0.50f),
            end = Offset(this.size.width - inset * 0.4f, this.size.height * 0.50f),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }
}
