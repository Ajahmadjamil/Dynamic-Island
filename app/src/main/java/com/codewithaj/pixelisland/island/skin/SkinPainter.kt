package com.codewithaj.pixelisland.island.skin

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Paints the island's shape in the current [SkinStyle]: glow, fill, drips, eyes and border.
 * Plain Canvas code shared by the island ([com.codewithaj.pixelisland.island.view.IslandView]) and
 * the settings preview, so what you pick is exactly what you get.
 *
 * Nothing here allocates while drawing: paints, the eye path and the gradient are built in
 * [setStyle]; per frame only colours, alphas and the gradient's local matrix change.
 * All decorations are static, so a skin never adds frames while the island is idle.
 *
 * Draw order (the view calls these in this order):
 *  1. [drawGlow]   – behind everything; only the part outside the shape stays visible
 *  2. fill         – [prepareFill] gives the paint for the round rect (and bubble)
 *  3. [drawDrips]  – below the bottom edge
 *  4. [drawPattern] – faint web / armour lines inside the shape (clipped)
 *  5. content      – the view's renderers
 *  6. [drawIdleDecoration] – eyes, bats, cat eyes, core; idle only
 *  7. [drawBorder] – a crisp line on top
 */
class SkinPainter(private val density: Float) {

    var style: SkinStyle = SkinStyle.CLASSIC
        private set

