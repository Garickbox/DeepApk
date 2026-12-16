package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

/** Тесты чистой JVM-логики GlassChip (без Compose/Android зависимостей). */
class GlassChipTest {

    @Test
    fun outlineColor_active_hasAccentAlpha() {
        val color = glassChipOutlineInt(true, false)
        assertEquals(0xCC4D6BFE.toInt(), color)
    }

    @Test
    fun outlineColor_inactive_usesGlassBorder() {
        val dark = glassChipOutlineInt(false, true)
        assertEquals(0x2AFFFFFF, dark)
        val light = glassChipOutlineInt(false, false)
        assertEquals(0x33000000, light)
    }

    @Test
    fun defaultSize_is36dp() {
        assertEquals(36f, GlassChipDefaultSizeDp, 0.001f)
    }

    @Test
    fun glassAccentInt_isDeepSeekBlue() {
        assertEquals(0xFF4D6BFE.toInt(), GlassAccentInt)
    }
}
