package com.amelia.ai.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

enum class OverlayMode {
    NONE,
    NUMBERS,
    GRID
}

data class GridCell(
    val number: Int,
    val rect: RectF
) {
    val centerX: Float get() = rect.centerX()
    val centerY: Float get() = rect.centerY()
}

/**
 * Manages system-wide TYPE_ACCESSIBILITY_OVERLAY windows drawn on top of EVERY app:
 * 1. Full-screen touch-transparent Number Badges & Numbered Grid overlay.
 * 2. Compact draggable floating Amelia mic orb for hands-free voice control inside any app.
 */
class AmeliaOverlayManager(
    private val serviceContext: Context,
    private val onFloatingMicTapped: () -> Unit,
    private val onFloatingMicLongPressed: () -> Unit
) {
    private val windowManager = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var screenOverlayView: AmeliaScreenOverlayView? = null
    private var floatingOrbView: AmeliaFloatingOrbView? = null
    private var floatingOrbParams: WindowManager.LayoutParams? = null

    private val _overlayMode = MutableStateFlow(OverlayMode.NONE)
    val overlayMode: StateFlow<OverlayMode> = _overlayMode.asStateFlow()

    private val _floatingMicVisible = MutableStateFlow(false)
    val floatingMicVisible: StateFlow<Boolean> = _floatingMicVisible.asStateFlow()

    @Volatile
    private var displayedElements: List<ScreenElementItem> = emptyList()

    @Volatile
    private var displayedGridCells: List<GridCell> = emptyList()

    fun getDisplayedElements(): List<ScreenElementItem> = displayedElements

    fun getGridCell(number: Int): GridCell? = displayedGridCells.firstOrNull { it.number == number }

    fun getGridCellCount(): Int = displayedGridCells.size

    fun showNumbers(elements: List<ScreenElementItem>) {
        displayedElements = elements
        _overlayMode.value = OverlayMode.NUMBERS
        mainHandler.post {
            val view = ensureScreenOverlayAttached()
            view.setNumbersMode(elements)
            view.visibility = View.VISIBLE
        }
    }

    fun updateNumbersIfVisible(elements: List<ScreenElementItem>) {
        if (_overlayMode.value != OverlayMode.NUMBERS) return
        displayedElements = elements
        mainHandler.post {
            screenOverlayView?.setNumbersMode(elements)
        }
    }

    fun showGrid(columns: Int = DEFAULT_GRID_COLS, rows: Int = DEFAULT_GRID_ROWS) {
        _overlayMode.value = OverlayMode.GRID
        mainHandler.post {
            val view = ensureScreenOverlayAttached()
            val cells = buildGridCells(columns, rows)
            displayedGridCells = cells
            view.setGridMode(cells, columns, rows)
            view.visibility = View.VISIBLE
        }
    }

    fun hideOverlay() {
        _overlayMode.value = OverlayMode.NONE
        displayedElements = emptyList()
        displayedGridCells = emptyList()
        mainHandler.post {
            detachScreenOverlay()
        }
    }

    fun flashTapIndicator(screenX: Float, screenY: Float) {
        mainHandler.post {
            screenOverlayView?.flashTapAt(screenX, screenY)
        }
    }

    fun showFloatingMic(isListening: Boolean = false, statusHint: String = "") {
        _floatingMicVisible.value = true
        mainHandler.post {
            val orb = ensureFloatingOrbAttached()
            orb.updateState(isListening = isListening, statusHint = statusHint)
            orb.visibility = View.VISIBLE
        }
    }

    fun updateFloatingMicState(isListening: Boolean, isSpeaking: Boolean, statusHint: String = "") {
        mainHandler.post {
            floatingOrbView?.updateState(
                isListening = isListening,
                isSpeaking = isSpeaking,
                statusHint = statusHint
            )
        }
    }

    fun hideFloatingMic() {
        _floatingMicVisible.value = false
        mainHandler.post {
            detachFloatingOrb()
        }
    }

    fun destroyAll() {
        _overlayMode.value = OverlayMode.NONE
        _floatingMicVisible.value = false
        displayedElements = emptyList()
        displayedGridCells = emptyList()
        mainHandler.post {
            detachScreenOverlay()
            detachFloatingOrb()
        }
    }

    private fun buildGridCells(columns: Int, rows: Int): List<GridCell> {
        val dm = serviceContext.resources.displayMetrics
        val width = dm.widthPixels.toFloat().coerceAtLeast(720f)
        val height = dm.heightPixels.toFloat().coerceAtLeast(1280f)
        val topInset = (36f * dm.density).coerceAtMost(height * 0.08f)
        val bottomInset = (24f * dm.density).coerceAtMost(height * 0.06f)
        val usableHeight = (height - topInset - bottomInset).coerceAtLeast(300f)

        val cellW = width / columns
        val cellH = usableHeight / rows
        val cells = ArrayList<GridCell>(columns * rows)
        var num = 1
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val left = c * cellW
                val top = topInset + r * cellH
                cells.add(GridCell(num, RectF(left, top, left + cellW, top + cellH)))
                num++
            }
        }
        return cells
    }

    private fun ensureScreenOverlayAttached(): AmeliaScreenOverlayView {
        screenOverlayView?.let { return it }

        val view = AmeliaScreenOverlayView(serviceContext)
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
            screenOverlayView = view
        } catch (_: Exception) {
        }
        return view
    }

    private fun detachScreenOverlay() {
        val view = screenOverlayView ?: return
        screenOverlayView = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun ensureFloatingOrbAttached(): AmeliaFloatingOrbView {
        floatingOrbView?.let { return it }

        val dm = serviceContext.resources.displayMetrics
        val orbSizePx = (60f * dm.density).toInt()
        val params = WindowManager.LayoutParams(
            orbSizePx,
            orbSizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - orbSizePx - (14f * dm.density).toInt()
            y = (dm.heightPixels * 0.62f).toInt()
        }

        val view = AmeliaFloatingOrbView(
            context = serviceContext,
            onTap = onFloatingMicTapped,
            onLongPress = onFloatingMicLongPressed,
            onDragDelta = { dx, dy ->
                val p = floatingOrbParams ?: return@AmeliaFloatingOrbView
                p.x = (p.x + dx).coerceIn(0, (dm.widthPixels - orbSizePx).coerceAtLeast(0))
                p.y = (p.y + dy).coerceIn((24f * dm.density).toInt(), (dm.heightPixels - orbSizePx - (24f * dm.density).toInt()).coerceAtLeast(0))
                try {
                    windowManager.updateViewLayout(floatingOrbView, p)
                } catch (_: Exception) {
                }
            }
        )

        try {
            windowManager.addView(view, params)
            floatingOrbView = view
            floatingOrbParams = params
        } catch (_: Exception) {
        }
        return view
    }

    private fun detachFloatingOrb() {
        val view = floatingOrbView ?: return
        floatingOrbView = null
        floatingOrbParams = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val DEFAULT_GRID_COLS = 4
        const val DEFAULT_GRID_ROWS = 8
    }
}

