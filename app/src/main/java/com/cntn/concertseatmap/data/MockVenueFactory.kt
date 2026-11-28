package com.cntn.concertseatmap.data

import com.cntn.concertseatmap.data.model.Circle
import com.cntn.concertseatmap.data.model.Gate
import com.cntn.concertseatmap.data.model.Point
import com.cntn.concertseatmap.data.model.RowLabel
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.SeatStatus
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.data.model.StadiumTrack
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.data.model.Venue
import com.cntn.concertseatmap.data.model.WorldRect
import com.cntn.concertseatmap.data.model.Zone
import com.cntn.concertseatmap.data.model.ZoneLabel
import com.cntn.concertseatmap.data.model.ZoneShape
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Builds the mock stadium concert "Đêm nhạc Ánh Sao 2026".
 *
 * OVERVIEW (stadium world units):
 * ```
 *                 ┌── LED ──┐
 *          [CỔNG 1]  ═ SÂN KHẤU ═  [CỔNG 2]        (khu kỹ thuật behind the stage)
 *    SVIP A  │  FANZONE A ║ FANZONE B  │  SVIP B   ← lower ring
 *            │      GA 1A   GA 1B      │
 *    VIP A   │      GA 2A   GA 2B      │  VIP B
 *            │           FOH           │
 *             ╲        CAT 1         ╱
 *              CAT 2A  [CỔNG 3]  CAT 2B             ← upper ring (rest closed)
 * ```
 * SEAT PLANS: every one of the 13 sections has its own plan with 168–234 positions
 * (≈ 2,550 in total). Only one plan is drawn at a time, so the canvas always shows
 * between 150 and 250 selectable objects.
 *
 * Generation is deterministic (fixed seed): same map and same sold seats on every run / test.
 */
object MockVenueFactory {

    // ---- Seat plans (section world units) ----------------------------------------------------
    const val DOT_SIZE = 20f
    const val TILE_SIZE = 20f
    private const val SEAT_PITCH = 26f
    private const val ROW_PITCH = 30f
    private const val TILE_ROW_PITCH = 26f
    private const val CURVE_RADIUS = 900f
    private const val AISLE_EXTRA = 24f
    private const val AISLE_THRESHOLD = 16
    private const val ROW_LABEL_OFFSET = 28f
    private const val PLAN_MARGIN = 28f

    // ---- Overview bowl (radii from the stadium axis) -------------------------------------------
    private const val HALF_STRAIGHT = 90f
    private const val FIELD_RADIUS = 250f
    private const val RING1_INNER = 254f
    private const val RING1_LABEL = 270f
    private const val RING1_INFO = 298f
    private const val RING1_OUTER = 316f
    private const val CONCOURSE_INNER = 320f
    private const val CONCOURSE_OUTER = 346f
    private const val RING2_INNER = 350f
    private const val RING2_LABEL = 364f
    private const val RING2_INFO = 384f
    private const val RING2_OUTER = 397f
    private const val WALL_RADIUS = 406f
    private const val MARGIN = 18f

    private const val CX = WALL_RADIUS + MARGIN
    private const val TOP_CENTER_Y = WALL_RADIUS + MARGIN
    private const val CY = TOP_CENTER_Y + HALF_STRAIGHT

    /** Seated plan: [rows] rows, first row has [firstRow] seats, each next row [growth] more. */
    private data class SeatedPlan(val rows: Int, val firstRow: Int, val growth: Int)

    /** Standing plan: a grid of numbered floor positions. */
    private data class StandingPlan(val cols: Int, val rows: Int)

    private data class SectionSpec(
        val code: String,
        val name: String,
        val tier: Tier,
        val shape: ZoneShape,
        val label: ZoneLabel,
        val seated: SeatedPlan? = null,
        val standing: StandingPlan? = null,
    )

    private val BOOKED_RATIO = mapOf(
        Tier.FANZONE to 0.55f, Tier.GA1 to 0.45f, Tier.GA2 to 0.32f,
        Tier.SVIP to 0.50f, Tier.VIP to 0.38f, Tier.CAT1 to 0.30f, Tier.CAT2 to 0.22f,
    )

    private val ALWAYS_LOCKED = setOf(
        "CAT1-A-8", "CAT1-A-9", "CAT1-A-10", // camera platform
        "FZA-A-1", "FZB-A-12", // security posts at the barricade
        "SVIPA-A-1", "SVIPB-A-14", // wheelchair companion spots kept by the organiser
    )

