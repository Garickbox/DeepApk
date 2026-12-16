package com.garickbox.deepapk

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Цветовые палитры в стиле Aether (T2): акцентный seed + нейтральные поверхности.
 * «ocean» — исходная тема DeepApk дословно (без регрессий), остальные — тот же каркас с другим акцентом.
 */
internal data class ThemePalette(val id: String, val title: String, val seed: Color)

internal object ThemePalettes {
    val ALL = listOf(
        ThemePalette("ocean", "Океан (синий)", Color(0xFF4D6BFE)),
        ThemePalette("emerald", "Изумруд", Color(0xFF2FA866)),
        ThemePalette("sunset", "Закат", Color(0xFFFF7A45)),
        ThemePalette("violet", "Фиолет", Color(0xFF8B5CF6)),
        ThemePalette("mono", "Монохром", Color(0xFF9AA3B2))
    )

    fun find(id: String): ThemePalette = ALL.firstOrNull { it.id == id } ?: ALL.first()

    /** Полупрозрачные поверхности в духе Aether (визуал ч.2): surface/surfaceVariant слегка просвечивают в background. */
    private fun ColorScheme.glassy(): ColorScheme = copy(
        surface = surface.copy(alpha = 0.94f),
        surfaceVariant = surfaceVariant.copy(alpha = 0.92f)
    )

    private fun mix(a: Color, b: Color, t: Float): Color = Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f
    )

    private val oceanDark by lazy {
        darkColorScheme(
            primary = Color(0xFF4D6BFE),
            onPrimary = Color.White,
            background = Color(0xFF111215),
            onBackground = Color(0xFFE7E9EE),
            surface = Color(0xFF181A1F),
            onSurface = Color(0xFFE7E9EE),
            surfaceVariant = Color(0xFF23262E),
            onSurfaceVariant = Color(0xFF9EA6B5),
            primaryContainer = Color(0xFF232B42),
            onPrimaryContainer = Color(0xFFE8EEFF)
        )
    }

    private val oceanLight by lazy {
        lightColorScheme(
            primary = Color(0xFF4D6BFE),
            onPrimary = Color.White,
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF1A1C1E),
            surface = Color(0xFFF5F6F8),
            onSurface = Color(0xFF1A1C1E),
            surfaceVariant = Color(0xFFF0F2F6),
            onSurfaceVariant = Color(0xFF6B7280),
            primaryContainer = Color(0xFFEFF4FF),
            onPrimaryContainer = Color(0xFF1A1C1E)
        )
    }

    fun darkScheme(id: String): ColorScheme {
        val p = find(id)
        val base = if (p.id == "ocean") oceanDark else darkColorScheme(
            primary = p.seed,
            onPrimary = Color.White,
            background = Color(0xFF111215),
            onBackground = Color(0xFFE7E9EE),
            surface = Color(0xFF181A1F),
            onSurface = Color(0xFFE7E9EE),
            surfaceVariant = Color(0xFF23262E),
            onSurfaceVariant = Color(0xFF9EA6B5),
            primaryContainer = mix(p.seed, Color(0xFF181A1F), 0.78f),
            onPrimaryContainer = Color(0xFFE8EEFF)
        )
        return base.glassy()
    }

    fun lightScheme(id: String): ColorScheme {
        val p = find(id)
        val base = if (p.id == "ocean") oceanLight else lightColorScheme(
            primary = p.seed,
            onPrimary = Color.White,
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF1A1C1E),
            surface = Color(0xFFF5F6F8),
            onSurface = Color(0xFF1A1C1E),
            surfaceVariant = Color(0xFFF0F2F6),
            onSurfaceVariant = Color(0xFF6B7280),
            primaryContainer = mix(p.seed, Color.White, 0.88f),
            onPrimaryContainer = Color(0xFF1A1C1E)
        )
        return base.glassy()
    }
}
