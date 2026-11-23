package com.cntn.cinemaseatmap.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.CinemaRepository
import com.cntn.cinemaseatmap.data.model.CinemaHall
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.state.SeatBookingEngine
import com.cntn.cinemaseatmap.state.SeatFilter
import com.cntn.cinemaseatmap.state.SeatMapState
import com.cntn.cinemaseatmap.state.TapOutcome
import com.cntn.cinemaseatmap.ui.map.SeatRenderSnapshot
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
class CinemaViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    val hall: CinemaHall = CinemaRepository.hall
    private val engine = SeatBookingEngine(hall)

    private var state: SeatMapState = restoreState()

    private val _uiState = MutableStateFlow(buildUiState(state))
    val uiState: StateFlow<CinemaUiState> = _uiState.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    // ============================================================== intents: canvas

    fun onSeatTapped(seatId: String) {
        val (newState, outcome) = engine.onSeatTapped(state, seatId)
        commit(newState)
        reportTap(seatId, outcome)
    }

    fun onEmptyAreaTapped() {
        if (state.focusedId != null) commit(engine.focus(state, null))
    }

    // ============================================================== intents: bottom sheet

    fun focusSeat(seatId: String) = commit(engine.focus(state, seatId))

    fun clearFocus() = commit(engine.focus(state, null))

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
        send(R.string.msg_booked, booked.size, booked.joinToString(", ") { it.id })
    }

    // ============================================================== intents: filter / legend

    fun setTypeFilter(type: SeatType?) = updateFilter(state.filter.copy(type = type))

    fun setOnlyAvailable(onlyAvailable: Boolean) = updateFilter(state.filter.copy(onlyAvailable = onlyAvailable))

    fun setQuery(query: String) {
        if (query == state.filter.query) return
        updateFilter(state.filter.copy(query = query))
    }

    fun clearFilters() = updateFilter(SeatFilter())

    fun setLegendVisible(visible: Boolean) = commit(state.copy(legendVisible = visible))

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

    private fun buildUiState(s: SeatMapState): CinemaUiState {
        val seats = hall.seats
        val matches = BooleanArray(seats.size) { engine.matchesFilter(seats[it], s) }
        val render = SeatRenderSnapshot(
            displayStates = Array(seats.size) { engine.displayStateOf(seats[it], s) },
            // Nothing is dimmed when no filter is active.
            dimmed = BooleanArray(seats.size) { s.filter.isActive && !matches[it] },
            focusedIndex = s.focusedId?.let { hall.indexOf(it) } ?: -1,
        )
        val selected = engine.selectedSeats(s).map { seat ->
            SelectedSeatItem(seat, matchesFilter = matches[hall.indexOf(seat.id)])
        }
        val focused = s.focusedId?.let { hall.seatById(it) }?.let { seat ->
            FocusedSeatInfo(
                seat = seat,
                displayState = engine.displayStateOf(seat, s),
                zoneName = hall.zoneById(seat.zoneId)?.name.orEmpty(),
                matchesFilter = matches[hall.indexOf(seat.id)],
            )
        }
        return CinemaUiState(
            render = render,
            filter = s.filter,
            matchCount = matches.count { it },
            selectedItems = selected,
            totalPrice = engine.totalPrice(s),
            focused = focused,
            legendVisible = s.legendVisible,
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
        savedState[KEY_TYPE] = s.filter.type?.name
        savedState[KEY_ONLY_AVAILABLE] = s.filter.onlyAvailable
        savedState[KEY_QUERY] = s.filter.query
        savedState[KEY_LEGEND] = s.legendVisible
    }

    private fun restoreState(): SeatMapState {
        val validIds = { ids: List<String>? -> ids.orEmpty().filter { hall.seatById(it) != null }.distinct() }
        return SeatMapState(
            selectedIds = validIds(savedState.get<ArrayList<String>>(KEY_SELECTED)),
            focusedId = savedState.get<String>(KEY_FOCUSED)?.takeIf { hall.seatById(it) != null },
            userBookedIds = validIds(savedState.get<ArrayList<String>>(KEY_BOOKED)).toSet(),
            filter = SeatFilter(
                type = savedState.get<String>(KEY_TYPE)?.let { name -> SeatType.entries.firstOrNull { it.name == name } },
                onlyAvailable = savedState.get<Boolean>(KEY_ONLY_AVAILABLE) ?: false,
                query = savedState.get<String>(KEY_QUERY).orEmpty(),
            ),
            legendVisible = savedState.get<Boolean>(KEY_LEGEND) ?: false,
        )
    }

    private companion object {
        const val KEY_SELECTED = "selected_ids"
        const val KEY_FOCUSED = "focused_id"
        const val KEY_BOOKED = "user_booked_ids"
        const val KEY_TYPE = "filter_type"
        const val KEY_ONLY_AVAILABLE = "filter_only_available"
        const val KEY_QUERY = "filter_query"
        const val KEY_LEGEND = "legend_visible"
    }
}
