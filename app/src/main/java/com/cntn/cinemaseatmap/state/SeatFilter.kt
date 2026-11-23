package com.cntn.cinemaseatmap.state

import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.data.model.SeatStatus
import com.cntn.cinemaseatmap.data.model.SeatType

/**
 * Filter conditions. All active conditions are combined with AND.
 *
 * Search query syntax (case and spaces ignored):
 *  - "E"   -> every seat in row E
 *  - "E7"  -> exactly seat E7
 *  - "7"   -> seat number 7 in every row
 *  - anything else matches nothing (the UI then shows the "no result" message).
 */
data class SeatFilter(
    val type: SeatType? = null,
    val onlyAvailable: Boolean = false,
    val query: String = "",
) {
    val normalizedQuery: String = query.filterNot { it.isWhitespace() }.uppercase()

    val isActive: Boolean get() = type != null || onlyAvailable || normalizedQuery.isNotEmpty()

    /** @param status the seat's effective booking status (data status + bookings made in-app). */
    fun matches(seat: Seat, status: SeatStatus): Boolean {
        if (type != null && seat.type != type) return false
        if (onlyAvailable && status != SeatStatus.AVAILABLE) return false
        return matchesQuery(seat)
    }

    private fun matchesQuery(seat: Seat): Boolean {
        val q = normalizedQuery
        if (q.isEmpty()) return true
        val letters = q.takeWhile { it.isLetter() }
        val digits = q.substring(letters.length)
        if (digits.any { !it.isDigit() }) return false
        return when {
            letters.isEmpty() -> seat.number == digits.toIntOrNull()
            letters.length > 1 -> false
            digits.isEmpty() -> seat.row == letters[0]
            else -> seat.row == letters[0] && seat.number == digits.toIntOrNull()
        }
    }
}
