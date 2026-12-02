package com.amelia.ai.accessibility

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import kotlin.math.sin

enum class EdgeLightState {
    OFF,
    LISTENING,
    SPEAKING
}

/**
 * Touch-transparent pink/purple glowing edge light shown over all apps ONLY during an active
 * Amelia live session. Soft when listening, brighter & pulsing when Amelia speaks, and removed
 * completely when the live session ends.
 */
class AmeliaEdgeLightOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var edgeView: PinkEdgeGlowView? = null
    private var currentState: EdgeLightState = EdgeLightState.OFF

    fun setState(state: EdgeLightState) {
        mainHandler.post {
            currentState = state
            when (state) {
                EdgeLightState.OFF -> removeViewLocked()
                EdgeLightState.LISTENING -> {
                    ensureViewAttachedLocked()
                    edgeView?.setMode(isSpeaking = false)
                }
                EdgeLightState.SPEAKING -> {
                    ensureViewAttachedLocked()
                    edgeView?.setMode(isSpeaking = true)
                }
            }
        }
    }

    fun updateSpeechAmplitude(amplitude: Float) {
        mainHandler.post {
            edgeView?.setSpeechAmplitude(amplitude.coerceIn(0f, 1f))
        }
    }

    fun updateLiveCaption(text: String) {
        mainHandler.post {
            edgeView?.setLiveCaption(text)
        }
    }

    fun hideImmediately() {
        setState(EdgeLightState.OFF)
    }

    fun isVisible(): Boolean = currentState != EdgeLightState.OFF && edgeView != null

    private fun ensureViewAttachedLocked() {
        if (edgeView != null) return
        val view = PinkEdgeGlowView(context)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            windowManager.addView(view, params)
            edgeView = view
        } catch (_: Exception) {
            edgeView = null
        }
    }

    private fun removeViewLocked() {
        val view = edgeView ?: return
        edgeView = null
        view.stopAnimation()
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
            // View already detached
        }
    }

    private class PinkEdgeGlowView(context: Context) : View(context) {

        private val density = context.resources.displayMetrics.density
        private val edgeThicknessPx = 18f * density
        private val borderStrokePx = 3.2f * density

        private val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = borderStrokePx
        }

        private val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 18, 14, 30)
            style = Paint.Style.FILL
        }
        private val captionBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 244, 114, 182)
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
        }
        private val captionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f * density
            textAlign = Paint.Align.CENTER
        }

        private var isSpeaking = false
        private var speechAmplitude = 0f
        private var liveCaption = ""
        private var phase = 0f

        private val pink = Color.parseColor("#F472B6")
        private val purple = Color.parseColor("#A855F7")
        private val softPink = Color.argb(170, 244, 114, 182)
        private val softPurple = Color.argb(120, 168, 85, 247)

        private val pulseAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 2400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
        }

        init {
            setLayerType(LAYER_TYPE_HARDWARE, null)
            pulseAnimator.start()
        }

        fun setMode(isSpeaking: Boolean) {
            this.isSpeaking = isSpeaking
            if (!isSpeaking) speechAmplitude = 0f
            invalidate()
        }

        fun setSpeechAmplitude(amp: Float) {
            speechAmplitude = amp
            invalidate()
        }

        fun setLiveCaption(text: String) {
            liveCaption = text.trim().take(72)
            invalidate()
        }

        fun stopAnimation() {
            pulseAnimator.cancel()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val fw = w.toFloat()
            val fh = h.toFloat()

            leftPaint.shader = LinearGradient(
                0f, 0f, edgeThicknessPx, 0f,
                intArrayOf(softPink, softPurple, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            rightPaint.shader = LinearGradient(
                fw, 0f, fw - edgeThicknessPx, 0f,
                intArrayOf(softPink, softPurple, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            topPaint.shader = LinearGradient(
                0f, 0f, 0f, edgeThicknessPx,
                intArrayOf(softPink, softPurple, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            bottomPaint.shader = LinearGradient(
                0f, fh, 0f, fh - edgeThicknessPx,
                intArrayOf(softPurple, softPink, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            rimPaint.shader = LinearGradient(
                0f, 0f, fw, fh,
                intArrayOf(pink, purple, pink),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val wave = (sin(phase.toDouble()).toFloat() + 1f) * 0.5f
            val baseAlpha = if (isSpeaking) {
                (0.58f + speechAmplitude * 0.42f).coerceIn(0.55f, 1f)
            } else {
                0.28f + wave * 0.22f
            }
            val glowAlpha = (baseAlpha * 255).toInt().coerceIn(50, 255)
            val rimAlpha = ((baseAlpha * 0.9f) * 255).toInt().coerceIn(60, 240)

            leftPaint.alpha = glowAlpha
            rightPaint.alpha = glowAlpha
            topPaint.alpha = glowAlpha
            bottomPaint.alpha = glowAlpha
            rimPaint.alpha = rimAlpha

            canvas.drawRect(0f, 0f, edgeThicknessPx, h, leftPaint)
            canvas.drawRect(w - edgeThicknessPx, 0f, w, h, rightPaint)
            canvas.drawRect(0f, 0f, w, edgeThicknessPx, topPaint)
            canvas.drawRect(0f, h - edgeThicknessPx, w, h, bottomPaint)

            val halfStroke = borderStrokePx / 2f
            val corner = 26f * density
            canvas.drawRoundRect(
                halfStroke,
                halfStroke,
                w - halfStroke,
                h - halfStroke,
                corner,
                corner,
                rimPaint
            )

            if (liveCaption.isNotBlank()) {
                val displayText = "🎙 $liveCaption"
                val textWidth = captionTextPaint.measureText(displayText)
                val maxPillW = w * 0.84f
                val pillW = (textWidth + 32f * density).coerceAtMost(maxPillW)
                val pillH = 34f * density
                val left = (w - pillW) / 2f
                val top = 46f * density
                val pillRadius = pillH / 2f
                canvas.drawRoundRect(left, top, left + pillW, top + pillH, pillRadius, pillRadius, captionBgPaint)
                canvas.drawRoundRect(left, top, left + pillW, top + pillH, pillRadius, pillRadius, captionBorderPaint)
                val baseline = top + pillH * 0.64f
                canvas.drawText(displayText, w / 2f, baseline, captionTextPaint)
            }
        }
    }
}
