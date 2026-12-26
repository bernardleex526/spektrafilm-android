package com.spektrafilm.app

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.OverScroller
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Fit-to-screen darkroom image view with smooth animated double-tap zoom (1x <-> 3x),
 * pinch zoom, inertial fling pan when zoomed, single-tap immersive toggle callback,
 * and haptic press-and-hold before/after comparison.
 *
 * Swapping in a bitmap of the same dimensions keeps the active zoom & pan untouched,
 * so live 120Hz preview updates never jump.
 */
class ZoomImageView(context: Context) : ImageView(context) {

    var onHold: ((Boolean) -> Unit)? = null
    var onSingleTap: (() -> Unit)? = null
    var onZoomChanged: ((Float) -> Unit)? = null

    val currentZoom: Float get() = zoom()

    private val current = Matrix()
    private val tempFit = Matrix()
    private val tempRect = RectF()
    private val tempValsA = FloatArray(9)
    private val tempValsB = FloatArray(9)
    private val animStart = FloatArray(9)
    private val animEnd = FloatArray(9)
    private val animCur = FloatArray(9)

    private var bmpW = 0
    private var bmpH = 0
    private var holding = false
    private var scaledThisGesture = false
    private var lastReportedZoom = 1f

    private var zoomAnimator: ValueAnimator? = null
    private val scroller = OverScroller(context)
    private var lastFlingX = 0
    private var lastFlingY = 0
    private var flinging = false

