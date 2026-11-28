package com.cntn.concertseatmap.data.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

data class Point(val x: Float, val y: Float)

/**
 * Geometry of a stadium ("discorectangle") bowl: two semicircles joined by two straight sides,
 * all concentric. A ring of the bowl is identified by its [radius] (distance from the axis).
 *
 * Positions around the bowl use a parameter `p` in [0, 5), increasing CLOCKWISE on screen:
 * ```
 *            p = 0 / 5 (top centre, behind the stage)
 *        4..5  ╭──────╮  0..1     top semicircle, centre (cx, cy - halfStraight)
 *              │      │
 *        3..4  │      │  1..2     straight sides
 *              │      │
 *              ╰──────╯           bottom semicircle (p 2..3), centre (cx, cy + halfStraight)
 *               p = 2.5 (bottom centre)
 * ```
 * The same `p` on different radii lies on the same normal, so bands, rows and labels stay
 * aligned across rings. Pure Kotlin → unit-tested.
 */
class StadiumTrack(
    val cx: Float,
    val cy: Float,
    val halfStraight: Float,
) {

    fun point(radius: Float, p: Float): Point {
        val q = ((p % 5f) + 5f) % 5f
        return when {
            q < 1f -> arc(cx, cy - halfStraight, radius, -90f + 90f * q)
            q < 2f -> Point(cx + radius, cy - halfStraight + 2f * halfStraight * (q - 1f))
            q < 3f -> arc(cx, cy + halfStraight, radius, 180f * (q - 2f))
            q < 4f -> Point(cx - radius, cy + halfStraight - 2f * halfStraight * (q - 3f))
            else -> arc(cx, cy - halfStraight, radius, 180f + 90f * (q - 4f))
        }
    }

    /** Points from [p0] to [p1] (either direction) at [radius]; used for bands and text paths. */
    fun polyline(radius: Float, p0: Float, p1: Float, step: Float = 0.01f): List<Point> {
        val steps = maxOf(1, (kotlin.math.abs(p1 - p0) / step).toInt())
        return List(steps + 1) { i -> point(radius, p0 + (p1 - p0) * i / steps) }
    }

    fun length(radius: Float, p0: Float, p1: Float): Float {
        val pts = polyline(radius, p0, p1, 0.002f)
        var total = 0f
        for (i in 1 until pts.size) total += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        return total
    }

    /**
     * Evenly spaced positions (as `p` values) along [p0]..[p1] at [radius], [pitch] apart
     * along the curve, centred in the available length.
     */
    fun placeAlong(radius: Float, p0: Float, p1: Float, pitch: Float, itemSize: Float): List<Float> {
        val samples = 600
        val ps = FloatArray(samples + 1) { p0 + (p1 - p0) * it / samples }
        val cumulative = FloatArray(samples + 1)
        var prev = point(radius, ps[0])
        for (i in 1..samples) {
            val pt = point(radius, ps[i])
            cumulative[i] = cumulative[i - 1] + hypot(pt.x - prev.x, pt.y - prev.y)
            prev = pt
        }
        val total = cumulative[samples]
        if (total < itemSize) return emptyList()
        val count = floor((total - itemSize) / pitch).toInt() + 1
        val start = (total - (count - 1) * pitch) / 2f
        var j = 1
        return List(count) { i ->
            val target = start + i * pitch
            while (j < samples && cumulative[j] < target) j++
            val t = (target - cumulative[j - 1]) / (cumulative[j] - cumulative[j - 1])
            ps[j - 1] + (ps[j] - ps[j - 1]) * t
        }
    }

    private fun arc(centerX: Float, centerY: Float, radius: Float, degrees: Float): Point {
        val rad = degrees * PI.toFloat() / 180f
        return Point(centerX + radius * cos(rad), centerY + radius * sin(rad))
    }
}
