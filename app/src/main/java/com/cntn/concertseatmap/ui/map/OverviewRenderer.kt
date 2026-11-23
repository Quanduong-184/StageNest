package com.cntn.concertseatmap.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.MockVenueFactory
import com.cntn.concertseatmap.data.model.Point
import com.cntn.concertseatmap.data.model.StadiumTrack
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.data.model.Venue
import com.cntn.concertseatmap.data.model.WorldRect
import com.cntn.concertseatmap.data.model.ZoneLabel
import com.cntn.concertseatmap.data.model.ZoneShape
import kotlin.math.hypot

/**
 * Level 1 — the stadium overview. Each ticketed section is ONE tappable shape filled with its
 * tier colour, labelled with its name and live availability ("còn 102"); sections that contain
 * selected tickets get a white badge. Individual seats are not drawn at this level.
 *
 * Paths, shaders and text paths are built once in [setVenue]; per-state strings are built in
 * [setSnapshot] (only when the state changes), so [draw] allocates nothing.
 */
class OverviewRenderer(private val context: Context) {

    private fun color(id: Int) = ContextCompat.getColor(context, id)
    private fun font(id: Int): Typeface? = ResourcesCompat.getFont(context, id)

    private val tierColors = IntArray(Tier.entries.size) { color(SeatGlyphPainter.tierColorRes(Tier.entries[it])) }

    private val wallFill = fill(color(R.color.map_wall))
    private val wallStroke = stroke(color(R.color.map_wall_stroke), 1.5f)
    private val concourseFill = fill(color(R.color.map_concourse))
    private val fieldFill = fill(color(R.color.map_field))
    private val fieldStroke = stroke(color(R.color.map_field_stroke), 1.5f)
    private val closedFill = fill(color(R.color.map_closed))
    private val closedStroke = stroke(color(R.color.map_wall_stroke), 1.2f)
    private val sectionFill = fill(Color.BLACK)
    private val sectionStroke = stroke(Color.BLACK, 1.4f)
    private val highlightStroke = stroke(color(R.color.cs_brand), 3.5f)
    // Shader paints need an opaque base colour: the paint alpha also applies to the shader.
    private val stageFill = fill(Color.BLACK)
    private val stageGlow = fill(Color.BLACK)
    private val ledFill = fill(Color.BLACK)
    private val fohStroke = stroke(color(R.color.cs_outline), 1.2f)
    private val gateFill = fill(SeatGlyphPainter.withAlpha(color(R.color.map_gate), 0.18f))
    private val gateStroke = stroke(color(R.color.map_gate), 1.2f)
    private val badgeFill = fill(color(R.color.seat_selected))
    private val badgeRing = stroke(color(R.color.cs_brand), 2.4f)

    private val onTierText = color(R.color.seat_label_on_tier)
    private val soldOutFill = color(R.color.seat_booked)
    private val mutedText = color(R.color.cs_text_muted)

    private val stageText = text(R.font.be_vietnam_pro_bold, 14f, color(R.color.cs_text), 0.32f)
    private val smallText = text(R.font.be_vietnam_pro_semibold, 9f, mutedText, 0.15f)
    private val gateText = text(R.font.be_vietnam_pro_bold, 8.5f, color(R.color.map_gate), 0.08f)
    private val nameText = text(R.font.be_vietnam_pro_bold, 13.5f, onTierText, 0.1f)
    private val infoText = text(R.font.be_vietnam_pro_semibold, 10.5f, onTierText, 0.02f)
    private val closedText = text(R.font.be_vietnam_pro_semibold, 9.5f, color(R.color.map_closed_label), 0.16f)
    private val badgeText = text(R.font.be_vietnam_pro_bold, 11f, color(R.color.seat_selected_mark), 0f)

    // ---- geometry built once ------------------------------------------------------------------
    private val wallPath = Path()
    private val concoursePath = Path()
    private val fieldPath = Path()
    private var closedPaths: List<Path> = emptyList()
    private var closedLabels: List<CurvedText> = emptyList()

    private class CurvedText(val path: Path, val length: Float)

