package com.cntn.concertseatmap.ui.legend

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.MockVenueFactory
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.ui.map.SeatGlyphPainter
import kotlin.math.min

/**
 * Small sample used in the legend and in bottom-sheet rows. Positions are drawn with the SAME
 * [SeatGlyphPainter] as the map, so the legend can never drift from what the map shows.
 */
class LegendSwatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class Kind { SEAT, FOCUSED_SEAT, GATE, CONCOURSE, CLOSED, SOLD_OUT, STAGE }

    private val painter = SeatGlyphPainter(context)
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val box = RectF()

    private var kind = Kind.SEAT
    private var tier = Tier.SVIP
    private var shape = SeatShape.DOT
    private var displayState = SeatDisplayState.AVAILABLE
    private var dimmed = false

    fun bindSeat(
        tier: Tier,
        state: SeatDisplayState,
        shape: SeatShape = SeatShape.DOT,
        dimmed: Boolean = false,
        focused: Boolean = false,
    ) {
        val newKind = if (focused) Kind.FOCUSED_SEAT else Kind.SEAT
        if (kind == newKind && this.tier == tier && displayState == state && this.shape == shape && this.dimmed == dimmed) return
        kind = newKind
        this.tier = tier
        this.shape = shape
        displayState = state
        this.dimmed = dimmed
        invalidate()
    }

    fun bindStructure(structure: Kind) {
        if (kind == structure) return
        kind = structure
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        when (kind) {
            Kind.SEAT, Kind.FOCUSED_SEAT -> {
                val size = MockVenueFactory.DOT_SIZE
                val needed = if (kind == Kind.FOCUSED_SEAT) size + 22f else size + 7f
                val scale = min(w, h) / needed
                canvas.save()
                canvas.translate(w / 2f, h / 2f)
                canvas.scale(scale, scale)
                painter.drawSeat(canvas, 0f, 0f, size, shape, tier, displayState, dimmed, null, detail = 1)
                if (kind == Kind.FOCUSED_SEAT) painter.drawFocusRing(canvas, 0f, 0f, size, shape, 0f)
                canvas.restore()
            }
            Kind.GATE -> {
                box.set(1f, h * 0.22f, w - 1f, h * 0.78f)
                boxPaint.color = SeatGlyphPainter.withAlpha(color(R.color.map_gate), 0.18f)
                strokePaint.color = color(R.color.map_gate)
                canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, boxPaint)
                canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, strokePaint)
            }
            Kind.CONCOURSE, Kind.CLOSED, Kind.SOLD_OUT -> {
                box.set(1f, h * 0.2f, w - 1f, h * 0.8f)
                boxPaint.color = color(
                    when (kind) {
                        Kind.CLOSED -> R.color.map_closed
                        Kind.SOLD_OUT -> R.color.seat_booked
                        else -> R.color.map_concourse
                    },
                )
                strokePaint.color = color(R.color.map_wall_stroke)
                canvas.drawRoundRect(box, 4f, 4f, boxPaint)
                canvas.drawRoundRect(box, 4f, 4f, strokePaint)
            }
            Kind.STAGE -> {
                box.set(1f, h * 0.22f, w - 1f, h * 0.78f)
                canvas.drawRoundRect(box, 4f, 4f, stagePaint)
            }
        }
    }

    private val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        stagePaint.shader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            color(R.color.map_stage_start), color(R.color.map_stage_end), Shader.TileMode.CLAMP,
        )
    }

    private fun color(id: Int) = ContextCompat.getColor(context, id)
}
