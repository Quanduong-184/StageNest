package com.cntn.cinemaseatmap.state

import com.cntn.cinemaseatmap.data.MockCinemaHallFactory
import com.cntn.cinemaseatmap.data.model.SeatStatus
import com.cntn.cinemaseatmap.data.model.SeatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatBookingEngineTest {

    private val hall = MockCinemaHallFactory.create()
    private val engine = SeatBookingEngine(hall)

    private fun firstSeat(status: SeatStatus, type: SeatType? = null) =
        hall.seats.first { it.status == status && (type == null || it.type == type) }

    @Test
    fun selectThenDeselectRestoresPreviousDisplayState() {
        val seat = firstSeat(SeatStatus.AVAILABLE)
        val (selected, outcome1) = engine.onSeatTapped(SeatMapState(), seat.id)
        assertEquals(TapOutcome.SELECTED, outcome1)
        assertEquals(SeatDisplayState.SELECTED, engine.displayStateOf(seat, selected))

        val (deselected, outcome2) = engine.onSeatTapped(selected, seat.id)
        assertEquals(TapOutcome.DESELECTED, outcome2)
        assertEquals(SeatDisplayState.AVAILABLE, engine.displayStateOf(seat, deselected))
    }

    @Test
    fun deselectingOneSeatDoesNotTouchOthers() {
        val (a, b) = hall.seats.filter { it.status == SeatStatus.AVAILABLE }.take(2)
        var state = engine.onSeatTapped(SeatMapState(), a.id).first
        state = engine.onSeatTapped(state, b.id).first
        state = engine.deselect(state, a.id)
        assertEquals(listOf(b.id), state.selectedIds)
        val before = hall.seats.map { engine.displayStateOf(it, SeatMapState(selectedIds = listOf(b.id))) }
        val after = hall.seats.map { engine.displayStateOf(it, state) }
        assertEquals(before, after)
    }

    @Test
    fun bookedAndLockedSeatsCannotBeSelectedButAreFocused() {
        val booked = firstSeat(SeatStatus.BOOKED)
        val (s1, o1) = engine.onSeatTapped(SeatMapState(), booked.id)
        assertEquals(TapOutcome.BLOCKED_BOOKED, o1)
        assertTrue(s1.selectedIds.isEmpty())
        assertEquals(booked.id, s1.focusedId)

        val locked = firstSeat(SeatStatus.LOCKED)
        val (s2, o2) = engine.onSeatTapped(SeatMapState(), locked.id)
        assertEquals(TapOutcome.BLOCKED_LOCKED, o2)
        assertTrue(s2.selectedIds.isEmpty())
    }

    @Test
    fun filteredOutSeatCannotBeNewlySelected() {
        val standard = firstSeat(SeatStatus.AVAILABLE, SeatType.STANDARD)
        val state = SeatMapState(filter = SeatFilter(type = SeatType.VIP))
        val (newState, outcome) = engine.onSeatTapped(state, standard.id)
        assertEquals(TapOutcome.BLOCKED_FILTERED, outcome)
        assertTrue(newState.selectedIds.isEmpty())
    }

    @Test
    fun selectionSurvivesFilterChangeAndCanStillBeRemoved() {
        val standard = firstSeat(SeatStatus.AVAILABLE, SeatType.STANDARD)
        var state = engine.onSeatTapped(SeatMapState(), standard.id).first
        state = engine.withFilter(state, SeatFilter(type = SeatType.VIP))
        assertEquals(listOf(standard.id), state.selectedIds)
        state = engine.onSeatTapped(state, standard.id).first
        assertTrue(state.selectedIds.isEmpty())
    }

    @Test
    fun selectionHasNoDuplicatesAndRespectsLimit() {
        val available = hall.seats.filter { it.status == SeatStatus.AVAILABLE }
        var state = SeatMapState()
        for (seat in available.take(SeatBookingEngine.MAX_SELECTION)) {
            state = engine.onSeatTapped(state, seat.id).first
        }
        val (limited, outcome) = engine.onSeatTapped(state, available[SeatBookingEngine.MAX_SELECTION].id)
        assertEquals(TapOutcome.LIMIT_REACHED, outcome)
        assertEquals(SeatBookingEngine.MAX_SELECTION, limited.selectedIds.size)
        assertEquals(limited.selectedIds.size, limited.selectedIds.toSet().size)
    }

    @Test
    fun confirmBookingMarksSeatsBookedAndClearsSelection() {
        val seat = firstSeat(SeatStatus.AVAILABLE, SeatType.VIP)
        val selected = engine.onSeatTapped(SeatMapState(), seat.id).first
        assertEquals(seat.price, engine.totalPrice(selected))
        val (booked, seats) = engine.confirmBooking(selected)
        assertEquals(listOf(seat), seats)
        assertTrue(booked.selectedIds.isEmpty())
        assertEquals(SeatDisplayState.BOOKED, engine.displayStateOf(seat, booked))
    }

    @Test
    fun matchCountFollowsFilter() {
        val vipCount = hall.seats.count { it.type == SeatType.VIP }
        assertEquals(vipCount, engine.matchCount(SeatMapState(filter = SeatFilter(type = SeatType.VIP))))
        assertEquals(0, engine.matchCount(SeatMapState(filter = SeatFilter(query = "Z99"))))
    }
}
