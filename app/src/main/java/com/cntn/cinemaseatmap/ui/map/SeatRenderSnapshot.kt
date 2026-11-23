package com.cntn.cinemaseatmap.ui.map

import com.cntn.cinemaseatmap.state.SeatDisplayState

/**
 * Everything the canvas needs to know about the CURRENT state, pre-computed outside onDraw().
 * Arrays are indexed like `CinemaHall.seats`, so drawing does no map/set lookups.
 *
 * A new snapshot is created only when the state changes; the view redraws only then
 * (or while the camera moves).
 */
class SeatRenderSnapshot(
    val displayStates: Array<SeatDisplayState>,
    val dimmed: BooleanArray,
    val focusedIndex: Int,
)
