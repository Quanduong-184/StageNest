package com.cntn.cinemaseatmap.ui.map

import com.cntn.cinemaseatmap.data.MockCinemaHallFactory
import com.cntn.cinemaseatmap.data.model.WorldRect
import org.junit.Assert.assertEquals
import org.junit.Test

class SeatHitTesterTest {

    private val hall = MockCinemaHallFactory.create()
    private val tester = SeatHitTester(hall.seats)

    private fun indexOf(id: String) = hall.indexOf(id)

    @Test
    fun everySeatCenterAndCornerHitsItself() {
        hall.seats.forEachIndexed { index, seat ->
            val b = seat.bounds
            assertEquals(seat.id, index, tester.findSeatIndex(b.centerX, b.centerY, 0f))
            assertEquals(seat.id, index, tester.findSeatIndex(b.left + 0.1f, b.top + 0.1f, 0f))
            assertEquals(seat.id, index, tester.findSeatIndex(b.right - 0.1f, b.bottom - 0.1f, 0f))
        }
    }

    @Test
    fun touchJustOutsideBorderUsesTolerance() {
        val b = hall.seatById("E7")!!.bounds
        // 1.5 units left of E7 -> still E7 (E6 is 4.5 units away)
        assertEquals(indexOf("E7"), tester.findSeatIndex(b.left - 1.5f, b.centerY, 3f))
        assertEquals(-1, tester.findSeatIndex(b.left - 1.5f, b.centerY, 1f))
    }

    @Test
    fun gapBetweenSeatsPicksNearest() {
        val e7 = hall.seatById("E7")!!.bounds
        val e8 = hall.seatById("E8")!!.bounds
        val nearE8 = e8.left - 1f // gap is 6 units wide
        assertEquals(indexOf("E8"), tester.findSeatIndex(nearE8, e7.centerY, 4f))
    }

    @Test
    fun aisleAndEmptySpaceMiss() {
        for (aisle in hall.aisles) {
            assertEquals(-1, tester.findSeatIndex(aisle.centerX, aisle.centerY, 8f))
        }
        assertEquals(-1, tester.findSeatIndex(-500f, -500f, 8f))
    }

    @Test
    fun hitTestIsCorrectAfterPanAndZoom() {
        val viewport = Viewport().apply {
            edgePadding = 16f
            setContent(hall.bounds)
            setViewSize(1080f, 1920f, 320f)
            resetToFit()
            zoomBy(3.2f, 250f, 700f)
            panBy(-180f, 95f)
        }
        val target = hall.seatById("H12")!!.bounds
        // Simulate a finger on the screen position of the seat's lower-right area.
        val sx = viewport.worldToScreenX(target.right - 2f)
        val sy = viewport.worldToScreenY(target.bottom - 2f)
        val hit = tester.findSeatIndex(viewport.screenToWorldX(sx), viewport.screenToWorldY(sy), 0f)
        assertEquals(indexOf("H12"), hit)
    }

    @Test
    fun worksWithCustomRects() {
        val seats = hall.seats.take(2).mapIndexed { i, seat ->
            seat.copy(bounds = WorldRect(i * 100f, 0f, i * 100f + 10f, 10f))
        }
        val local = SeatHitTester(seats, cellSize = 7f)
        assertEquals(1, local.findSeatIndex(105f, 5f, 0f))
        assertEquals(-1, local.findSeatIndex(50f, 5f, 5f))
    }
}
