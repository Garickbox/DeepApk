package com.garickbox.deepapk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun ColorScheme.isDark(): Boolean {
    val c = surface
    val (r, g, b, _) = c
    return r * 0.299f + g * 0.587f + b * 0.114f < 0.5f
}

/** Фон стеклянной поверхности (полупрозрачный surface). */
internal val GlassBackground: Color = Color(0xFF181A1F).copy(alpha = 0.82f)

/** Обводка стеклянной поверхности. */
internal val GlassBorder: Color = Color(0x33000000)

/** Акцент в стиле DeepSeek (#4D6BFE) — используется во всём приложении. */
val GlassAccent = Color(0xFF4D6BFE)

/** Чистые JVM-константы для тестирования без Compose (ARGB Int). */
internal val GlassAccentInt: Int = 0xFF4D6BFE.toInt()
internal val GlassBackgroundAlpha: Float = 0.82f

internal fun glassBorderInt(isDark: Boolean): Int {
    return if (isDark) 0x2AFFFFFF else 0x33000000
}

internal fun glassChipOutlineInt(isActive: Boolean, isDark: Boolean): Int {
    return if (isActive) {
        val base = 0xFF4D6BFE.toInt()
        val alpha = if (isDark) 0.8f else 0.8f
        ((alpha * 255f).toInt() shl 24) or (base and 0x00FFFFFF)
    } else {
        glassBorderInt(isDark)
    }
}

internal val GlassChipDefaultSizeDp: Float = 36f

/**
 * Базовая стеклянная поверхность: полупрозрачный фон, обводка, мягкая тень.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    background: Color = GlassBackground,
    elevation: Float = 6f,
    blur: Float = 0f,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, GlassBorder, shape)
            .shadow(elevation.dp, shape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Чип иконки в стеклянном стиле. */
@Composable
fun GlassChip(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    sizeDp: Float = 36f,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.isDark()
    val bg = if (active) GlassAccent.copy(alpha = if (dark) 0.28f else 0.14f) else GlassBackground
    val border = if (active) GlassAccent.copy(alpha = 0.8f) else GlassBorder
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Группа стеклянных иконок действий сообщения — компактный ряд, основное действие выделено акцентом. */
@Composable
fun GlassActionRow(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onCopy: () -> Unit = {},
    onRetry: () -> Unit = {},
    onContinue: () -> Unit = {},
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GlassBackground)
            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
            .shadow(2.dp, RoundedCornerShape(12.dp)),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassChip(
            active = false,
            sizeDp = 32f,
            onClick = onCopy
        ) {
            Text(
                text = "📋",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassChip(
            active = false,
            sizeDp = 32f,
            onClick = onRetry
        ) {
            Text(
                text = "↻",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassChip(
            active = active,
            sizeDp = 32f,
            onClick = onContinue
        ) {
            Text(
                text = "▶",
                fontSize = 15.sp,
                color = if (active) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(Modifier.fillMaxWidth()) { content() }
    }
}
