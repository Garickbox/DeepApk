package com.garickbox.deepapk

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun ColorScheme.isDark(): Boolean {
    val c = surface
    return c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f < 0.5f
}

/** Акцент в стиле DeepSeek (#4D6BFE) — базовая константа для JVM-тестов. */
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
 * Чистая тональная поверхность с тонкой границей без громоздких теней.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    background: Color = Color.Unspecified,
    elevation: Float = 0f,
    blur: Float = 0f,
    content: @Composable () -> Unit
) {
    val resolvedBg = if (background != Color.Unspecified) background
    else MaterialTheme.colorScheme.surface
    val resolvedBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        modifier = modifier,
        shape = shape,
        color = resolvedBg,
        tonalElevation = if (elevation > 0f) 1.dp else 0.dp,
        border = BorderStroke(0.75.dp, resolvedBorder)
    ) {
        content()
    }
}

/** Компактный чип действия в стиле текущей темы. */
@Composable
fun GlassChip(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    sizeDp: Float = 36f,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val border = if (active) primary.copy(alpha = 0.55f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(bg)
            .border(0.75.dp, border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Лёгкий плоский ряд действий под сообщением (без коробки и теней). */
@Composable
fun GlassActionRow(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onCopy: () -> Unit = {},
    onRetry: () -> Unit = {},
    onContinue: () -> Unit = {},
    content: @Composable RowScope.() -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onCopy),
            contentAlignment = Alignment.Center
        ) {
            Text("❐", fontSize = 14.sp, color = muted)
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRetry),
            contentAlignment = Alignment.Center
        ) {
            Text("↻", fontSize = 15.sp, color = muted)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable(onClick = onContinue)
                .padding(horizontal = if (active) 8.dp else 7.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (active) "⏭ Продолжить" else "▶",
                fontSize = if (active) 12.sp else 13.sp,
                color = if (active) primary else muted
            )
        }
        content()
    }
}
