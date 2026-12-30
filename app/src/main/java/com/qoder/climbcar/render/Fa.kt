package com.qoder.climbcar.render

import com.qoder.climbcar.i18n.Loc
import java.util.Locale

/**
 * Persian text helpers.
 *
 * [rtl] surrounds a string with RIGHT-TO-LEFT MARKS.  Android's Canvas runs the
 * bidi algorithm with an LTR paragraph level by default, so a sentence such as
 * "هدف: 300 متر" can visually reorder its runs on devices whose system locale is
 * English.  A leading RLM pins the paragraph direction to RTL; the trailing mark
 * keeps closing punctuation on the correct side.
 *
 * [digits] converts ASCII numerals to Persian numerals and the decimal point to
 * the Persian decimal separator, which is what players expect in a Persian UI.
 */
object Fa {

    private const val RLM = '\u200F'
    private const val PERSIAN_DECIMAL = '\u066B'
    private val DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun rtl(text: String): String {
        if (text.isEmpty()) return text
        return if (text[0] == RLM) text else "$RLM$text$RLM"
    }

    fun digits(text: String): String {
        if (text.isEmpty()) return text
        val out = StringBuilder(text.length)
        for (ch in text) {
            when {
                ch in '0'..'9' -> out.append(DIGITS[ch - '0'])
                ch == '.' -> out.append(PERSIAN_DECIMAL)
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    fun text(text: String): String =
        if (Loc.english) Loc.translate(text) else rtl(digits(text))

    fun number(value: Int): String =
        if (Loc.english) value.toString() else digits(value.toString())

    fun decimal(value: Float, decimals: Int = 1): String =
        if (Loc.english) String.format(Locale.US, "%.${decimals}f", value)
        else digits(String.format(Locale.US, "%.${decimals}f", value))
}
