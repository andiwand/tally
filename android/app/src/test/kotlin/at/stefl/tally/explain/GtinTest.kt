package at.stefl.tally.explain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GtinTest {
    @Test
    fun everyLengthIsRead() {
        for (code in listOf("96385074", "036000291452", "4006381333931", "10012345678902")) {
            assertTrue(code, Gtin.isValid(code))
        }
    }

    @Test
    fun wrongCheckDigit() {
        assertFalse(Gtin.isValid("4006381333932"))
    }

    @Test
    fun notAProductNumber() {
        for (code in listOf("", "123", "400638133393A")) {
            assertFalse(code, Gtin.isValid(code))
        }
    }
}
