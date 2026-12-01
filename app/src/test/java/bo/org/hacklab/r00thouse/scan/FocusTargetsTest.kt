package bo.org.hacklab.r00thouse.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusTargetsTest {

    private fun centre(rotation: Int, mirrored: Boolean) = FocusTargets.center(
        tapX = 320f,
        tapY = 240f,
        viewWidth = 640,
        viewHeight = 480,
        previewRotation = rotation,
        mirrored = mirrored
    )

    private fun corner(rotation: Int, mirrored: Boolean) = FocusTargets.center(
        tapX = 0f,
        tapY = 0f,
        viewWidth = 640,
        viewHeight = 480,
        previewRotation = rotation,
        mirrored = mirrored
    )

    @Test
    fun centreIsTheSameAtEveryRotation() {
        for (rotation in listOf(0, 90, 180, 270, 360, -90)) {
            for (mirrored in listOf(false, true)) {
                val point = centre(rotation, mirrored)
                assertEquals("rotation $rotation mirrored $mirrored", 0, point?.x)
                assertEquals("rotation $rotation mirrored $mirrored", 0, point?.y)
            }
        }
    }

    @Test
    fun unrotatedBackCameraMapsLikeTheDisplay() {
        val point = corner(0, mirrored = false)
        assertEquals(-1000, point?.x)
        assertEquals(-1000, point?.y)
    }

    @Test
    fun rotationNinetyPutsTheTopLeftOfTheDisplayAtTheSensorsBottomLeft() {
        val point = corner(90, mirrored = false)
        assertEquals(-1000, point?.x)
        assertEquals(1000, point?.y)
    }

    @Test
    fun rotationHundredEightyFlipsBothAxes() {
        val point = corner(180, mirrored = false)
        assertEquals(1000, point?.x)
        assertEquals(1000, point?.y)
    }

    @Test
    fun rotationTwoSeventyPutsTheTopLeftOfTheDisplayAtTheSensorsTopRight() {
        val point = corner(270, mirrored = false)
        assertEquals(1000, point?.x)
        assertEquals(-1000, point?.y)
    }

    @Test
    fun frontCameraMirrorsHorizontallyOnly() {
        val point = corner(0, mirrored = true)
        assertEquals(1000, point?.x)
        assertEquals(-1000, point?.y)
    }

    @Test
    fun tapsOutsideThePreviewAreRejected() {
        assertNull(
            FocusTargets.center(
                tapX = -1f,
                tapY = 10f,
                viewWidth = 640,
                viewHeight = 480,
                previewRotation = 0,
                mirrored = false
            )
        )
    }

    @Test
    fun oversizedPreviewsStillMapIntoRange() {
        val point = FocusTargets.center(
            tapX = 9999f,
            tapY = 9999f,
            viewWidth = 640,
            viewHeight = 480,
            previewRotation = 0,
            mirrored = false
        )
        assertEquals(1000, point?.x)
        assertEquals(1000, point?.y)
    }
}
