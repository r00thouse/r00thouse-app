package bo.org.hacklab.r00thouse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupUriTest {

    private val valid =
        "cosas://setup?v=1&url=https%3A%2F%2Fcosas.example%2Fapi%2Fv1&token=cosas_secret&kiosk=1"

    @Test
    fun parsesProvisioningQr() {
        val payload = SetupUri.parse(valid)
        assertEquals("https://cosas.example/api/v1", payload?.baseUrl)
        assertEquals("cosas_secret", payload?.token)
        assertTrue(payload?.kiosk == true)
    }

    @Test
    fun kioskIsOptional() {
        val payload = SetupUri.parse(
            "cosas://setup?v=1&url=https%3A%2F%2Fcosas.example&token=cosas_secret"
        )
        assertEquals("https://cosas.example", payload?.baseUrl)
        assertFalse(payload?.kiosk == true)
    }

    @Test
    fun rejectsWrongVersionSchemeHostAndPath() {
        assertNull(SetupUri.parse(valid.replace("v=1", "v=2")))
        assertNull(SetupUri.parse(valid.replace("v=1&", "")))
        assertNull(SetupUri.parse(valid.replace("cosas://", "https://")))
        assertNull(SetupUri.parse(valid.replace("setup?", "other?")))
        assertNull(SetupUri.parse(valid.replace("setup?", "setup/x?")))
    }

    @Test
    fun rejectsMissingUrlOrToken() {
        assertNull(SetupUri.parse("cosas://setup?v=1&token=cosas_secret"))
        assertNull(SetupUri.parse("cosas://setup?v=1&url=https%3A%2F%2Fcosas.example"))
        assertNull(SetupUri.parse("cosas://setup?v=1&url=&token="))
    }

    @Test
    fun rejectsMalformedInput() {
        assertNull(SetupUri.parse(null))
        assertNull(SetupUri.parse(""))
        assertNull(SetupUri.parse("not a uri"))
        assertNull(SetupUri.parse("cosas://setup"))
    }
}
