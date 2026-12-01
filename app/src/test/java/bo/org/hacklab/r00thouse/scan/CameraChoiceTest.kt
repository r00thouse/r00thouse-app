package bo.org.hacklab.r00thouse.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraChoiceTest {

    private val sola = listOf(CameraChoice.Device(0, CameraChoice.BACK))
    private val tablet = listOf(
        CameraChoice.Device(0, CameraChoice.FRONT),
        CameraChoice.Device(1, CameraChoice.BACK)
    )

    @Test
    fun singleBackCameraWinsOverTheFrontPreference() {
        // The Xperia Sola case: the store defaults to "front", the phone only
        // has a back camera, and opening it must not read as a fallback.
        assertEquals(0, CameraChoice.pick(-1, CameraChoice.FRONT, sola))
    }

    @Test
    fun singleCameraIsPickedWhateverIsSaved() {
        assertEquals(0, CameraChoice.pick(7, CameraChoice.FRONT, sola))
    }

    @Test
    fun savedIdWinsWhenItStillExists() {
        assertEquals(1, CameraChoice.pick(1, CameraChoice.FRONT, tablet))
    }

    @Test
    fun savedIdFromAnotherDeviceFallsBackToTheFacing() {
        assertEquals(0, CameraChoice.pick(9, CameraChoice.FRONT, tablet))
    }

    @Test
    fun preferredFacingIsUsedWhenNothingIsSaved() {
        assertEquals(1, CameraChoice.pick(-1, CameraChoice.BACK, tablet))
    }

    @Test
    fun otherFacingIsLastResortBeforeTheFirstCamera() {
        // Only a back camera exists, but the request asks for the front.
        assertEquals(0, CameraChoice.pick(-1, CameraChoice.FRONT, sola))
    }

    @Test
    fun noDeviceIsNoCamera() {
        assertNull(CameraChoice.pick(-1, CameraChoice.FRONT, emptyList()))
        assertNull(CameraChoice.effectiveFacing(CameraChoice.FRONT, emptyList()))
    }

    @Test
    fun settingsOfferOnlyTheFacingsThatExist() {
        assertFalse(CameraChoice.hasFacing(CameraChoice.FRONT, sola))
        assertTrue(CameraChoice.hasFacing(CameraChoice.BACK, sola))
        assertTrue(CameraChoice.hasFacing(CameraChoice.FRONT, tablet))
    }

    @Test
    fun effectiveFacingFallsBackToTheOnlyCamera() {
        assertEquals(CameraChoice.BACK, CameraChoice.effectiveFacing(CameraChoice.FRONT, sola))
        assertEquals(CameraChoice.FRONT, CameraChoice.effectiveFacing(CameraChoice.FRONT, tablet))
    }
}