    fun create(seed: Long = 2026L): Venue {
        val random = Random(seed)
        val track = StadiumTrack(CX, CY, HALF_STRAIGHT)

        // ---- Floor: stage set and pens ----------------------------------------------------------
        val top = TOP_CENTER_Y - FIELD_RADIUS
        val stage = WorldRect(CX - 160f, top + 72f, CX + 160f, top + 116f)
        val ledScreens = listOf(
            WorldRect(CX - 110f, top + 46f, CX + 110f, top + 54f),
            WorldRect(CX - 180f, top + 84f, CX - 170f, top + 124f),
            WorldRect(CX + 170f, top + 84f, CX + 180f, top + 124f),
        )
        val runway = WorldRect(CX - 12f, stage.bottom, CX + 12f, stage.bottom + 110f)
        val bStage = Circle(CX, runway.bottom + 20f, 24f)
        val fzTop = stage.bottom + 22f
        val gaTop = bStage.cy + bStage.radius + 22f
        val fzA = WorldRect(CX - 150f, fzTop, CX - 28f, fzTop + 80f)
        val fzB = WorldRect(CX + 28f, fzTop, CX + 150f, fzTop + 80f)
        val ga1A = WorldRect(CX - 180f, gaTop, CX - 36f, gaTop + 56f)
        val ga1B = WorldRect(CX + 36f, gaTop, CX + 180f, gaTop + 56f)
        val ga2A = WorldRect(CX - 180f, gaTop + 84f, CX - 36f, gaTop + 140f)
        val ga2B = WorldRect(CX + 36f, gaTop + 84f, CX + 180f, gaTop + 140f)
        val foh = WorldRect(CX - 30f, ga2A.bottom + 44f, CX + 30f, ga2A.bottom + 76f)

        fun pen(code: String, name: String, tier: Tier, rect: WorldRect, plan: StandingPlan) =
            SectionSpec(code, name, tier, ZoneShape.Pen(rect), ZoneLabel.At(rect.centerX, rect.centerY), standing = plan)

        fun band(code: String, name: String, tier: Tier, ring2: Boolean, p0: Float, p1: Float, plan: SeatedPlan) =
            SectionSpec(
                code, name, tier,
                if (ring2) ZoneShape.Band(RING2_INNER, RING2_OUTER, p0, p1) else ZoneShape.Band(RING1_INNER, RING1_OUTER, p0, p1),
                ZoneLabel.Along(if (ring2) RING2_LABEL else RING1_LABEL, p0, p1),
                seated = plan,
            )

        val specs = listOf(
            pen("FZA", "FANZONE A", Tier.FANZONE, fzA, StandingPlan(cols = 12, rows = 16)),
            pen("FZB", "FANZONE B", Tier.FANZONE, fzB, StandingPlan(cols = 12, rows = 16)),
            pen("GA1A", "GA 1A", Tier.GA1, ga1A, StandingPlan(cols = 14, rows = 14)),
            pen("GA1B", "GA 1B", Tier.GA1, ga1B, StandingPlan(cols = 14, rows = 14)),
            pen("GA2A", "GA 2A", Tier.GA2, ga2A, StandingPlan(cols = 14, rows = 12)),
            pen("GA2B", "GA 2B", Tier.GA2, ga2B, StandingPlan(cols = 14, rows = 12)),
            band("SVIPB", "SVIP B", Tier.SVIP, ring2 = false, 0.42f, 1.50f, SeatedPlan(rows = 10, firstRow = 14, growth = 1)),
            band("VIPB", "VIP B", Tier.VIP, ring2 = false, 1.56f, 2.30f, SeatedPlan(rows = 12, firstRow = 14, growth = 1)),
            band("CAT1", "CAT 1", Tier.CAT1, ring2 = false, 2.36f, 2.64f, SeatedPlan(rows = 10, firstRow = 16, growth = 1)),
            band("VIPA", "VIP A", Tier.VIP, ring2 = false, 2.70f, 3.44f, SeatedPlan(rows = 12, firstRow = 14, growth = 1)),
            band("SVIPA", "SVIP A", Tier.SVIP, ring2 = false, 3.50f, 4.58f, SeatedPlan(rows = 10, firstRow = 14, growth = 1)),
            band("CAT2B", "CAT 2B", Tier.CAT2, ring2 = true, 2.08f, 2.44f, SeatedPlan(rows = 9, firstRow = 18, growth = 1)),
            band("CAT2A", "CAT 2A", Tier.CAT2, ring2 = true, 2.56f, 2.92f, SeatedPlan(rows = 9, firstRow = 18, growth = 1)),
        )

        val sections = specs.map { spec -> buildSection(spec, track, random) }

        val closedZones = listOf(
            Zone("TECH", "Khu kỹ thuật", ZoneShape.Band(RING1_INNER, RING1_OUTER, 4.64f, 5.36f), ZoneLabel.Along(RING1_LABEL + 8f, 4.64f, 5.36f)),
            Zone(
                "UPPER", "Khán đài tầng 2 · Không mở bán",
                ZoneShape.Band(RING2_INNER, RING2_OUTER, 2.98f, 7.02f), ZoneLabel.Along(RING2_LABEL + 10f, 4.25f, 5.75f),
            ),
        )

        // Gates sit where nothing is drawn behind them: two corners next to the stage and the
        // main gate in the stairway gap between CAT 2B and CAT 2A.
        val gates = listOf(gate(track, "CỔNG 1", 4.50f), gate(track, "CỔNG 2", 0.50f), gate(track, "CỔNG 3", 2.50f))

        return Venue(
            eventTitle = "Đêm nhạc Ánh Sao 2026",
            venueName = "Sân vận động CNTN",
            showTime = "20:00 · Thứ Bảy, 28/11/2026",
            bounds = WorldRect(0f, 0f, CX * 2f, CY + HALF_STRAIGHT + WALL_RADIUS + MARGIN),
            track = track,
            fieldRadius = FIELD_RADIUS,
            concourseInner = CONCOURSE_INNER,
            concourseOuter = CONCOURSE_OUTER,
            wallRadius = WALL_RADIUS,
            stage = stage,
            runway = runway,
            bStage = bStage,
            ledScreens = ledScreens,
            foh = foh,
            closedZones = closedZones,
            sections = sections,
            gates = gates,
        )
    }