/**
 * Touch-transparent full-screen overlay drawing either:
 * - High-contrast pink/purple number badges on every interactive element in any app
 * - A numbered 4x8 grid across the entire screen for voice grid tapping
 */
private class AmeliaScreenOverlayView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density
    private var mode: OverlayMode = OverlayMode.NONE
    private var elements: List<ScreenElementItem> = emptyList()
    private var gridCells: List<GridCell> = emptyList()
    private var tapFlashPoint: Pair<Float, Float>? = null
    private val locationOnScreen = IntArray(2)

    private val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val badgeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(150, 11, 11, 18)
    }
    private val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = Color.WHITE
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val elementOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.argb(130, 244, 114, 182)
    }
    private val gridFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(38, 11, 11, 18)
    }
    private val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.argb(175, 244, 114, 182)
    }
    private val gridNumberBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(215, 20, 16, 31)
    }
    private val gridNumberTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 15f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(218, 20, 16, 31)
    }
    private val bannerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.argb(210, 244, 114, 182)
    }
    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val tapRipplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
        color = Color.rgb(244, 114, 182)
    }

    private val clearFlashRunnable = Runnable {
        tapFlashPoint = null
        invalidate()
    }

    fun setNumbersMode(items: List<ScreenElementItem>) {
        mode = OverlayMode.NUMBERS
        elements = items
        invalidate()
    }

    fun setGridMode(cells: List<GridCell>, columns: Int, rows: Int) {
        mode = OverlayMode.GRID
        gridCells = cells
        invalidate()
    }

    fun flashTapAt(screenX: Float, screenY: Float) {
        removeCallbacks(clearFlashRunnable)
        tapFlashPoint = screenX to screenY
        invalidate()
        postDelayed(clearFlashRunnable, 420L)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mode == OverlayMode.NONE) return

        getLocationOnScreen(locationOnScreen)
        val offsetX = locationOnScreen[0].toFloat()
        val offsetY = locationOnScreen[1].toFloat()

        when (mode) {
            OverlayMode.NUMBERS -> drawNumberBadges(canvas, offsetX, offsetY)
            OverlayMode.GRID -> drawNumberedGrid(canvas, offsetX, offsetY)
            OverlayMode.NONE -> Unit
        }

        tapFlashPoint?.let { (sx, sy) ->
            val lx = sx - offsetX
            val ly = sy - offsetY
            canvas.drawCircle(lx, ly, 26f * density, tapRipplePaint)
        }
    }

    private fun drawNumberBadges(canvas: Canvas, offsetX: Float, offsetY: Float) {
        val placedBadges = ArrayList<RectF>(elements.size)
        val badgeHeight = 22f * density
        val cornerRadius = badgeHeight / 2f
        val minBadgeWidth = 24f * density
        val padH = 7f * density
        val maxX = width.toFloat().coerceAtLeast(100f)
        val maxY = height.toFloat().coerceAtLeast(100f)

        for (item in elements) {
            val r = item.bounds
            val localLeft = r.left - offsetX
            val localTop = r.top - offsetY
            val localRight = r.right - offsetX
            val localBottom = r.bottom - offsetY

            if (localRight < 0f || localLeft > maxX || localBottom < 0f || localTop > maxY) continue

            // Subtle outline around smaller tappable elements for visual clarity
            if (r.width() < width * 0.85f && r.height() < height * 0.45f) {
                canvas.drawRoundRect(
                    localLeft,
                    localTop,
                    localRight,
                    localBottom,
                    6f * density,
                    6f * density,
                    elementOutlinePaint
                )
            }

            val label = item.number.toString()
            val textW = badgeTextPaint.measureText(label)
            val badgeW = (textW + padH * 2f).coerceAtLeast(minBadgeWidth)

            var bx = (localLeft + 2f * density).coerceIn(4f * density, (maxX - badgeW - 4f * density).coerceAtLeast(4f * density))
            var by = (localTop + 2f * density).coerceIn(28f * density, (maxY - badgeHeight - 4f * density).coerceAtLeast(28f * density))

            var rect = RectF(bx, by, bx + badgeW, by + badgeHeight)
            // Nudge badge slightly if it overlaps a previously placed badge
            var tries = 0
            while (tries < 4 && placedBadges.any { RectF.intersects(it, rect) }) {
                by = (by + badgeHeight * 0.9f).coerceAtMost((maxY - badgeHeight - 4f * density).coerceAtLeast(28f * density))
                rect = RectF(bx, by, bx + badgeW, by + badgeHeight)
                tries++
            }
            placedBadges.add(rect)

            // Shadow
            val shadowRect = RectF(rect.left, rect.top + 1.5f * density, rect.right, rect.bottom + 1.5f * density)
            canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, badgeShadowPaint)

            // Pink -> Purple gradient fill
            badgeFillPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.rgb(244, 114, 182),
                Color.rgb(168, 85, 247),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, badgeFillPaint)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, badgeBorderPaint)

            val baseline = rect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(label, rect.centerX(), baseline, badgeTextPaint)
        }

        drawTopModeBanner(
            canvas = canvas,
            text = "Amelia Numbers (${elements.size}) · Say a number or \"hide numbers\""
        )
    }

    private fun drawNumberedGrid(canvas: Canvas, offsetX: Float, offsetY: Float) {
        val badgeRadius = 17f * density
        for (cell in gridCells) {
            val localRect = RectF(
                cell.rect.left - offsetX,
                cell.rect.top - offsetY,
                cell.rect.right - offsetX,
                cell.rect.bottom - offsetY
            )
            canvas.drawRect(localRect, gridFillPaint)
            canvas.drawRect(localRect, gridLinePaint)

            val cx = localRect.centerX()
            val cy = localRect.centerY()
            val radius = min(badgeRadius, min(localRect.width(), localRect.height()) * 0.32f)

            canvas.drawCircle(cx, cy, radius, gridNumberBgPaint)
            canvas.drawCircle(cx, cy, radius, badgeBorderPaint)

            val baseline = cy - (gridNumberTextPaint.descent() + gridNumberTextPaint.ascent()) / 2f
            canvas.drawText(cell.number.toString(), cx, baseline, gridNumberTextPaint)
        }

        drawTopModeBanner(
            canvas = canvas,
            text = "Amelia Grid (1–${gridCells.size}) · Say a number or \"hide grid\""
        )
    }

    private fun drawTopModeBanner(canvas: Canvas, text: String) {
        val textW = bannerTextPaint.measureText(text)
        val pillW = (textW + 24f * density).coerceAtMost(width - 24f * density)
        val pillH = 26f * density
        val left = (width - pillW) / 2f
        val top = 34f * density
        val rect = RectF(left, top, left + pillW, top + pillH)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bannerBgPaint)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bannerBorderPaint)
        val baseline = rect.centerY() - (bannerTextPaint.descent() + bannerTextPaint.ascent()) / 2f
        canvas.drawText(text, rect.centerX(), baseline, bannerTextPaint)
    }
}

