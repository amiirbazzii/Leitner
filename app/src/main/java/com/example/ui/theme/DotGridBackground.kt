package com.example.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders the matte charcoal canvas (#1B1B1C) with an optional tint overlay
 * (e.g. 10% black tint below the Leitner box strip) and subtle #FFFFFF micro-dots.
 */
fun Modifier.dotGridBackground(
    backgroundColor: Color = CharcoalCanvas,
    tintOverlay: Color = Color.Transparent,
    dotColor: Color = DotGridWhite5,
    spacing: Dp = 16.dp,
    dotRadius: Dp = 1.15.dp,
): Modifier = this.drawBehind {
    drawRect(color = backgroundColor)
    if (tintOverlay.alpha > 0f) {
        drawRect(color = tintOverlay)
    }

    val stepPx = spacing.toPx()
    val radiusPx = dotRadius.toPx()
    if (stepPx <= 0f) return@drawBehind

    val startX = stepPx * 0.5f
    val startY = stepPx * 0.5f
    var y = startY
    while (y < size.height) {
        var x = startX
        while (x < size.width) {
            drawCircle(
                color = dotColor,
                radius = radiusPx,
                center = Offset(x, y),
            )
            x += stepPx
        }
        y += stepPx
    }
}
