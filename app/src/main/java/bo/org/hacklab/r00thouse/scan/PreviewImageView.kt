package bo.org.hacklab.r00thouse.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View

/**
 * Software preview: the camera keeps rendering into its SurfaceView, but this
 * view draws the same frames with a tone curve on top of it, because the
 * cameras in the tablets have no contrast control and deliver a flat grey
 * picture. Frames arrive at the sensor rate (13 fps on the TA71CA5), so the
 * cost of the stretch has to stay small: one histogram pass and a 256 entry
 * lookup, full resolution, no reallocation per frame.
 */
class PreviewImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    // Scaling is at most a few percent on the tablets; filtering the 640x480
    // frame every tick costs more than it buys there.
    private val paint = Paint()
    private val dst = Rect()
    private var bitmap: Bitmap? = null
    private var pixels = IntArray(0)
    private var rotatedPixels = IntArray(0)
    private val histogram = IntArray(256)
    private val lut = IntArray(256) { it }

    /** Degrees the camera rotates its frames before display (0, 90, 180, 270). */
    var rotationDegrees: Int = 0
        set(value) {
            val normalized = ((value % 360) + 360) % 360
            if (normalized == field) return
            field = normalized
            bitmap?.recycle()
            bitmap = null
            postInvalidate()
        }

    /** Called from the render thread; the view is invalidated afterwards. */
    fun submit(luminance: ByteArray, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || luminance.size < width * height) return
        val sw = (width + SAMPLE - 1) / SAMPLE
        val sh = (height + SAMPLE - 1) / SAMPLE
        val swap = rotationDegrees % 180 != 0
        val targetWidth = if (swap) sh else sw
        val targetHeight = if (swap) sw else sh
        val target = bitmap
        if (target == null || target.width != targetWidth || target.height != targetHeight) {
            bitmap?.recycle()
            pixels = IntArray(sw * sh)
            rotatedPixels = if (rotationDegrees != 0) IntArray(sw * sh) else IntArray(0)
            bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        }
        buildLut(luminance, width * height)
        val source = pixels
        val table = lut
        for (y in 0 until sh) {
            val srcRow = y * SAMPLE * width
            val dstRow = y * sw
            for (x in 0 until sw) {
                val grey = table[luminance[srcRow + x * SAMPLE].toInt() and 0xFF]
                source[dstRow + x] = 0xFF000000.toInt() or (grey shl 16) or (grey shl 8) or grey
            }
        }
        val frame = if (rotationDegrees == 0) source else rotate(source, sw, sh)
        val target2 = bitmap
        if (target2 != null && !target2.isRecycled) {
            target2.setPixels(frame, 0, targetWidth, 0, 0, targetWidth, targetHeight)
        }
        postInvalidate()
    }

    /** Row reorder for 90/180/270; the only per-frame allocation-free step. */
    private fun rotate(source: IntArray, width: Int, height: Int): IntArray {
        val out = rotatedPixels
        when (rotationDegrees) {
            90 -> for (y in 0 until height) {
                for (x in 0 until width) {
                    out[x * height + (height - 1 - y)] = source[y * width + x]
                }
            }
            180 -> for (y in 0 until height) {
                for (x in 0 until width) {
                    out[(height - 1 - y) * width + (width - 1 - x)] = source[y * width + x]
                }
            }
            else -> for (y in 0 until height) {
                for (x in 0 until width) {
                    out[y * width + (width - 1 - x)] = source[y * width + x]
                }
            }
        }
        return out
    }

    /** Auto levels plus a fixed S-curve; recomputed on every frame. */
    private fun buildLut(luminance: ByteArray, count: Int) {
        histogram.fill(0)
        // Every fourth pixel is enough for percentiles and quarters the pass.
        val step = 4
        var samples = 0
        var i = 0
        while (i < count) {
            histogram[luminance[i].toInt() and 0xFF]++
            samples++
            i += step
        }
        val cut = (samples / 50).coerceAtLeast(1)
        var low = 0
        var high = 255
        var seen = 0
        for (i in 0..255) {
            seen += histogram[i]
            if (seen >= cut) {
                low = i
                break
            }
        }
        seen = 0
        for (i in 255 downTo 0) {
            seen += histogram[i]
            if (seen >= cut) {
                high = i
                break
            }
        }
        if (high - low < 24) {
            low = 0
            high = 255
        }
        val span = (high - low).toFloat()
        for (i in 0..255) {
            val stretched = ((i - low) * 255f / span).coerceIn(0f, 255f)
            val contrast = ((stretched - 128f) * CONTRAST + 128f).coerceIn(0f, 255f)
            val gamma = 255f * Math.pow((contrast / 255f).toDouble(), GAMMA.toDouble())
            lut[i] = gamma.toInt().coerceIn(0, 255)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val source = bitmap ?: return
        if (source.isRecycled) return
        // The container keeps the camera aspect ratio, so this is normally an
        // exact fit; centre crop guards against rounding and odd sizes.
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val w = (source.width * scale).toInt()
        val h = (source.height * scale).toInt()
        dst.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
        canvas.drawBitmap(source, null, dst, paint)
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
    }

    companion object {
        /**
         * The view is never larger than 640x480 on the tablets, so taking every
         * second pixel (and letting the canvas scale it back up) keeps the
         * per-frame work small enough that the camera keeps its frame rate.
         */
        private const val SAMPLE = 2
        private const val CONTRAST = 1.25f
        private const val GAMMA = 0.9f
    }
}
