package com.cntn.cinemaseatmap.data

import com.cntn.cinemaseatmap.data.model.SeatStatus
import com.cntn.cinemaseatmap.data.model.SeatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockCinemaHallFactoryTest {

    private val hall = MockCinemaHallFactory.create()

    @Test
    fun seatCountIsWithinExamRange() {
        assertEquals(198, hall.seats.size)
        assertTrue(hall.seats.size in 150..250)
    }

    @Test
    fun seatIdsAreUnique() {
        assertEquals(hall.seats.size, hall.seats.map { it.id }.toSet().size)
    }

    @Test
    fun seatsDoNotOverlap() {
        val seats = hall.seats
        for (i in seats.indices) {
            for (j in i + 1 until seats.size) {
                assertFalse("${seats[i].id} overlaps ${seats[j].id}", seats[i].bounds.intersects(seats[j].bounds))
            }
        }
    }

    @Test
    fun seatsStayInsideHallBoundsAndZones() {
        for (seat in hall.seats) {
            val b = seat.bounds
            assertTrue(hall.bounds.contains(b.left, b.top) && hall.bounds.contains(b.right, b.bottom))
            val zone = hall.zoneById(seat.zoneId)!!
            assertTrue(zone.bounds.contains(b.centerX, b.centerY))
            assertEquals(zone.type, seat.type)
        }
    }

    @Test
    fun seatsNeverSitInsideAnAisle() {
        for (seat in hall.seats) {
            for (aisle in hall.aisles) {
                assertFalse(seat.id, seat.bounds.intersects(aisle))
            }
        }
    }

    @Test
    fun allTypesAndStatusesArePresent() {
        assertEquals(SeatType.entries.toSet(), hall.seats.map { it.type }.toSet())
        assertEquals(SeatStatus.entries.toSet(), hall.seats.map { it.status }.toSet())
    }

    @Test
    fun generationIsDeterministic() {
        val again = MockCinemaHallFactory.create()
        assertEquals(hall.seats, again.seats)
    }
}
