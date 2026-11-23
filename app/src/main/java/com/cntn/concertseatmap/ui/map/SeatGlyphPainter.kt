package com.cntn.concertseatmap.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.state.SeatDisplayState

/**
 * Draws ONE position glyph in world units. Shared by the map renderer and the legend, so the
 * legend always looks exactly like the map. All Paint/Path objects are created once here.
 *
 * Visual language (colour + shape + icon, readable without colour vision):
 *  - AVAILABLE : solid tier colour (dot = seat, rounded square = standing tile)
 *  - SELECTED  : white with a dark check mark and a brand-coloured halo
 *  - BOOKED    : dark grey, small "×" when zoomed in
 *  - LOCKED    : hollow with a dashed outline, padlock when zoomed in
 *  - filtered out: same glyph at low opacity
 */
class SeatGlyphPainter(private val context: Context) {

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    private val tierColors = IntArray(Tier.entries.size) { color(tierColorRes(Tier.entries[it])) }
    private val selectedColor = color(R.color.seat_selected)
    private val selectedMark = color(R.color.seat_selected_mark)
    private val labelOnTier = color(R.color.seat_label_on_tier)
    private val bookedColor = color(R.color.seat_booked)
    private val bookedMark = color(R.color.seat_booked_mark)
    private val lockedFill = color(R.color.seat_locked_fill)
    private val lockedStroke = color(R.color.seat_locked_stroke)
    private val brand = color(R.color.cs_brand)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
        pathEffect = DashPathEffect(floatArrayOf(3f, 2.2f), 0f)
    }
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold)
        textSize = 8.5f
    }
    private val textCenterOffset = -(text.fontMetrics.ascent + text.fontMetrics.descent) / 2f
    private val focus = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = brand
    }

    // Icons defined in a unit box [-1, 1]; scaled to the glyph at draw time.
    private val checkPath = Path().apply { moveTo(-0.55f, 0.02f); lineTo(-0.15f, 0.42f); lineTo(0.6f, -0.4f) }
    private val crossPath = Path().apply {
        moveTo(-0.42f, -0.42f); lineTo(0.42f, 0.42f)
        moveTo(0.42f, -0.42f); lineTo(-0.42f, 0.42f)
    }
    private val lockShackle = Path().apply {
        moveTo(-0.32f, -0.05f); lineTo(-0.32f, -0.32f)
        cubicTo(-0.32f, -0.78f, 0.32f, -0.78f, 0.32f, -0.32f); lineTo(0.32f, -0.05f)
    }
    private val lockBody = RectF(-0.5f, -0.08f, 0.5f, 0.6f)
    private val box = RectF()

    /**
     * @param detail level of detail chosen by the caller from the on-screen size:
     *               0 = colour only, 1 = + state icons, 2 = + position numbers.
     */
    fun drawSeat(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        shape: SeatShape,
        tier: Tier,
        state: SeatDisplayState,
        dimmed: Boolean,
        label: String?,
        detail: Int,
    ) {
        val alpha = when {
            !dimmed -> 1f
            state == SeatDisplayState.SELECTED -> DIMMED_SELECTED_ALPHA
            else -> DIMMED_ALPHA
        }
        val half = size / 2f
        when (state) {
            SeatDisplayState.AVAILABLE -> {
                fill.color = withAlpha(tierColors[tier.ordinal], alpha)
                drawShape(canvas, shape, cx, cy, half, fill)
                if (detail >= 2 && label != null) {
                    text.color = withAlpha(labelOnTier, alpha)
                    canvas.drawText(label, cx, cy + textCenterOffset, text)
                }
            }

            SeatDisplayState.SELECTED -> {
                stroke.color = withAlpha(brand, alpha)
                stroke.strokeWidth = 2.2f
                drawShape(canvas, shape, cx, cy, half + 2.6f, stroke)
                fill.color = withAlpha(selectedColor, alpha)
                drawShape(canvas, shape, cx, cy, half, fill)
                mark.color = withAlpha(selectedMark, alpha)
                mark.strokeWidth = 0.26f
                drawIcon(canvas, checkPath, cx, cy, half * 0.95f)
            }

            SeatDisplayState.BOOKED -> {
                fill.color = withAlpha(bookedColor, alpha)
                drawShape(canvas, shape, cx, cy, half, fill)
                if (detail >= 1) {
                    mark.color = withAlpha(bookedMark, alpha)
                    mark.strokeWidth = 0.2f
                    drawIcon(canvas, crossPath, cx, cy, half * 0.8f)
                }
            }

            SeatDisplayState.LOCKED -> {
                fill.color = withAlpha(lockedFill, alpha)
                drawShape(canvas, shape, cx, cy, half, fill)
                dashed.color = withAlpha(lockedStroke, alpha)
                drawShape(canvas, shape, cx, cy, half - 0.7f, dashed)
                if (detail >= 1) {
                    mark.color = withAlpha(lockedStroke, alpha)
                    mark.strokeWidth = 0.16f
                    canvas.save()
                    canvas.translate(cx, cy + half * 0.08f)
                    canvas.scale(half * 0.75f, half * 0.75f)
                    canvas.drawPath(lockShackle, mark)
                    fill.color = mark.color
                    canvas.drawRoundRect(lockBody, 0.12f, 0.12f, fill)
                    canvas.restore()
                }
            }
        }
    }

    /** Ring around the position shown in the bottom sheet. [pulse] in 0..1. */
    fun drawFocusRing(canvas: Canvas, cx: Float, cy: Float, size: Float, shape: SeatShape, pulse: Float) {
        val grow = 5f + 4f * pulse
        focus.strokeWidth = 2.2f + 1.2f * pulse
        focus.alpha = (255 * (1f - 0.5f * pulse)).toInt()
        drawShape(canvas, shape, cx, cy, size / 2f + grow, focus)
    }

    private fun drawShape(canvas: Canvas, shape: SeatShape, cx: Float, cy: Float, half: Float, paint: Paint) {
        when (shape) {
            SeatShape.DOT -> canvas.drawCircle(cx, cy, half, paint)
            SeatShape.TILE -> {
                box.set(cx - half, cy - half, cx + half, cy + half)
                val r = half * 0.42f
                canvas.drawRoundRect(box, r, r, paint)
            }
        }
    }

    private fun drawIcon(canvas: Canvas, icon: Path, cx: Float, cy: Float, scale: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.drawPath(icon, mark)
        canvas.restore()
    }

    companion object {
        const val DIMMED_ALPHA = 0.13f
        const val DIMMED_SELECTED_ALPHA = 0.5f

        fun tierColorRes(tier: Tier): Int = when (tier) {
            Tier.FANZONE -> R.color.tier_fanzone
            Tier.GA1 -> R.color.tier_ga1
            Tier.GA2 -> R.color.tier_ga2
            Tier.SVIP -> R.color.tier_svip
            Tier.VIP -> R.color.tier_vip
            Tier.CAT1 -> R.color.tier_cat1
            Tier.CAT2 -> R.color.tier_cat2
        }

        fun withAlpha(color: Int, alphaFactor: Float): Int {
            val a = ((color ushr 24) * alphaFactor).toInt().coerceIn(0, 255)
            return (color and 0x00FFFFFF) or (a shl 24)
        }
    }
}
