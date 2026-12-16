package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

/** Тесты чистой JVM-логики GlassTheme (без Compose/Android зависимостей). */
class GlassThemeTest {

    @Test
    fun glassAccentInt_isDeepSeekBlue() {
        assertEquals(0xFF4D6BFE.toInt(), GlassAccentInt)
    }

    @Test
    fun glassBackgroundAlpha_is0_82() {
        assertEquals(0.82f, GlassBackgroundAlpha, 0.001f)
    }

    @Test
    fun glassBorderInt_dark() {
        val border = glassBorderInt(true)
        val a = border shr 24
        assertEquals(0x2A, a)
    }

    @Test
    fun glassBorderInt_light() {
        val border = glassBorderInt(false)
        val a = border shr 24
        assertEquals(0x33, a)
    }

    @Test
    fun glassChipOutlineInt_active() {
        val color = glassChipOutlineInt(true, false)
        assertEquals(0xCC4D6BFE.toInt(), color)
    }

    @Test
    fun glassChipOutlineInt_inactive_dark() {
        val color = glassChipOutlineInt(false, true)
        assertEquals(0x2AFFFFFF, color)
    }

    @Test
    fun glassChipOutlineInt_inactive_light() {
        val color = glassChipOutlineInt(false, false)
        assertEquals(0x33000000, color)
    }

    @Test
    fun glassChipDefaultSizeDp_is36() {
        assertEquals(36f, GlassChipDefaultSizeDp, 0.001f)
    }
}
