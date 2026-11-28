package com.cntn.concertseatmap.ui

import androidx.annotation.StringRes
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.state.PriceLine
import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.state.SeatFilter
import com.cntn.concertseatmap.state.SectionStats
import com.cntn.concertseatmap.ui.map.MapSnapshot

data class SelectedSeatItem(
    val seat: Seat,
    /** False when the position is hidden by the current filter (it stays selected). */
    val matchesFilter: Boolean,
)

data class FocusedSeatInfo(
    val seat: Seat,
    val displayState: SeatDisplayState,
    val matchesFilter: Boolean,
)

data class OpenSectionInfo(val section: Section, val stats: SectionStats)

/**
 * Render state derived from [com.cntn.concertseatmap.state.SeatMapState],
 * shared by the canvas, filters and bottom sheet.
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

class UiMessage(@StringRes val resId: Int, vararg val args: Any)
