package com.cntn.concertseatmap.data.model

import kotlin.math.hypot
import kotlin.math.max

/** The three areas required by the brief. */
enum class Category {
    STANDING,
    VIP,
    STANDARD,
}

/** Ticket tiers (price list of the event). Prices are mock data in VND. */
enum class Tier(val displayName: String, val category: Category, val price: Long) {
    FANZONE("Fanzone", Category.STANDING, 2_500_000),
    GA1("GA 1", Category.STANDING, 1_800_000),
    GA2("GA 2", Category.STANDING, 1_200_000),
    SVIP("SVIP", Category.VIP, 4_000_000),
    VIP("VIP", Category.VIP, 2_200_000),
    CAT1("CAT 1", Category.STANDARD, 900_000),
    CAT2("CAT 2", Category.STANDARD, 600_000),
}

/**
 * Booking status from the (mock) data source. "Selected" is NOT a data status: it is temporary
 * user state kept in [com.cntn.concertseatmap.state.SeatMapState].
 */
enum class SeatStatus {
    AVAILABLE,
    BOOKED,
    LOCKED,
}

/** Standing positions are square floor tiles; seats in the stands are round dots. */
enum class SeatShape {
    TILE,
    DOT,
}

/**
 * One ticketable position on the map (a seat in the stands or a numbered standing spot).
 *
 * @param id        unique code "SECTION-ROW-NUMBER", e.g. "SVIPB-C-12" or "FZA-B-7".
 * @param rowLabel  row letter inside the section (A = closest to the stage).
 * @param cx, cy    centre in the SECTION plan's world coordinates; [size] is the diameter / tile side.
 */
data class Seat(
    val id: String,
    val sectionCode: String,
    val sectionName: String,
    val rowLabel: String,
    val number: Int,
    val tier: Tier,
    val status: SeatStatus,
    val shape: SeatShape,
    val cx: Float,
    val cy: Float,
    val size: Float,
) {
    val category: Category get() = tier.category
    val price: Long get() = tier.price

    /** Axis-aligned box, used by the spatial index and for culling. */
    val bounds: WorldRect = WorldRect(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)

    /** Distance from a world point to the visible shape (circle or square); 0 when inside. */
    fun distanceTo(x: Float, y: Float): Float = when (shape) {
        SeatShape.DOT -> max(0f, hypot(x - cx, y - cy) - size / 2f)
        SeatShape.TILE -> bounds.distanceTo(x, y)
    }

    fun contains(x: Float, y: Float): Boolean = distanceTo(x, y) == 0f
}
