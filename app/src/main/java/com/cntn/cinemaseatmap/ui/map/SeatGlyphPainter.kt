package com.cntn.cinemaseatmap.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.state.SeatDisplayState

/**
 * Draws ONE seat glyph in world units. Shared by the map renderer and the legend swatches,
 * so the legend always looks exactly like the map.
 *
 * All Paint/Path objects are created once here; drawSeat() allocates nothing.
 *
 * Visual encoding (colour + shape + icon, so states differ even without colour vision):
 *  - AVAILABLE : solid fill by seat type, darker backrest band, seat number when zoomed in
 *  - SELECTED  : green fill, thick white border, check mark
 *  - BOOKED    : dark grey fill, X mark
 *  - LOCKED    : almost transparent fill, dashed border, padlock icon
 *  - filtered out (dimmed): same glyph at low opacity
 */
class SeatGlyphPainter(private val context: Context) {

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    private val typeColors = intArrayOf(
        color(R.color.seat_standard),
        color(R.color.seat_vip),
        color(R.color.seat_couple),
    )
    private val typeBackrestColors = IntArray(typeColors.size) { darken(typeColors[it], 0.72f) }
    private val selectedColor = color(R.color.seat_selected)
    private val selectedBackrest = darken(selectedColor, 0.75f)
    private val selectedBorder = color(R.color.seat_selected_border)
    private val bookedColor = color(R.color.seat_booked)
    private val bookedMarkColor = color(R.color.seat_booked_mark)
    private val lockedBorderColor = color(R.color.seat_locked_border)
    private val textColor = color(R.color.seat_text)
    private val focusColor = color(R.color.seat_focus)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
    }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 12f
    }
    private val textBaselineOffset = -(textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2f
    private val focusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = focusColor
    }

    // Icons in a local 16x16 box centred on (0, 0).
    private val checkPath = Path().apply {
        moveTo(-6f, 0.5f); lineTo(-2f, 4.5f); lineTo(6.5f, -4.5f)
    }
    private val crossPath = Path().apply {
        moveTo(-5f, -5f); lineTo(5f, 5f)
        moveTo(5f, -5f); lineTo(-5f, 5f)
    }
    private val lockShacklePath = Path().apply {
        moveTo(-3.5f, -1f); lineTo(-3.5f, -4f)
        cubicTo(-3.5f, -8.5f, 3.5f, -8.5f, 3.5f, -4f)
        lineTo(3.5f, -1f)
    }
    private val lockBody = RectF(-5.5f, -1f, 5.5f, 6.5f)
    private val backrest = RectF()
    private val ringRect = RectF()

    fun drawSeat(
        canvas: Canvas,
        rect: RectF,
        type: SeatType,
        state: SeatDisplayState,
        dimmed: Boolean,
        label: String?,
    ) {
        val alpha = when {
            !dimmed -> 1f
            state == SeatDisplayState.SELECTED -> DIMMED_SELECTED_ALPHA
            else -> DIMMED_ALPHA
        }
        val radius = SEAT_CORNER
        backrest.set(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.28f)

        when (state) {
            SeatDisplayState.AVAILABLE -> {
                fillPaint.color = withAlpha(typeColors[type.ordinal], alpha)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                fillPaint.color = withAlpha(typeBackrestColors[type.ordinal], alpha)
                canvas.drawRoundRect(backrest, radius, radius, fillPaint)
                if (label != null) {
                    textPaint.color = withAlpha(textColor, alpha)
                    canvas.drawText(label, rect.centerX(), rect.centerY() + 2f + textBaselineOffset, textPaint)
                }
            }

            SeatDisplayState.SELECTED -> {
                fillPaint.color = withAlpha(selectedColor, alpha)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                fillPaint.color = withAlpha(selectedBackrest, alpha)
                canvas.drawRoundRect(backrest, radius, radius, fillPaint)
                borderPaint.color = withAlpha(selectedBorder, alpha)
                borderPaint.strokeWidth = 2.6f
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
                markPaint.color = withAlpha(selectedBorder, alpha)
                markPaint.strokeWidth = 3f
                drawIcon(canvas, rect, checkPath)
            }

            SeatDisplayState.BOOKED -> {
                fillPaint.color = withAlpha(bookedColor, alpha)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                markPaint.color = withAlpha(bookedMarkColor, alpha)
                markPaint.strokeWidth = 2.4f
                drawIcon(canvas, rect, crossPath)
            }

            SeatDisplayState.LOCKED -> {
                fillPaint.color = withAlpha(typeColors[type.ordinal], alpha * 0.16f)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                dashedPaint.color = withAlpha(lockedBorderColor, alpha)
                canvas.drawRoundRect(rect, radius, radius, dashedPaint)
                markPaint.color = withAlpha(lockedBorderColor, alpha)
                markPaint.strokeWidth = 1.8f
                canvas.save()
                canvas.translate(rect.centerX(), rect.centerY() + 1f)
                canvas.drawPath(lockShacklePath, markPaint)
                fillPaint.color = markPaint.color
                canvas.drawRoundRect(lockBody, 1.5f, 1.5f, fillPaint)
                canvas.restore()
            }
        }
    }

    /** Pulsing ring around the seat currently shown in the bottom sheet. [pulse] in 0..1. */
    fun drawFocusRing(canvas: Canvas, rect: RectF, pulse: Float) {
        val grow = 4f + 3f * pulse
        ringRect.set(rect.left - grow, rect.top - grow, rect.right + grow, rect.bottom + grow)
        focusPaint.strokeWidth = 2.5f + 1.5f * pulse
        focusPaint.alpha = (255 * (1f - 0.45f * pulse)).toInt()
        canvas.drawRoundRect(ringRect, SEAT_CORNER + grow, SEAT_CORNER + grow, focusPaint)
    }

    private fun drawIcon(canvas: Canvas, rect: RectF, icon: Path) {
        canvas.save()
        canvas.translate(rect.centerX(), rect.centerY() + 2f)
        canvas.drawPath(icon, markPaint)
        canvas.restore()
    }

    companion object {
        const val SEAT_CORNER = 6f
        const val DIMMED_ALPHA = 0.16f
        const val DIMMED_SELECTED_ALPHA = 0.5f

        fun withAlpha(color: Int, alphaFactor: Float): Int {
            val a = ((color ushr 24) * alphaFactor).toInt().coerceIn(0, 255)
            return (color and 0x00FFFFFF) or (a shl 24)
        }

        private fun darken(color: Int, factor: Float): Int {
            val r = (((color shr 16) and 0xFF) * factor).toInt()
            val g = (((color shr 8) and 0xFF) * factor).toInt()
            val b = ((color and 0xFF) * factor).toInt()
            return (color and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
    }
}
