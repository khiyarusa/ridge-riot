package com.qoder.climbcar.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaTest {

    private val rlm = '\u200F'

    @Test
    fun rtlWrapsOnceAndKeepsEmptyStringsEmpty() {
        val wrapped = Fa.rtl("سلام")
        assertEquals("${rlm}سلام${rlm}", wrapped)
        assertEquals(wrapped, Fa.rtl(wrapped))
        assertEquals("", Fa.rtl(""))
    }

    @Test
    fun digitsConvertsAsciiNumeralsAndDecimalPoint() {
        assertEquals("۰۱۲۳۴۵۶۷۸۹", Fa.digits("0123456789"))
        assertEquals("۱۲٫۵", Fa.digits("12.5"))
        assertEquals("هدف ۳۰۰ متر", Fa.digits("هدف 300 متر"))
    }

    @Test
    fun textCombinesRtlWrappingWithPersianDigits() {
        val result = Fa.text("هدف 300 متر")
        assertEquals("${rlm}هدف ۳۰۰ متر${rlm}", result)
        assertTrue(result.startsWith(rlm))
        assertFalse(result.contains("300"))
    }

    @Test
    fun numberAndDecimalUsePersianSeparators() {
        assertEquals("۰", Fa.number(0))
        assertEquals("۱۲۳۴", Fa.number(1234))
        assertEquals("۱٫۴", Fa.decimal(1.4f))
        assertEquals("۲٫۲۵", Fa.decimal(2.25f, 2))
    }
}
