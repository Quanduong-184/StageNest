package com.cntn.cinemaseatmap.state

import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.data.model.SeatBlock
import com.cntn.cinemaseatmap.data.model.SeatStatus
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.data.model.WorldRect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatFilterTest {

    private fun seat(row: Char, number: Int, type: SeatType = SeatType.STANDARD) = Seat(
        id = "$row$number", row = row, number = number, type = type, status = SeatStatus.AVAILABLE,
        block = SeatBlock.CENTER, zoneId = "z", bounds = WorldRect(0f, 0f, 1f, 1f),
    )

    @Test
    fun emptyFilterMatchesEverythingAndIsInactive() {
        val filter = SeatFilter()
        assertFalse(filter.isActive)
        assertTrue(filter.matches(seat('A', 1), SeatStatus.BOOKED))
    }

    @Test
    fun queryByRowSeatAndNumber() {
        assertTrue(SeatFilter(query = "e").matches(seat('E', 3), SeatStatus.AVAILABLE))
        assertFalse(SeatFilter(query = "e").matches(seat('F', 3), SeatStatus.AVAILABLE))
        assertTrue(SeatFilter(query = " e 7 ").matches(seat('E', 7), SeatStatus.AVAILABLE))
        assertFalse(SeatFilter(query = "E7").matches(seat('E', 17), SeatStatus.AVAILABLE))
        assertTrue(SeatFilter(query = "7").matches(seat('K', 7), SeatStatus.AVAILABLE))
    }

    @Test
    fun invalidQueryMatchesNothing() {
        assertFalse(SeatFilter(query = "EF").matches(seat('E', 1), SeatStatus.AVAILABLE))
        assertFalse(SeatFilter(query = "E7X").matches(seat('E', 7), SeatStatus.AVAILABLE))
        assertFalse(SeatFilter(query = "#").matches(seat('E', 7), SeatStatus.AVAILABLE))
    }

    @Test
    fun typeAndAvailabilityAreCombinedWithAnd() {
        val filter = SeatFilter(type = SeatType.VIP, onlyAvailable = true)
        assertTrue(filter.isActive)
        assertTrue(filter.matches(seat('F', 1, SeatType.VIP), SeatStatus.AVAILABLE))
        assertFalse(filter.matches(seat('F', 1, SeatType.VIP), SeatStatus.BOOKED))
        assertFalse(filter.matches(seat('A', 1, SeatType.STANDARD), SeatStatus.AVAILABLE))
    }
}
