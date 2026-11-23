package com.cntn.concertseatmap.state

import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.data.model.SeatStatus
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.data.model.Venue

/** One line of the order summary: tickets of a tier. */
data class PriceLine(val tier: Tier, val count: Int, val subtotal: Long)

/**
 * Per-section numbers for the stadium overview.
 * @param matches positions of the section that pass the current filter.
 */
data class SectionStats(val total: Int, val available: Int, val selected: Int, val matches: Int)

/**
 * Pure state transitions for the seat map. No Android types, so every rule is unit-tested.
 *
 * Rules:
 *  - Only AVAILABLE positions that match the current filter can be newly selected.
 *  - A selected position can always be deselected (canvas or bottom sheet), even if filtered out.
 *  - Deselecting only removes that id: the position falls back to its own data status and
 *    nothing else changes.
 *  - Changing the filter never drops the selection; the sheet marks positions outside the filter.
 */
class SeatBookingEngine(
    private val venue: Venue,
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
        val seat = venue.seatById(seatId) ?: return state to TapOutcome.BLOCKED_LOCKED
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

    /** Toggles the focused position from the bottom sheet button; same rules as a canvas tap. */
    fun toggleFocused(state: SeatMapState): Pair<SeatMapState, TapOutcome>? =
        state.focusedId?.let { onSeatTapped(state, it) }

    fun deselect(state: SeatMapState, seatId: String): SeatMapState =
        state.copy(selectedIds = state.selectedIds - seatId)

    fun clearSelection(state: SeatMapState): SeatMapState = state.copy(selectedIds = emptyList())

    fun focus(state: SeatMapState, seatId: String?): SeatMapState =
        if (seatId == null || venue.seatById(seatId) != null) state.copy(focusedId = seatId) else state

    fun withFilter(state: SeatMapState, filter: SeatFilter): SeatMapState = state.copy(filter = filter)

    /** Opens a section's seat plan (or the overview with null). Selection and filter are kept. */
    fun openSection(state: SeatMapState, code: String?): SeatMapState =
        if (code == null || venue.sectionByCode(code) != null) state.copy(openSectionCode = code) else state

    fun sectionStats(state: SeatMapState, section: Section): SectionStats {
        var available = 0
        var selected = 0
        var matches = 0
        for (seat in section.seats) {
            val display = displayStateOf(seat, state)
            if (display == SeatDisplayState.AVAILABLE) available++
            if (display == SeatDisplayState.SELECTED) selected++
            if (matchesFilter(seat, state)) matches++
        }
        return SectionStats(section.seats.size, available, selected, matches)
    }

    /** Mock checkout: selected positions become BOOKED and the selection is cleared. */
    fun confirmBooking(state: SeatMapState): Pair<SeatMapState, List<Seat>> {
        val booked = selectedSeats(state)
        val newState = state.copy(
            selectedIds = emptyList(),
            userBookedIds = state.userBookedIds + booked.map { it.id },
        )
        return newState to booked
    }

    fun selectedSeats(state: SeatMapState): List<Seat> = state.selectedIds.mapNotNull { venue.seatById(it) }

    fun totalPrice(state: SeatMapState): Long = selectedSeats(state).sumOf { it.price }

    /** Order summary grouped by tier, most expensive first. */
    fun priceLines(state: SeatMapState): List<PriceLine> =
        selectedSeats(state)
            .groupBy { it.tier }
            .map { (tier, seats) -> PriceLine(tier, seats.size, seats.sumOf { it.price }) }
            .sortedByDescending { it.tier.price }

    fun matchCount(state: SeatMapState): Int = venue.allSeats.count { matchesFilter(it, state) }

    companion object {
        const val MAX_SELECTION = 6
    }
}
