package bo.org.hacklab.r00thouse.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** ISO-8601 UTC parsing and the 24-hour dd/MM HH:mm display format. */
object TimeFmt {

    private fun localFormatter(): SimpleDateFormat =
        SimpleDateFormat("dd/MM HH:mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }

    private val isoMillis = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val isoSecs = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val isoMinutes = SimpleDateFormat("yyyy-MM-dd'T'HH:mmZ", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    @Synchronized
    fun parse(value: String?): Date? {
        if (value.isNullOrBlank()) return null
        var text = value.trim()
        // Python style microseconds -> milliseconds.
        val dot = text.indexOf('.')
        if (dot >= 0) {
            val zoneAt = text.indexOfAny(charArrayOf('Z', '+', '-'), dot)
            if (zoneAt > dot + 4) {
                text = text.substring(0, dot + 4) + text.substring(zoneAt)
            }
        }
        if (text.endsWith("Z")) text = text.substring(0, text.length - 1) + "+0000"
        // +00:00 -> +0000
        val colonZone = Regex("([+-]\\d{2}):(\\d{2})$")
        text = colonZone.replace(text) { m -> m.groupValues[1] + m.groupValues[2] }
        for (fmt in listOf(isoMillis, isoSecs, isoMinutes)) {
            try {
                return fmt.parse(text)
            } catch (e: Exception) {
                // try next
            }
        }
        return null
    }

    fun format(date: Date?): String = if (date == null) "—" else localFormatter().format(date)

    fun format(value: String?): String = format(parse(value))

    fun isOverdue(due: String?, now: Long = System.currentTimeMillis()): Boolean {
        val date = parse(due) ?: return false
        return date.time < now
    }

    /** Relative seconds until [date], clamped at zero. */
    fun secondsUntil(date: Date?, now: Long = System.currentTimeMillis()): Int {
        if (date == null) return 0
        return ((date.time - now) / 1000).toInt().coerceAtLeast(0)
    }
}
