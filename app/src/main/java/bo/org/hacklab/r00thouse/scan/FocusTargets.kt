package bo.org.hacklab.r00thouse.scan

import kotlin.math.roundToInt

/**
 * Turns a tap on the preview into a point in the Camera1 focus coordinate
 * system, which spans -1000..1000 on both axes and is pinned to the sensor:
 * unrotated and unmirrored, whatever setDisplayOrientation and the front
 * camera's mirror did to the image on screen.
 *
 * The preview shows the whole frame letterboxed at its own aspect ratio, so
 * there is no crop to undo: undo the display rotation, undo the mirror, and
 * rescale. Kept free of Android types so the mapping can be unit tested.
 */
object FocusTargets {

    /** Centre of a focus area, in Camera1 units (-1000..1000 per axis). */
    data class Point(val x: Int, val y: Int)

    fun center(
        tapX: Float,
        tapY: Float,
        viewWidth: Int,
        viewHeight: Int,
        previewRotation: Int,
        mirrored: Boolean
    ): Point? {
        if (viewWidth <= 0 || viewHeight <= 0) return null
        if (tapX < 0f || tapY < 0f) return null
        val u = (tapX / viewWidth).coerceIn(0f, 1f)
        val v = (tapY / viewHeight).coerceIn(0f, 1f)
        // setDisplayOrientation rotates the image clockwise, so walk the
        // rotation backwards to get back to sensor axes.
        val sensorX: Float
        val sensorY: Float
        when (((previewRotation % 360) + 360) % 360) {
            90 -> {
                sensorX = v
                sensorY = 1f - u
            }
            180 -> {
                sensorX = 1f - u
                sensorY = 1f - v
            }
            270 -> {
                sensorX = 1f - v
                sensorY = u
            }
            else -> {
                sensorX = u
                sensorY = v
            }
        }
        // The front camera mirrors horizontally but never vertically.
        val x = if (mirrored) 1f - sensorX else sensorX
        return Point(toUnits(x), toUnits(sensorY))
    }

    private fun toUnits(fraction: Float): Int =
        ((fraction - 0.5f) * 2000f).roundToInt().coerceIn(-1000, 1000)
}
