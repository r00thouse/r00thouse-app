package bo.org.hacklab.r00thouse.core

import android.util.Log
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * In-memory diagnostics ring. No token, member names or request bodies are
 * ever written here; callers pass short technical messages only.
 */
object Diagnostics {

    data class Event(val time: String, val tag: String, val message: String)

    private const val CAPACITY = 100
    private const val LOGCAT_TAG = "r00thouse"
    private val ring = ArrayDeque<Event>(CAPACITY)
    private val lock = Any()

    fun log(tag: String, message: String) {
        record(tag, message)
        Log.d(LOGCAT_TAG, "$tag: $message")
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        record(tag, message)
        if (throwable == null) {
            Log.e(LOGCAT_TAG, "$tag: $message")
        } else {
            Log.e(LOGCAT_TAG, "$tag: $message", throwable)
        }
    }

    private fun record(tag: String, message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        synchronized(lock) {
            if (ring.size >= CAPACITY) ring.removeFirst()
            ring.addLast(Event(stamp, tag, message))
        }
    }

    fun snapshot(): List<Event> = synchronized(lock) { ArrayList(ring) }

    fun clear() = synchronized(lock) { ring.clear() }
}
