package bo.org.hacklab.r00thouse.core

import java.net.URI
import java.net.URLDecoder

/** `cosas://setup?v=1&url=…&token=…&kiosk=1` */
object SetupUri {

    data class Payload(val baseUrl: String, val token: String, val kiosk: Boolean)

    fun parse(raw: String?): Payload? {
        if (raw == null) return null
        val uri = try {
            URI(raw.trim())
        } catch (e: Exception) {
            return null
        }
        if (!"cosas".equals(uri.scheme, ignoreCase = true)) return null
        if (!"setup".equals(uri.host, ignoreCase = true)) return null
        val path = uri.path ?: ""
        if (path.isNotEmpty() && path != "/") return null

        val query = uri.rawQuery ?: return null
        var version: String? = null
        var url: String? = null
        var token: String? = null
        var kiosk = false
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            val decoded = try {
                URLDecoder.decode(value, "UTF-8")
            } catch (e: Exception) {
                return null
            }
            when (key) {
                "v" -> version = decoded
                "url" -> url = decoded
                "token" -> token = decoded
                "kiosk" -> kiosk = decoded == "1" || decoded.equals("true", true)
            }
        }
        if (version != "1") return null
        if (url.isNullOrBlank() || token.isNullOrBlank()) return null
        return Payload(url, token, kiosk)
    }
}
