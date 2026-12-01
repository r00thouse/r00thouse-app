package bo.org.hacklab.r00thouse.api

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LoanPresetsTest {

    @Test
    fun hoursAreTheFourServerPresets() {
        assertArrayEquals(intArrayOf(1, 4, 24, 168), LoanPresets.HOURS)
        assertEquals(24, LoanPresets.DEFAULT_HOURS)
    }

    @Test
    fun timersMatchTheSpec() {
        assertEquals(90_000L, LoanPresets.IDLE_MS)
        assertEquals(5_000L, LoanPresets.RESULT_MS)
        assertEquals(2_000L, LoanPresets.DUPLICATE_SCAN_MS)
    }
}
