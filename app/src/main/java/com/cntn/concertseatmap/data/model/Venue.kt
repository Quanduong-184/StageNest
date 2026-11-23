package com.cntn.cinemaseatmap.data.model

/** A labelled seating zone (Standard / VIP / Couple) drawn as a tinted background area. */
data class Zone(
    val id: String,
    val name: String,
    val type: SeatType,
    val bounds: WorldRect,
)

enum class LabelKind {
    SCREEN,
    ZONE,
    ROW,
    EXIT,
}

/** Static text drawn on the map. (x, y) is the CENTER of the text in world coordinates. */
data class MapLabel(
    val text: String,
    val x: Float,
    val y: Float,
    val kind: LabelKind,
)

/**
 * Complete, immutable description of one cinema hall in world coordinates.
 * The drawing layer only reads this; it never mutates it.
 */
class CinemaHall(
    val name: String,
    val movieTitle: String,
    val showtime: String,
    /** Bounds of the whole drawing (used for fit-to-screen and pan limits). */
    val bounds: WorldRect,
    val screen: WorldRect,
    val aisles: List<WorldRect>,
    val exits: List<WorldRect>,
    val zones: List<Zone>,
    val labels: List<MapLabel>,
    val seats: List<Seat>,
) {
    private val indexById: Map<String, Int> =
        seats.withIndex().associate { (index, seat) -> seat.id to index }

    fun indexOf(seatId: String): Int = indexById[seatId] ?: -1

    fun seatById(seatId: String): Seat? = indexById[seatId]?.let { seats[it] }

    fun zoneById(zoneId: String): Zone? = zones.firstOrNull { it.id == zoneId }
}
