package com.cntn.cinemaseatmap.ui.map

import com.cntn.cinemaseatmap.data.model.Seat
import kotlin.math.floor

/**
 * Finds the seat under a point given in WORLD coordinates.
 *
 * Seats are put in a uniform grid of buckets once (O(n)); a query only inspects the few
 * buckets around the touch point instead of all seats.
 *
 * Algorithm:
 *  1. A seat whose rectangle contains the point wins immediately (exact hit).
 *  2. Otherwise, the closest seat whose distance to the point is <= [tolerance] wins
 *     (touch near the border / in the small gap between seats).
 *  3. Otherwise there is no hit (aisle, labels, empty space).
 */
class SeatHitTester(
    private val seats: List<Seat>,
    private val cellSize: Float = 80f,
) {
    private val buckets = HashMap<Long, MutableList<Int>>()

    init {
        seats.forEachIndexed { index, seat ->
            val b = seat.bounds
            for (cx in cell(b.left)..cell(b.right)) {
                for (cy in cell(b.top)..cell(b.bottom)) {
                    buckets.getOrPut(key(cx, cy)) { mutableListOf() }.add(index)
                }
            }
        }
    }

    /** @return index into the seat list, or -1. */
    fun findSeatIndex(worldX: Float, worldY: Float, tolerance: Float): Int {
        var bestIndex = -1
        var bestDistance = Float.MAX_VALUE
        for (cx in cell(worldX - tolerance)..cell(worldX + tolerance)) {
            for (cy in cell(worldY - tolerance)..cell(worldY + tolerance)) {
                val indices = buckets[key(cx, cy)] ?: continue
                for (index in indices) {
                    val bounds = seats[index].bounds
                    if (bounds.contains(worldX, worldY)) return index
                    val distance = bounds.distanceTo(worldX, worldY)
                    if (distance <= tolerance && distance < bestDistance) {
                        bestDistance = distance
                        bestIndex = index
                    }
                }
            }
        }
        return bestIndex
    }

    private fun cell(value: Float): Int = floor(value / cellSize).toInt()

    private fun key(cx: Int, cy: Int): Long = (cx.toLong() shl 32) or (cy.toLong() and 0xffffffffL)
}
