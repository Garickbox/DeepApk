package com.garickbox.deepapk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
    return c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f < 0.5f
}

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
        val alpha = 0.8f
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
    background: Color = Color.Unspecified,
    elevation: Float = 6f,
    blur: Float = 0f,
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.isDark()
    val resolvedBg = if (background != Color.Unspecified) background
    else MaterialTheme.colorScheme.surface.copy(alpha = GlassBackgroundAlpha)
    val resolvedBorder = Color(glassBorderInt(dark))
    Box(
        modifier = modifier
            .shadow(elevation.dp, shape)
            .clip(shape)
            .background(resolvedBg)
            .border(1.dp, resolvedBorder, shape)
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
    val bg = if (active) GlassAccent.copy(alpha = if (dark) 0.28f else 0.14f)
    else MaterialTheme.colorScheme.surface.copy(alpha = GlassBackgroundAlpha)
    val border = Color(glassChipOutlineInt(active, dark))
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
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
    content: @Composable RowScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.isDark()
    val bg = MaterialTheme.colorScheme.surface.copy(alpha = GlassBackgroundAlpha)
    val border = Color(glassBorderInt(dark))
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, shape)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassChip(
            active = false,
            sizeDp = 30f,
            onClick = onCopy
        ) {
            Text(
                text = "❐",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassChip(
            active = false,
            sizeDp = 30f,
            onClick = onRetry
        ) {
            Text(
                text = "↻",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassChip(
            active = active,
            sizeDp = 30f,
            onClick = onContinue
        ) {
            Text(
                text = if (active) "⏭" else "▶",
                fontSize = 14.sp,
                color = if (active) GlassAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content()
    }
}
