package com.example.remoteinput.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.example.remoteinput.settings.AppTheme
import kotlin.math.max

object LiquidGlassKit {

    // Cached 96x96 fine sandblasted frosted-glass micro-grain shader
    val frostNoiseShader: BitmapShader by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x5F3759DF
        for (i in pixels.indices) {
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            val r = (seed ushr 16) and 0xFF
            val isLight = (seed and 1) == 0
            pixels[i] = if (isLight) {
                // Soft stream-blue micro-crystal fleck (alpha 3..10, never harsh white)
                val a = 3 + (r % 8)
                Color.argb(a, 160, 210, 232)
            } else {
                // Subtle matte pore (alpha 3..9)
                val a = 3 + (r % 7)
                Color.argb(a, 6, 10, 14)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    fun blend(c1: Int, c2: Int, ratioC2: Float): Int {
        val t = ratioC2.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = (Color.alpha(c1) * inv + Color.alpha(c2) * t).toInt()
        val r = (Color.red(c1) * inv + Color.red(c2) * t).toInt()
        val g = (Color.green(c1) * inv + Color.green(c2) * t).toInt()
        val b = (Color.blue(c1) * inv + Color.blue(c2) * t).toInt()
        return Color.argb(a, r, g, b)
    }
}

/**
 * Root backdrop drawable: #0A0A0A 深夜黑 upper expanse melting smoothly into #66A9C9 涧石蓝 upward glow.
 */
class LiquidBackdropDrawable(
    private var theme: AppTheme,
    private var glowIntensity: Float = 0.78f
) : Drawable() {

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val radialGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 130
    }

    fun update(newTheme: AppTheme, newIntensity: Float) {
        theme = newTheme
        glowIntensity = newIntensity
        rebuildShaders(bounds)
        invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildShaders(bounds)
    }

    private fun rebuildShaders(b: Rect) {
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return

        val intensity = glowIntensity.coerceIn(0f, 1.2f)
        val glow = theme.glowColor
        val bg = theme.background

        // Smooth poster-inspired vertical transition: #0A0A0A 深夜黑 top -> #66A9C9 涧石蓝 bottom wash
        basePaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                bg,
                LiquidGlassKit.blend(bg, glow, 0.05f * intensity),
                LiquidGlassKit.blend(bg, glow, 0.24f * intensity),
                LiquidGlassKit.blend(bg, glow, 0.52f * intensity)
            ),
            floatArrayOf(0f, 0.44f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )

        val cx = w * 0.50f
        val cy = h * 1.06f
        val radius = max(w * 0.68f, h * 0.92f)
        val coreAlpha = (115 * intensity).toInt().coerceIn(0, 195)
        val midAlpha = (58 * intensity).toInt().coerceIn(0, 140)

        val radial = RadialGradient(
            cx, cy, radius,
            intArrayOf(
                LiquidGlassKit.withAlpha(glow, coreAlpha),
                LiquidGlassKit.withAlpha(glow, midAlpha),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        val matrix = Matrix().apply {
            setScale(1.35f, 0.62f, cx, cy)
        }
        radial.setLocalMatrix(matrix)
        radialGlowPaint.shader = radial
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, basePaint)
        if (glowIntensity > 0.01f) {
            canvas.drawRect(b, radialGlowPaint)
        }
        canvas.drawRect(b, grainPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/**
 * Smoked frosted-glass top status bar with an ultra-subtle hairline bottom edge.
 */
class LiquidTopBarDrawable(
    private var theme: AppTheme,
    private val density: Float
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 150
    }
    private val bottomLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.5f * density
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            LiquidGlassKit.withAlpha(theme.surface, 225),
            LiquidGlassKit.withAlpha(theme.surface, 195),
            Shader.TileMode.CLAMP
        )

        bottomLinePaint.color = LiquidGlassKit.withAlpha(theme.accent, 26)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, fillPaint)
        canvas.drawRect(b, frostPaint)
        val y = b.bottom - 0.3f * density
        canvas.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, bottomLinePaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Feather-light frosted liquid-glass drawable supporting both dark #0A0A0A glass and bold #66A9C9 color-block glass.
 * Borders and shadows are intentionally whisper-subtle for an effortless, borderless feel.
 */
class FrostedGlassDrawable(
    private val theme: AppTheme,
    private val cornerRadiusPx: Float,
    private val density: Float,
    private val state: GlassState = GlassState.NORMAL
) : Drawable() {

    enum class GlassState {
        NORMAL,
        PRESSED,
        COLOR_BLOCK,
        COLOR_BLOCK_PRESSED,
        ACTIVE_LOCKED,
        DIALOG_PANEL
    }

    private val shadowRect = RectF()
    private val glassRect = RectF()

    // Feather-light shadow (alpha 18 instead of 105)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(18, 0, 0, 0)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 190
    }
    // Whisper-thin single hairline rim (0.55dp instead of double 1.0dp + 0.85dp borders)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (state == GlassState.ACTIVE_LOCKED) 0.85f * density else 0.55f * density
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val inset = 0.5f * density
        glassRect.set(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset - (if (state == GlassState.DIALOG_PANEL) 0f else 0.5f * density)
        )
        shadowRect.set(
            glassRect.left,
            glassRect.top + 0.7f * density,
            glassRect.right,
            glassRect.bottom + 0.7f * density
        )

        val top = glassRect.top
        val bot = glassRect.bottom
        if (bot <= top) return

        val accent = theme.accent
        val glow = theme.glowColor

        when (state) {
            GlassState.NORMAL -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.keyBg, accent, 0.14f), 178),
                        LiquidGlassKit.withAlpha(theme.keyBg, 162),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.keyBg, glow, 0.22f), 174)
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(accent, 34),
                        LiquidGlassKit.withAlpha(accent, 12),
                        LiquidGlassKit.withAlpha(glow, 24)
                    ),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.COLOR_BLOCK -> {
                // Bold translucent frosted #66A9C9 color-block
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, theme.keyText, 0.20f), 212),
                        LiquidGlassKit.withAlpha(accent, 196),
                        LiquidGlassKit.withAlpha(theme.accentDim, 206)
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(theme.keyText, 52),
                        LiquidGlassKit.withAlpha(accent, 22),
                        LiquidGlassKit.withAlpha(theme.background, 36)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.PRESSED, GlassState.COLOR_BLOCK_PRESSED -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(theme.keyPressed, 232),
                        LiquidGlassKit.withAlpha(accent, 218)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    LiquidGlassKit.withAlpha(theme.keyText, 75),
                    LiquidGlassKit.withAlpha(accent, 45),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.ACTIVE_LOCKED -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(theme.keyPressed, 235),
                        LiquidGlassKit.withAlpha(accent, 215),
                        LiquidGlassKit.withAlpha(theme.accentDim, 225)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    LiquidGlassKit.withAlpha(theme.keyText, 90),
                    LiquidGlassKit.withAlpha(accent, 55),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.DIALOG_PANEL -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.surface, accent, 0.08f), 242),
                        LiquidGlassKit.withAlpha(theme.surface, 238),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.surface, glow, 0.20f), 244)
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(accent, 46),
                        LiquidGlassKit.withAlpha(accent, 16),
                        LiquidGlassKit.withAlpha(glow, 38)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        if (state != GlassState.DIALOG_PANEL &&
            state != GlassState.PRESSED &&
            state != GlassState.COLOR_BLOCK_PRESSED
        ) {
            canvas.drawRoundRect(shadowRect, cornerRadiusPx, cornerRadiusPx, shadowPaint)
        }
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, frostPaint)
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, rimPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
