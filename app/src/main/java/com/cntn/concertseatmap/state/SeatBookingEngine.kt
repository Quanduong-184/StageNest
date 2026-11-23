package com.cntn.cinemaseatmap.state

import com.cntn.cinemaseatmap.data.model.CinemaHall
import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.data.model.SeatStatus

/**
 * Pure state transitions for the seat map. No Android types, so every rule is unit-tested.
 *
 * Rules:
 *  - Only AVAILABLE seats that match the current filter can be newly selected.
 *  - A selected seat can always be deselected (canvas or bottom sheet), even if filtered out.
 *  - Deselecting only removes that seat id: the seat falls back to its own data status and
 *    no other seat is touched.
 *  - Changing the filter never drops the selection; the sheet marks seats outside the filter.
 */
class SeatBookingEngine(
    private val hall: CinemaHall,
    private val maxSelection: Int = MAX_SELECTION,
) {

    fun statusOf(seat: Seat, state: SeatMapState): SeatStatus =
        if (seat.id in state.userBookedIds) SeatStatus.BOOKED else seat.status

    fun displayStateOf(seat: Seat, state: SeatMapState): SeatDisplayState = when (statusOf(seat, state)) {
        SeatStatus.BOOKED -> SeatDisplayState.BOOKED
        SeatStatus.LOCKED -> SeatDisplayState.LOCKED
        SeatStatus.AVAILABLE ->
            if (seat.id in state.selectedIds) SeatDisplayState.SELECTED else SeatDisplayState.AVAILABLE
    }

    fun matchesFilter(seat: Seat, state: SeatMapState): Boolean =
        state.filter.matches(seat, statusOf(seat, state))

    fun onSeatTapped(state: SeatMapState, seatId: String): Pair<SeatMapState, TapOutcome> {
        val seat = hall.seatById(seatId) ?: return state to TapOutcome.BLOCKED_LOCKED
        val focused = state.copy(focusedId = seatId)
        if (seatId in state.selectedIds) {
            return deselect(focused, seatId) to TapOutcome.DESELECTED
        }
        return when {
            statusOf(seat, state) == SeatStatus.BOOKED -> focused to TapOutcome.BLOCKED_BOOKED
            statusOf(seat, state) == SeatStatus.LOCKED -> focused to TapOutcome.BLOCKED_LOCKED
            !matchesFilter(seat, state) -> focused to TapOutcome.BLOCKED_FILTERED
            state.selectedIds.size >= maxSelection -> focused to TapOutcome.LIMIT_REACHED
            else -> focused.copy(selectedIds = state.selectedIds + seatId) to TapOutcome.SELECTED
        }
    }

    /** Toggles the focused seat from the bottom sheet button; same rules as a canvas tap. */
    fun toggleFocused(state: SeatMapState): Pair<SeatMapState, TapOutcome>? =
        state.focusedId?.let { onSeatTapped(state, it) }

    fun deselect(state: SeatMapState, seatId: String): SeatMapState =
        state.copy(selectedIds = state.selectedIds - seatId)

    fun clearSelection(state: SeatMapState): SeatMapState = state.copy(selectedIds = emptyList())

    fun focus(state: SeatMapState, seatId: String?): SeatMapState =
        if (seatId == null || hall.seatById(seatId) != null) state.copy(focusedId = seatId) else state

    fun withFilter(state: SeatMapState, filter: SeatFilter): SeatMapState = state.copy(filter = filter)

    /** Mock checkout: selected seats become BOOKED and the selection is cleared. */
    fun confirmBooking(state: SeatMapState): Pair<SeatMapState, List<Seat>> {
        val booked = state.selectedIds.mapNotNull { hall.seatById(it) }
        val newState = state.copy(
            selectedIds = emptyList(),
            userBookedIds = state.userBookedIds + booked.map { it.id },
        )
        return newState to booked
    }

    fun selectedSeats(state: SeatMapState): List<Seat> = state.selectedIds.mapNotNull { hall.seatById(it) }

    fun totalPrice(state: SeatMapState): Long = selectedSeats(state).sumOf { it.price }

    fun matchCount(state: SeatMapState): Int = hall.seats.count { matchesFilter(it, state) }

    companion object {
        const val MAX_SELECTION = 8
    }
}
