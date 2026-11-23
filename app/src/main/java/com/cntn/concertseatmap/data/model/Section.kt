package com.cntn.concertseatmap.data.model

/** A row letter drawn at both ends of a row in the section plan. */
data class RowLabel(val text: String, val x: Float, val y: Float)

/**
 * A ticketed section (e.g. "SVIP B", "FANZONE A").
 *
 * Two representations, one per map level:
 *  - OVERVIEW: [overviewShape] / [overviewLabel] in the stadium's world coordinates, and
 *    [hitPolygon] used to detect a tap on the section;
 *  - SEAT PLAN: [seats], [rowLabels], [stageMarker] in the section's OWN world coordinates
 *    ([bounds]); only one section plan is drawn on the canvas at a time (150–250 positions).
 */
class Section(
    val code: String,
    val name: String,
    val tier: Tier,
    val overviewShape: ZoneShape,
    val overviewLabel: ZoneLabel,
    val hitPolygon: List<Point>,
    val seats: List<Seat>,
    val bounds: WorldRect,
    val rowLabels: List<RowLabel>,
    /** "SÂN KHẤU" pill at the top of the plan: tells the user which side faces the stage. */
    val stageMarker: WorldRect,
) {
    val category: Category get() = tier.category

    private val indexById: Map<String, Int> = seats.withIndex().associate { (i, s) -> s.id to i }

    fun indexOf(seatId: String): Int = indexById[seatId] ?: -1

    fun containsOnOverview(x: Float, y: Float): Boolean = Geometry.polygonContains(hitPolygon, x, y)
}

object Geometry {
    /** Even-odd ray casting; works for the concave band polygons of the bowl. */
    fun polygonContains(points: List<Point>, x: Float, y: Float): Boolean {
        var inside = false
        var j = points.size - 1
        for (i in points.indices) {
            val pi = points[i]
            val pj = points[j]
            if ((pi.y > y) != (pj.y > y) && x < (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x) {
                inside = !inside
            }
            j = i
        }
        return inside
    }
}
