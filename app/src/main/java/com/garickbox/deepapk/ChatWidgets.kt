package com.garickbox.deepapk

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ContextMenuItem(
    icon: String,
    label: String,
    accent: Color? = null,
    onClick: () -> Unit
) {
    val col = accent ?: MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 17.sp, color = col, modifier = Modifier.width(28.dp))
        Text(label, fontSize = 15.5.sp, color = col, fontWeight = FontWeight.Normal)
    }
}

@Composable
internal fun ModePill(
    label: String,
    active: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.7f)
    val border = if (active) primary.copy(alpha = 0.55f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val textCol = if (active) primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(0.75.dp, border),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = textCol,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
internal fun DeepWhaleLogo(sizeDp: Int, cornerDp: Int = sizeDp / 2) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(accent),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size((sizeDp * 0.72f).dp)) {
            val w = size.width
            val h = size.height
            val whale = Path().apply {
                moveTo(w * 0.08f, h * 0.54f)
                cubicTo(w * 0.08f, h * 0.28f, w * 0.28f, h * 0.16f, w * 0.50f, h * 0.19f)
                cubicTo(w * 0.66f, h * 0.21f, w * 0.75f, h * 0.34f, w * 0.79f, h * 0.46f)
                lineTo(w * 0.96f, h * 0.30f)
                lineTo(w * 0.91f, h * 0.52f)
                lineTo(w * 0.96f, h * 0.72f)
                lineTo(w * 0.77f, h * 0.62f)
                cubicTo(w * 0.70f, h * 0.78f, w * 0.56f, h * 0.84f, w * 0.38f, h * 0.84f)
                cubicTo(w * 0.18f, h * 0.84f, w * 0.08f, h * 0.72f, w * 0.08f, h * 0.54f)
                close()
            }
            drawPath(whale, Color.White)
            val prompt = Path().apply {
                moveTo(w * 0.31f, h * 0.40f)
                lineTo(w * 0.44f, h * 0.52f)
                lineTo(w * 0.31f, h * 0.64f)
            }
            drawPath(
                prompt,
                accent,
                style = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
            )
            drawLine(
                color = accent,
                start = Offset(w * 0.49f, h * 0.64f),
                end = Offset(w * 0.63f, h * 0.64f),
                strokeWidth = w * 0.075f,
                cap = StrokeCap.Round
            )
        }
    }
}
