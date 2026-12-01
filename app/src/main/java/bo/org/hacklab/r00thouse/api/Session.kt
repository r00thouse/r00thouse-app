package bo.org.hacklab.r00thouse.api

import android.content.Context
import bo.org.hacklab.r00thouse.core.Diagnostics
import java.util.concurrent.CopyOnWriteArrayList

/** Token health for the Home footer, refreshed on resume and every 60 s. */
object Session {

    enum class Connection { CHECKING, OK, OFFLINE, REVOKED }

    @Volatile
    var connection: Connection = Connection.CHECKING
        private set

    /** Most recent failure, including its technical detail. */
    @Volatile
    var lastError: ApiError? = null
        private set

    @Volatile
    private var refreshing = false
    private val listeners = CopyOnWriteArrayList<(Connection) -> Unit>()

    fun observe(listener: (Connection) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun unobserve(listener: (Connection) -> Unit) {
        listeners.remove(listener)
    }

    fun refresh(context: Context, force: Boolean = false) {
        if (refreshing && !force) return
        val api = Api.get(context) ?: return
        refreshing = true
        Api.io.execute {
            val result = try {
                api.me()
            } catch (e: Exception) {
                ApiResult.Err(ApiError(ApiError.Kind.UNKNOWN))
            }
            val error = (result as? ApiResult.Err)?.error
            val next = when (result) {
                is ApiResult.Ok -> Connection.OK
                is ApiResult.Err -> when (result.error.kind) {
                    ApiError.Kind.UNAUTHORIZED, ApiError.Kind.FORBIDDEN -> Connection.REVOKED
                    else -> Connection.OFFLINE
                }
            }
            if (error == null) {
                Diagnostics.log("me", next.name)
            } else {
                Diagnostics.error("me", "${next.name} ${error.detail.orEmpty()}".trim())
            }
            Api.main {
                refreshing = false
                lastError = error
                publish(next)
            }
        }
    }

    private fun publish(next: Connection) {
        connection = next
        for (listener in listeners) listener(next)
    }
}

object MemberCache {
    data class Page(val members: List<Member>, val total: Int, val at: Long)

    private const val TTL_MS = 5 * 60 * 1000L
    private var cached: Page? = null

    fun get(): Page? {
        val page = cached ?: return null
        if (System.currentTimeMillis() - page.at > TTL_MS) return null
        return page
    }

    fun put(members: List<Member>, total: Int) {
        cached = Page(members, total, System.currentTimeMillis())
    }

    fun clear() {
        cached = null
    }
}

/** Accent- and case-insensitive local member search. */
object MemberFilter {

    fun normalize(value: String): String {
        val decomposed = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{M}+"), "").lowercase(java.util.Locale.ROOT)
    }

    fun matches(member: Member, query: String): Boolean {
        val q = normalize(query.trim())
        if (q.isEmpty()) return true
        if (normalize(member.displayName).contains(q)) return true
        if (normalize(member.username).contains(q)) return true
        return false
    }

    fun search(members: List<Member>, query: String): List<Member> =
        if (query.trim().isEmpty()) members else members.filter { matches(it, query) }
}

object LoanPresets {
    val HOURS = intArrayOf(1, 4, 24, 168)
    const val DEFAULT_HOURS = 24
    const val IDLE_MS = 90_000L
    const val RESULT_MS = 5_000L
    const val DUPLICATE_SCAN_MS = 2_000L
}
