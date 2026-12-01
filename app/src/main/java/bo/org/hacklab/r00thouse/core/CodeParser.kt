package bo.org.hacklab.r00thouse.core

import java.net.URI
import java.util.Locale

/**
 * Cosas sticker decoding.
 *
 * Accepts raw Crockford base32, pretty groups, and any http(s) URL whose path
 * contains an `r` segment followed by the code. Returns the canonical lowercase
 * code, or null when the input is not a plausible 16-character sticker.
 */
object CodeParser {

    const val LENGTH = 16
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    fun normalize(raw: String?): String? {
        if (raw == null) return null
        var value = raw.trim()
        if (value.isEmpty()) return null

        if (value.contains("://")) {
            value = codeFromUri(value) ?: return null
        }

        value = value.replace(Regex("\\s"), "").replace("-", "")
        value = value.uppercase(Locale.US)
        if (value.length != LENGTH) return null
        for (c in value) {
            if (ALPHABET.indexOf(c) < 0) return null
        }
        return value.lowercase(Locale.US)
    }

    private fun codeFromUri(value: String): String? {
        val uri = try {
            URI(value)
        } catch (e: Exception) {
            return null
        }
        val path = uri.path ?: return null
        val segments = path.split('/').filter { it.isNotEmpty() }
        for (i in segments.indices) {
            if (segments[i].equals("r", ignoreCase = true) && i + 1 < segments.size) {
                return segments[i + 1]
            }
        }
        return null
    }

    /** Uppercase groups of four, matching the sticker. */
    fun pretty(code: String): String {
        val upper = code.uppercase(Locale.US)
        val sb = StringBuilder()
        for (i in upper.indices) {
            if (i > 0 && i % 4 == 0) sb.append('-')
            sb.append(upper[i])
        }
        return sb.toString()
    }

    fun isKeypadLetter(c: Char): Boolean = ALPHABET.indexOf(c.uppercaseChar()) >= 0

    fun canonicalKeypad(): List<Char> = ALPHABET.toList()
}
