package com.cntn.cinemaseatmap.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.model.CinemaHall
import com.cntn.cinemaseatmap.data.model.LabelKind
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.data.model.WorldRect

/**
 * Draws the whole hall in WORLD coordinates (the caller has already applied the camera
 * transform to the canvas).
 *
 * Performance rules applied here:
 *  - every Paint / Path / RectF / Shader is created once (constructor or [setHall]), never in draw();
 *  - geometry is converted from the data model to RectF once per hall ([setHall]);
 *  - seats outside the visible world rectangle are skipped (culling);
 *  - seat numbers are only drawn when seats are big enough on screen (level of detail).
 */
class SeatMapRenderer(private val context: Context) {

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    val seatPainter = SeatGlyphPainter(context)

    private val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.map_floor) }
    private val zoneFillPaints = arrayOf(R.color.seat_standard, R.color.seat_vip, R.color.seat_couple).map { id ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SeatGlyphPainter.withAlpha(color(id), 0.10f) }
    }
    private val zoneStrokePaints = arrayOf(R.color.seat_standard, R.color.seat_vip, R.color.seat_couple).map { id ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = SeatGlyphPainter.withAlpha(color(id), 0.45f)
        }
    }
    private val aislePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.map_aisle) }
    private val aisleLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = color(R.color.map_aisle_line)
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        color = color(R.color.map_screen)
    }
    private val screenGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val exitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.map_exit) }

    private val labelPaints = mapOf(
        LabelKind.SCREEN to textPaint(13f, color(R.color.map_screen), spacing = 0.4f),
        LabelKind.ZONE to textPaint(14f, color(R.color.map_zone_label), spacing = 0.08f),
        LabelKind.ROW to textPaint(15f, color(R.color.map_label)),
        LabelKind.EXIT to textPaint(11f, color(R.color.seat_text)),
    )

    // ---- Geometry prepared once per hall --------------------------------------------------
    private var floorRect = RectF()
    private var zoneRects: Array<RectF> = emptyArray()
    private var zoneTypes: Array<SeatType> = emptyArray()
    private var aisleRects: Array<RectF> = emptyArray()
    private var exitRects: Array<RectF> = emptyArray()
    private val screenPath = Path()
    private val screenGlowPath = Path()
    private var seatRects: Array<RectF> = emptyArray()
    private var seatTypes: Array<SeatType> = emptyArray()
    private var seatLabels: Array<String> = emptyArray()
    private var labelTexts: Array<String> = emptyArray()
    private var labelX = FloatArray(0)
    private var labelBaseline = FloatArray(0)
    private var labelPaintOf: Array<Paint> = emptyArray()

    fun setHall(hall: CinemaHall) {
        floorRect = hall.bounds.toRectF()
        zoneRects = hall.zones.map { it.bounds.toRectF() }.toTypedArray()
        zoneTypes = hall.zones.map { it.type }.toTypedArray()
        aisleRects = hall.aisles.map { it.toRectF() }.toTypedArray()
        exitRects = hall.exits.map { it.toRectF() }.toTypedArray()

        seatRects = hall.seats.map { it.bounds.toRectF() }.toTypedArray()
        seatTypes = hall.seats.map { it.type }.toTypedArray()
        seatLabels = hall.seats.map { if (it.type == SeatType.COUPLE) it.id else it.number.toString() }.toTypedArray()

        labelTexts = hall.labels.map { it.text }.toTypedArray()
        labelX = hall.labels.map { it.x }.toFloatArray()
        labelPaintOf = hall.labels.map { labelPaints.getValue(it.kind) }.toTypedArray()
        labelBaseline = hall.labels.mapIndexed { i, label ->
            val fm = labelPaintOf[i].fontMetrics
            label.y - (fm.ascent + fm.descent) / 2f
        }.toFloatArray()

        // Curved screen + soft projection light.
        val s = hall.screen
        screenPath.reset()
        screenPath.moveTo(s.left, s.bottom)
        screenPath.quadTo(s.centerX, s.top - 6f, s.right, s.bottom)
        screenGlowPath.reset()
        screenGlowPath.moveTo(s.left, s.bottom)
        screenGlowPath.quadTo(s.centerX, s.top - 6f, s.right, s.bottom)
        screenGlowPath.lineTo(s.right + 40f, s.bottom + 110f)
        screenGlowPath.lineTo(s.left - 40f, s.bottom + 110f)
        screenGlowPath.close()
        val glow = color(R.color.map_screen)
        screenGlowPaint.shader = LinearGradient(
            0f, s.top, 0f, s.bottom + 110f,
            SeatGlyphPainter.withAlpha(glow, 0.22f), SeatGlyphPainter.withAlpha(glow, 0f),
            Shader.TileMode.CLAMP,
        )
    }

    /**
     * @param visibleWorld the part of the world currently on screen, used for culling.
     * @param showSeatLabels level-of-detail switch decided by the view from the current zoom.
     */
    fun draw(
        canvas: Canvas,
        snapshot: SeatRenderSnapshot,
        visibleWorld: RectF,
        showSeatLabels: Boolean,
        pulse: Float,
    ) {
        canvas.drawRoundRect(floorRect, 24f, 24f, floorPaint)

        for (i in zoneRects.indices) {
            canvas.drawRoundRect(zoneRects[i], 14f, 14f, zoneFillPaints[zoneTypes[i].ordinal])
            canvas.drawRoundRect(zoneRects[i], 14f, 14f, zoneStrokePaints[zoneTypes[i].ordinal])
        }
        for (aisle in aisleRects) {
            canvas.drawRoundRect(aisle, 8f, 8f, aislePaint)
            if (aisle.height() > aisle.width()) {
                canvas.drawLine(aisle.centerX(), aisle.top + 8f, aisle.centerX(), aisle.bottom - 8f, aisleLinePaint)
            } else {
                canvas.drawLine(aisle.left + 8f, aisle.centerY(), aisle.right - 8f, aisle.centerY(), aisleLinePaint)
            }
        }

        canvas.drawPath(screenGlowPath, screenGlowPaint)
        canvas.drawPath(screenPath, screenPaint)
        for (exit in exitRects) canvas.drawRoundRect(exit, 5f, 5f, exitPaint)

        for (i in labelTexts.indices) {
            canvas.drawText(labelTexts[i], labelX[i], labelBaseline[i], labelPaintOf[i])
        }

        for (i in seatRects.indices) {
            val rect = seatRects[i]
            if (!rect.intersects(visibleWorld.left, visibleWorld.top, visibleWorld.right, visibleWorld.bottom)) continue
            seatPainter.drawSeat(
                canvas,
                rect,
                seatTypes[i],
                snapshot.displayStates[i],
                snapshot.dimmed[i],
                if (showSeatLabels) seatLabels[i] else null,
            )
        }

        val focused = snapshot.focusedIndex
        if (focused in seatRects.indices) seatPainter.drawFocusRing(canvas, seatRects[focused], pulse)
    }

    private fun textPaint(size: Float, textColor: Int, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = size
        color = textColor
        letterSpacing = spacing
    }

    private fun WorldRect.toRectF() = RectF(left, top, right, bottom)
}
