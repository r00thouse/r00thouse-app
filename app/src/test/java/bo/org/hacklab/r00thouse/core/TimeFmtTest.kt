package bo.org.hacklab.r00thouse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class TimeFmtTest {

    @Test
    fun parsesSecondsMillisAndMicroseconds() {
        val seconds = TimeFmt.parse("2026-01-02T03:04:05Z")
        val millis = TimeFmt.parse("2026-01-02T03:04:05.000Z")
        val micros = TimeFmt.parse("2026-01-02T03:04:05.123456Z")
        assertNotNull(seconds)
        assertEquals(seconds!!.time, millis!!.time)
        assertEquals(seconds.time + 123L, micros!!.time)
    }

    @Test
    fun parsesOffsets() {
        val utc = TimeFmt.parse("2026-01-02T03:04:05Z")!!
        val plusTwo = TimeFmt.parse("2026-01-02T05:04:05+02:00")!!
        assertEquals(utc.time, plusTwo.time)
    }

    @Test
    fun formatsNullAndInvalidAsDash() {
        assertEquals("—", TimeFmt.format(null as java.util.Date?))
        assertEquals("—", TimeFmt.format("not a date"))
    }

    @Test
    fun formatsLocalDayMonthAndTime() {
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("02/01 03:04", TimeFmt.format("2026-01-02T03:04:05Z"))
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun overdueAndCountdown() {
        val now = TimeFmt.parse("2026-01-02T03:04:05Z")!!.time
        assertTrue(TimeFmt.isOverdue("2026-01-02T03:04:04Z", now))
        assertFalse(TimeFmt.isOverdue("2026-01-02T03:04:06Z", now))
        assertFalse(TimeFmt.isOverdue("bogus", now))
        assertEquals(2, TimeFmt.secondsUntil(java.util.Date(now + 2_500), now))
        assertEquals(0, TimeFmt.secondsUntil(java.util.Date(now - 1_000), now))
        assertEquals(0, TimeFmt.secondsUntil(null, now))
        assertNull(TimeFmt.parse(""))
    }
}
