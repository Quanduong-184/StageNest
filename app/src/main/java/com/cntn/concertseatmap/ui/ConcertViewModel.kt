package com.cntn.concertseatmap.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.VenueRepository
import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.Venue
import com.cntn.concertseatmap.state.SeatBookingEngine
import com.cntn.concertseatmap.state.SeatFilter
import com.cntn.concertseatmap.state.SeatMapState
import com.cntn.concertseatmap.state.TapOutcome
import com.cntn.concertseatmap.ui.map.MapSnapshot
import com.cntn.concertseatmap.ui.map.OverviewSnapshot
import com.cntn.concertseatmap.ui.map.SectionSnapshot
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Owns the single source of truth ([SeatMapState]) and turns user intents into new states.
 *
 *  - Survives rotation because it is a ViewModel.
 *  - Survives process death because every change is written to [SavedStateHandle].
 *  - All rules live in [SeatBookingEngine] (pure, unit-tested); this class only wires them.
 */
class ConcertViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    val venue: Venue = VenueRepository.venue
    private val engine = SeatBookingEngine(venue)

    private var state: SeatMapState = restoreState()

    private val _uiState = MutableStateFlow(buildUiState(state))
    val uiState: StateFlow<ConcertUiState> = _uiState.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    // ============================================================== intents: canvas

    /** Overview level: tapping a section opens its seat plan. */
    fun onSectionTapped(sectionCode: String) = commit(engine.openSection(state, sectionCode))

    /** Back to the stadium overview (selection, focus and filter are kept). */
    fun closeSection() = commit(engine.openSection(state, null))

    fun onSeatTapped(seatId: String) {
        val (newState, outcome) = engine.onSeatTapped(state, seatId)
        commit(newState)
        reportTap(seatId, outcome)
    }

    fun onEmptyAreaTapped() {
        if (state.focusedId != null) commit(engine.focus(state, null))
    }

    // ============================================================== intents: bottom sheet

    /** "Locate" from the sheet: open the position's section and focus it. */
    fun focusSeat(seatId: String) {
        val section = venue.sectionOf(seatId) ?: return
        commit(engine.openSection(engine.focus(state, seatId), section.code))
    }

    fun toggleFocusedSeat() {
        val focusedId = state.focusedId ?: return
        val (newState, outcome) = engine.toggleFocused(state) ?: return
        commit(newState)
        reportTap(focusedId, outcome)
    }

    fun removeSelected(seatId: String) {
        commit(engine.deselect(state, seatId))
        send(R.string.msg_removed, seatId)
    }

    fun clearSelection() {
        if (state.selectedIds.isEmpty()) return
        commit(engine.clearSelection(state))
        send(R.string.msg_selection_cleared)
    }

    fun confirmBooking() {
        if (state.selectedIds.isEmpty()) return
        val (newState, booked) = engine.confirmBooking(state)
        commit(newState)
        send(R.string.msg_booked, booked.size, Labels.money(booked.sumOf { it.price }))
    }

    // ============================================================== intents: filter

    fun setCategoryFilter(category: Category?) = updateFilter(state.filter.copy(category = category))

    fun setOnlyAvailable(onlyAvailable: Boolean) = updateFilter(state.filter.copy(onlyAvailable = onlyAvailable))

    fun setQuery(query: String) {
        if (query == state.filter.query) return
        updateFilter(state.filter.copy(query = query))
    }

    fun clearFilters() = updateFilter(SeatFilter())

    private fun updateFilter(filter: SeatFilter) {
        if (filter == state.filter) return
        commit(engine.withFilter(state, filter))
    }

    // ============================================================== state plumbing

    private fun commit(newState: SeatMapState) {
        if (newState == state) return
        state = newState
        persist(newState)
        _uiState.value = buildUiState(newState)
    }

    private fun buildUiState(s: SeatMapState): ConcertUiState {
        val filterActive = s.filter.isActive
        val searching = s.filter.normalizedQuery.isNotEmpty()

        // Level 1: one entry per section.
        val stats = Array(venue.sections.size) { engine.sectionStats(s, venue.sections[it]) }
        val overview = OverviewSnapshot(
            stats = stats,
            dimmed = BooleanArray(stats.size) { filterActive && stats[it].matches == 0 },
            highlighted = BooleanArray(stats.size) { searching && stats[it].matches > 0 },
        )

        // Level 2: only the open section's positions (150–250).
        val open = s.openSectionCode?.let { venue.sectionByCode(it) }
        val sectionSnapshot = open?.let { section ->
            val seats = section.seats
            SectionSnapshot(
                sectionCode = section.code,
                displayStates = Array(seats.size) { engine.displayStateOf(seats[it], s) },
                // Nothing is dimmed when no filter is active.
                dimmed = BooleanArray(seats.size) { filterActive && !engine.matchesFilter(seats[it], s) },
                focusedIndex = s.focusedId?.let { section.indexOf(it) } ?: -1,
            )
        }

        val selected = engine.selectedSeats(s).map { seat -> SelectedSeatItem(seat, engine.matchesFilter(seat, s)) }
        val focused = s.focusedId?.let { venue.seatById(it) }?.let { seat ->
            FocusedSeatInfo(seat, engine.displayStateOf(seat, s), engine.matchesFilter(seat, s))
        }
        return ConcertUiState(
            render = MapSnapshot(overview, sectionSnapshot),
            openSection = open?.let { OpenSectionInfo(it, stats[venue.sections.indexOf(it)]) },
            filter = s.filter,
            matchCount = stats.sumOf { it.matches },
            selectedItems = selected,
            priceLines = engine.priceLines(s),
            totalPrice = engine.totalPrice(s),
            focused = focused,
        )
    }

    private fun reportTap(seatId: String, outcome: TapOutcome) {
        when (outcome) {
            TapOutcome.SELECTED, TapOutcome.DESELECTED -> Unit // visible immediately on canvas + sheet
            TapOutcome.BLOCKED_BOOKED -> send(R.string.msg_seat_booked, seatId)
            TapOutcome.BLOCKED_LOCKED -> send(R.string.msg_seat_locked, seatId)
            TapOutcome.BLOCKED_FILTERED -> send(R.string.msg_seat_filtered, seatId)
            TapOutcome.LIMIT_REACHED -> send(R.string.msg_limit, SeatBookingEngine.MAX_SELECTION)
        }
    }

    private fun send(resId: Int, vararg args: Any) {
        _messages.trySend(UiMessage(resId, *args))
    }

    private fun persist(s: SeatMapState) {
        savedState[KEY_SELECTED] = ArrayList(s.selectedIds)
        savedState[KEY_FOCUSED] = s.focusedId
        savedState[KEY_BOOKED] = ArrayList(s.userBookedIds)
        savedState[KEY_CATEGORY] = s.filter.category?.name
        savedState[KEY_ONLY_AVAILABLE] = s.filter.onlyAvailable
        savedState[KEY_QUERY] = s.filter.query
        savedState[KEY_OPEN_SECTION] = s.openSectionCode
    }

    private fun restoreState(): SeatMapState {
        val validIds = { ids: List<String>? -> ids.orEmpty().filter { venue.seatById(it) != null }.distinct() }
        return SeatMapState(
            selectedIds = validIds(savedState.get<ArrayList<String>>(KEY_SELECTED)),
            focusedId = savedState.get<String>(KEY_FOCUSED)?.takeIf { venue.seatById(it) != null },
            userBookedIds = validIds(savedState.get<ArrayList<String>>(KEY_BOOKED)).toSet(),
            filter = SeatFilter(
                category = savedState.get<String>(KEY_CATEGORY)?.let { name -> Category.entries.firstOrNull { it.name == name } },
                onlyAvailable = savedState.get<Boolean>(KEY_ONLY_AVAILABLE) ?: false,
                query = savedState.get<String>(KEY_QUERY).orEmpty(),
            ),
            openSectionCode = savedState.get<String>(KEY_OPEN_SECTION)?.takeIf { venue.sectionByCode(it) != null },
        )
    }

    private companion object {
        const val KEY_SELECTED = "selected_ids"
        const val KEY_FOCUSED = "focused_id"
        const val KEY_BOOKED = "user_booked_ids"
        const val KEY_CATEGORY = "filter_category"
        const val KEY_ONLY_AVAILABLE = "filter_only_available"
        const val KEY_QUERY = "filter_query"
        const val KEY_OPEN_SECTION = "open_section"
    }
}
