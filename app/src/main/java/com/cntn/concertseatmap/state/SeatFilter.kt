package com.cntn.concertseatmap.state

import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.SeatStatus

/**
 * Filter conditions, combined with AND.
 *
 * Search (case, spaces and dashes ignored):
 *  - section code or name prefix: "SVIP" → SVIP A + SVIP B, "GA" → every GA pen,
 *    "CAT1" → CAT 1, "FANZONE" → both fanzones;
 *  - section + row: "VIPB-C", "FZA-B";
 *  - exact position: "SVIPB-C-12", "FZA-B-7".
 * Anything else matches nothing (the UI then shows the "no result" message).
 */
data class SeatFilter(
    val category: Category? = null,
    val onlyAvailable: Boolean = false,
    val query: String = "",
) {
    /** Upper-case, no spaces; dashes kept because they separate section / row / number. */
    val normalizedQuery: String = query.filterNot { it.isWhitespace() }.uppercase()

    val isActive: Boolean get() = category != null || onlyAvailable || normalizedQuery.isNotEmpty()

    /** @param status the seat's effective booking status (data status + bookings made in-app). */
    fun matches(seat: Seat, status: SeatStatus): Boolean {
        if (category != null && seat.category != category) return false
        if (onlyAvailable && status != SeatStatus.AVAILABLE) return false
        return matchesQuery(seat)
    }

    private fun matchesQuery(seat: Seat): Boolean {
        val q = normalizedQuery
        if (q.isEmpty()) return true
        val compact = q.replace("-", "")
        if (compact.isEmpty()) return false
        val code = seat.sectionCode
        val name = seat.sectionName.filterNot { it.isWhitespace() }.uppercase()
        return when {
            q == seat.id -> true
            q == "$code-${seat.rowLabel}" -> true
            '-' in q -> false
            else -> code.startsWith(compact) || name.startsWith(compact)
        }
    }
}
