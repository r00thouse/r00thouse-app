package bo.org.hacklab.r00thouse.core

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2-HMAC-SHA1 PIN. Iterations are calibrated to roughly 300 ms on the
 * device (between 10k and 200k), salt is random per PIN, comparison is
 * constant-time, and the 5-wrong-attempt cooldown is persisted.
 */
class PinManager(private val store: Store) {

    sealed class Result {
        object Ok : Result()
        data class Wrong(val remainingBeforeCooldown: Int) : Result()
        data class Locked(val seconds: Int) : Result()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val iterations = calibrate()
        val hash = hash(pin, salt, iterations)
        store.pinSalt = Base64.encodeToString(salt, Base64.NO_WRAP)
        store.pinIterations = iterations
        store.pinHash = Base64.encodeToString(hash, Base64.NO_WRAP)
        store.failedAttempts = 0
        store.lockoutUntil = 0L
    }

    /** Seconds left on the persisted cooldown, or 0. Never counts as an attempt. */
    fun lockedSeconds(): Int {
        val left = store.lockoutUntil - System.currentTimeMillis()
        return if (left <= 0L) 0 else ((left + 999) / 1000).toInt().coerceAtLeast(1)
    }

    fun verify(pin: String): Result {
        val now = System.currentTimeMillis()
        val lockout = store.lockoutUntil
        if (lockout > now) {
            val secs = ((lockout - now + 999) / 1000).toInt().coerceAtLeast(1)
            return Result.Locked(secs)
        }
        if (lockout != 0L && lockout <= now) {
            // Cooldown elapsed: the counter starts from zero again.
            store.lockoutUntil = 0L
            store.failedAttempts = 0
        }
        if (!store.hasPin()) {
            return Result.Wrong(MAX_ATTEMPTS)
        }
        val salt = try {
            Base64.decode(store.pinSalt, Base64.NO_WRAP)
        } catch (e: Exception) {
            return Result.Wrong(MAX_ATTEMPTS)
        }
        val expected = try {
            Base64.decode(store.pinHash, Base64.NO_WRAP)
        } catch (e: Exception) {
            return Result.Wrong(MAX_ATTEMPTS)
        }
        val actual = hash(pin, salt, store.pinIterations)
        if (MessageDigest.isEqual(expected, actual)) {
            store.failedAttempts = 0
            store.lockoutUntil = 0L
            return Result.Ok
        }
        val failed = store.failedAttempts + 1
        if (failed >= MAX_ATTEMPTS) {
            store.failedAttempts = 0
            store.lockoutUntil = now + COOLDOWN_MS
            return Result.Locked((COOLDOWN_MS / 1000).toInt())
        }
        store.failedAttempts = failed
        return Result.Wrong(MAX_ATTEMPTS - failed)
    }

    private fun hash(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Choose iterations that cost close to 300 ms, clamped to a sane range. */
    private fun calibrate(): Int {
        val probeIterations = 8000
        val salt = ByteArray(16)
        val start = System.nanoTime()
        hash("0000", salt, probeIterations)
        val elapsedNs = (System.nanoTime() - start).coerceAtLeast(1L)
        val perIteration = elapsedNs.toDouble() / probeIterations
        val targetNs = 300_000_000.0
        return (targetNs / perIteration).toInt().coerceIn(MIN_ITERATIONS, MAX_ITERATIONS)
    }

    companion object {
        const val MIN_PIN = 4
        const val MAX_PIN = 6
        const val MAX_ATTEMPTS = 5
        const val COOLDOWN_MS = 30_000L
        private const val MIN_ITERATIONS = 10_000
        private const val MAX_ITERATIONS = 200_000

        fun isValidPin(pin: String): Boolean =
            pin.length in MIN_PIN..MAX_PIN && pin.all { it in '0'..'9' }
    }
}
