package com.cntn.concertseatmap.data

import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.SeatStatus
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.data.model.ZoneShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class MockVenueFactoryTest {

    private val venue = MockVenueFactory.create()

    @Test
    fun everySeatPlanHas150To250Positions() {
        assertEquals(13, venue.sections.size)
        for (section in venue.sections) {
            assertTrue("${section.code} = ${section.seats.size}", section.seats.size in 150..250)
        }
        assertTrue(venue.allSeats.size > 2000)
    }

    @Test
    fun idsAreUniqueAcrossTheVenue() {
        assertEquals(venue.allSeats.size, venue.allSeats.map { it.id }.toSet().size)
    }

    @Test
    fun positionsInASectionDoNotOverlap() {
        for (section in venue.sections) {
            val seats = section.seats
            for (i in seats.indices) {
                for (j in i + 1 until seats.size) {
                    val a = seats[i]
                    val b = seats[j]
                    if (a.shape == SeatShape.DOT) {
                        assertTrue("${a.id} / ${b.id}", hypot(a.cx - b.cx, a.cy - b.cy) >= a.size + 4f)
                    } else {
                        assertFalse("${a.id} / ${b.id}", a.bounds.intersects(b.bounds))
                    }
                }
            }
        }
    }

    @Test
    fun seatPlanFitsItsBoundsBelowTheStageMarker() {
        for (section in venue.sections) {
            for (seat in section.seats) {
                val b = seat.bounds
                assertTrue(seat.id, section.bounds.contains(b.left, b.top) && section.bounds.contains(b.right, b.bottom))
                assertTrue(seat.id, b.top > section.stageMarker.bottom)
            }
            section.rowLabels.forEach { assertTrue(section.code, section.bounds.contains(it.x, it.y)) }
        }
    }

    @Test
    fun rowsAreLetteredFromTheStage() {
        val svip = venue.sectionByCode("SVIPB")!!
        val rowA = svip.seats.filter { it.rowLabel == "A" }
        val rowB = svip.seats.filter { it.rowLabel == "B" }
        assertEquals(14, rowA.size)
        assertEquals(15, rowB.size) // rows grow towards the back
        assertTrue(rowA.maxOf { it.cy } < rowB.maxOf { it.cy })
    }

    @Test
    fun shapesAndCategoriesMatch() {
        for (seat in venue.allSeats) {
            val expected = if (seat.category == Category.STANDING) SeatShape.TILE else SeatShape.DOT
            assertEquals(seat.id, expected, seat.shape)
        }
        assertEquals(Category.entries.toSet(), venue.allSeats.map { it.category }.toSet())
        assertEquals(Tier.entries.toSet(), venue.allSeats.map { it.tier }.toSet())
        assertEquals(SeatStatus.entries.toSet(), venue.allSeats.map { it.status }.toSet())
    }

    @Test
    fun overviewHitTestFindsEachSection() {
        for (section in venue.sections) {
            val probe = when (val shape = section.overviewShape) {
                is ZoneShape.Pen -> shape.rect.centerX to shape.rect.centerY
                is ZoneShape.Band -> venue.track.point((shape.innerRadius + shape.outerRadius) / 2f, (shape.p0 + shape.p1) / 2f)
                    .let { it.x to it.y }
            }
            assertEquals(section.code, venue.sectionAt(probe.first, probe.second)?.code)
        }
        // Stage, field centre and concourse are not sections.
        assertNull(venue.sectionAt(venue.stage.centerX, venue.stage.centerY))
        assertNull(venue.sectionAt(venue.foh.centerX, venue.foh.centerY))
        val concourse = venue.track.point((venue.concourseInner + venue.concourseOuter) / 2f, 1.5f)
        assertNull(venue.sectionAt(concourse.x, concourse.y))
    }

    @Test
    fun fixedLockedPositionsAndDeterminism() {
        assertEquals(SeatStatus.LOCKED, venue.seatById("CAT1-A-9")?.status)
        assertEquals(venue.allSeats, MockVenueFactory.create().allSeats)
    }
}
