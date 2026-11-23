package com.cntn.concertseatmap.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.Tier

/**
 * Level 2 — the seat plan of ONE section (150–250 positions): stage marker, row letters on
 * both sides, every seat / standing spot with its state.
 *
 * Geometry is copied to flat arrays once in [setSection]; [draw] allocates nothing, skips
 * positions outside the visible area (culling) and adds icons / numbers only when zoomed in.
 */
class SectionRenderer(private val context: Context) {

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    val seatPainter = SeatGlyphPainter(context)

    private val plateFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val plateStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f }
    // Shader paint needs an opaque base colour: the paint alpha also applies to the shader.
    private val markerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val markerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold)
        textSize = 13f
        letterSpacing = 0.3f
        color = color(R.color.cs_text)
    }
    private val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_semibold)
        textSize = 12f
        color = color(R.color.cs_text_subtle)
    }

    private var sectionCode: String? = null
    private val plate = RectF()
    private val marker = RectF()
    private var markerBaseline = 0f
    private var rowX = FloatArray(0)
    private var rowBaseline = FloatArray(0)
    private var rowTexts: Array<String> = emptyArray()
    private var seatX = FloatArray(0)
    private var seatY = FloatArray(0)
    private var seatSize = FloatArray(0)
    private var seatLabels: Array<String> = emptyArray()
    private var shape = SeatShape.DOT
    private var tier = Tier.SVIP

    val currentCode: String? get() = sectionCode

    fun setSection(section: Section) {
        if (section.code == sectionCode) return
        sectionCode = section.code
        tier = section.tier
        shape = section.seats.first().shape
        val seats = section.seats
        seatX = FloatArray(seats.size) { seats[it].cx }
        seatY = FloatArray(seats.size) { seats[it].cy }
        seatSize = FloatArray(seats.size) { seats[it].size }
        seatLabels = Array(seats.size) { seats[it].number.toString() }

        val rfm = rowText.fontMetrics
        rowTexts = section.rowLabels.map { it.text }.toTypedArray()
        rowX = FloatArray(section.rowLabels.size) { section.rowLabels[it].x }
        rowBaseline = FloatArray(section.rowLabels.size) { section.rowLabels[it].y - (rfm.ascent + rfm.descent) / 2f }

        val m = section.stageMarker
        marker.set(m.left, m.top, m.right, m.bottom)
        val mfm = markerText.fontMetrics
        markerBaseline = marker.centerY() - (mfm.ascent + mfm.descent) / 2f
        markerFill.shader = LinearGradient(
            marker.left, 0f, marker.right, 0f,
            color(R.color.map_stage_start), color(R.color.map_stage_end), Shader.TileMode.CLAMP,
        )

        // Soft plate behind the positions, tinted with the tier colour.
        val pad = 14f
        plate.set(
            seats.minOf { it.cx - it.size / 2 } - pad - 30f, seats.minOf { it.cy - it.size / 2 } - pad,
            seats.maxOf { it.cx + it.size / 2 } + pad + 30f, seats.maxOf { it.cy + it.size / 2 } + pad,
        )
        val tierColor = color(SeatGlyphPainter.tierColorRes(section.tier))
        plateFill.color = SeatGlyphPainter.withAlpha(tierColor, 0.06f)
        plateStroke.color = SeatGlyphPainter.withAlpha(tierColor, 0.25f)
    }

    fun draw(canvas: Canvas, snapshot: SectionSnapshot, visibleWorld: RectF, detail: Int, pulse: Float) {
        canvas.drawRoundRect(plate, 24f, 24f, plateFill)
        canvas.drawRoundRect(plate, 24f, 24f, plateStroke)
        canvas.drawRoundRect(marker, marker.height() / 2f, marker.height() / 2f, markerFill)
        canvas.drawText(STAGE_LABEL, marker.centerX(), markerBaseline, markerText)
        for (i in rowTexts.indices) canvas.drawText(rowTexts[i], rowX[i], rowBaseline[i], rowText)

        val states = snapshot.displayStates
        val dimmed = snapshot.dimmed
        for (i in seatX.indices) {
            val half = seatSize[i] / 2f
            val x = seatX[i]
            val y = seatY[i]
            if (x + half < visibleWorld.left || x - half > visibleWorld.right ||
                y + half < visibleWorld.top || y - half > visibleWorld.bottom
            ) continue
            seatPainter.drawSeat(canvas, x, y, seatSize[i], shape, tier, states[i], dimmed[i], seatLabels[i], detail)
        }
        val f = snapshot.focusedIndex
        if (f in seatX.indices) seatPainter.drawFocusRing(canvas, seatX[f], seatY[f], seatSize[f], shape, pulse)
    }

    private companion object {
        const val STAGE_LABEL = "SÂN KHẤU"
    }
}