    /** Radius of the second (availability) text line for a band, used by the renderer. */
    fun infoRadius(band: ZoneShape.Band): Float = if (band.innerRadius >= RING2_INNER) RING2_INFO else RING1_INFO

    // ================================================================= section plans

    private class RawSeat(val row: Int, val rowLabel: String, val number: Int, val x: Float, val y: Float)

    private fun buildSection(spec: SectionSpec, track: StadiumTrack, random: Random): Section {
        val raw = mutableListOf<RawSeat>()
        val labels = mutableListOf<RowLabel>()
        val rows: Int
        if (spec.seated != null) {
            rows = spec.seated.rows
            seatedLayout(spec.seated, raw, labels)
        } else {
            rows = spec.standing!!.rows
            standingLayout(spec.standing, raw, labels)
        }

        // Normalise: stage marker on top, everything shifted to positive coordinates.
        val half = DOT_SIZE / 2f
        val minX = minOf(raw.minOf { it.x - half }, labels.minOf { it.x - 12f })
        val maxX = maxOf(raw.maxOf { it.x + half }, labels.maxOf { it.x + 12f })
        val minY = raw.minOf { it.y - half }
        val maxY = raw.maxOf { it.y + half }
        val markerWidth = 240f
        val markerHeight = 30f
        val dx = PLAN_MARGIN - minX
        val dy = PLAN_MARGIN + markerHeight + 34f - minY
        val width = maxX - minX + 2 * PLAN_MARGIN
        val planCenter = width / 2f

        val shape = if (spec.seated != null) SeatShape.DOT else SeatShape.TILE
        val seats = raw.map { r ->
            val id = "${spec.code}-${r.rowLabel}-${r.number}"
            Seat(
                id = id, sectionCode = spec.code, sectionName = spec.name, rowLabel = r.rowLabel, number = r.number,
                tier = spec.tier, status = mockStatus(id, spec.tier, r.row.toFloat() / (rows - 1).coerceAtLeast(1), random),
                shape = shape, cx = r.x + dx, cy = r.y + dy, size = if (shape == SeatShape.DOT) DOT_SIZE else TILE_SIZE,
            )
        }
        return Section(
            code = spec.code,
            name = spec.name,
            tier = spec.tier,
            overviewShape = spec.shape,
            overviewLabel = spec.label,
            hitPolygon = hitPolygon(spec.shape, track),
            seats = seats,
            bounds = WorldRect(0f, 0f, width, maxY + dy + PLAN_MARGIN),
            rowLabels = labels.map { RowLabel(it.text, it.x + dx, it.y + dy) },
            stageMarker = WorldRect(planCenter - markerWidth / 2f, PLAN_MARGIN, planCenter + markerWidth / 2f, PLAN_MARGIN + markerHeight),
        )
    }

