package com.cntn.concertseatmap.ui.map

import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.state.SectionStats

/**
 * Everything the canvas needs about the CURRENT state, pre-computed outside onDraw().
 * A new snapshot object is created only when the state changes; the view redraws only then
 * (or while the camera moves).
 */
class MapSnapshot(
    val overview: OverviewSnapshot,
    /** Non-null when a section's seat plan is open. */
    val section: SectionSnapshot?,
)

/** Stadium level: one entry per `Venue.sections`, same order. */
class OverviewSnapshot(
    val stats: Array<SectionStats>,
    /** Filter active and the section has no matching position. */
    val dimmed: BooleanArray,
    /** A search is active and this section contains matches. */
    val highlighted: BooleanArray,
)

/** Seat-plan level: arrays indexed like `Section.seats`. */
class SectionSnapshot(
    val sectionCode: String,
    val displayStates: Array<SeatDisplayState>,
    val dimmed: BooleanArray,
    val focusedIndex: Int,
)
