package bo.org.hacklab.r00thouse.ui

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Measures the decode variants against synthetic camera frames instead of
 * guessing: a 16 character QR is rendered at a few pixels per module, then
 * blurred (fixed focus), flattened (no contrast control) and noised the way
 * the tablet front camera delivers it.
 *
 * The point is not to hit every synthetic frame; it is to check that the
 * handful of variants the scanner cycles through are the ones that actually
 * add coverage, and that they cover the frames that some variant can read.
 */
class QrDecodePipelineTest {

    private class Candidate(
        val label: String,
        val pipeline: QrDecodePipeline,
        val variant: QrDecodeVariant
    )

    @Test
    fun variantsCoverTheReadableFrames() {
        val content = "HL-1234567890AB"
        val frames = mutableListOf<Frame>()
        for (modulePx in MODULE_PIXELS) {
            for (sigma in BLUR) {
                for (contrast in CONTRAST) {
                    for (seed in 1..2) {
                        frames += Frame(modulePx, sigma, contrast, seed, render(content, modulePx, sigma, contrast, seed))
                    }
                }
            }
        }

        val candidates = candidates()
        val reads = frames.map { frame ->
            candidates.map { candidate ->
                candidate.pipeline.decode(frame.pixels, WIDTH, HEIGHT, candidate.variant) != null
            }
        }

        println("candidate -> frames decoded (of ${frames.size})")
        candidates.indices.forEach { i ->
            println("${candidates[i].label} -> ${reads.count { it[i] }}")
        }

        val anyRead = reads.count { row -> row.any { it } }
        val production = QrDecodePipeline.variants
        production.forEach { println("production variant: $it") }
        // Coverage of the variants the scanner actually ships.
        val shipped = candidates.filter { it.pipeline.tiles == 8 && it.pipeline.clipFactor == 3f && it.variant in production }
        val shippedIndices = shipped.map { candidates.indexOf(it) }
        val covered = reads.count { row -> shippedIndices.any { row[it] } }
        println("frames decoded by any candidate: $anyRead")
        println("frames decoded by shipped variants: $covered")

        val readable = frames.indices.filter { frames[it].readable() }
        val readableCovered = readable.count { frameIndex -> shippedIndices.any { reads[frameIndex][it] } }
        val missing = readable.filter { frameIndex -> shippedIndices.none { reads[frameIndex][it] } }
        println("readable frames: ${readable.size}, covered by shipped variants: $readableCovered")
        missing.forEach { println("missed: ${frames[it]}") }

        assertTrue(
            "shipped variants decode only $covered of $anyRead decodable frames",
            anyRead == 0 || covered.toDouble() / anyRead >= 0.9
        )
        assertTrue(
            "shipped variants miss readable frames: $missing",
            readable.isEmpty() || readableCovered.toDouble() / readable.size >= 0.9
        )
    }

    private data class Frame(
        val modulePx: Int,
        val sigma: Double,
        val contrast: Double,
        val seed: Int,
        val pixels: ByteArray
    ) {
        /** A frame the eye would call a fair shot for a 16 character QR. */
        fun readable(): Boolean = modulePx >= 4 && sigma <= 1.0 && contrast >= 0.45
        override fun toString() = "px=$modulePx sigma=$sigma contrast=$contrast seed=$seed"
    }

    private fun candidates(): List<Candidate> {
        val defaults = QrDecodePipeline()
        val gentle = QrDecodePipeline(clipFactor = 1.5f)
        val coarse = QrDecodePipeline(clipFactor = 6f)
        return listOf(
            Candidate("full", defaults, QrDecodeVariant(false, false, false)),
            Candidate("crop", defaults, QrDecodeVariant(true, false, false)),
            Candidate("crop+smooth", defaults, QrDecodeVariant(true, false, true)),
            Candidate("full+eq3+smooth", defaults, QrDecodeVariant(false, true, true)),
            Candidate("crop+eq3+smooth", defaults, QrDecodeVariant(true, true, true)),
            Candidate("crop+eq1.5+smooth", gentle, QrDecodeVariant(true, true, true)),
            Candidate("crop+eq6+smooth", coarse, QrDecodeVariant(true, true, true))
        )
    }

