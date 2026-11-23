package com.cntn.cinemaseatmap.data.model

/** Seat category of the cinema hall. Price is mock data in VND. */
enum class SeatType(val price: Long) {
    STANDARD(75_000),
    VIP(110_000),
    COUPLE(200_000),
}

/**
 * Booking status coming from the (mock) data source. "Selected" is NOT a data status:
 * it is temporary user state and lives in [com.cntn.cinemaseatmap.state.SeatMapState].
 */
enum class SeatStatus {
    AVAILABLE,
    BOOKED,
    LOCKED,
}

/** Horizontal seat block, separated by vertical aisles. */
enum class SeatBlock {
    LEFT,
    CENTER,
    RIGHT,
}

/**
 * One selectable object on the map.
 *
 * @param id      unique seat code shown to the user, e.g. "E7" (row letter + number).
 * @param bounds  rectangle in world coordinates; used both for drawing and for hit-testing.
 */
data class Seat(
    val id: String,
    val row: Char,
    val number: Int,
    val type: SeatType,
    val status: SeatStatus,
    val block: SeatBlock,
    val zoneId: String,
    val bounds: WorldRect,
) {
    val price: Long get() = type.price
}
