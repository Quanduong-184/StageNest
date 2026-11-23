package com.cntn.cinemaseatmap.state

/**
 * The whole mutable user state of the screen, as one immutable value.
 * Canvas, filter bar and bottom sheet are all rendered from this single source of truth.
 *
 * @param selectedIds  seats chosen for booking, in the order the user picked them (no duplicates).
 * @param focusedId    seat whose details are shown in the bottom sheet (may be booked/locked).
 * @param userBookedIds seats booked inside the app during this session (mock "Đặt vé").
 */
data class SeatMapState(
    val selectedIds: List<String> = emptyList(),
    val focusedId: String? = null,
    val filter: SeatFilter = SeatFilter(),
    val userBookedIds: Set<String> = emptySet(),
    val legendVisible: Boolean = false,
)

/** What the user sees for a seat, combining data status and selection. */
enum class SeatDisplayState {
    AVAILABLE,
    SELECTED,
    BOOKED,
    LOCKED,
}

/** Result of tapping a seat, used by the ViewModel to show feedback messages. */
enum class TapOutcome {
    SELECTED,
    DESELECTED,
    BLOCKED_BOOKED,
    BLOCKED_LOCKED,
    BLOCKED_FILTERED,
    LIMIT_REACHED,
}
