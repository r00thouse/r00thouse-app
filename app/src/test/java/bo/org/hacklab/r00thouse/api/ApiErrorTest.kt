package bo.org.hacklab.r00thouse.api

import bo.org.hacklab.r00thouse.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorTest {

    @Test
    fun mapsUserFacingStrings() {
        assertEquals(R.string.error_unknown, ApiError(ApiError.Kind.UNKNOWN_CODE).messageRes())
        assertEquals(R.string.error_gone, ApiError(ApiError.Kind.GONE).messageRes())
        assertEquals(R.string.error_token, ApiError(ApiError.Kind.UNAUTHORIZED).messageRes())
        assertEquals(R.string.error_forbidden, ApiError(ApiError.Kind.FORBIDDEN).messageRes())
        assertEquals(R.string.error_not_leaseable, ApiError(ApiError.Kind.NOT_LEASEABLE).messageRes())
        assertEquals(R.string.error_no_qty, ApiError(ApiError.Kind.NO_QTY).messageRes())
        assertEquals(R.string.error_member_inactive, ApiError(ApiError.Kind.MEMBER_INACTIVE).messageRes())
        assertEquals(R.string.error_validation, ApiError(ApiError.Kind.VALIDATION).messageRes())
        assertEquals(R.string.error_rate, ApiError(ApiError.Kind.RATE_LIMIT).messageRes())
        assertEquals(R.string.error_server, ApiError(ApiError.Kind.SERVER).messageRes())
        assertEquals(R.string.error_network, ApiError(ApiError.Kind.NETWORK).messageRes())
        assertEquals(R.string.error_old_server, ApiError(ApiError.Kind.OLD_SERVER).messageRes())
        assertEquals(R.string.error_unconfirmed_lend, ApiError(ApiError.Kind.UNCONFIRMED_LEND).messageRes())
        assertEquals(R.string.error_review_loans, ApiError(ApiError.Kind.REVIEW_LOANS).messageRes())
        assertEquals(R.string.error_unconfirmed_return, ApiError(ApiError.Kind.UNCONFIRMED_RETURN).messageRes())
        assertEquals(R.string.error_server, ApiError(ApiError.Kind.UNKNOWN).messageRes())
    }

    @Test
    fun onlyTransportAndTransientErrorsAreRetryable() {
        assertTrue(ApiError(ApiError.Kind.NETWORK).retryable)
        assertTrue(ApiError(ApiError.Kind.SERVER).retryable)
        assertTrue(ApiError(ApiError.Kind.RATE_LIMIT).retryable)
        assertFalse(ApiError(ApiError.Kind.UNAUTHORIZED).retryable)
        assertFalse(ApiError(ApiError.Kind.NO_QTY).retryable)
        assertFalse(ApiError(ApiError.Kind.VALIDATION).retryable)
        assertFalse(ApiError(ApiError.Kind.UNCONFIRMED_LEND).retryable)
        assertFalse(ApiError(ApiError.Kind.REVIEW_LOANS).retryable)
        assertFalse(ApiError(ApiError.Kind.UNCONFIRMED_RETURN).retryable)
    }
}
