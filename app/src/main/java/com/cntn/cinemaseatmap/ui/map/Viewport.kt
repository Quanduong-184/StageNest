package com.cntn.cinemaseatmap.ui.map

import com.cntn.cinemaseatmap.data.model.WorldRect
import kotlin.math.max
import kotlin.math.min

/**
 * Camera of the map: a uniform scale followed by a translation.
 *
 * ```
 *   screenX = worldX * scale + translateX        worldX = (screenX - translateX) / scale
 *   screenY = worldY * scale + translateY        worldY = (screenY - translateY) / scale
 * ```
 *
 * The canvas is drawn with exactly the same transform (`translate(tx, ty)` then `scale(s, s)`),
 * so drawing and hit-testing can never disagree.
 *
 * Pure Kotlin (no android.*) => fully unit-tested in `ViewportTest`.
 */
class Viewport {

    var scale = 1f
        private set
    var translateX = 0f
        private set
    var translateY = 0f
        private set

    var minScale = 0.1f
        private set
    var maxScale = 10f
        private set

    var viewWidth = 0f
        private set
    var viewHeight = 0f
        private set

    /** Part of the view covered by overlays (collapsed bottom sheet); excluded from "fit". */
    var insetBottom = 0f
        private set

    /** Inner padding used when fitting and as the pan "rubber band" margin, in screen pixels. */
    var edgePadding = 0f

    var content = WorldRect(0f, 0f, 1f, 1f)
        private set

    val hasSize: Boolean get() = viewWidth > 0f && viewHeight > 0f

    /** Visible area (above the bottom inset) in screen coordinates. */
    val availableHeight: Float get() = max(1f, viewHeight - insetBottom)
    val availableCenterX: Float get() = viewWidth / 2f
    val availableCenterY: Float get() = availableHeight / 2f

    // ---------------------------------------------------------------- coordinate conversion

    fun screenToWorldX(screenX: Float): Float = (screenX - translateX) / scale
    fun screenToWorldY(screenY: Float): Float = (screenY - translateY) / scale
    fun worldToScreenX(worldX: Float): Float = worldX * scale + translateX
    fun worldToScreenY(worldY: Float): Float = worldY * scale + translateY

    /** World x/y currently at the center of the available (uncovered) area. */
    fun centerWorldX(): Float = screenToWorldX(availableCenterX)
    fun centerWorldY(): Float = screenToWorldY(availableCenterY)

    // ---------------------------------------------------------------- configuration

    fun setContent(bounds: WorldRect) {
        content = bounds
        updateScaleLimits()
    }

    fun setViewSize(width: Float, height: Float, bottomInset: Float) {
        viewWidth = width
        viewHeight = height
        insetBottom = bottomInset.coerceIn(0f, height * 0.5f)
        updateScaleLimits()
    }

    /** Scale at which the whole content fits in the available area. */
    fun fitScale(): Float {
        if (!hasSize) return 1f
        val w = max(1f, viewWidth - 2 * edgePadding)
        val h = max(1f, availableHeight - 2 * edgePadding)
        return min(w / content.width, h / content.height)
    }

    private fun updateScaleLimits() {
        val fit = fitScale()
        minScale = fit * MIN_ZOOM_OF_FIT
        maxScale = fit * MAX_ZOOM_OF_FIT
        if (hasSize) scale = scale.coerceIn(minScale, maxScale)
    }

    // ---------------------------------------------------------------- camera operations

    /** Raw setter used to restore a previous camera (no clamping). */
    fun setTransform(newScale: Float, newTranslateX: Float, newTranslateY: Float) {
        scale = newScale
        translateX = newTranslateX
        translateY = newTranslateY
    }

    /** Puts the default camera: whole hall fitted and centered in the available area. */
    fun resetToFit() {
        centerOn(content.centerX, content.centerY, fitScale())
    }

    /** Places world point (worldX, worldY) at the center of the available area with [newScale]. */
    fun centerOn(worldX: Float, worldY: Float, newScale: Float, clamp: Boolean = true) {
        scale = newScale.coerceIn(minScale, maxScale)
        translateX = availableCenterX - worldX * scale
        translateY = availableCenterY - worldY * scale
        if (clamp) clampTranslation()
    }

    fun panBy(dx: Float, dy: Float) {
        translateX += dx
        translateY += dy
        clampTranslation()
    }

    /**
     * Zooms by [factor] keeping the world point under (focusX, focusY) fixed on screen:
     * tx' = fx - (fx - tx) * s'/s   (same for y). The applied factor is limited by min/max scale.
     */
    fun zoomBy(factor: Float, focusX: Float, focusY: Float) {
        val newScale = (scale * factor).coerceIn(minScale, maxScale)
        val applied = newScale / scale
        translateX = focusX - (focusX - translateX) * applied
        translateY = focusY - (focusY - translateY) * applied
        scale = newScale
        clampTranslation()
    }

    /**
     * Keeps the map on screen. On each axis at least `minVisible` pixels of content must stay
     * inside the view, where
     *
     *     minVisible = min(viewSize - edgePadding, contentSizeOnScreen * MIN_VISIBLE_FRACTION)
     *
     *  - zoomed in (content much larger than the view): minVisible = viewSize - padding, i.e. the
     *    classic rule "a content edge can not move more than [edgePadding] inside the view";
     *  - zoomed out: at least half of the hall stays visible, so it can never be dragged away
     *    completely, and pinch-zoom near a border is not pushed off its focal point.
     *
     * The bound is continuous in `scale`, so there is no jump while zooming.
     */
    fun clampTranslation() {
        translateX = clampAxis(translateX, content.left, content.right, viewWidth)
        translateY = clampAxis(translateY, content.top, content.bottom, availableHeight)
    }

    private fun clampAxis(t: Float, worldStart: Float, worldEnd: Float, viewSize: Float): Float {
        val contentSize = (worldEnd - worldStart) * scale
        val minVisible = min(viewSize - edgePadding, contentSize * MIN_VISIBLE_FRACTION)
        // content start on screen (worldStart * s + t) <= viewSize - minVisible
        val maxT = viewSize - minVisible - worldStart * scale
        // content end on screen (worldEnd * s + t) >= minVisible
        val minT = minVisible - worldEnd * scale
        return if (minT <= maxT) t.coerceIn(minT, maxT) else (minT + maxT) / 2f
    }

    companion object {
        /** Zoom out a little beyond "fit" so the whole hall can be seen with margin. */
        const val MIN_ZOOM_OF_FIT = 0.8f
        /** Zoom in up to 6x the fitted scale (seat numbers become large and easy to tap). */
        const val MAX_ZOOM_OF_FIT = 6f
        /** Fraction of the (zoomed-out) hall that must always remain visible while panning. */
        const val MIN_VISIBLE_FRACTION = 0.5f
    }
}
