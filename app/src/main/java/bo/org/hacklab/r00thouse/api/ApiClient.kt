package bo.org.hacklab.r00thouse.api

import bo.org.hacklab.r00thouse.BuildConfig
import bo.org.hacklab.r00thouse.core.Diagnostics
import okhttp3.ConnectionSpec
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.HttpUrl
import okhttp3.TlsVersion
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Cosas v1 client. Synchronous calls; the single-threaded [Api.io] executor
 * runs them off the UI thread. GETs retry once on transport errors, 429 and
 * 5xx; POSTs never retry here.
 */
class ApiClient(val baseUrl: String, private val token: String) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        // API 19 has TLS 1.2 but no AES-GCM cipher suites. Keep TLS 1.2
        // enabled so a CBC suite can be negotiated; never fall back to TLS 1.0.
        .connectionSpecs(
            listOf(
                ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                    .tlsVersions(TlsVersion.TLS_1_2)
                    .build(),
                ConnectionSpec.CLEARTEXT
            )
        )
        .sslSocketFactory(Tls12SocketFactory(), Tls12SocketFactory.systemTrustManager())
        .build()

    private val jsonType = MediaType.parse("application/json; charset=utf-8")

    fun matches(base: String, otherToken: String): Boolean =
        base == baseUrl && otherToken == token

    private fun userAgent(): String =
        "r00thouse/${BuildConfig.VERSION_NAME} (Android ${android.os.Build.VERSION.SDK_INT})"

    private fun authorizedBuilder(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .header("User-Agent", userAgent())

    // ---- Endpoints --------------------------------------------------------

    fun me(): ApiResult<Me> {
        val raw = get("/me")
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 401) return ApiResult.Err(httpError(ApiError.Kind.UNAUTHORIZED, raw))
        if (raw.code == 404) return ApiResult.Err(httpError(ApiError.Kind.OLD_SERVER, raw))
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body) ?: return ApiResult.Err(httpError(ApiError.Kind.SERVER, raw))
        val obj = root.optJSONObject("token") ?: root
        val scope = when (val s = obj.opt("scope")) {
            is JSONArray -> (0 until s.length()).map { s.optString(it) }.joinToString(",")
            null -> ""
            else -> s.toString()
        }
        return ApiResult.Ok(
            Me(
                kind = obj.optString("kind", ""),
                name = obj.optString("name", ""),
                scope = scope,
                expiresAt = obj.optString("expires_at", "").takeIf { it.isNotBlank() }
            )
        )
    }

    fun serverInfo(): ApiResult<ServerInfo> {
        val raw = get("/")
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 401) return ApiResult.Err(httpError(ApiError.Kind.UNAUTHORIZED, raw))
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body) ?: return ApiResult.Ok(ServerInfo(null, emptyList()))
        val caps = ArrayList<String>()
        val arr = root.optJSONArray("capabilities")
        if (arr != null) for (i in 0 until arr.length()) caps.add(arr.optString(i))
        val version = root.optString("version", "").takeIf { it.isNotBlank() }
            ?: root.optString("server_version", "").takeIf { it.isNotBlank() }
        return ApiResult.Ok(ServerInfo(version, caps))
    }

    fun item(code: String): ApiResult<Item> {
        val raw = get("/items/$code")
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 404) return ApiResult.Err(httpError(ApiError.Kind.UNKNOWN_CODE, raw))
        if (raw.code == 410) return ApiResult.Err(httpError(ApiError.Kind.GONE, raw))
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body) ?: return ApiResult.Err(httpError(ApiError.Kind.SERVER, raw))
        val obj = root.optJSONObject("item") ?: root
        return ApiResult.Ok(Json.item(obj, code))
    }

    fun members(query: String?, page: Int = 1, perPage: Int = 200): ApiResult<MemberPage> {
        val url = HttpUrl.parse(baseUrl + "/members")?.newBuilder()
            ?.addQueryParameter("page", page.toString())
            ?.addQueryParameter("per_page", perPage.toString())
            ?.apply { if (!query.isNullOrBlank()) addQueryParameter("q", query) }
            ?.build() ?: return ApiResult.Err(ApiError(ApiError.Kind.SERVER))
        val raw = getUrl(url.toString(), oldServerOnForbidden = true)
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 404 || raw.code == 403) {
            return ApiResult.Err(httpError(ApiError.Kind.OLD_SERVER, raw))
        }
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body)
        if (root == null) {
            val arr = try { JSONArray(raw.body) } catch (e: Exception) { null }
            if (arr != null) {
                val list = Json.membersFromArray(arr)
                return ApiResult.Ok(MemberPage(list, list.size))
            }
            return ApiResult.Err(httpError(ApiError.Kind.SERVER, raw))
        }
        val (list, total) = Json.membersFrom(root)
        return ApiResult.Ok(MemberPage(list, total))
    }

    fun openLeases(code: String): ApiResult<List<Lease>> {
        val raw = get("/items/$code/leases", oldServerOnForbidden = true)
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 404 || raw.code == 403) {
            return ApiResult.Err(httpError(ApiError.Kind.OLD_SERVER, raw))
        }
        if (raw.code == 410) return ApiResult.Err(httpError(ApiError.Kind.GONE, raw))
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body) ?: return ApiResult.Err(httpError(ApiError.Kind.SERVER, raw))
        return ApiResult.Ok(Json.leases(root))
    }

    fun createLease(code: String, memberId: Long, hours: Int, qty: Int): ApiResult<Lease> {
        val body = JSONObject()
            .put("member_id", memberId)
            .put("hours", hours)
            .put("qty", qty)
            .toString()
        val raw = post("/items/$code/leases", body, oldServerOnForbidden = false)
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body)
        val obj = root?.optJSONObject("lease") ?: root
        if (obj == null) {
            // A 201 with no usable body is still a confirmed write; the caller
            // reconciles through the open-loans read when it needs details.
            return ApiResult.Ok(Lease(0L, code, memberId, null, null, qty, null, null, false))
        }
        val memberObj = obj.optJSONObject("member")
        return ApiResult.Ok(
            Lease(
                id = obj.optLong("id"),
                code = obj.optString("code", code),
                memberId = obj.optLong("member_id", memberObj?.optLong("id", memberId) ?: memberId),
                memberName = obj.optString("member_name", "").takeIf { it.isNotBlank() }
                    ?: memberObj?.optString("display_name", "")?.takeIf { it.isNotBlank() },
                memberUsername = memberObj?.optString("username", "")?.takeIf { it.isNotBlank() },
                qty = obj.optInt("qty", qty),
                startedAt = obj.optString("started_at", "").takeIf { it.isNotBlank() },
                dueAt = obj.optString("due_at", "").takeIf { it.isNotBlank() },
                overdue = false
            )
        )
    }

    fun returnLease(leaseId: Long): ApiResult<Boolean> {
        val raw = post("/leases/$leaseId/return", "{}", oldServerOnForbidden = false)
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 409) {
            val code = errorCode(raw.body)
            if (code == "already_returned") return ApiResult.Ok(true)
            return ApiResult.Err(mapError(raw))
        }
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        return ApiResult.Ok(false)
    }

    fun firstPhotoUrl(code: String): ApiResult<String?> {
        val raw = get("/items/$code/photos")
        if (raw.transport != null) return ApiResult.Err(networkError(raw))
        if (raw.code == 404 || raw.code == 410) return ApiResult.Ok(null)
        if (!raw.isSuccess) return ApiResult.Err(mapError(raw))
        val root = Json.objOrNull(raw.body) ?: return ApiResult.Ok(null)
        val arr = root.optJSONArray("photos") ?: root.optJSONArray("data")
        if (arr == null || arr.length() == 0) return ApiResult.Ok(null)
        val first = arr.opt(0)
        val url = when (first) {
            is JSONObject -> first.optString("url", "").takeIf { it.isNotBlank() }
                ?: first.optString("src", "").takeIf { it.isNotBlank() }
            is String -> first
            else -> null
        }
        return ApiResult.Ok(url)
    }

    /** Only the configured origin may be fetched, even for photo URLs. */
    fun isAllowedPhotoUrl(url: String): Boolean {
        val a = HttpUrl.parse(baseUrl) ?: return false
        val b = HttpUrl.parse(url) ?: return false
        return a.scheme() == b.scheme() && a.host() == b.host() && a.port() == b.port()
    }

    fun photoRequest(url: String): Request = authorizedBuilder(url).get().build()

    fun httpClient(): OkHttpClient = client

    // ---- Transport --------------------------------------------------------

    private class Raw(
        val code: Int,
        val body: String,
        val transport: IOException? = null,
        val retryAfterMs: Long? = null,
        val url: String = ""
    ) {
        val isSuccess: Boolean get() = code in 200..299
    }

    private fun get(path: String, oldServerOnForbidden: Boolean = false): Raw =
        getUrl(baseUrl + path, oldServerOnForbidden)

    private fun getUrl(url: String, oldServerOnForbidden: Boolean): Raw {
        var attempt = 0
        while (true) {
            val raw = try {
                client.newCall(authorizedBuilder(url).get().build()).execute().use { response ->
                    val retryAfter = response.header("Retry-After")?.trim()?.toLongOrNull()?.times(1000L)
                    Raw(
                        response.code(),
                        response.body()?.string().orEmpty(),
                        retryAfterMs = retryAfter,
                        url = url
                    )
                }
            } catch (e: IOException) {
                Raw(0, "", e, url = url)
            }
            val retryable = raw.transport != null || raw.code == 429 || raw.code >= 500
            if (retryable && attempt == 0) {
                attempt++
                sleepBeforeRetry(raw)
                continue
            }
            if (raw.transport == null) {
                if (raw.code >= 400) {
                    Diagnostics.error("GET", "${pathOnly(url)} -> ${raw.code}")
                } else {
                    Diagnostics.log("GET", "${pathOnly(url)} -> ${raw.code}")
                }
            } else {
                Diagnostics.error(
                    "GET",
                    "${pathOnly(url)} -> ${transportDetail(url, raw.transport)}",
                    raw.transport
                )
            }
            return raw
        }
    }

    private fun post(path: String, body: String, oldServerOnForbidden: Boolean): Raw {
        val request = authorizedBuilder(baseUrl + path)
            .post(RequestBody.create(jsonType, body))
            .build()
        val url = baseUrl + path
        val raw = try {
            client.newCall(request).execute().use { response ->
                Raw(response.code(), response.body()?.string().orEmpty(), url = url)
            }
        } catch (e: IOException) {
            Raw(0, "", e, url = url)
        }
        if (raw.transport != null) {
            Diagnostics.error("POST", "$path -> ${transportDetail(url, raw.transport)}", raw.transport)
        } else if (raw.code >= 400) {
            Diagnostics.error("POST", "$path -> ${raw.code}")
        } else {
            Diagnostics.log("POST", "$path -> ${raw.code}")
        }
        return raw
    }

    private fun pathOnly(url: String): String {
        val parsed = HttpUrl.parse(url) ?: return url
        return parsed.encodedPath()
    }

    private fun sleepBeforeRetry(raw: Raw) {
        val ms = if (raw.code == 429) {
            raw.retryAfterMs?.coerceAtMost(10_000L) ?: 1500L
        } else {
            400L
        }
        try {
            Thread.sleep(ms)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun networkError(raw: Raw): ApiError =
        ApiError(ApiError.Kind.NETWORK, detail = transportDetail(raw.url, raw.transport))

    private fun httpError(kind: ApiError.Kind, raw: Raw): ApiError {
        val detail = httpDetail(raw)
        Diagnostics.error("API", detail)
        return ApiError(kind, raw.code, errorMessage(raw.body), detail)
    }

    private fun transportDetail(url: String, error: IOException?): String {
        val parsed = HttpUrl.parse(url)
        val target = if (parsed == null) {
            pathOnly(url)
        } else {
            "${parsed.scheme()}://${parsed.host()}:${parsed.port()}${parsed.encodedPath()}"
        }
        val type = error?.javaClass?.simpleName ?: "IOException"
        val message = error?.message
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(240)
        return if (message.isNullOrEmpty()) "$type · $target" else "$type: $message · $target"
    }

    private fun httpDetail(raw: Raw): String {
        val parts = ArrayList<String>()
        parts.add("HTTP ${raw.code}")
        if (raw.url.isNotBlank()) parts.add(pathOnly(raw.url))
        errorCode(raw.body)?.let { parts.add("code=$it") }
        errorMessage(raw.body)?.replace(Regex("\\s+"), " ")?.trim()?.take(200)
            ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        return parts.joinToString(" · ")
    }

    private fun mapError(raw: Raw): ApiError {
        val code = errorCode(raw.body)
        val message = errorMessage(raw.body)
        val kind = when (raw.code) {
            401 -> ApiError.Kind.UNAUTHORIZED
            403 -> ApiError.Kind.FORBIDDEN
            404 -> ApiError.Kind.UNKNOWN_CODE
            410 -> ApiError.Kind.GONE
            422 -> ApiError.Kind.VALIDATION
            429 -> ApiError.Kind.RATE_LIMIT
            in 500..599 -> ApiError.Kind.SERVER
            409 -> when (code) {
                "not_leaseable" -> ApiError.Kind.NOT_LEASEABLE
                "no_qty" -> ApiError.Kind.NO_QTY
                "member_inactive" -> ApiError.Kind.MEMBER_INACTIVE
                else -> ApiError.Kind.VALIDATION
            }
            else -> ApiError.Kind.UNKNOWN
        }
        val detail = httpDetail(raw)
        Diagnostics.error("API", detail)
        return ApiError(kind, raw.code, message, detail)
    }

    private fun errorCode(body: String): String? {
        val root = Json.objOrNull(body) ?: return null
        root.optJSONObject("error")?.let { nested ->
            return nested.optString("code", "").takeIf { it.isNotBlank() }
        }
        return root.optString("code", "").takeIf { it.isNotBlank() }
            ?: root.optString("error", "").takeIf { it.isNotBlank() && !it.startsWith("{") }
    }

    private fun errorMessage(body: String): String? {
        val root = Json.objOrNull(body) ?: return null
        root.optJSONObject("error")?.let { nested ->
            return nested.optString("message", "").takeIf { it.isNotBlank() }
        }
        return root.optString("message", "").takeIf { it.isNotBlank() }
            ?: root.optString("error", "").takeIf { it.isNotBlank() && !it.startsWith("{") }
    }
}
