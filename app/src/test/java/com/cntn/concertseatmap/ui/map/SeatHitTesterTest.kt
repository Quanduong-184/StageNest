package com.cntn.concertseatmap.ui.map

import com.cntn.concertseatmap.data.MockVenueFactory
import org.junit.Assert.assertEquals
import org.junit.Test

class SeatHitTesterTest {

    private val venue = MockVenueFactory.create()
    private val svip = venue.sectionByCode("SVIPB")!!
    private val fanzone = venue.sectionByCode("FZB")!!
    private val svipTester = SeatHitTester(svip.seats)
    private val fanzoneTester = SeatHitTester(fanzone.seats)

    @Test
    fun everyCentreHitsItselfInEverySection() {
        for (section in venue.sections) {
            val tester = SeatHitTester(section.seats)
            section.seats.forEachIndexed { index, seat ->
                assertEquals(seat.id, index, tester.findSeatIndex(seat.cx, seat.cy, 0f))
            }
        }
    }

    @Test
    fun dotUsesCircleNotBox() {
        val dot = svip.seats[20]
        val r = dot.size / 2f
        // The box corner is outside the circle: no exact hit, but within tolerance it resolves.
        val x = dot.cx + r * 0.95f
        val y = dot.cy + r * 0.95f
        assertEquals(-1, svipTester.findSeatIndex(x, y, 0f))
        assertEquals(20, svipTester.findSeatIndex(x, y, 4f))
    }

    @Test
    fun touchJustOutsideBorderUsesTolerance() {
        val seat = svip.seats.first { it.id == "SVIPB-C-5" }
        val y = seat.cy - seat.size / 2f - 1.5f
        assertEquals(svip.indexOf(seat.id), svipTester.findSeatIndex(seat.cx, y, 3f))
    }

    @Test
    fun gapBetweenTilesPicksNearest() {
        val a = fanzone.seats.first { it.id == "FZB-C-1" }
        val b = fanzone.seats.first { it.id == "FZB-C-2" }
        assertEquals(fanzone.indexOf(b.id), fanzoneTester.findSeatIndex(b.bounds.left - 1f, a.cy, 4f))
        assertEquals(fanzone.indexOf(a.id), fanzoneTester.findSeatIndex(a.bounds.right + 1f, a.cy, 4f))
    }

    @Test
    fun centreAisleAndStageMarkerMiss() {
        // Centre walkway of the standing grid: between seat 6 and 7 of a row.
        val left = fanzone.seats.first { it.id == "FZB-D-6" }
        val right = fanzone.seats.first { it.id == "FZB-D-7" }
        assertEquals(-1, fanzoneTester.findSeatIndex((left.cx + right.cx) / 2f, left.cy, 8f))
        val m = svip.stageMarker
        assertEquals(-1, svipTester.findSeatIndex(m.centerX, m.centerY, 8f))
    }

    @Test
    fun hitTestIsCorrectAfterPanAndZoom() {
        val viewport = Viewport().apply {
            edgePadding = 16f
            setContent(svip.bounds)
            setViewSize(1080f, 1600f, 280f)
            resetToFit()
            zoomBy(2.8f, 200f, 700f)
            panBy(-120f, 180f)
        }
        val target = svip.seats.first { it.id == "SVIPB-F-9" }
        // Finger near the lower-right edge of the circle (inside it), via screen coordinates.
        val sx = viewport.worldToScreenX(target.cx + 6f)
        val sy = viewport.worldToScreenY(target.cy + 6f)
        val hit = svipTester.findSeatIndex(viewport.screenToWorldX(sx), viewport.screenToWorldY(sy), 0f)
        assertEquals(svip.indexOf(target.id), hit)
    }

    @Test
    fun overviewTapAfterPanAndZoomFindsSection() {
        val viewport = Viewport().apply {
            edgePadding = 16f
            setContent(venue.bounds)
            setViewSize(1080f, 1600f, 280f)
            resetToFit()
            zoomBy(2.2f, 540f, 900f)
            panBy(60f, -90f)
        }
        val fz = venue.sectionByCode("FZA")!!
        val center = (fz.overviewShape as com.cntn.concertseatmap.data.model.ZoneShape.Pen).rect
        val sx = viewport.worldToScreenX(center.centerX)
        val sy = viewport.worldToScreenY(center.centerY)
        assertEquals("FZA", venue.sectionAt(viewport.screenToWorldX(sx), viewport.screenToWorldY(sy))?.code)
    }
}
