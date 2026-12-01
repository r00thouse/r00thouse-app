package bo.org.hacklab.r00thouse.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberFilterTest {

    private val jose = Member(1, "José Álvarez", "jose", true)
    private val ana = Member(2, "Ana", "ana_88", true)
    private val all = listOf(jose, ana)

    @Test
    fun matchesAccentsAndCase() {
        assertTrue(MemberFilter.matches(jose, "JOSE"))
        assertTrue(MemberFilter.matches(jose, "álvarez"))
        assertTrue(MemberFilter.matches(jose, "alvarez"))
    }

    @Test
    fun matchesUsername() {
        assertTrue(MemberFilter.matches(ana, "ana_88"))
    }

    @Test
    fun emptyQueryReturnsAll() {
        assertEquals(all, MemberFilter.search(all, ""))
        assertEquals(all, MemberFilter.search(all, "   "))
    }

    @Test
    fun filtersOutNonMatches() {
        assertTrue(MemberFilter.search(all, "ana").contains(ana))
        assertFalse(MemberFilter.search(all, "zzz").contains(jose))
        assertTrue(MemberFilter.search(all, "zzz").isEmpty())
    }
}