/**
 * Compact draggable glowing Amelia orb overlay so the user can trigger voice commands
 * ("show numbers", "seven", "scroll down", "go back", etc.) from ANY app on the phone.
 */
private class AmeliaFloatingOrbView(
    context: Context,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit,
    private val onDragDelta: (Int, Int) -> Unit
) : View(context) {

    private val density = context.resources.displayMetrics.density
    private var listening = false
    private var speaking = false

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragging = false
    private var longPressTriggered = false

    private val longPressRunnable = Runnable {
        if (!dragging) {
            longPressTriggered = true
            onLongPress()
        }
    }

    private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.WHITE
    }
    private val starTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    fun updateState(isListening: Boolean, isSpeaking: Boolean = false, statusHint: String = "") {
        listening = isListening
        speaking = isSpeaking
        contentDescription = when {
            isListening -> "Amelia listening across apps. Tap to stop."
            isSpeaking -> "Amelia speaking."
            statusHint.isNotBlank() -> statusHint
            else -> "Amelia voice control orb. Tap to speak, long press to hide."
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                dragging = false
                longPressTriggered = false
                postDelayed(longPressRunnable, 650L)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val totalDist = hypot(event.rawX - downRawX, event.rawY - downRawY)
                if (totalDist > 10f * density) {
                    dragging = true
                    removeCallbacks(longPressRunnable)
                }
                if (dragging) {
                    val dx = (event.rawX - lastRawX).toInt()
                    val dy = (event.rawY - lastRawY).toInt()
                    if (abs(dx) > 0 || abs(dy) > 0) {
                        onDragDelta(dx, dy)
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (!dragging && !longPressTriggered) {
                    performClick()
                    onTap()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val outerR = min(cx, cy) - 2f * density
        val coreR = outerR * 0.78f

        outerGlowPaint.color = when {
            listening -> Color.argb(145, 244, 114, 182)
            speaking -> Color.argb(135, 168, 85, 247)
            else -> Color.argb(85, 244, 114, 182)
        }
        canvas.drawCircle(cx, cy, outerR, outerGlowPaint)

        corePaint.shader = LinearGradient(
            cx - coreR, cy - coreR, cx + coreR, cy + coreR,
            if (listening) Color.rgb(236, 72, 153) else Color.rgb(244, 114, 182),
            if (listening) Color.rgb(192, 38, 211) else Color.rgb(168, 85, 247),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, coreR, corePaint)
        canvas.drawCircle(cx, cy, coreR, borderPaint)

        val symbol = if (listening) "●" else "✦"
        val baseline = cy - (starTextPaint.descent() + starTextPaint.ascent()) / 2f
        canvas.drawText(symbol, cx, baseline, starTextPaint)
    }
}
