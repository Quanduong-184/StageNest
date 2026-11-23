package com.cntn.cinemaseatmap.ui.legend

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.MockCinemaHallFactory
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.state.SeatDisplayState
import com.cntn.cinemaseatmap.ui.map.SeatGlyphPainter
import kotlin.math.min

/**
 * Small sample used in the legend and in bottom-sheet rows. It draws with the SAME
 * [SeatGlyphPainter] as the map, so the legend can never drift from what the map shows.
 */
class LegendSwatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class Kind { SEAT, FOCUSED_SEAT, AISLE, EXIT }

    private val painter = SeatGlyphPainter(context)
    private val glyph = RectF()
    private val aislePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.map_aisle) }
    private val aisleLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.map_aisle_line)
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    private val aisleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.map_aisle_line)
    }
    private val exitPaint =Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.map_exit) }

    private var kind = Kind.SEAT
    private var seatType = SeatType.STANDARD
    private var displayState = SeatDisplayState.AVAILABLE
    private var dimmed = false

    fun bindSeat(type: SeatType, state: SeatDisplayState, dimmed: Boolean = false, focused: Boolean = false) {
        val newKind = if (focused) Kind.FOCUSED_SEAT else Kind.SEAT
        if (kind == newKind && seatType == type && displayState == state && this.dimmed == dimmed) return
        kind = newKind
        seatType = type
        displayState = state
        this.dimmed = dimmed
        invalidate()
    }

    fun bindStructure(structureKind: Kind) {
        if (kind == structureKind) return
        kind = structureKind
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val seatSize = MockCinemaHallFactory.SEAT_SIZE
        val glyphWidth = when (kind) {
            Kind.SEAT, Kind.FOCUSED_SEAT ->
                if (seatType == SeatType.COUPLE) seatSize * 2 + MockCinemaHallFactory.SEAT_GAP else seatSize
            Kind.AISLE, Kind.EXIT -> seatSize * 1.6f
        }
        val glyphHeight = if (kind == Kind.AISLE || kind == Kind.EXIT) seatSize * 0.75f else seatSize
        val margin = if (kind == Kind.FOCUSED_SEAT) 9f else 2f
        val scale = min(width / (glyphWidth + 2 * margin), height / (glyphHeight + 2 * margin))
        if (scale <= 0f) return

        canvas.save()
        canvas.translate((width - glyphWidth * scale) / 2f, (height - glyphHeight * scale) / 2f)
        canvas.scale(scale, scale)
        glyph.set(0f, 0f, glyphWidth, glyphHeight)
        when (kind) {
            Kind.SEAT -> painter.drawSeat(canvas, glyph, seatType, displayState, dimmed, null)
            Kind.FOCUSED_SEAT -> {
                painter.drawSeat(canvas, glyph, seatType, displayState, dimmed, null)
                painter.drawFocusRing(canvas, glyph, 0f)
            }
            Kind.AISLE -> {
                canvas.drawRoundRect(glyph, 6f, 6f, aislePaint)
                canvas.drawRoundRect(glyph, 6f, 6f, aisleBorderPaint)
                canvas.drawLine(4f, glyph.centerY(), glyph.right - 4f, glyph.centerY(), aisleLinePaint)
            }
            Kind.EXIT -> canvas.drawRoundRect(glyph, 5f, 5f, exitPaint)
        }
        canvas.restore()
    }
}
