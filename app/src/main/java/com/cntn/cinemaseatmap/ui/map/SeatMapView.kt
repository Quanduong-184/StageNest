package com.cntn.cinemaseatmap.ui.map

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.OverScroller
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.MockCinemaHallFactory
import com.cntn.cinemaseatmap.data.model.CinemaHall
import kotlin.math.min
import kotlin.math.pow

/**
 * The single Canvas surface that draws the whole hall (no child views per seat).
 *
 * Responsibilities:
 *  - gestures: one-finger pan (+ fling), two-finger pinch-zoom around the fingers' focus,
 *    tap with hit-testing in world coordinates;
 *  - camera animations (Reset View, zoom buttons, "locate seat");
 *  - keeping the camera across rotation (onSaveInstanceState).
 *
 * It does NOT own any seat state: it receives an immutable [SeatRenderSnapshot] via [render]
 * and reports taps through [Listener]. The ViewModel decides what a tap means.
 */
class SeatMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onSeatTapped(seatId: String)
        fun onEmptyAreaTapped()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val viewport = Viewport().apply { edgePadding = 16f * density }
    private val renderer = SeatMapRenderer(context)
    private val backgroundColor = ContextCompat.getColor(context, R.color.cinema_background)

    private var hall: CinemaHall? = null
    private var hitTester: SeatHitTester? = null
    private var snapshot: SeatRenderSnapshot? = null

    /** Reused every frame for culling. */
    private val visibleWorld = RectF()

    /** Finger tolerance for hit-testing (screen px), converted to world units at tap time. */
    private val touchTolerancePx = 10f * density
    /** Seat numbers are drawn only when a seat is at least this big on screen. */
    private val seatLabelMinPx = 20f * density
    /** Zoom used by "locate seat": a seat becomes ~44dp wide. */
    private val focusScale get() = 44f * density / MockCinemaHallFactory.SEAT_SIZE

    private var cameraAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private var pulse = 0f

    private val scroller = OverScroller(context)
    private var lastFlingX = 0
    private var lastFlingY = 0
    private var gestureHadScale = false

    private var cameraInitialized = false
    private var pendingCamera: CameraState? = null

    /** Height covered by the collapsed bottom sheet; excluded from "fit" and pan limits. */
    var bottomInset: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            if (width > 0 && height > 0) onViewportChanged(width, height)
        }

    // ============================================================== public API

    fun setHall(newHall: CinemaHall) {
        if (newHall === hall) return
        hall = newHall
        hitTester = SeatHitTester(newHall.seats)
        renderer.setHall(newHall)
        viewport.setContent(newHall.bounds)
        if (width > 0 && height > 0) onViewportChanged(width, height)
        invalidate()
    }

    /** Called whenever the state changes. Redraws only if the snapshot is a new object. */
    fun render(newSnapshot: SeatRenderSnapshot) {
        if (newSnapshot === snapshot) return
        snapshot = newSnapshot
        invalidate()
    }

    /** Animates back to the default camera. Selection and filters are not touched. */
    fun resetView(animate: Boolean = true) {
        val hall = hall ?: return
        if (animate) {
            animateCamera(hall.bounds.centerX, hall.bounds.centerY, viewport.fitScale())
        } else {
            stopCameraMotion()
            viewport.resetToFit()
            invalidate()
        }
    }

    fun zoomIn() = animateZoom(ZOOM_STEP)

    fun zoomOut() = animateZoom(1f / ZOOM_STEP)

    /** Centers and zooms on a seat (used when the user picks it in the bottom sheet). */
    fun focusOnSeat(seatId: String) {
        val seat = hall?.seatById(seatId) ?: return
        val targetScale = maxOf(viewport.scale, focusScale)
        animateCamera(seat.bounds.centerX, seat.bounds.centerY, targetScale)
        startPulse()
    }

    // ============================================================== layout & state

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        onViewportChanged(w, h)
    }

    private fun onViewportChanged(w: Int, h: Int) {
        if (hall == null) return
        // Keep what the user was looking at (rotation, multi-window resize, inset change).
        val keep = pendingCamera ?: if (cameraInitialized) captureCamera() else null
        stopCameraMotion()
        viewport.setViewSize(w.toFloat(), h.toFloat(), bottomInset)
        if (keep != null) {
            viewport.centerOn(keep.centerX, keep.centerY, keep.zoomOfFit * viewport.fitScale())
        } else {
            viewport.resetToFit()
        }
        pendingCamera = null
        cameraInitialized = true
        invalidate()
    }

    private fun captureCamera() = CameraState(
        centerX = viewport.centerWorldX(),
        centerY = viewport.centerWorldY(),
        zoomOfFit = viewport.scale / viewport.fitScale(),
    )

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(KEY_SUPER, super.onSaveInstanceState())
        if (cameraInitialized) {
            val camera = captureCamera()
            putFloat(KEY_CENTER_X, camera.centerX)
            putFloat(KEY_CENTER_Y, camera.centerY)
            putFloat(KEY_ZOOM, camera.zoomOfFit)
        }
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, KEY_SUPER, Parcelable::class.java))
        if (state.containsKey(KEY_ZOOM)) {
            pendingCamera = CameraState(state.getFloat(KEY_CENTER_X), state.getFloat(KEY_CENTER_Y), state.getFloat(KEY_ZOOM))
            if (width > 0 && height > 0) onViewportChanged(width, height)
        }
    }

    // ============================================================== drawing

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(backgroundColor)
        val snap = snapshot ?: return
        if (hall == null) return

        visibleWorld.set(
            viewport.screenToWorldX(0f),
            viewport.screenToWorldY(0f),
            viewport.screenToWorldX(width.toFloat()),
            viewport.screenToWorldY(height.toFloat()),
        )
        val showLabels = MockCinemaHallFactory.SEAT_SIZE * viewport.scale >= seatLabelMinPx

        canvas.save()
        // Same transform as Viewport.worldToScreen: screen = world * scale + translate.
        canvas.translate(viewport.translateX, viewport.translateY)
        canvas.scale(viewport.scale, viewport.scale)
        renderer.draw(canvas, snap, visibleWorld, showLabels, pulse)
        canvas.restore()
    }

    // ============================================================== gestures

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private var lastFocusX = 0f
            private var lastFocusY = 0f

            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                gestureHadScale = true
                stopCameraMotion()
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                // Moving both fingers together also pans the map.
                viewport.panBy(detector.focusX - lastFocusX, detector.focusY - lastFocusY)
                viewport.zoomBy(detector.scaleFactor, detector.focusX, detector.focusY)
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                invalidate()
                return true
            }
        },
    ).apply {
        // Double-tap-and-drag zoom would conflict with tapping seats quickly.
        isQuickScaleEnabled = false
    }

    // Implements only OnGestureListener (not OnDoubleTapListener) so taps are delivered
    // immediately in onSingleTapUp without waiting for a possible double tap.
    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.OnGestureListener {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onShowPress(e: MotionEvent) = Unit

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (gestureHadScale) return false
                performClick()
                handleTap(e.x, e.y)
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (gestureHadScale || e2.pointerCount > 1) return false
                viewport.panBy(-distanceX, -distanceY)
                invalidate()
                return true
            }

            override fun onLongPress(e: MotionEvent) = Unit

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (gestureHadScale) return false
                lastFlingX = 0
                lastFlingY = 0
                scroller.fling(0, 0, velocityX.toInt(), velocityY.toInt(), Int.MIN_VALUE, Int.MAX_VALUE, Int.MIN_VALUE, Int.MAX_VALUE)
                postInvalidateOnAnimation()
                return true
            }
        },
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (hall == null) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            gestureHadScale = false
            stopCameraMotion()
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun handleTap(screenX: Float, screenY: Float) {
        val hall = hall ?: return
        val tester = hitTester ?: return
        // Screen -> world with the CURRENT pan/zoom, then hit-test in world space.
        val worldX = viewport.screenToWorldX(screenX)
        val worldY = viewport.screenToWorldY(screenY)
        val tolerance = min(touchTolerancePx / viewport.scale, MAX_TOLERANCE_WORLD)
        val index = tester.findSeatIndex(worldX, worldY, tolerance)
        if (index >= 0) listener?.onSeatTapped(hall.seats[index].id) else listener?.onEmptyAreaTapped()
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            val dx = scroller.currX - lastFlingX
            val dy = scroller.currY - lastFlingY
            lastFlingX = scroller.currX
            lastFlingY = scroller.currY
            val beforeX = viewport.translateX
            val beforeY = viewport.translateY
            viewport.panBy(dx.toFloat(), dy.toFloat())
            if (beforeX == viewport.translateX && beforeY == viewport.translateY && (dx != 0 || dy != 0)) {
                scroller.forceFinished(true) // hit the pan limit on both axes
            }
            postInvalidateOnAnimation()
        }
    }

    // ============================================================== animations

    private fun animateZoom(factor: Float) {
        animateCamera(viewport.centerWorldX(), viewport.centerWorldY(), viewport.scale * factor)
    }

    /**
     * Smoothly moves the camera so (worldX, worldY) ends in the middle of the visible area.
     * The end position is clamped first, so the animation never "jumps" when it finishes.
     */
    private fun animateCamera(worldX: Float, worldY: Float, targetScale: Float) {
        stopCameraMotion()
        val startScale = viewport.scale
        val startTx = viewport.translateX
        val startTy = viewport.translateY
        val startCx = viewport.centerWorldX()
        val startCy = viewport.centerWorldY()

        viewport.centerOn(worldX, worldY, targetScale, clamp = true)
        val endScale = viewport.scale
        val endCx = viewport.centerWorldX()
        val endCy = viewport.centerWorldY()
        viewport.setTransform(startScale, startTx, startTy)

        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = CAMERA_ANIMATION_MS
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                // Geometric interpolation of scale feels uniform; centre moves linearly.
                val s = startScale * (endScale / startScale).pow(t)
                viewport.centerOn(startCx + (endCx - startCx) * t, startCy + (endCy - startCy) * t, s, clamp = false)
                invalidate()
            }
            doOnEnd {
                viewport.clampTranslation()
                invalidate()
            }
            start()
        }
    }

    private fun startPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            repeatCount = 5
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            doOnEnd {
                pulse = 0f
                invalidate()
            }
            start()
        }
    }

    private fun stopCameraMotion() {
        cameraAnimator?.cancel()
        cameraAnimator = null
        scroller.forceFinished(true)
    }

    override fun onDetachedFromWindow() {
        stopCameraMotion()
        pulseAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private data class CameraState(val centerX: Float, val centerY: Float, val zoomOfFit: Float)

    private companion object {
        const val ZOOM_STEP = 1.6f
        const val CAMERA_ANIMATION_MS = 380L
        /** Upper bound for the hit-test tolerance in world units (seat gap is 6). */
        const val MAX_TOLERANCE_WORLD = 10f
        const val KEY_SUPER = "super"
        const val KEY_CENTER_X = "camera_center_x"
        const val KEY_CENTER_Y = "camera_center_y"
        const val KEY_ZOOM = "camera_zoom_of_fit"
    }
}
