package bo.org.hacklab.r00thouse.ui

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.common.BitArray
import com.google.zxing.common.BitMatrix

/**
 * One QR decode variant: which part of the frame to look at and what to do to
 * the luminance before binarizing.
 */
internal data class QrDecodeVariant(
    /** Decode only the centre crop that matches the viewfinder marks. */
    val crop: Boolean,
    /** Local contrast normalization; the tablet cameras give a washed-out image. */
    val equalize: Boolean,
    /** 3x3 box blur: the sensor noise is strong on these cameras. */
    val smooth: Boolean,
    /** Use our own global threshold instead of ZXing's adaptive one. */
    val otsu: Boolean = false
)

/**
 * The whole decode path, free of Android dependencies so the variants can be
 * measured from JVM tests against degraded QR images instead of guessed at on
 * a tablet. Callers pass the Y plane of a camera preview frame.
 */
internal class QrDecodePipeline(
    val roiFraction: Float = 0.72f,
    val tiles: Int = 8,
    val clipFactor: Float = 3f
) {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    private var attempts = 0

    /** Variant used by the most recent [decodeNext], for logging only. */
    var lastVariant = 0
        private set

    /** Cycles the variants, one per frame, so the preview never waits. */
    fun decodeNext(luminance: ByteArray, width: Int, height: Int): String? {
        lastVariant = attempts++ % variants.size
        return decode(luminance, width, height, variants[lastVariant])
    }

    fun decode(
        luminance: ByteArray,
        width: Int,
        height: Int,
        variant: QrDecodeVariant
    ): String? {
        return try {
            val source = source(luminance, width, height, variant)
            val binarizer = if (variant.otsu) {
                OtsuBinarizer(source, otsu(source.matrix))
            } else {
                HybridBinarizer(source)
            }
            reader.decodeWithState(BinaryBitmap(binarizer)).text
        } catch (e: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun source(
        luminance: ByteArray,
        width: Int,
        height: Int,
        variant: QrDecodeVariant
    ): PlanarYUVLuminanceSource {
        if (!variant.crop && !variant.equalize && !variant.smooth) {
            return PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
        }
        val side = ((minOf(width, height) * roiFraction).toInt()) and 0xFFFE
        val left = (width - side) / 2
        val top = (height - side) / 2
        var pixels = crop(luminance, width, left, top, side)
        if (variant.equalize) pixels = equalize(pixels, side, side)
        if (variant.smooth) pixels = smooth(pixels, side)
        return PlanarYUVLuminanceSource(pixels, side, side, 0, 0, side, side, false)
    }

    private fun crop(
        luminance: ByteArray,
        dataWidth: Int,
        left: Int,
        top: Int,
        side: Int
    ): ByteArray {
        val out = ByteArray(side * side)
        for (y in 0 until side) {
            System.arraycopy(luminance, (top + y) * dataWidth + left, out, y * side, side)
        }
        return out
    }

    /** 3x3 box blur, separable; takes the worst of the sensor noise off. */
    private fun smooth(pixels: ByteArray, side: Int): ByteArray {
        val pass = ByteArray(pixels.size)
        for (y in 0 until side) {
            val row = y * side
            for (x in 0 until side) {
                val l = pixels[row + (if (x > 0) x - 1 else 0)].toInt() and 0xFF
                val c = pixels[row + x].toInt() and 0xFF
                val r = pixels[row + (if (x < side - 1) x + 1 else side - 1)].toInt() and 0xFF
                pass[row + x] = ((l + c + r) / 3).toByte()
            }
        }
        val out = ByteArray(pixels.size)
        for (y in 0 until side) {
            val row = y * side
            val rowUp = if (y > 0) row - side else row
            val rowDown = if (y < side - 1) row + side else row
            for (x in 0 until side) {
                val up = pass[rowUp + x].toInt() and 0xFF
                val c = pass[row + x].toInt() and 0xFF
                val down = pass[rowDown + x].toInt() and 0xFF
                out[row + x] = ((up + c + down) / 3).toByte()
            }
        }
        return out
    }

    /**
     * Contrast-limited adaptive histogram equalization. The cameras on these
     * tablets have no contrast control at all and the image is a flat grey
     * haze, so each tile gets its own histogram equalization, clipped so noise
     * in a solid area does not get blown up, and the per-tile curves are
     * interpolated bilinearly to avoid visible tile edges.
     */
    private fun equalize(pixels: ByteArray, width: Int, height: Int): ByteArray {
        val tilesX = tiles
        val tilesY = tiles
        val tileW = width / tilesX
        val tileH = height / tilesY
        if (tileW < 4 || tileH < 4) return pixels

        val luts = Array(tilesX * tilesY) { IntArray(256) }
        val histogram = IntArray(256)
        for (ty in 0 until tilesY) {
            for (tx in 0 until tilesX) {
                histogram.fill(0)
                val x0 = tx * tileW
                val y0 = ty * tileH
                val x1 = if (tx == tilesX - 1) width else x0 + tileW
                val y1 = if (ty == tilesY - 1) height else y0 + tileH
                var total = 0
                for (y in y0 until y1) {
                    val row = y * width
                    for (x in x0 until x1) {
                        histogram[pixels[row + x].toInt() and 0xFF]++
                        total++
                    }
                }
                val clip = (clipFactor * total / 256).toInt().coerceAtLeast(1)
                var excess = 0
                for (i in 0..255) {
                    if (histogram[i] > clip) {
                        excess += histogram[i] - clip
                        histogram[i] = clip
                    }
                }
                val spread = excess / 256
                var sum = 0
                val lut = luts[ty * tilesX + tx]
                for (i in 0..255) {
                    sum += histogram[i] + spread
                    lut[i] = (sum * 255 / total).coerceIn(0, 255)
                }
            }
        }

        val out = ByteArray(pixels.size)
        for (y in 0 until height) {
            val fy = (y.toFloat() / tileH - 0.5f).coerceIn(0f, (tilesY - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = minOf(y0 + 1, tilesY - 1)
            val wy = fy - y0
            for (x in 0 until width) {
                val fx = (x.toFloat() / tileW - 0.5f).coerceIn(0f, (tilesX - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = minOf(x0 + 1, tilesX - 1)
                val wx = fx - x0
                val v = pixels[y * width + x].toInt() and 0xFF
                val a = luts[y0 * tilesX + x0][v]
                val b = luts[y0 * tilesX + x1][v]
                val c = luts[y1 * tilesX + x0][v]
                val d = luts[y1 * tilesX + x1][v]
                val topRow = a + (b - a) * wx
                val bottomRow = c + (d - c) * wx
                out[y * width + x] = (topRow + (bottomRow - topRow) * wy).toInt().toByte()
            }
        }
        return out
    }

    /**
     * Binarizer with a fixed threshold. ZXing's adaptive binarizer is
     * miscompiled or otherwise unreliable in the minified-free release dex on
     * the old Dalvik tablets: the same frame and code decode from the debug
     * build and from the JVM but not there. Computing one global threshold
     * ourselves keeps the result identical on every build.
     */
    private class OtsuBinarizer(
        private val yuv: PlanarYUVLuminanceSource,
        private val threshold: Int
    ) : com.google.zxing.Binarizer(yuv) {

        private var matrix: BitMatrix? = null

        override fun getBlackMatrix(): BitMatrix {
            matrix?.let { return it }
            val width = yuv.width
            val height = yuv.height
            val out = BitMatrix(width, height)
            val row = ByteArray(width)
            for (y in 0 until height) {
                yuv.getRow(y, row)
                for (x in 0 until width) {
                    if ((row[x].toInt() and 0xFF) < threshold) out.set(x, y)
                }
            }
            matrix = out
            return out
        }

        override fun getBlackRow(y: Int, row: BitArray?): BitArray {
            val target = row ?: BitArray(yuv.width)
            target.clear()
            val pixels = ByteArray(yuv.width)
            yuv.getRow(y, pixels)
            for (x in pixels.indices) {
                if ((pixels[x].toInt() and 0xFF) < threshold) target.set(x)
            }
            return target
        }

        override fun createBinarizer(source: com.google.zxing.LuminanceSource): com.google.zxing.Binarizer =
            OtsuBinarizer(source as PlanarYUVLuminanceSource, threshold)
    }

    private fun otsu(pixels: ByteArray): Int {
        val hist = IntArray(256)
        for (b in pixels) hist[b.toInt() and 0xFF]++
        val total = pixels.size
        var sum = 0L
        for (i in 0 until 256) sum += i.toLong() * hist[i]
        var sumB = 0L
        var wB = 0
        var best = 0.0
        var threshold = 128
        for (t in 0 until 256) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t.toLong() * hist[t]
            val mB = sumB.toDouble() / wB
            val mF = (sum - sumB).toDouble() / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                threshold = t
            }
        }
        return threshold
    }

    companion object {
        /** Tried in turn, one per preview frame. */
        val variants = listOf(
            QrDecodeVariant(crop = false, equalize = false, smooth = false),
            QrDecodeVariant(crop = true, equalize = false, smooth = false),
            QrDecodeVariant(crop = true, equalize = true, smooth = true),
            QrDecodeVariant(crop = false, equalize = true, smooth = true),
            QrDecodeVariant(crop = false, equalize = false, smooth = false, otsu = true),
            QrDecodeVariant(crop = true, equalize = false, smooth = false, otsu = true),
            QrDecodeVariant(crop = true, equalize = true, smooth = true, otsu = true),
            QrDecodeVariant(crop = false, equalize = true, smooth = true, otsu = true)
        )
    }
}
