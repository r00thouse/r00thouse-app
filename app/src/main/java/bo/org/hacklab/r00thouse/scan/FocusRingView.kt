package bo.org.hacklab.r00thouse.scan

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import bo.org.hacklab.r00thouse.R

/**
 * Tap-to-focus feedback: a bracket square that snaps onto the tap point while
 * the camera hunts for focus, then flashes green or red once the HAL reports
 * back. Drawn with the same corner marks as the viewfinder, no circles, so it
 * matches the rest of the scanner chrome.
 *
 * It never touches the touch stream; the SurfaceView underneath keeps
 * receiving taps.
 */
class FocusRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val ink = ContextCompat.getColor(context, R.color.color_scanner_ink)
    private val hilo = ContextCompat.getColor(context, R.color.hilo)
    private val okColor = ContextCompat.getColor(context, R.color.verde)
    private val failColor = ContextCompat.getColor(context, R.color.egreso)
    private val stroke = density * 2f

    /** Drawn under the marks so the reticle reads on a light or dark frame. */
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke * 2.5f
        color = hilo
        strokeCap = Paint.Cap.BUTT
    }
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = ink
    }

    private var centerX = 0f
    private var centerY = 0f
    private var settledHalf = 0f
    private var half = 0f
    private var fade = 0f

    private var animator: ValueAnimator? = null
    private val timeout = Runnable { clear() }

    private val density get() = resources.displayMetrics.density

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Starts the contraction at [x], [y], in this view's coordinates. */
    fun show(x: Float, y: Float) {
        if (width <= 0 || height <= 0) return
        removeCallbacks(timeout)
        centerX = x.coerceIn(0f, width.toFloat())
        centerY = y.coerceIn(0f, height.toFloat())
        val limit = minOf(centerX, centerY, width - centerX, height - centerY)
        settledHalf = minOf(minOf(width, height) * 0.11f, limit).coerceAtLeast(0f)
        if (settledHalf < stroke) {
            // Too close to the edge for a usable reticle; show nothing rather
            // than a clipped one.
            clear()
            return
        }
        mark.color = ink
        fade = 1f
        invalidate()
        animate(0f, 1f, SNAP_MS, DecelerateInterpolator()) {
            half = settledHalf * (1.5f - 0.5f * it)
        }
        postDelayed(timeout, TIMEOUT_MS)
    }

    /** Turns the reticle green or red and fades it out. */
    fun confirm(success: Boolean) {
        if (fade <= 0f) return
        removeCallbacks(timeout)
        mark.color = if (success) okColor else failColor
        invalidate()
        animate(1f, 0f, FADE_MS, DecelerateInterpolator()) {
            fade = it
            half = settledHalf * (1f + 0.12f * (1f - it))
        }.also { running ->
            running.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    clear()
                }
            })
        }
    }

    fun clear() {
        removeCallbacks(timeout)
        animator?.cancel()
        animator = null
        fade = 0f
        invalidate()
    }

    private fun animate(
        from: Float,
        to: Float,
        duration: Long,
        interpolator: TimeInterpolator,
        update: (Float) -> Unit
    ): ValueAnimator {
        animator?.cancel()
        val value = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener {
                update(it.animatedValue as Float)
                invalidate()
            }
        }
        animator = value
        value.start()
        return value
    }

    override fun onDetachedFromWindow() {
        clear()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (fade <= 0f || half <= 0f) return
        val alpha = (fade * 255f).toInt().coerceIn(0, 255)
        halo.alpha = alpha
        mark.alpha = alpha
        val left = centerX - half
        val top = centerY - half
        val right = centerX + half
        val bottom = centerY + half
        val arm = half * 0.45f
        drawCorners(canvas, halos = true, left, top, right, bottom, arm)
        drawCorners(canvas, halos = false, left, top, right, bottom, arm)
    }

    private fun drawCorners(
        canvas: Canvas,
        halos: Boolean,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        arm: Float
    ) {
        val paint = if (halos) halo else mark
        canvas.drawLine(left, top, left + arm, top, paint)
        canvas.drawLine(left, top, left, top + arm, paint)
        canvas.drawLine(right, top, right - arm, top, paint)
        canvas.drawLine(right, top, right, top + arm, paint)
        canvas.drawLine(left, bottom, left + arm, bottom, paint)
        canvas.drawLine(left, bottom, left, bottom - arm, paint)
        canvas.drawLine(right, bottom, right - arm, bottom, paint)
        canvas.drawLine(right, bottom, right, bottom - arm, paint)
    }

    companion object {
        /** A camera that never calls back still loses its reticle after this long. */
        private const val TIMEOUT_MS = 2_500L
        private const val SNAP_MS = 220L
        private const val FADE_MS = 420L
    }
}
