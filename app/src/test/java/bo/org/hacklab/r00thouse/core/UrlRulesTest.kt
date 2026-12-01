package bo.org.hacklab.r00thouse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlRulesTest {

    @Test
    fun canonicalisesHostAndApiPath() {
        assertEquals("https://cosas.example/api/v1", UrlRules.normalize("https://cosas.example", false))
        assertEquals("https://cosas.example/api/v1", UrlRules.normalize("https://cosas.example/", false))
        assertEquals(
            "https://cosas.example/api/v1",
            UrlRules.normalize("https://cosas.example/api/v1/", false)
        )
    }

    @Test
    fun httpOnlyWhenAllowed() {
        assertNull(UrlRules.normalize("http://localhost:8080", false))
        assertEquals(
            "http://localhost:8080/api/v1",
            UrlRules.normalize("http://localhost:8080", true)
        )
    }

    @Test
    fun rejectsCredentialsQueriesFragmentsAndOtherPaths() {
        assertNull(UrlRules.normalize("https://user:pass@cosas.example", false))
        assertNull(UrlRules.normalize("https://cosas.example?x=1", false))
        assertNull(UrlRules.normalize("https://cosas.example#top", false))
        assertNull(UrlRules.normalize("https://cosas.example/v2", false))
        assertNull(UrlRules.normalize("ftp://cosas.example", true))
    }

    @Test
    fun rejectsBlankInput() {
        assertNull(UrlRules.normalize(null, false))
        assertNull(UrlRules.normalize("", false))
        assertNull(UrlRules.normalize("   ", false))
    }
}
