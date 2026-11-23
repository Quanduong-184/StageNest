package com.cntn.concertseatmap.data.model

/** Shape of an area on the stadium overview; the renderer turns it into Paths once. */
sealed interface ZoneShape {
    /** A curved band of the bowl between two radii, from p0 to p1 (see [StadiumTrack]). */
    data class Band(val innerRadius: Float, val outerRadius: Float, val p0: Float, val p1: Float) : ZoneShape

    /** A rectangular pen on the floor (standing area). */
    data class Pen(val rect: WorldRect) : ZoneShape
}

sealed interface ZoneLabel {
    /** Text written along the bowl at [radius] between p0..p1 (follows the curve). */
    data class Along(val radius: Float, val p0: Float, val p1: Float) : ZoneLabel

    /** Straight text centred at (x, y). */
    data class At(val x: Float, val y: Float) : ZoneLabel
}

/** Decorative area of the overview that is not on sale (technical area, closed upper stand). */
data class Zone(
    val id: String,
    val name: String,
    val shape: ZoneShape,
    val label: ZoneLabel?,
)

data class Circle(val cx: Float, val cy: Float, val radius: Float)

/** Entrance gate drawn as a small pill on the overview. */
data class Gate(val name: String, val rect: WorldRect)

/**
 * Complete, immutable description of the event venue.
 * Overview geometry is in the stadium's world coordinates; every [Section] carries its own
 * seat plan. The drawing layer only reads this.
 */
class Venue(
    val eventTitle: String,
    val venueName: String,
    val showTime: String,
    val bounds: WorldRect,
    val track: StadiumTrack,
    val fieldRadius: Float,
    val concourseInner: Float,
    val concourseOuter: Float,
    val wallRadius: Float,
    val stage: WorldRect,
    val runway: WorldRect,
    val bStage: Circle,
    val ledScreens: List<WorldRect>,
    val foh: WorldRect,
    val closedZones: List<Zone>,
    val sections: List<Section>,
    val gates: List<Gate>,
) {
    val allSeats: List<Seat> = sections.flatMap { it.seats }

    private val seatIndex: Map<String, Seat> = allSeats.associateBy { it.id }
    private val sectionIndex: Map<String, Section> = sections.associateBy { it.code }

    fun seatById(seatId: String): Seat? = seatIndex[seatId]

    fun sectionByCode(code: String): Section? = sectionIndex[code]

    fun sectionOf(seatId: String): Section? = seatById(seatId)?.let { sectionIndex[it.sectionCode] }

    /** Section under a point of the overview, or null. */
    fun sectionAt(x: Float, y: Float): Section? = sections.firstOrNull { it.containsOnOverview(x, y) }
}
