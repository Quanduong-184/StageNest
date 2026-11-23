package com.cntn.concertseatmap.state

import com.cntn.concertseatmap.data.MockVenueFactory
import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.SeatStatus
import com.cntn.concertseatmap.data.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatBookingEngineTest {

    private val venue = MockVenueFactory.create()
    private val engine = SeatBookingEngine(venue)

    private fun first(status: SeatStatus, category: Category? = null) =
        venue.allSeats.first { it.status == status && (category == null || it.category == category) }

    @Test
    fun selectThenDeselectRestoresPreviousDisplayState() {
        val seat = first(SeatStatus.AVAILABLE)
        val (selected, o1) = engine.onSeatTapped(SeatMapState(), seat.id)
        assertEquals(TapOutcome.SELECTED, o1)
        assertEquals(SeatDisplayState.SELECTED, engine.displayStateOf(seat, selected))
        val (deselected, o2) = engine.onSeatTapped(selected, seat.id)
        assertEquals(TapOutcome.DESELECTED, o2)
        assertEquals(SeatDisplayState.AVAILABLE, engine.displayStateOf(seat, deselected))
    }

    @Test
    fun deselectingOneDoesNotTouchOthers() {
        val (a, b) = venue.allSeats.filter { it.status == SeatStatus.AVAILABLE }.take(2)
        var state = engine.onSeatTapped(SeatMapState(), a.id).first
        state = engine.onSeatTapped(state, b.id).first
        state = engine.deselect(state, a.id)
        assertEquals(listOf(b.id), state.selectedIds)
        val expected = venue.allSeats.map { engine.displayStateOf(it, SeatMapState(selectedIds = listOf(b.id))) }
        assertEquals(expected, venue.allSeats.map { engine.displayStateOf(it, state) })
    }

    @Test
    fun bookedAndLockedCannotBeSelectedButAreFocused() {
        val booked = first(SeatStatus.BOOKED)
        val (s1, o1) = engine.onSeatTapped(SeatMapState(), booked.id)
        assertEquals(TapOutcome.BLOCKED_BOOKED, o1)
        assertTrue(s1.selectedIds.isEmpty())
        assertEquals(booked.id, s1.focusedId)

        val locked = first(SeatStatus.LOCKED)
        val (s2, o2) = engine.onSeatTapped(SeatMapState(), locked.id)
        assertEquals(TapOutcome.BLOCKED_LOCKED, o2)
        assertTrue(s2.selectedIds.isEmpty())
    }

    @Test
    fun filteredOutCannotBeNewlySelected() {
        val standing = first(SeatStatus.AVAILABLE, Category.STANDING)
        val state = SeatMapState(filter = SeatFilter(category = Category.VIP))
        val (newState, outcome) = engine.onSeatTapped(state, standing.id)
        assertEquals(TapOutcome.BLOCKED_FILTERED, outcome)
        assertTrue(newState.selectedIds.isEmpty())
    }

    @Test
    fun selectionSurvivesFilterChangeAndCanStillBeRemoved() {
        val standing = first(SeatStatus.AVAILABLE, Category.STANDING)
        var state = engine.onSeatTapped(SeatMapState(), standing.id).first
        state = engine.withFilter(state, SeatFilter(category = Category.VIP))
        assertEquals(listOf(standing.id), state.selectedIds)
        state = engine.onSeatTapped(state, standing.id).first
        assertTrue(state.selectedIds.isEmpty())
    }

    @Test
    fun noDuplicatesAndLimitIsEnforced() {
        val available = venue.allSeats.filter { it.status == SeatStatus.AVAILABLE }
        var state = SeatMapState()
        for (seat in available.take(SeatBookingEngine.MAX_SELECTION)) state = engine.onSeatTapped(state, seat.id).first
        val (limited, outcome) = engine.onSeatTapped(state, available[SeatBookingEngine.MAX_SELECTION].id)
        assertEquals(TapOutcome.LIMIT_REACHED, outcome)
        assertEquals(SeatBookingEngine.MAX_SELECTION, limited.selectedIds.size)
        assertEquals(limited.selectedIds.size, limited.selectedIds.toSet().size)
    }

    @Test
    fun priceLinesGroupByTierAndSumToTotal() {
        val svip = venue.allSeats.filter { it.tier == Tier.SVIP && it.status == SeatStatus.AVAILABLE }.take(2)
        val cat2 = venue.allSeats.first { it.tier == Tier.CAT2 && it.status == SeatStatus.AVAILABLE }
        var state = SeatMapState()
        (svip + cat2).forEach { state = engine.onSeatTapped(state, it.id).first }
        val lines = engine.priceLines(state)
        assertEquals(listOf(Tier.SVIP, Tier.CAT2), lines.map { it.tier })
        assertEquals(2, lines[0].count)
        assertEquals(engine.totalPrice(state), lines.sumOf { it.subtotal })
        assertEquals(2 * Tier.SVIP.price + Tier.CAT2.price, engine.totalPrice(state))
    }

    @Test
    fun confirmBookingMarksBookedAndClearsSelection() {
        val seat = first(SeatStatus.AVAILABLE, Category.VIP)
        val selected = engine.onSeatTapped(SeatMapState(), seat.id).first
        val (booked, seats) = engine.confirmBooking(selected)
        assertEquals(listOf(seat), seats)
        assertTrue(booked.selectedIds.isEmpty())
        assertEquals(SeatDisplayState.BOOKED, engine.displayStateOf(seat, booked))
    }

    @Test
    fun matchCountFollowsFilter() {
        val vip = venue.allSeats.count { it.category == Category.VIP }
        assertEquals(vip, engine.matchCount(SeatMapState(filter = SeatFilter(category = Category.VIP))))
        assertEquals(0, engine.matchCount(SeatMapState(filter = SeatFilter(query = "ZZZ"))))
    }
}