    private val flingRunnable = object : Runnable {
        override fun run() {
            if (!flinging) return
            if (scroller.computeScrollOffset()) {
                val cx = scroller.currX
                val cy = scroller.currY
                val dx = (cx - lastFlingX).toFloat()
                val dy = (cy - lastFlingY).toFloat()
                lastFlingX = cx
                lastFlingY = cy
                current.postTranslate(dx, dy)
                clampAndApply()
                if (!scroller.isFinished) {
                    postOnAnimation(this)
                } else {
                    flinging = false
                }
            } else {
                flinging = false
            }
        }
    }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scaledThisGesture = true
                if (holding) {
                    holding = false
                    onHold?.invoke(false)
                }
                cancelMotion()
                return true
            }

            override fun onScale(d: ScaleGestureDetector): Boolean {
                val s = d.scaleFactor
                val z = zoom()
                val target = (z * s).coerceIn(1f, MAX_ZOOM)
                if (z > 0f) {
                    current.postScale(target / z, target / z, d.focusX, d.focusY)
                    clampAndApply()
                }
                return true
            }
        },
    )

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                cancelMotion()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!scaledThisGesture) onSingleTap?.invoke()
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (zoom() > ZOOM_EPSILON) {
                    current.postTranslate(-dx, -dy)
                    clampAndApply()
                }
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float,
            ): Boolean {
                if (zoom() <= ZOOM_EPSILON || bmpW <= 0 || width <= 0) return false
                startFling(velocityX, velocityY)
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (bmpW <= 0 || width <= 0) return true
                if (zoom() > ZOOM_EPSILON) {
                    resetFit(animated = true)
                } else {
                    val target = Matrix(current).apply {
                        postScale(DOUBLE_TAP_ZOOM, DOUBLE_TAP_ZOOM, e.x, e.y)
                    }
                    clampMatrix(target)
                    animateToMatrix(target)
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (scaledThisGesture || scaleDetector.isInProgress) return
                holding = true
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onHold?.invoke(true)
            }
        },
    )

    init {
        scaleType = ScaleType.MATRIX
        isHapticFeedbackEnabled = true
    }

    fun setBitmapKeepZoom(bmp: Bitmap?) {
        val sameSize = bmp != null && bmp.width == bmpW && bmp.height == bmpH
        super.setImageBitmap(bmp)
        bmpW = bmp?.width ?: 0
        bmpH = bmp?.height ?: 0
        if (!sameSize) {
            resetFit(animated = false)
        } else {
            imageMatrix = Matrix(current)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw || h != oldh) {
            resetFit(animated = false)
        }
    }

    override fun onDetachedFromWindow() {
        cancelMotion()
        super.onDetachedFromWindow()
    }

    fun resetFit() {
        resetFit(animated = false)
    }

    fun resetFit(animated: Boolean) {
        cancelMotion()
        val fit = Matrix().also { computeFitMatrix(it) }
        if (animated && bmpW > 0 && width > 0) {
            animateToMatrix(fit)
        } else {
            current.set(fit)
            imageMatrix = Matrix(current)
            notifyZoom()
        }
    }

    private fun computeFitMatrix(out: Matrix) {
        out.reset()
        if (bmpW > 0 && bmpH > 0 && width > 0 && height > 0) {
            out.setRectToRect(
                RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()),
                RectF(0f, 0f, width.toFloat(), height.toFloat()),
                Matrix.ScaleToFit.CENTER,
            )
        }
    }

    private fun zoom(matrix: Matrix = current): Float {
        computeFitMatrix(tempFit)
        tempFit.getValues(tempValsA)
        matrix.getValues(tempValsB)
        val fitScale = tempValsA[Matrix.MSCALE_X]
        val curScale = tempValsB[Matrix.MSCALE_X]
        return if (fitScale > 0f) curScale / fitScale else 1f
    }

    private fun clampMatrix(matrix: Matrix) {
        if (zoom(matrix) <= 1f) {
            computeFitMatrix(matrix)
            return
        }
        tempRect.set(0f, 0f, bmpW.toFloat(), bmpH.toFloat())
        matrix.mapRect(tempRect)
        var dx = 0f
        var dy = 0f
        if (tempRect.width() <= width) {
            dx = width / 2f - tempRect.centerX()
        } else if (tempRect.left > 0f) {
            dx = -tempRect.left
        } else if (tempRect.right < width) {
            dx = width - tempRect.right
        }
        if (tempRect.height() <= height) {
            dy = height / 2f - tempRect.centerY()
        } else if (tempRect.top > 0f) {
            dy = -tempRect.top
        } else if (tempRect.bottom < height) {
            dy = height - tempRect.bottom
        }
        if (dx != 0f || dy != 0f) {
            matrix.postTranslate(dx, dy)
        }
    }

    private fun clampAndApply() {
        clampMatrix(current)
        imageMatrix = Matrix(current)
        notifyZoom()
    }

    private fun animateToMatrix(target: Matrix) {
        cancelMotion()
        current.getValues(animStart)
        target.getValues(animEnd)
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ZOOM_ANIM_MS
            interpolator = ZOOM_INTERPOLATOR
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                for (i in 0 until 9) {
                    animCur[i] = animStart[i] + (animEnd[i] - animStart[i]) * t
                }
                current.setValues(animCur)
                imageMatrix = Matrix(current)
                notifyZoom()
            }
        }
        zoomAnimator = animator
        animator.start()
    }

    private fun startFling(velocityX: Float, velocityY: Float) {
        cancelMotion()
        tempRect.set(0f, 0f, bmpW.toFloat(), bmpH.toFloat())
        current.mapRect(tempRect)
        val minDx: Int
        val maxDx: Int
        if (tempRect.width() <= width) {
            minDx = 0
            maxDx = 0
        } else {
            minDx = (width - tempRect.right).roundToInt().coerceAtMost(0)
            maxDx = (-tempRect.left).roundToInt().coerceAtLeast(0)
        }
        val minDy: Int
        val maxDy: Int
        if (tempRect.height() <= height) {
            minDy = 0
            maxDy = 0
        } else {
            minDy = (height - tempRect.bottom).roundToInt().coerceAtMost(0)
            maxDy = (-tempRect.top).roundToInt().coerceAtLeast(0)
        }
        if (minDx == 0 && maxDx == 0 && minDy == 0 && maxDy == 0) return

        lastFlingX = 0
        lastFlingY = 0
        scroller.fling(
            0,
            0,
            velocityX.roundToInt(),
            velocityY.roundToInt(),
            minDx,
            maxDx,
            minDy,
            maxDy,
        )
        flinging = true
        postOnAnimation(flingRunnable)
    }

    private fun cancelMotion() {
        zoomAnimator?.cancel()
        zoomAnimator = null
        if (flinging || !scroller.isFinished) {
            flinging = false
            removeCallbacks(flingRunnable)
            scroller.forceFinished(true)
        }
    }

    private fun notifyZoom() {
        val z = zoom()
        if (abs(z - lastReportedZoom) > 0.01f) {
            lastReportedZoom = z
            onZoomChanged?.invoke(z)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            scaledThisGesture = false
        } else if (e.pointerCount > 1) {
            scaledThisGesture = true
            if (holding) {
                holding = false
                onHold?.invoke(false)
            }
        }
        scaleDetector.onTouchEvent(e)
        if (!scaleDetector.isInProgress) {
            gestures.onTouchEvent(e)
        }
        if ((e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) && holding) {
            holding = false
            onHold?.invoke(false)
        }
        return true
    }

    companion object {
        private const val MAX_ZOOM = 12f
        private const val DOUBLE_TAP_ZOOM = 3f
        private const val ZOOM_EPSILON = 1.01f
        private const val ZOOM_ANIM_MS = 240L
        private val ZOOM_INTERPOLATOR = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
    }
}
