package com.magium.rust.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MagnifierPillAppearance(
    val alwaysOn: Boolean = false,        // Always-on draggable glass magnifier pill
    val rimStyle: String = "gold",        // "gold" | "frost" | "minimal" | "none"
    val rimThicknessDp: Float = 1.6f,     // 1.0f .. 3.0f
    val showReticle: Boolean = true,      // delicate edge ticks marking focal center
    val offsetAboveFingerDp: Int = 80,    // 56 .. 115 dp
    val cap60HzReading: Boolean = true,   // Cap display refresh rate to 60Hz to save ~35-45% OLED/GPU battery!
)

object MagiumPillPrefs {
    private const val PREF_NAME = "magium_pill_ui_prefs"
    private const val KEY_ALWAYS_ON = "always_on"
    private const val KEY_RIM_STYLE = "rim_style"
    private const val KEY_RIM_THICKNESS = "rim_thickness_dp"
    private const val KEY_SHOW_RETICLE = "show_reticle"
    private const val KEY_OFFSET_DP = "offset_above_finger_dp"
    private const val KEY_CAP_60HZ = "cap_60hz_reading"

    private val _state = MutableStateFlow(MagnifierPillAppearance())
    val state: StateFlow<MagnifierPillAppearance> = _state.asStateFlow()
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _state.value = MagnifierPillAppearance(
            alwaysOn = sp.getBoolean(KEY_ALWAYS_ON, false),
            rimStyle = sp.getString(KEY_RIM_STYLE, "gold") ?: "gold",
            rimThicknessDp = sp.getFloat(KEY_RIM_THICKNESS, 1.6f).coerceIn(1.0f, 3.0f),
            showReticle = sp.getBoolean(KEY_SHOW_RETICLE, true),
            offsetAboveFingerDp = sp.getInt(KEY_OFFSET_DP, 80).coerceIn(56, 115),
            cap60HzReading = sp.getBoolean(KEY_CAP_60HZ, true),
        )
    }

    fun update(context: Context, transform: (MagnifierPillAppearance) -> MagnifierPillAppearance) {
        ensureLoaded(context)
        val next = transform(_state.value)
        _state.value = next
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALWAYS_ON, next.alwaysOn)
            .putString(KEY_RIM_STYLE, next.rimStyle)
            .putFloat(KEY_RIM_THICKNESS, next.rimThicknessDp)
            .putBoolean(KEY_SHOW_RETICLE, next.showReticle)
            .putInt(KEY_OFFSET_DP, next.offsetAboveFingerDp)
            .putBoolean(KEY_CAP_60HZ, next.cap60HzReading)
            .apply()
    }
}

/**
 * Hardware-accelerated overlay drawable rendered directly on top of Android's
 * native Magnifier pill surface (API 29+ via Magnifier.Builder.setOverlay).
 *
 * Draws a crisp, thin luminous capsule layer around the pill plus optional subtle
 * top-glass sheen and edge focus ticks that never obscure magnified text.
 */
fun createMagnifierPillOverlayDrawable(
    rimStyle: String,
    rimThicknessPx: Float,
    densityScale: Float,
    accentColor: Color,
    isDarkTheme: Boolean,
    showReticle: Boolean,
): Drawable? {
    if (rimStyle == "none" && !showReticle) return null

    val accentArgb = accentColor.toArgb()
    val strokePx = rimThicknessPx.coerceIn(1.5f, 12f)

    return object : Drawable() {
        private val outerContrastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx + (1.2f * densityScale)
            color = if (isDarkTheme) 0x55000000 else 0x33000000
        }

        private val mainRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            color = when (rimStyle) {
                "frost" -> if (isDarkTheme) 0xDDF4F7FF.toInt() else 0xCCFFFFFF.toInt()
                "minimal" -> if (isDarkTheme) 0x88E0E4EC.toInt() else 0x882A2E38.toInt()
                else -> accentArgb // "gold" (matches active Magium theme accent)
            }
        }

        private val innerBevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.85f * densityScale
            color = if (isDarkTheme) 0x44FFFFFF else 0x66FFFFFF
        }

        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        private val reticlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * densityScale
            strokeCap = Paint.Cap.ROUND
            color = when (rimStyle) {
                "frost" -> if (isDarkTheme) 0xCCF4F7FF.toInt() else 0xBB1E2430.toInt()
                "minimal" -> if (isDarkTheme) 0xAAE0E4EC.toInt() else 0xAA2A2E38.toInt()
                else -> (accentArgb and 0x00FFFFFF) or (0xCC shl 24)
            }
        }

        private val rect = RectF()
        private val innerRect = RectF()

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 2f || h <= 2f) return

            val radius = h / 2f

            // 1. Subtle glass top sheen for "gold" and "frost" styles (ultra-light so text stays crisp)
            if (rimStyle == "gold" || rimStyle == "frost") {
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.42f,
                    intArrayOf(
                        if (isDarkTheme) 0x1EFFFFFF else 0x28FFFFFF,
                        0x00FFFFFF,
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
                rect.set(0f, 0f, w, h)
                canvas.drawRoundRect(rect, radius, radius, sheenPaint)
            }

            // 2. Thin pill border layer hugging the exact capsule edge
            if (rimStyle != "none") {
                val inset = strokePx / 2f + 0.5f
                rect.set(inset, inset, w - inset, h - inset)
                val r = (radius - inset).coerceAtLeast(1f)

                // Soft dark hairline behind the border for separation on bright backgrounds
                canvas.drawRoundRect(rect, r, r, outerContrastPaint)
                // Crisp primary thin pill rim
                canvas.drawRoundRect(rect, r, r, mainRimPaint)

                // Ultra-thin inner glass bevel highlight
                if (rimStyle == "gold" || rimStyle == "frost") {
                    val innerInset = inset + strokePx * 0.65f + (0.5f * densityScale)
                    innerRect.set(innerInset, innerInset, w - innerInset, h - innerInset)
                    val ir = (radius - innerInset).coerceAtLeast(1f)
                    canvas.drawRoundRect(innerRect, ir, ir, innerBevelPaint)
                }
            }

            // 3. Delicate top & bottom center edge ticks (shows focal point without blocking text)
            if (showReticle) {
                val cx = w / 2f
                val tickLen = 4.5f * densityScale
                val edgePad = (strokePx + 2.2f * densityScale)
                canvas.drawLine(cx, edgePad, cx, edgePad + tickLen, reticlePaint)
                canvas.drawLine(cx, h - edgePad, cx, h - edgePad - tickLen, reticlePaint)
            }
        }

        override fun setAlpha(alpha: Int) {
            mainRimPaint.alpha = alpha
            reticlePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            mainRimPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
