package bo.org.hacklab.r00thouse.core

import java.net.URI
import java.util.Locale

/** Validation and canonicalisation of the API base URL. */
object UrlRules {

    /**
     * Accepts `https://host`, `https://host/api/v1` (with optional trailing
     * slash) and returns the canonical base ending in `/api/v1`.
     *
     * @param allowHttp only true in debug builds, for local servers.
     */
    fun normalize(raw: String?, allowHttp: Boolean): String? {
        if (raw.isNullOrBlank()) return null
        val uri = try {
            URI(raw.trim())
        } catch (e: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
        if (scheme != "https" && !(allowHttp && scheme == "http")) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null) return null
        if (uri.query != null || uri.fragment != null) return null
        val path = (uri.path ?: "").trimEnd('/')
        if (path.isNotEmpty() && path != "/api/v1") return null
        val authority = uri.rawAuthority ?: return null
        return "$scheme://$authority/api/v1"
    }
}
