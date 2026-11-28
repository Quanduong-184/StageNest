package com.cntn.concertseatmap.data

import com.cntn.concertseatmap.data.model.StadiumTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class StadiumTrackTest {

    private val track = StadiumTrack(cx = 400f, cy = 500f, halfStraight = 100f)

    @Test
    fun pathIsContinuousAtSegmentJoints() {
        for (p in listOf(1f, 2f, 3f, 4f)) {
            val before = track.point(300f, p - 1e-4f)
            val after = track.point(300f, p + 1e-4f)
            assertTrue("joint $p", hypot(before.x - after.x, before.y - after.y) < 0.5f)
        }
        val start = track.point(300f, 0f)
        val end = track.point(300f, 4.9999f)
        assertTrue(hypot(start.x - end.x, start.y - end.y) < 0.5f)
    }

    @Test
    fun keyPointsAreWhereExpected() {
        val top = track.point(300f, 0f)
        assertEquals(400f, top.x, 0.01f)
        assertEquals(500f - 100f - 300f, top.y, 0.01f)
        val bottom = track.point(300f, 2.5f)
        assertEquals(400f, bottom.x, 0.01f)
        assertEquals(500f + 100f + 300f, bottom.y, 0.01f)
        val right = track.point(300f, 1.5f)
        assertEquals(700f, right.x, 0.01f)
        assertEquals(500f, right.y, 0.01f)
    }

    @Test
    fun placeAlongKeepsRequestedSpacing() {
        val ps = track.placeAlong(300f, 0.5f, 1.5f, pitch = 26f, itemSize = 18f)
        assertTrue(ps.size > 5)
        for (i in 1 until ps.size) {
            val a = track.point(300f, ps[i - 1])
            val b = track.point(300f, ps[i])
            assertEquals(26f, hypot(a.x - b.x, a.y - b.y), 0.6f)
        }
    }
}
