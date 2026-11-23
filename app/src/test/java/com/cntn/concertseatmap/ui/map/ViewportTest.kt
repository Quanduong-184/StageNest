package com.cntn.concertseatmap.ui.map

import com.cntn.concertseatmap.data.model.WorldRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ViewportTest {

    private val eps = 1e-3f
    private lateinit var viewport: Viewport

    @Before
    fun setUp() {
        viewport = Viewport().apply {
            edgePadding = 20f
            setContent(WorldRect(0f, 0f, 900f, 800f))
            setViewSize(1080f, 2000f, bottomInset = 300f)
            resetToFit()
        }
    }

    @Test
    fun screenWorldRoundTrip() {
        viewport.zoomBy(2.3f, 400f, 900f)
        viewport.panBy(-120f, 45f)
        val sx = 321f
        val sy = 654f
        val wx = viewport.screenToWorldX(sx)
        val wy = viewport.screenToWorldY(sy)
        assertEquals(sx, viewport.worldToScreenX(wx), eps)
        assertEquals(sy, viewport.worldToScreenY(wy), eps)
    }

    @Test
    fun fitCentersHorizontallyAndAlignsToTop() {
        assertEquals(viewport.fitScale(), viewport.scale, eps)
        assertEquals(450f, viewport.centerWorldX(), 0.5f)
        // Width-limited portrait view with spare height: content top sits at the padding.
        assertEquals(viewport.edgePadding, viewport.worldToScreenY(0f), 0.5f)
    }

    @Test
    fun zoomKeepsWorldPointUnderFingersFixed() {
        val focusX = 700f
        val focusY = 600f
        val worldX = viewport.screenToWorldX(focusX)
        val worldY = viewport.screenToWorldY(focusY)
        viewport.zoomBy(1.8f, focusX, focusY)
        assertEquals(worldX, viewport.screenToWorldX(focusX), 0.01f)
        assertEquals(worldY, viewport.screenToWorldY(focusY), 0.01f)
    }

    @Test
    fun zoomIsClampedToLimits() {
        repeat(50) { viewport.zoomBy(1.5f, 500f, 500f) }
        assertEquals(viewport.maxScale, viewport.scale, eps)
        repeat(50) { viewport.zoomBy(0.5f, 500f, 500f) }
        assertEquals(viewport.minScale, viewport.scale, eps)
    }

    @Test
    fun panCannotDragContentOffScreen() {
        viewport.zoomBy(4f, 540f, 800f)
        viewport.panBy(100_000f, 100_000f)
        // Content left/top edge may not go further right/down than the padding.
        assertTrue(viewport.worldToScreenX(0f) <= viewport.edgePadding + eps)
        assertTrue(viewport.worldToScreenY(0f) <= viewport.edgePadding + eps)
        viewport.panBy(-200_000f, -200_000f)
        assertTrue(viewport.worldToScreenX(900f) >= viewport.viewWidth - viewport.edgePadding - eps)
        assertTrue(viewport.worldToScreenY(800f) >= viewport.availableHeight - viewport.edgePadding - eps)
    }

    @Test
    fun zoomedOutMapKeepsAtLeastHalfVisible() {
        repeat(10) { viewport.zoomBy(0.5f, 540f, 800f) }
        viewport.panBy(100_000f, 0f)
        val contentWidth = 900f * viewport.scale
        val visible = viewport.viewWidth - viewport.worldToScreenX(0f)
        assertTrue(visible >= contentWidth * Viewport.MIN_VISIBLE_FRACTION - eps)
        viewport.panBy(0f, -100_000f)
        assertTrue(viewport.worldToScreenY(800f) >= 800f * viewport.scale * Viewport.MIN_VISIBLE_FRACTION - eps)
    }

    @Test
    fun topInsetIsExcludedAndCentredModeCentres() {
        val v = Viewport().apply {
            edgePadding = 20f
            alignTop = false
            setContent(WorldRect(0f, 0f, 900f, 800f))
            setViewSize(1080f, 2000f, bottomInset = 300f, topInset = 200f)
            resetToFit()
        }
        // Visible area is y in [200, 1700]: the content is centred in it, never under the top overlay.
        assertEquals(400f, v.centerWorldY(), 0.5f)
        assertEquals(950f, v.availableCenterY, eps)
        assertTrue(v.worldToScreenY(0f) >= 200f)
        v.panBy(0f, 100_000f)
        // Dragged far down: at least half of the content is still inside the visible band.
        val visible = 200f + v.availableHeight - v.worldToScreenY(0f)
        assertTrue(visible >= 800f * v.scale * Viewport.MIN_VISIBLE_FRACTION - eps)
    }

    @Test
    fun centerOnPutsPointInMiddle() {
        viewport.centerOn(100f, 120f, viewport.fitScale() * 3f, clamp = false)
        assertEquals(100f, viewport.centerWorldX(), eps)
        assertEquals(120f, viewport.centerWorldY(), eps)
    }
}
