package com.qoder.climbcar.i18n

import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.ColorblindMode
import com.qoder.climbcar.game.DayPhase
import com.qoder.climbcar.game.DecalStyle
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.Hazard
import com.qoder.climbcar.game.HelmetStyle
import com.qoder.climbcar.game.ModeRules
import com.qoder.climbcar.game.OutfitStyle
import com.qoder.climbcar.game.RoofCargoStyle
import com.qoder.climbcar.game.WheelStyle
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.render.Fa
import com.qoder.climbcar.render.MenuTab
import com.qoder.climbcar.render.QualityLevel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocTest {

    @After
    fun resetLocale() {
        Loc.setLocale("fa")
    }

    @Test
    fun persianIsPrimaryWithPersianDigits() {
        Loc.setLocale("fa")
        assertEquals("۱۲۳", Fa.number(123))
        assertEquals("۳٫۵", Fa.decimal(3.5f, 1))
        assertTrue(Fa.text("گاز").startsWith("\u200F"))
    }

    @Test
    fun englishUsesLatinDigitsAndLatinCopy() {
        Loc.setLocale("en")
        assertEquals("123", Fa.number(123))
        assertEquals("3.5", Fa.decimal(3.5f, 1))
        assertEquals("Meadow", Fa.text(Biome.MEADOW.label))
        assertEquals("Coral", Fa.text(CarProfile.CORAL.label))
        assertEquals("Distance", Fa.text("مسافت"))
        assertEquals("Today's Challenge", Fa.text("چالش امروز"))
        assertFalse(Fa.text("گاز").contains("گاز"))
    }

    @Test
    fun everyDomainLabelHasAnEnglishEntry() {
        Loc.setLocale("en")
        val values = ArrayList<String>()
        Biome.values().forEach { values += it.label; values += it.tagline }
        CarProfile.values().forEach { values += it.label }
        QualityLevel.values().forEach { values += it.label; values += it.description }
        MenuTab.values().forEach { values += it.label }
        GameMode.values().forEach { values += it.label; values += it.labelEn; values += ModeRules.config(it).description }
        Hazard.values().forEach { values += it.label }
        DayPhase.values().forEach { values += it.label }
        ColorblindMode.values().forEach { values += it.label }
        DecalStyle.values().forEach { values += it.label }
        WheelStyle.values().forEach { values += it.label }
        RoofCargoStyle.values().forEach { values += it.label }
        HelmetStyle.values().forEach { values += it.label }
        OutfitStyle.values().forEach { values += it.label }
        Achievements.ALL.forEach { values += it.title; values += it.description; values += it.badge }
        for (day in 0L..13L) {
            val c = Daily.of(day)
            values += c.title
            values += c.hint
            values += c.formatTarget()
            values += c.formatValue(c.target)
        }
        val persian = Regex("[\\u0600-\\u06FF]")
        for (value in values) {
            val translated = Loc.translate(value)
            assertFalse("Missing English for: $value -> $translated", persian.containsMatchIn(translated))
        }
    }
}
