package bo.org.hacklab.r00thouse.api

import android.content.Context
import bo.org.hacklab.r00thouse.R

/** Transport/API failure with a user-facing string and a retry hint. */
data class ApiError(
    val kind: Kind,
    val status: Int = 0,
    val serverMessage: String? = null,
    /** Technical detail for setup/settings diagnostics; never shown to borrowers. */
    val detail: String? = null
) {
    enum class Kind {
        UNKNOWN_CODE,
        GONE,
        UNAUTHORIZED,
        FORBIDDEN,
        NOT_LEASEABLE,
        NO_QTY,
        MEMBER_INACTIVE,
        VALIDATION,
        RATE_LIMIT,
        SERVER,
        NETWORK,
        OLD_SERVER,
        UNCONFIRMED_LEND,
        REVIEW_LOANS,
        UNCONFIRMED_RETURN,
        UNKNOWN
    }

    val retryable: Boolean
        get() = when (kind) {
            Kind.RATE_LIMIT, Kind.SERVER, Kind.NETWORK -> true
            else -> false
        }

    fun messageRes(): Int = when (kind) {
        Kind.UNKNOWN_CODE -> R.string.error_unknown
        Kind.GONE -> R.string.error_gone
        Kind.UNAUTHORIZED -> R.string.error_token
        Kind.FORBIDDEN -> R.string.error_forbidden
        Kind.NOT_LEASEABLE -> R.string.error_not_leaseable
        Kind.NO_QTY -> R.string.error_no_qty
        Kind.MEMBER_INACTIVE -> R.string.error_member_inactive
        Kind.VALIDATION -> R.string.error_validation
        Kind.RATE_LIMIT -> R.string.error_rate
        Kind.SERVER -> R.string.error_server
        Kind.NETWORK -> R.string.error_network
        Kind.OLD_SERVER -> R.string.error_old_server
        Kind.UNCONFIRMED_LEND -> R.string.error_unconfirmed_lend
        Kind.REVIEW_LOANS -> R.string.error_review_loans
        Kind.UNCONFIRMED_RETURN -> R.string.error_unconfirmed_return
        Kind.UNKNOWN -> R.string.error_server
    }

    fun text(context: Context): String = context.getString(messageRes())

    /**
     * User-facing message plus the underlying reason. Used only where staff are
     * configuring or testing the connection, never in the lending flow.
     */
    fun verboseText(context: Context): String {
        val base = text(context)
        val extra = detail?.trim()
        return if (extra.isNullOrEmpty()) base else "$base\n$extra"
    }
}

sealed class ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>()
    data class Err(val error: ApiError) : ApiResult<Nothing>()
}

inline fun <T> ApiResult<T>.onOk(block: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Ok) block(value)
    return this
}

inline fun <T> ApiResult<T>.onErr(block: (ApiError) -> Unit): ApiResult<T> {
    if (this is ApiResult.Err) block(error)
    return this
}
