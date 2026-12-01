package bo.org.hacklab.r00thouse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeParserTest {

    private val code = "0123456789abcdef"

    @Test
    fun acceptsRawAndPrettyCodes() {
        assertEquals(code, CodeParser.normalize(code))
        assertEquals(code, CodeParser.normalize("0123-4567-89AB-CDEF"))
        assertEquals(code, CodeParser.normalize("  0123 4567 89ab cdef "))
    }

    @Test
    fun acceptsAnyHostWithRSegment() {
        assertEquals(code, CodeParser.normalize("https://cosas.example/r/$code"))
        assertEquals(code, CodeParser.normalize("https://sticker.example/a/R/$code?x=1"))
        assertEquals(code, CodeParser.normalize("http://localhost:8080/r/$code"))
    }

    @Test
    fun rejectsMissingRSegment() {
        assertNull(CodeParser.normalize("https://cosas.example/items/$code"))
        assertNull(CodeParser.normalize("https://cosas.example/r"))
    }

    @Test
    fun rejectsWrongLengthAndAlphabet() {
        assertNull(CodeParser.normalize("0123456789abcde"))
        assertNull(CodeParser.normalize("0123456789abcdef0"))
        assertNull(CodeParser.normalize("0123456789abcdei"))
        assertNull(CodeParser.normalize("0123456789abcdel"))
        assertNull(CodeParser.normalize("0123456789abcdeo"))
        assertNull(CodeParser.normalize("0123456789abcdeu"))
        assertNull(CodeParser.normalize(""))
        assertNull(CodeParser.normalize(null))
    }

    @Test
    fun prettyGroupsOfFour() {
        assertEquals("0123-4567-89AB-CDEF", CodeParser.pretty(code))
    }

    @Test
    fun keypadExcludesAmbiguousLetters() {
        val keypad = CodeParser.canonicalKeypad()
        assertEquals(32, keypad.size)
        assertFalse(keypad.contains('I'))
        assertFalse(keypad.contains('L'))
        assertFalse(keypad.contains('O'))
        assertFalse(keypad.contains('U'))
        assertTrue(CodeParser.isKeypadLetter('z'))
        assertTrue(CodeParser.isKeypadLetter('0'))
        assertFalse(CodeParser.isKeypadLetter('i'))
    }
}
