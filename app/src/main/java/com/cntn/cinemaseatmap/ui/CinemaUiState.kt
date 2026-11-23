package com.cntn.cinemaseatmap.ui

import androidx.annotation.StringRes
import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.state.SeatDisplayState
import com.cntn.cinemaseatmap.state.SeatFilter
import com.cntn.cinemaseatmap.ui.map.SeatRenderSnapshot

/** One row of the "selected seats" list in the bottom sheet. */
data class SelectedSeatItem(
    val seat: Seat,
    /** False when the seat is hidden by the current filter (it stays selected). */
    val matchesFilter: Boolean,
)

/** The seat shown in the bottom sheet details. */
data class FocusedSeatInfo(
    val seat: Seat,
    val displayState: SeatDisplayState,
    val zoneName: String,
    val matchesFilter: Boolean,
)

/**
 * Everything the screen renders, derived from [com.cntn.cinemaseatmap.state.SeatMapState].
 * Canvas, filter bar and bottom sheet all read this same object, so they can not disagree.
 */
data class CinemaUiState(
    val render: SeatRenderSnapshot,
    val filter: SeatFilter,
    val matchCount: Int,
    val selectedItems: List<SelectedSeatItem>,
    val totalPrice: Long,
    val focused: FocusedSeatInfo?,
    val legendVisible: Boolean,
)

/** One-shot message shown in a Snackbar. */
class UiMessage(@StringRes val resId: Int, vararg val args: Any)