    /**
     * Rows are concentric arcs whose centre lies far beyond the top edge (towards the stage),
     * so every row bends slightly around the stage like a real stand. Long rows get a centre aisle.
     */
    private fun seatedLayout(plan: SeatedPlan, out: MutableList<RawSeat>, labels: MutableList<RowLabel>) {
        for (row in 0 until plan.rows) {
            val count = plan.firstRow + plan.growth * row
            val radius = CURVE_RADIUS + row * ROW_PITCH
            val split = count > AISLE_THRESHOLD
            val leftCount = count / 2
            val offsets = FloatArray(count) { j ->
                val base = (j - (count - 1) / 2f) * SEAT_PITCH
                if (!split) base else base + if (j < leftCount) -AISLE_EXTRA / 2f else AISLE_EXTRA / 2f
            }
            val rowLabel = rowLetter(row)
            offsets.forEachIndexed { j, s ->
                val p = arcPoint(radius, s)
                out += RawSeat(row, rowLabel, j + 1, p.x, p.y)
            }
            val l = arcPoint(radius, offsets.first() - ROW_LABEL_OFFSET)
            val r = arcPoint(radius, offsets.last() + ROW_LABEL_OFFSET)
            labels += RowLabel(rowLabel, l.x, l.y)
            labels += RowLabel(rowLabel, r.x, r.y)
        }
    }

    private fun arcPoint(radius: Float, arcOffset: Float): Point {
        val theta = arcOffset / radius
        return Point(radius * sin(theta), radius * cos(theta) - CURVE_RADIUS)
    }

    /** Standing floor: a grid of numbered positions with a centre walkway. */
    private fun standingLayout(plan: StandingPlan, out: MutableList<RawSeat>, labels: MutableList<RowLabel>) {
        val leftCount = plan.cols / 2
        for (row in 0 until plan.rows) {
            val y = row * TILE_ROW_PITCH
            val rowLabel = rowLetter(row)
            var firstX = 0f
            var lastX = 0f
            for (c in 0 until plan.cols) {
                val x = (c - (plan.cols - 1) / 2f) * SEAT_PITCH + if (c < leftCount) -AISLE_EXTRA / 2f else AISLE_EXTRA / 2f
                if (c == 0) firstX = x
                lastX = x
                out += RawSeat(row, rowLabel, c + 1, x, y)
            }
            labels += RowLabel(rowLabel, firstX - ROW_LABEL_OFFSET, y)
            labels += RowLabel(rowLabel, lastX + ROW_LABEL_OFFSET, y)
        }
    }

    private fun rowLetter(index: Int): String = ('A' + index).toString()

    private fun hitPolygon(shape: ZoneShape, track: StadiumTrack): List<Point> = when (shape) {
        is ZoneShape.Band ->
            track.polyline(shape.outerRadius, shape.p0, shape.p1) + track.polyline(shape.innerRadius, shape.p1, shape.p0)
        is ZoneShape.Pen -> with(shape.rect) {
            listOf(Point(left, top), Point(right, top), Point(right, bottom), Point(left, bottom))
        }
    }

    private fun gate(track: StadiumTrack, name: String, p: Float): Gate {
        val c = track.point(RING2_LABEL + 14f, p)
        return Gate(name, WorldRect(c.x - 30f, c.y - 10f, c.x + 30f, c.y + 10f))
    }

    /** Front rows (rowFraction 0) sell faster than back rows (rowFraction 1). */
    private fun mockStatus(id: String, tier: Tier, rowFraction: Float, random: Random): SeatStatus {
        // Always consume one random value per seat so the data stays stable.
        val roll = random.nextFloat()
        val bookedRatio = BOOKED_RATIO.getValue(tier) * (1.3f - 0.6f * rowFraction)
        return when {
            id in ALWAYS_LOCKED -> SeatStatus.LOCKED
            roll < bookedRatio -> SeatStatus.BOOKED
            roll > 0.99f -> SeatStatus.LOCKED
            else -> SeatStatus.AVAILABLE
        }
    }
}
