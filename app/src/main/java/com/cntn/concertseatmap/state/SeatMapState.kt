package com.cntn.concertseatmap.state

/**
 * The whole mutable user state of the screen, as one immutable value.
 * Canvas, filter bar and bottom sheet are all rendered from this single source of truth.
 *
 * @param selectedIds   positions chosen for checkout, in the order picked (no duplicates).
 * @param focusedId     position shown in the bottom sheet details (may be booked/locked).
 * @param userBookedIds positions bought inside the app during this session (mock checkout).
 */
data class SeatMapState(
    val selectedIds: List<String> = emptyList(),
    val focusedId: String? = null,
    val filter: SeatFilter = SeatFilter(),
    val userBookedIds: Set<String> = emptySet(),
    /** Section whose seat plan is open; null = stadium overview. */
    val openSectionCode: String? = null,
)

/** What the user sees for a position, combining data status and selection. */
enum class SeatDisplayState {
    AVAILABLE,
    SELECTED,
    BOOKED,
    LOCKED,
}

/** Result of tapping a position, used by the ViewModel to show feedback messages. */
enum class TapOutcome {
    SELECTED,
    DESELECTED,
    BLOCKED_BOOKED,
    BLOCKED_LOCKED,
    BLOCKED_FILTERED,
    LIMIT_REACHED,
}