    private fun render(
        content: String,
        modulePx: Int,
        sigma: Double,
        contrast: Double,
        seed: Int
    ): ByteArray {
        val matrix = Encoder.encode(content, ErrorCorrectionLevel.M).matrix
        val modules = matrix.width
        val quiet = 4
        val side = (modules + quiet * 2) * modulePx
        val left = (WIDTH - side) / 2
        val top = (HEIGHT - side) / 2

        val ideal = DoubleArray(WIDTH * HEIGHT) { 255.0 }
        for (y in 0 until side) {
            for (x in 0 until side) {
                val mx = x.toDouble() / modulePx - quiet
                val my = y.toDouble() / modulePx - quiet
                val v = sample(matrix, mx, my)
                if (v < 255.0) ideal[(top + y) * WIDTH + left + x] = v
            }
        }

        val random = Random(seed)
        val blurred = if (sigma > 0.0) blur(ideal, sigma) else ideal
        val out = ByteArray(WIDTH * HEIGHT)
        for (y in 0 until HEIGHT) {
            for (x in 0 until WIDTH) {
                val i = y * WIDTH + x
                // Uneven illumination across the label, then the flat response
                // of a camera with no contrast control.
                val light = 1.0 - 0.25 * x / WIDTH
                val flat = 128.0 + (blurred[i] * light - 128.0) * contrast
                val noise = random.nextDouble(-1.0, 1.0) * 6.0
                out[i] = (flat + noise).roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return out
    }

    /** Bilinear sample of the module grid, in module coordinates. */
    private fun sample(matrix: com.google.zxing.qrcode.encoder.ByteMatrix, mx: Double, my: Double): Double {
        if (mx < 0 || my < 0 || mx >= matrix.width || my >= matrix.height) return 255.0
        val x0 = mx.toInt()
        val y0 = my.toInt()
        val x1 = (x0 + 1).coerceAtMost(matrix.width - 1)
        val y1 = (y0 + 1).coerceAtMost(matrix.height - 1)
        val fx = mx - x0
        val fy = my - y0
        fun value(x: Int, y: Int) = if (matrix.get(x, y).toInt() == 1) 0.0 else 255.0
        val top = value(x0, y0) * (1 - fx) + value(x1, y0) * fx
        val bottom = value(x0, y1) * (1 - fx) + value(x1, y1) * fx
        return top * (1 - fy) + bottom * fy
    }

    /** Separable gaussian, the cheap stand-in for defocus. */
    private fun blur(input: DoubleArray, sigma: Double): DoubleArray {
        val radius = (sigma * 3).roundToInt().coerceAtLeast(1)
        val kernel = DoubleArray(radius * 2 + 1)
        var sum = 0.0
        for (i in kernel.indices) {
            val d = (i - radius).toDouble()
            kernel[i] = exp(-(d * d) / (2 * sigma * sigma))
            sum += kernel[i]
        }
        for (i in kernel.indices) kernel[i] /= sum

        val horizontal = DoubleArray(input.size)
        for (y in 0 until HEIGHT) {
            for (x in 0 until WIDTH) {
                var acc = 0.0
                for (k in kernel.indices) {
                    val xx = (x + k - radius).coerceIn(0, WIDTH - 1)
                    acc += input[y * WIDTH + xx] * kernel[k]
                }
                horizontal[y * WIDTH + x] = acc
            }
        }
        val out = DoubleArray(input.size)
        for (y in 0 until HEIGHT) {
            for (x in 0 until WIDTH) {
                var acc = 0.0
                for (k in kernel.indices) {
                    val yy = (y + k - radius).coerceIn(0, HEIGHT - 1)
                    acc += horizontal[yy * WIDTH + x] * kernel[k]
                }
                out[y * WIDTH + x] = acc
            }
        }
        return out
    }

    companion object {
        private const val WIDTH = 640
        private const val HEIGHT = 480
        private val MODULE_PIXELS = listOf(3, 4, 5, 6, 8, 10)
        private val BLUR = listOf(0.6, 1.0, 1.5)
        private val CONTRAST = listOf(1.0, 0.45, 0.25)
    }
}
