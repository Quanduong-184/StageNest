package com.cntn.concertseatmap.ui.map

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
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.MockVenueFactory
import com.cntn.concertseatmap.data.model.Section
import com.cntn.concertseatmap.data.model.Venue
import com.cntn.concertseatmap.data.model.WorldRect
import kotlin.math.min
import kotlin.math.pow

/**
 * The single Canvas surface of the app (no child view per seat). It shows one of two levels:
 *  1. OVERVIEW — the stadium with one tappable shape per section;
 *  2. SECTION  — the seat plan of the open section (150–250 positions).
 *
 * Responsibilities: gestures (pan + fling, pinch-zoom around the fingers' focus, tap with
 * hit-testing in world coordinates), camera animations (Reset View, zoom buttons, level change,
 * "locate seat") and keeping the camera across rotation.
 *
 * It owns NO business state: it draws an immutable [MapSnapshot] given to [render] and reports
 * taps through [Listener]; the ViewModel decides which level is open and what a tap means.
 */
class SeatMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onSectionTapped(sectionCode: String)
        fun onSeatTapped(seatId: String)
        fun onEmptyAreaTapped()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val viewport = Viewport().apply { edgePadding = 16f * density }
    private val overviewRenderer = OverviewRenderer(context)
    private val sectionRenderer = SectionRenderer(context)
    private val backgroundColor = ContextCompat.getColor(context, R.color.cs_bg)

    private var venue: Venue? = null
    private var section: Section? = null
    private val seatTesters = HashMap<String, SeatHitTester>()
    private var snapshot: MapSnapshot? = null

    /** Identifies what is on screen ("overview" or a section code); used to restore the camera. */
    private val contentKey: String get() = section?.code ?: OVERVIEW_KEY

    /** Reused every frame for culling. */
    private val visibleWorld = RectF()

    /** Finger tolerance for hit-testing (screen px), converted to world units at tap time. */
    private val touchTolerancePx = 10f * density
    /** Level of detail: icons from 9dp on screen, position numbers from 18dp. */
    private val iconMinPx = 9f * density
    private val numberMinPx = 18f * density
    /** Zoom used by "locate": a position becomes ~28dp wide (neighbours stay visible). */
    private val focusScale get() = 28f * density / MockVenueFactory.DOT_SIZE

    private var cameraAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private var pulse = 0f

    private val scroller = OverScroller(context)
    private var lastFlingX = 0
    private var lastFlingY = 0
    private var gestureHadScale = false

    private var cameraInitialized = false
    private var pendingCamera: CameraState? = null
    private var pendingFocusSeatId: String? = null

    /** Height covered by the collapsed bottom sheet; excluded from "fit" and pan limits. */
    var bottomInset: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            if (width > 0 && height > 0) onViewportChanged(width, height)
        }

    /** Height covered by the floating section header at the top; excluded from "fit". */
    var topInset: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            if (width > 0 && height > 0) onViewportChanged(width, height)
        }

    // ============================================================== public API

    fun setVenue(newVenue: Venue) {
        if (newVenue === venue) return
        venue = newVenue
        overviewRenderer.setVenue(newVenue)
        viewport.setContent(newVenue.bounds)
        if (width > 0 && height > 0) onViewportChanged(width, height)
        invalidate()
    }

    /** Called whenever the state changes. Switches level if needed; redraws only for a new snapshot. */
    fun render(newSnapshot: MapSnapshot) {
        if (newSnapshot === snapshot) return
        if (newSnapshot.overview !== snapshot?.overview) overviewRenderer.setSnapshot(newSnapshot.overview)
        snapshot = newSnapshot
        val code = newSnapshot.section?.sectionCode
        if (code != section?.code) switchLevel(code)
        invalidate()
    }

    /** Animates back to the default camera of the current level. Selection and filters are kept. */
    fun resetView(animate: Boolean = true) {
        if (venue == null) return
        if (animate) {
            animateCamera(viewport.fitCenterWorldX(), viewport.fitCenterWorldY(), viewport.fitScale())
        } else {
            stopCameraMotion()
            viewport.resetToFit()
            invalidate()
        }
    }

    fun zoomIn() = animateZoom(ZOOM_STEP)

    fun zoomOut() = animateZoom(1f / ZOOM_STEP)

    /**
     * Centres and zooms on a position. If its section is not open yet, the request waits until the
     * ViewModel opens it (see [switchLevel]).
     */
    fun focusOnSeat(seatId: String) {
        val current = section
        val index = current?.indexOf(seatId) ?: -1
        if (current == null || index < 0 || width == 0) {
            pendingFocusSeatId = seatId
            return
        }
        val seat = current.seats[index]
        animateCamera(seat.cx, seat.cy, maxOf(viewport.scale, focusScale))
        startPulse()
    }

    // ============================================================== level switching

    private fun switchLevel(code: String?) {
        val v = venue ?: return
        section = code?.let { v.sectionByCode(it) }
        section?.let { s ->
            sectionRenderer.setSection(s)
            seatTesters.getOrPut(s.code) { SeatHitTester(s.seats) }
        }
        stopCameraMotion()
        // Stadium: stage first (top aligned). Seat plan: centred in the visible area.
        viewport.alignTop = section == null
        viewport.setContent(currentBounds())
        if (width == 0 || height == 0) return // onSizeChanged will place the camera
        viewport.setViewSize(width.toFloat(), height.toFloat(), bottomInset, effectiveTopInset())
        val restored = pendingCamera?.takeIf { it.key == contentKey }
        if (restored != null) {
            applyCamera(restored)
            pendingCamera = null
        } else {
            enterAnimation()
        }
        consumePendingFocus()
    }

    private fun currentBounds(): WorldRect = section?.bounds ?: venue!!.bounds

    /** The section header only floats over the map while a section is open. */
    private fun effectiveTopInset(): Float = if (section != null) topInset else 0f

    /** Short "zoom into the level" animation that ends on the default camera. */
    private fun enterAnimation() {
        val fit = viewport.fitScale()
        viewport.centerOn(viewport.fitCenterWorldX(), viewport.fitCenterWorldY(), fit * 0.86f, clamp = false)
        animateCamera(viewport.fitCenterWorldX(), viewport.fitCenterWorldY(), fit, ENTER_ANIMATION_MS)
    }

    private fun consumePendingFocus() {
        val seatId = pendingFocusSeatId ?: return
        if (section?.indexOf(seatId)?.let { it >= 0 } == true) {
            pendingFocusSeatId = null
            post { focusOnSeat(seatId) }
        }
    }

    // ============================================================== layout & state

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        onViewportChanged(w, h)
    }

    private fun onViewportChanged(w: Int, h: Int) {
        if (venue == null) return
        // Keep what the user was looking at (rotation, multi-window, inset change) when the
        // saved camera belongs to the level that is on screen.
        val keep = pendingCamera?.takeIf { it.key == contentKey }
            ?: if (cameraInitialized) captureCamera() else null
        stopCameraMotion()
        viewport.setViewSize(w.toFloat(), h.toFloat(), bottomInset, effectiveTopInset())
        if (keep != null) applyCamera(keep) else viewport.resetToFit()
        if (pendingCamera?.key == contentKey) pendingCamera = null
        cameraInitialized = true
        consumePendingFocus()
        invalidate()
    }

    private fun captureCamera() = CameraState(
        key = contentKey,
        centerX = viewport.centerWorldX(),
        centerY = viewport.centerWorldY(),
        zoomOfFit = viewport.scale / viewport.fitScale(),
    )

    private fun applyCamera(camera: CameraState) {
        viewport.centerOn(camera.centerX, camera.centerY, camera.zoomOfFit * viewport.fitScale())
    }

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(KEY_SUPER, super.onSaveInstanceState())
        if (cameraInitialized) {
            val camera = captureCamera()
            putString(KEY_CONTENT, camera.key)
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
        val key = state.getString(KEY_CONTENT) ?: return
        pendingCamera = CameraState(key, state.getFloat(KEY_CENTER_X), state.getFloat(KEY_CENTER_Y), state.getFloat(KEY_ZOOM))
        if (key == contentKey && width > 0 && height > 0) onViewportChanged(width, height)
    }

    // ============================================================== drawing

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(backgroundColor)
        val snap = snapshot ?: return
        if (venue == null) return

        visibleWorld.set(
            viewport.screenToWorldX(0f),
            viewport.screenToWorldY(0f),
            viewport.screenToWorldX(width.toFloat()),
            viewport.screenToWorldY(height.toFloat()),
        )
        canvas.save()
        // Same transform as Viewport.worldToScreen: screen = world * scale + translate.
        canvas.translate(viewport.translateX, viewport.translateY)
        canvas.scale(viewport.scale, viewport.scale)
        val sectionSnap = snap.section
        if (section != null && sectionSnap != null) {
            val onScreen = MockVenueFactory.DOT_SIZE * viewport.scale
            val detail = when {
                onScreen >= numberMinPx -> 2
                onScreen >= iconMinPx -> 1
                else -> 0
            }
            sectionRenderer.draw(canvas, sectionSnap, visibleWorld, detail, pulse)
        } else {
            overviewRenderer.draw(canvas)
        }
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

    // Only OnGestureListener (not OnDoubleTapListener): taps arrive immediately in onSingleTapUp.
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
        if (venue == null) return false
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
        val v = venue ?: return
        // Screen -> world with the CURRENT pan/zoom, then hit-test in world space.
        val worldX = viewport.screenToWorldX(screenX)
        val worldY = viewport.screenToWorldY(screenY)
        val open = section
        if (open == null) {
            val hit = v.sectionAt(worldX, worldY)
            if (hit != null) listener?.onSectionTapped(hit.code) else listener?.onEmptyAreaTapped()
            return
        }
        val tester = seatTesters.getOrPut(open.code) { SeatHitTester(open.seats) }
        val tolerance = min(touchTolerancePx / viewport.scale, MAX_TOLERANCE_WORLD)
        val index = tester.findSeatIndex(worldX, worldY, tolerance)
        if (index >= 0) listener?.onSeatTapped(open.seats[index].id) else listener?.onEmptyAreaTapped()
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
    private fun animateCamera(worldX: Float, worldY: Float, targetScale: Float, durationMs: Long = CAMERA_ANIMATION_MS) {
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
            duration = durationMs
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                // Geometric interpolation of scale feels uniform; the centre moves linearly.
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

    private data class CameraState(val key: String, val centerX: Float, val centerY: Float, val zoomOfFit: Float)

    private companion object {
        const val OVERVIEW_KEY = "overview"
        const val ZOOM_STEP = 1.6f
        const val CAMERA_ANIMATION_MS = 380L
        const val ENTER_ANIMATION_MS = 320L
        /** Upper bound for the hit-test tolerance in world units (gap between seats is 6). */
        const val MAX_TOLERANCE_WORLD = 10f
        const val KEY_SUPER = "super"
        const val KEY_CONTENT = "camera_content"
        const val KEY_CENTER_X = "camera_center_x"
        const val KEY_CENTER_Y = "camera_center_y"
        const val KEY_ZOOM = "camera_zoom_of_fit"
    }
}