    private class SectionDraw(
        val path: Path,
        val tierColor: Int,
        val nameAlong: CurvedText?,
        val infoAlong: CurvedText?,
        val centerX: Float,
        val centerY: Float,
        val badgeX: Float,
        val badgeY: Float,
        val name: String,
    )

    private var sections: List<SectionDraw> = emptyList()
    private var stageRect = RectF()
    private var runwayRect = RectF()
    private var ledRects: List<RectF> = emptyList()
    private var fohRect = RectF()
    private var gateRects: List<RectF> = emptyList()
    private var gateNames: List<String> = emptyList()
    private var bStage = floatArrayOf(0f, 0f, 0f)
    private var glow = floatArrayOf(0f, 0f, 0f)

    // ---- per-state data (rebuilt in setSnapshot) ------------------------------------------------
    private var infoStrings: Array<String> = emptyArray()
    private var snapshot: OverviewSnapshot? = null
    private var soldOutLabel = ""
    private var availableFormat = ""

    fun setVenue(venue: Venue) {
        val track = venue.track
        loop(wallPath, track, venue.wallRadius)
        concoursePath.reset()
        concoursePath.fillType = Path.FillType.EVEN_ODD
        addLoop(concoursePath, track, venue.concourseOuter)
        addLoop(concoursePath, track, venue.concourseInner)
        loop(fieldPath, track, venue.fieldRadius)

        closedPaths = venue.closedZones.map { shapePath(track, it.shape) }
        closedLabels = venue.closedZones.mapNotNull { zone ->
            (zone.label as? ZoneLabel.Along)?.let { curved(track, it.radius, it.p0, it.p1) }
        }
        closedNames = venue.closedZones.map { it.name.uppercase() }

        sections = venue.sections.map { section ->
            val shape = section.overviewShape
            val path = shapePath(track, shape)
            when (shape) {
                is ZoneShape.Band -> {
                    val label = section.overviewLabel as ZoneLabel.Along
                    val mid = (shape.p0 + shape.p1) / 2f
                    val badge = track.point(shape.innerRadius - 16f, mid)
                    SectionDraw(
                        path, tierColors[section.tier.ordinal],
                        nameAlong = curved(track, label.radius, shape.p0, shape.p1),
                        infoAlong = curved(track, MockVenueFactory.infoRadius(shape), shape.p0, shape.p1),
                        centerX = 0f, centerY = 0f, badgeX = badge.x, badgeY = badge.y,
                        name = section.name,
                    )
                }
                is ZoneShape.Pen -> SectionDraw(
                    path, tierColors[section.tier.ordinal], null, null,
                    centerX = shape.rect.centerX, centerY = shape.rect.centerY,
                    badgeX = shape.rect.right - 2f, badgeY = shape.rect.top + 2f,
                    name = section.name,
                )
            }
        }

        stageRect = venue.stage.toRectF()
        runwayRect = venue.runway.toRectF()
        ledRects = venue.ledScreens.map { it.toRectF() }
        fohRect = venue.foh.toRectF()
        gateRects = venue.gates.map { it.rect.toRectF() }
        gateNames = venue.gates.map { it.name }
        bStage = floatArrayOf(venue.bStage.cx, venue.bStage.cy, venue.bStage.radius)
        val start = color(R.color.map_stage_start)
        val end = color(R.color.map_stage_end)
        stageFill.shader = LinearGradient(stageRect.left, 0f, stageRect.right, 0f, start, end, Shader.TileMode.CLAMP)
        ledFill.shader = LinearGradient(
            0f, stageRect.top - 30f, 0f, stageRect.bottom,
            color(R.color.map_led), SeatGlyphPainter.withAlpha(color(R.color.map_led), 0.4f), Shader.TileMode.CLAMP,
        )
        glow = floatArrayOf(stageRect.centerX(), stageRect.bottom, stageRect.width() * 0.85f)
        stageGlow.shader = RadialGradient(
            glow[0], glow[1], glow[2],
            intArrayOf(SeatGlyphPainter.withAlpha(end, 0.20f), SeatGlyphPainter.withAlpha(start, 0.08f), 0),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        soldOutLabel = context.getString(R.string.overview_sold_out)
        availableFormat = context.getString(R.string.overview_available)
    }

    private var closedNames: List<String> = emptyList()

    /** Called only when the state changes: prepares the availability strings. */
    fun setSnapshot(newSnapshot: OverviewSnapshot) {
        snapshot = newSnapshot
        infoStrings = Array(newSnapshot.stats.size) { i ->
            val available = newSnapshot.stats[i].available
            if (available == 0) soldOutLabel else String.format(availableFormat, available)
        }
    }

    fun draw(canvas: Canvas) {
        val snap = snapshot ?: return
        canvas.drawPath(wallPath, wallFill)
        canvas.drawPath(wallPath, wallStroke)
        canvas.drawPath(concoursePath, concourseFill)
        canvas.drawPath(fieldPath, fieldFill)
        canvas.drawPath(fieldPath, fieldStroke)
        for (i in closedPaths.indices) {
            canvas.drawPath(closedPaths[i], closedFill)
            canvas.drawPath(closedPaths[i], closedStroke)
        }
        for (i in closedLabels.indices) drawCurved(canvas, closedNames[i], closedLabels[i], closedText)

        // Stage set
        canvas.drawCircle(glow[0], glow[1], glow[2], stageGlow)
        for (led in ledRects) canvas.drawRoundRect(led, 3f, 3f, ledFill)
        canvas.drawRoundRect(runwayRect, 6f, 6f, stageFill)
        canvas.drawCircle(bStage[0], bStage[1], bStage[2], stageFill)
        canvas.drawRoundRect(stageRect, 10f, 10f, stageFill)
        drawCentred(canvas, STAGE_LABEL, stageRect.centerX(), stageRect.centerY(), stageText)
        canvas.drawRoundRect(fohRect, 6f, 6f, fohStroke)
        drawCentred(canvas, "FOH", fohRect.centerX(), fohRect.centerY(), smallText)
        for (i in gateRects.indices) {
            val g = gateRects[i]
            canvas.drawRoundRect(g, g.height() / 2f, g.height() / 2f, gateFill)
            canvas.drawRoundRect(g, g.height() / 2f, g.height() / 2f, gateStroke)
            drawCentred(canvas, gateNames[i], g.centerX(), g.centerY(), gateText)
        }

        // Sections
        for (i in sections.indices) {
            val s = sections[i]
            val stats = snap.stats[i]
            val soldOut = stats.available == 0 && stats.selected == 0
            val alpha = if (snap.dimmed[i]) 0.22f else 1f
            sectionFill.color = SeatGlyphPainter.withAlpha(if (soldOut) soldOutFill else s.tierColor, alpha * 0.92f)
            canvas.drawPath(s.path, sectionFill)
            sectionStroke.color = SeatGlyphPainter.withAlpha(if (soldOut) soldOutFill else s.tierColor, alpha)
            canvas.drawPath(s.path, sectionStroke)
            if (snap.highlighted[i]) canvas.drawPath(s.path, highlightStroke)

            val textColor = SeatGlyphPainter.withAlpha(if (soldOut) mutedText else onTierText, alpha)
            nameText.color = textColor
            infoText.color = textColor
            if (s.nameAlong != null && s.infoAlong != null) {
                drawCurved(canvas, s.name, s.nameAlong, nameText)
                drawCurved(canvas, infoStrings[i], s.infoAlong, infoText)
            } else {
                drawCentred(canvas, s.name, s.centerX, s.centerY - 8f, nameText)
                drawCentred(canvas, infoStrings[i], s.centerX, s.centerY + 11f, infoText)
            }
        }

        // Badges: number of selected tickets in each section (drawn last, on top).
        for (i in sections.indices) {
            val count = snap.stats[i].selected
            if (count == 0) continue
            val s = sections[i]
            canvas.drawCircle(s.badgeX, s.badgeY, 10f, badgeFill)
            canvas.drawCircle(s.badgeX, s.badgeY, 11.5f, badgeRing)
            drawCentred(canvas, BADGE_NUMBERS[count.coerceAtMost(BADGE_NUMBERS.size - 1)], s.badgeX, s.badgeY, badgeText)
        }
    }

    // ============================================================== helpers

    /**
     * Text along a curve, centred on it. drawTextOnPath is used with a LEFT-aligned copy of the
     * paint and an explicit offset (length - textWidth) / 2, which is exact on every curve.
     */
    private fun drawCurved(canvas: Canvas, label: String, curve: CurvedText, paint: Paint) {
        curvedPaint.set(paint)
        curvedPaint.textAlign = Paint.Align.LEFT
        val h = ((curve.length - curvedPaint.measureText(label)) / 2f).coerceAtLeast(0f)
        canvas.drawTextOnPath(label, curve.path, h, centreOffset(paint), curvedPaint)
    }

    /** Reused for curved labels (no allocation while drawing). */
    private val curvedPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun drawCentred(canvas: Canvas, label: String, x: Float, y: Float, paint: Paint) {
        canvas.drawText(label, x, y + centreOffset(paint), paint)
    }

    /** Baseline offset that vertically centres a paint's text; computed once per paint. */
    private val centreOffsets = HashMap<Paint, Float>()

    private fun centreOffset(paint: Paint): Float = centreOffsets.getOrPut(paint) {
        val fm = paint.fontMetrics
        -(fm.ascent + fm.descent) / 2f
    }

    private fun shapePath(track: StadiumTrack, shape: ZoneShape): Path = when (shape) {
        is ZoneShape.Band -> {
            val outer = track.polyline(shape.outerRadius, shape.p0, shape.p1)
            val inner = track.polyline(shape.innerRadius, shape.p1, shape.p0)
            Path().apply {
                moveTo(outer[0].x, outer[0].y)
                for (i in 1 until outer.size) lineTo(outer[i].x, outer[i].y)
                for (pt in inner) lineTo(pt.x, pt.y)
                close()
            }
        }
        is ZoneShape.Pen -> Path().apply {
            val r = shape.rect
            addRoundRect(RectF(r.left, r.top, r.right, r.bottom), 8f, 8f, Path.Direction.CW)
        }
    }

    /**
     * Text path along the bowl, oriented so the text is readable: left-to-right where the curve
     * is roughly horizontal, and with the letters' tops toward the field on the sides.
     */
    private fun curved(track: StadiumTrack, radius: Float, p0: Float, p1: Float): CurvedText {
        val forward = track.polyline(radius, p0, p1)
        val mid = forward.size / 2
        val a = forward[(mid - 1).coerceAtLeast(0)]
        val b = forward[(mid + 1).coerceAtMost(forward.size - 1)]
        val dx = b.x - a.x
        val dy = b.y - a.y
        // Glyph "up" for the forward direction is (dy, -dx) in screen coordinates.
        val len = hypot(dx, dy).coerceAtLeast(1e-3f)
        val upX = dy / len
        val upY = -dx / len
        val useForward = when {
            upY < -0.35f -> true
            upY > 0.35f -> false
            else -> (upX > 0f) == (forward[mid].x < track.cx)
        }
        val pts: List<Point> = if (useForward) forward else forward.asReversed()
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
        return CurvedText(path, PathMeasure(path, false).length)
    }

    private fun loop(path: Path, track: StadiumTrack, radius: Float) {
        path.reset()
        addLoop(path, track, radius)
    }

    private fun addLoop(path: Path, track: StadiumTrack, radius: Float) {
        val pts = track.polyline(radius, 0f, 5f, 0.01f)
        path.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
        path.close()
    }

    private fun text(font: Int, size: Float, textColor: Int, spacing: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = font(font)
        textSize = size
        color = textColor
        letterSpacing = spacing
    }

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = c }

    private fun stroke(c: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = c
        strokeWidth = width
    }

    private fun WorldRect.toRectF() = RectF(left, top, right, bottom)

    private companion object {
        const val STAGE_LABEL = "SÂN KHẤU"
        val BADGE_NUMBERS = Array(10) { it.toString() }
    }
}