    /** One colour standing in for the fill where a gradient can't be used (the goo shader). */
    var baseColor: Int = SkinStyle.BLACK
        private set

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SkinStyle.BLACK }
    private var gradient: LinearGradient? = null
    private val gradientMatrix = Matrix()
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val eye = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmp = RectF()

    /**
     * Left eye in unit space (outer corner at x = -1, inner corner at x = 1). The flat, slanted
     * top edge drops towards the nose: the "angry" look. The right eye is the mirror image.
     */
    private val eyePath = Path().apply {
        moveTo(-1f, -0.30f)
        lineTo(1f, 0.18f)
        quadTo(0.35f, 0.95f, -0.55f, 0.45f)
        quadTo(-1.05f, 0.15f, -1f, -0.30f)
        close()
    }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val decor = Paint(Paint.ANTI_ALIAS_FLAG)
    private val decorRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val previewClip = Path()

    /** A generic bat, wings spread, in unit space (x -1..1, y about -0.33..0.33). */
    private val batPath = Path().apply {
        moveTo(-1f, -0.30f)
        quadTo(-0.40f, -0.32f, -0.12f, -0.10f)
        lineTo(-0.10f, -0.32f)
        lineTo(-0.03f, -0.17f)
        lineTo(0.03f, -0.17f)
        lineTo(0.10f, -0.32f)
        lineTo(0.12f, -0.10f)
        quadTo(0.40f, -0.32f, 1f, -0.30f)
        quadTo(0.85f, 0.02f, 0.70f, 0.16f)
        quadTo(0.55f, 0.02f, 0.40f, 0.16f)
        quadTo(0.25f, 0.06f, 0.10f, 0.32f)
        lineTo(0f, 0.24f)
        lineTo(-0.10f, 0.32f)
        quadTo(-0.25f, 0.06f, -0.40f, 0.16f)
        quadTo(-0.55f, 0.02f, -0.70f, 0.16f)
        quadTo(-0.85f, 0.02f, -1f, -0.30f)
        close()
    }

    /** Almond eye in unit space (corners at x = ±1). */
    private val almondPath = Path().apply {
        moveTo(-1f, 0f)
        quadTo(0f, -0.78f, 1f, 0f)
        quadTo(0f, 0.78f, -1f, 0f)
        close()
    }

    fun setStyle(s: SkinStyle) {
        if (s == style) return
        style = s
        gradient = if (s.isGradient) LinearGradient(0f, 0f, 0f, 1f, s.fillTop, s.fillBottom, Shader.TileMode.CLAMP) else null
        fill.shader = gradient
        fill.color = s.fillTop
        baseColor = if (s.isGradient) mix(s.fillTop, s.fillBottom) else s.fillTop
        solid.color = s.fillBottom
        glow.color = baseColor
        border.color = s.border
        border.strokeWidth = s.borderWidthDp * density
    }

    /** The fill paint for [rect] at [alpha] (gradient stretched over the shape's height). */
    fun prepareFill(rect: RectF, alpha: Float): Paint {
        val g = gradient
        if (g != null) {
            gradientMatrix.setScale(1f, rect.height().coerceAtLeast(1f))
            gradientMatrix.postTranslate(0f, rect.top)
            g.setLocalMatrix(gradientMatrix)
        }
        fill.alpha = alpha255(alpha)
        return fill
    }

    /** Soft halo in the border colour around the shape and the split bubble ([bubbleR] 0 = none). */
    fun drawGlow(canvas: Canvas, rect: RectF, radius: Float, alpha: Float, bubbleCx: Float, bubbleCy: Float, bubbleR: Float) {
        val s = style
        if (s.border == 0 || s.glowDp <= 0f || alpha <= 0.004f) return
        val glowPx = s.glowDp * density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // A shadow with no offset in the border colour = a glow. The shape itself is drawn in
            // the fill colour and covered by the real fill right after, so only the halo shows.
            glow.alpha = alpha255(alpha)
            glow.setShadowLayer(glowPx, 0f, 0f, withAlpha(s.border, alpha * GLOW_STRENGTH))
            canvas.drawRoundRect(rect, radius, radius, glow)
            if (bubbleR > 0.5f) canvas.drawCircle(bubbleCx, bubbleCy, bubbleR, glow)
        } else {
            // Android 8.x can't draw shadows on shapes with hardware acceleration: two soft strokes.
            glowStroke.color = s.border
            for (i in 0..1) {
                glowStroke.strokeWidth = glowPx * (if (i == 0) 1.3f else 0.65f)
                glowStroke.alpha = alpha255(alpha * (if (i == 0) 0.12f else 0.25f))
                canvas.drawRoundRect(rect, radius, radius, glowStroke)
                if (bubbleR > 0.5f) canvas.drawCircle(bubbleCx, bubbleCy, bubbleR, glowStroke)
            }
        }
    }

    /** Ink drips hanging from the flat part of the bottom edge. Lengths cap at ~28 dp shapes. */
    fun drawDrips(canvas: Canvas, rect: RectF, radius: Float, alpha: Float) {
        if (style.decoration != Decoration.DRIPS || alpha <= 0.004f) return
        val h = rect.height()
        val unit = min(h, DRIP_MAX_UNIT_DP * density) * 0.85f
        val w = (h * 0.16f).coerceIn(4f * density, 7f * density)
        var flatL = rect.left + radius
        var flatR = rect.right - radius
        if (flatR - flatL < w * 6f) {
            flatL = rect.centerX() - w * 3f
            flatR = rect.centerX() + w * 3f
        }
        solid.alpha = alpha255(alpha)
        val bottom = rect.bottom
        for (i in DRIP_X.indices) {
            val x = flatL + (flatR - flatL) * DRIP_X[i]
            val dw = w * DRIP_W[i]
            val len = unit * DRIP_LEN[i]
            // Neck: a flat blob where the drip pulls away from the edge.
            tmp.set(x - dw * 1.1f, bottom - dw * 0.9f, x + dw * 1.1f, bottom + dw * 0.5f)
            canvas.drawOval(tmp, solid)
            // Stem.
            tmp.set(x - dw / 2f, bottom - dw, x + dw / 2f, bottom + len)
            canvas.drawRoundRect(tmp, dw / 2f, dw / 2f, solid)
            // Drop.
            canvas.drawCircle(x, bottom + len - dw * 0.15f, dw * 0.68f, solid)
        }
    }

    /**
     * Idle-only decoration (eyes, bats, cat eyes, core). [alpha] already includes the idle fade.
     */
    fun drawIdleDecoration(canvas: Canvas, rect: RectF, alpha: Float) {
        if (alpha <= 0.01f) return
        when (style.decoration) {
            Decoration.EYES -> drawEyes(canvas, rect, alpha)
            Decoration.BATS -> drawBats(canvas, rect, alpha)
            Decoration.CAT_EYES -> drawCatEyes(canvas, rect, alpha)
            Decoration.CORE -> drawCore(canvas, rect, alpha)
            else -> Unit
        }
    }

    /** Two eyes either side of the camera. */
    private fun drawEyes(canvas: Canvas, rect: RectF, alpha: Float) {
        val h = rect.height()
        val w = rect.width()
        val half = min(h * 0.34f, w * 0.15f) / 2f
        val cy = rect.centerY() + h * 0.02f
        val dx = w * 0.25f
        drawEye(canvas, rect.centerX() - dx, cy, half, mirror = false, color = EYE_RED, alpha = alpha)
        drawEye(canvas, rect.centerX() + dx, cy, half, mirror = true, color = EYE_PALE, alpha = alpha)
    }

    private fun drawEye(canvas: Canvas, x: Float, y: Float, half: Float, mirror: Boolean, color: Int, alpha: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(if (mirror) -half else half, half)
        eye.color = color
        eye.alpha = alpha255(alpha)
        canvas.drawPath(eyePath, eye)
        eye.color = Color.WHITE
        eye.alpha = alpha255(alpha * 0.8f)
        canvas.drawCircle(-0.25f, 0.08f, 0.14f, eye) // glint
        canvas.restore()
    }

    private fun decorColorOr(fallback: Int) = if (style.decorColor != 0) style.decorColor else fallback

    /** Two small bats either side of the camera. */
    private fun drawBats(canvas: Canvas, rect: RectF, alpha: Float) {
        val h = rect.height()
        val w = rect.width()
        val half = min(h * 0.40f, w * 0.13f)
        val cy = rect.centerY() + h * 0.02f
        val dx = w * 0.27f
        decor.color = decorColorOr(Color.WHITE)
        decor.alpha = alpha255(alpha)
        for (side in 0..1) {
            canvas.save()
            canvas.translate(rect.centerX() + if (side == 0) -dx else dx, cy)
            canvas.scale(half, half)
            canvas.drawPath(batPath, decor)
            canvas.restore()
        }
    }

    /** Two glowing almond eyes with slit pupils, tilted up at the outer corners. */
    private fun drawCatEyes(canvas: Canvas, rect: RectF, alpha: Float) {
        val h = rect.height()
        val w = rect.width()
        val half = min(h * 0.30f, w * 0.12f)
        val cy = rect.centerY() + h * 0.02f
        val dx = w * 0.26f
        val iris = decorColorOr(0xFF8CFF5A.toInt())
        for (side in 0..1) {
            canvas.save()
            canvas.translate(rect.centerX() + if (side == 0) -dx else dx, cy)
            canvas.rotate(if (side == 0) -12f else 12f)
            canvas.scale(half, half)
            decor.color = iris
            decor.alpha = alpha255(alpha)
            canvas.drawPath(almondPath, decor)
            decor.color = SkinStyle.BLACK
            decor.alpha = alpha255(alpha)
            tmp.set(-0.12f, -0.52f, 0.12f, 0.52f)
            canvas.drawOval(tmp, decor)
            decor.color = Color.WHITE
            decor.alpha = alpha255(alpha * 0.75f)
            canvas.drawCircle(-0.32f, -0.16f, 0.1f, decor)
            canvas.restore()
        }
    }

    /** A glowing power-core ring around the camera hole (the camera itself covers the middle). */
    private fun drawCore(canvas: Canvas, rect: RectF, alpha: Float) {
        val h = rect.height()
        val c = decorColorOr(0xFF9FF3FF.toInt())
        decorRing.color = c
        decorRing.strokeWidth = h * 0.07f
        decorRing.alpha = alpha255(alpha)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decorRing.setShadowLayer(h * 0.18f, 0f, 0f, c)
        canvas.drawCircle(rect.centerX(), rect.centerY(), h * 0.40f, decorRing)
        decorRing.clearShadowLayer()
        decorRing.strokeWidth = h * 0.03f
        decorRing.alpha = alpha255(alpha * 0.45f)
        canvas.drawCircle(rect.centerX(), rect.centerY(), h * 0.47f, decorRing)
    }

    /**
     * Faint lines inside the shape, behind the content: a web around the camera or armour seams.
     * Call with the canvas already clipped to the shape. [idle] 1 = idle (stronger), 0 = content.
     */
    fun drawPattern(canvas: Canvas, rect: RectF, radius: Float, alpha: Float, idle: Float) {
        val p = style.pattern
        if (p == Pattern.NONE || alpha <= 0.004f) return
        line.color = style.patternColor
        line.alpha = alpha255(alpha * (0.22f + 0.43f * idle))
        line.strokeWidth = 1.1f * density
        val cx = rect.centerX()
        val cy = rect.centerY()
        val w = rect.width()
        val h = rect.height()
        when (p) {
            Pattern.WEB -> {
                val reach = w
                for (i in WEB_COS.indices) {
                    canvas.drawLine(cx, cy, cx + WEB_COS[i] * reach, cy + WEB_SIN[i] * reach, line)
                }
                for (f in WEB_RINGS) {
                    val rw = w * f / 2f
                    val rh = h * f / 2f + h * 0.12f
                    tmp.set(cx - rw, cy - rh, cx + rw, cy + rh)
                    canvas.drawRoundRect(tmp, rh, rh, line)
                }
            }
            Pattern.PLATES -> {
                for (f in PLATE_X) {
                    canvas.drawLine(cx - w * f, rect.top, cx - w * f, rect.bottom, line)
                    canvas.drawLine(cx + w * f, rect.top, cx + w * f, rect.bottom, line)
                }
                val y = rect.top + h * 0.74f
                canvas.drawLine(cx - w * PLATE_X[1], y, cx - w * PLATE_X[0], y, line)
                canvas.drawLine(cx + w * PLATE_X[0], y, cx + w * PLATE_X[1], y, line)
            }
            Pattern.NONE -> Unit
        }
    }

    /** Crisp border on top of everything, inset by half its width so it stays on the shape. */
    fun drawBorder(canvas: Canvas, rect: RectF, radius: Float, alpha: Float, bubbleCx: Float, bubbleCy: Float, bubbleR: Float) {
        val s = style
        if (s.border == 0 || alpha <= 0.004f) return
        border.alpha = alpha255(alpha * (Color.alpha(s.border) / 255f))
        val inset = border.strokeWidth / 2f
        tmp.set(rect)
        tmp.inset(inset, inset)
        val r = (radius - inset).coerceAtLeast(0f)
        canvas.drawRoundRect(tmp, r, r, border)
        if (bubbleR > inset) canvas.drawCircle(bubbleCx, bubbleCy, bubbleR - inset, border)
    }

    /** Everything at once, for previews: a still island in [rect], idle or showing content. */
    fun drawStatic(canvas: Canvas, rect: RectF, radius: Float, idle: Boolean) {
        drawGlow(canvas, rect, radius, 1f, 0f, 0f, 0f)
        canvas.drawRoundRect(rect, radius, radius, prepareFill(rect, 1f))
        drawDrips(canvas, rect, radius, 1f)
        canvas.save()
        previewClip.rewind()
        previewClip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.clipPath(previewClip)
        drawPattern(canvas, rect, radius, 1f, if (idle) 1f else 0f)
        if (idle) drawIdleDecoration(canvas, rect, 1f)
        canvas.restore()
        drawBorder(canvas, rect, radius, 1f, 0f, 0f, 0f)
    }

    private companion object {
        const val GLOW_STRENGTH = 0.9f
        const val DRIP_MAX_UNIT_DP = 28f
        // Six drips along the flat bottom edge: position (0..1), width and length factors.
        val DRIP_X = floatArrayOf(0.06f, 0.22f, 0.38f, 0.55f, 0.72f, 0.9f)
        val DRIP_W = floatArrayOf(0.9f, 1.1f, 0.8f, 1.2f, 1.0f, 0.8f)
        val DRIP_LEN = floatArrayOf(0.55f, 1.0f, 0.4f, 1.25f, 0.7f, 0.35f)
        const val EYE_RED = 0xFFFF3B30.toInt()
        const val EYE_PALE = 0xFFDCD8E8.toInt()
        // Web: 12 spokes from the camera and three rings.
        val WEB_COS = FloatArray(12) { kotlin.math.cos(it * Math.PI / 6.0 + 0.26).toFloat() }
        val WEB_SIN = FloatArray(12) { kotlin.math.sin(it * Math.PI / 6.0 + 0.26).toFloat() }
        val WEB_RINGS = floatArrayOf(0.32f, 0.62f, 0.92f)
        // Armour seams: fractions of the width either side of the centre.
        val PLATE_X = floatArrayOf(0.17f, 0.36f)

        fun alpha255(a: Float) = (a.coerceIn(0f, 1f) * 255f).roundToInt()

        fun withAlpha(color: Int, a: Float): Int =
            (alpha255(a * (Color.alpha(color) / 255f)) shl 24) or (color and 0x00FFFFFF)

        fun mix(a: Int, b: Int): Int = Color.rgb(
            (Color.red(a) + Color.red(b)) / 2,
            (Color.green(a) + Color.green(b)) / 2,
            (Color.blue(a) + Color.blue(b)) / 2,
        )
    }
}
