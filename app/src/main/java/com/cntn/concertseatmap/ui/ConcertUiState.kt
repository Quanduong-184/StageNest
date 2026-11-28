package com.cntn.concertseatmap.ui

import androidx.annotation.StringRes
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.state.PriceLine
import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.state.SeatFilter
import com.cntn.concertseatmap.state.SectionStats
import com.cntn.concertseatmap.ui.map.MapSnapshot

/** One row of the "selected tickets" list in the bottom sheet. */
data class SelectedSeatItem(
    val seat: Seat,
    /** False when the position is hidden by the current filter (it stays selected). */
    val matchesFilter: Boolean,
)

/** The position shown in the bottom sheet details. */
data class FocusedSeatInfo(
    val seat: Seat,
    val displayState: SeatDisplayState,
    val matchesFilter: Boolean,
)

/** The section whose seat plan is open, with its live numbers. */
data class OpenSectionInfo(val section: Section, val stats: SectionStats)

/**
 * Everything the screen renders, derived from [com.cntn.concertseatmap.state.SeatMapState].
 * Canvas, filter bar and bottom sheet all read this same object, so they can not disagree.
 */
data class ConcertUiState(
    val render: MapSnapshot,
    /** Null on the stadium overview. */
    val openSection: OpenSectionInfo?,
    val filter: SeatFilter,
    val matchCount: Int,
    val selectedItems: List<SelectedSeatItem>,
    val priceLines: List<PriceLine>,
    val totalPrice: Long,
    val focused: FocusedSeatInfo?,
)

/** One-shot message shown in a Snackbar. */
class UiMessage(@StringRes val resId: Int, vararg val args: Any)
