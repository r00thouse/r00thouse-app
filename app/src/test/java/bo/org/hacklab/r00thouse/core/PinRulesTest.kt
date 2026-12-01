package bo.org.hacklab.r00thouse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinRulesTest {

    @Test
    fun acceptsFourToSixDigits() {
        assertTrue(PinManager.isValidPin("1234"))
        assertTrue(PinManager.isValidPin("12345"))
        assertTrue(PinManager.isValidPin("123456"))
    }

    @Test
    fun rejectsWrongLengthOrCharacters() {
        assertFalse(PinManager.isValidPin(""))
        assertFalse(PinManager.isValidPin("123"))
        assertFalse(PinManager.isValidPin("1234567"))
        assertFalse(PinManager.isValidPin("12a4"))
        assertFalse(PinManager.isValidPin("12 4"))
    }

    @Test
    fun lockoutPolicyIsFiveTriesForThirtySeconds() {
        assertEquals(5, PinManager.MAX_ATTEMPTS)
        assertEquals(30_000L, PinManager.COOLDOWN_MS)
        assertEquals(4, PinManager.MIN_PIN)
        assertEquals(6, PinManager.MAX_PIN)
    }
}
