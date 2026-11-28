package com.cntn.concertseatmap.data.model

import kotlin.math.max
import kotlin.math.sqrt

/**
 * Axis-aligned rectangle in WORLD (map) coordinates.
 *
 * Kept as plain Kotlin (no android.graphics dependency) so geometry, hit-testing and the
 * viewport math can be unit-tested on the JVM.
 */
data class WorldRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom

    /** Euclidean distance from (x, y) to the closest point of this rectangle; 0 when inside. */
    fun distanceTo(x: Float, y: Float): Float {
        val dx = max(max(left - x, 0f), x - right)
        val dy = max(max(top - y, 0f), y - bottom)
        return sqrt(dx * dx + dy * dy)
    }

    fun intersects(other: WorldRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}
