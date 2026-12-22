package id.streakwick.app.ui.theme

import android.content.Context
import android.graphics.Paint
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object StreakDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space48 = 48.dp

    val RadiusCard = 20.dp
    val RadiusRow = 12.dp
    val MinTouchTarget = 48.dp

    val CardShape = RoundedCornerShape(RadiusCard)
    val RowShape = RoundedCornerShape(RadiusRow)
    val PillShape = RoundedCornerShape(percent = 50)
}

fun Context.isReducedMotionEnabled(): Boolean {
    return try {
        Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (_: Exception) {
        false
    }
}

/**
 * Raised tactile surface (DESIGN.md section 4.3): one soft drop shadow + 1dp top sheen edge.
 *
 * Hard rule: DO NOT use inside LazyColumn items. Use flat [Wine900] surfaces for lists.
 * Keep at most 4 raised surfaces visible simultaneously per screen.
 */
fun Modifier.tactileRaised(
    shape: Shape = StreakDimens.CardShape,
    containerColor: Color = Wine800,
    shadowColor: Color = ShadowDeep,
    highlightColor: Color = HighlightEdge,
    shadowBlur: Dp = 14.dp,
    shadowOffsetY: Dp = 6.dp,
): Modifier {
    val baseShadowModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        this.drawBehind {
            val blurPx = shadowBlur.toPx()
            val offsetYPx = shadowOffsetY.toPx()
            val outline = shape.createOutline(size, layoutDirection, this)
            drawIntoCanvas { canvas ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(blurPx, 0f, offsetYPx, shadowColor.toArgb())
                }
                val nativeCanvas = canvas.nativeCanvas
                when (outline) {
                    is Outline.Rounded -> {
                        val rr = outline.roundRect
                        nativeCanvas.drawRoundRect(
                            rr.left,
                            rr.top,
                            rr.right,
                            rr.bottom,
                            rr.topLeftCornerRadius.x,
                            rr.topLeftCornerRadius.y,
                            paint,
                        )
                    }
                    is Outline.Rectangle -> {
                        nativeCanvas.drawRect(
                            outline.rect.left,
                            outline.rect.top,
                            outline.rect.right,
                            outline.rect.bottom,
                            paint,
                        )
                    }
                    is Outline.Generic -> {
                        nativeCanvas.drawPath(android.graphics.Path(), paint)
                    }
                }
            }
            drawOutline(outline = outline, color = containerColor)
        }
    } else {
        this
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline = outline, color = containerColor)
            }
    }

    return baseShadowModifier
        .clip(shape)
        .drawWithContent {
            drawContent()
            val outline = shape.createOutline(size, layoutDirection, this)
            val sheenBrush = Brush.verticalGradient(
                colors = listOf(highlightColor, Color.Transparent),
                startY = 0f,
                endY = size.height * 0.4f,
            )
            val strokeWidthPx = 1.dp.toPx()
            when (outline) {
                is Outline.Rounded -> {
                    drawOutline(
                        outline = outline,
                        brush = sheenBrush,
                        style = Stroke(width = strokeWidthPx),
                    )
                }
                is Outline.Rectangle -> {
                    drawLine(
                        color = highlightColor,
                        start = Offset(0f, strokeWidthPx / 2f),
                        end = Offset(size.width, strokeWidthPx / 2f),
                        strokeWidth = strokeWidthPx,
                    )
                }
                is Outline.Generic -> {
                    drawOutline(
                        outline = outline,
                        brush = sheenBrush,
                        style = Stroke(width = strokeWidthPx),
                    )
                }
            }
        }
}

/**
 * Pressed/inset tactile surface (DESIGN.md section 4.3): [Wine850] fill with subtle top inner
 * shadow and no top sheen.
 *
 * Hard rule: DO NOT use inside LazyColumn items.
 */
fun Modifier.tactilePressed(
    shape: Shape = StreakDimens.CardShape,
    containerColor: Color = Wine850,
    innerShadowColor: Color = ShadowDeep,
): Modifier = this
    .clip(shape)
    .drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline = outline, color = containerColor)
        val topShadeHeight = 6.dp.toPx().coerceAtMost(size.height * 0.35f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(innerShadowColor.copy(alpha = 0.42f), Color.Transparent),
                startY = 0f,
                endY = topShadeHeight,
            ),
            size = Size(size.width, topShadeHeight),
        )
    }

/**
 * Keyboard / D-pad focus ring (DESIGN.md section 6): 2dp [Rose300] spaced 2dp outside element.
 */
fun Modifier.streakFocusRing(
    focused: Boolean,
    cornerRadius: Dp = StreakDimens.RadiusRow,
    ringColor: Color = Rose300,
): Modifier {
    if (!focused) return this
    return this.drawWithContent {
        drawContent()
        val gapPx = 2.dp.toPx()
        val strokePx = 2.dp.toPx()
        val expand = gapPx + strokePx / 2f
        val radiusPx = cornerRadius.toPx() + gapPx
        drawRoundRect(
            color = ringColor,
            topLeft = Offset(-expand, -expand),
            size = Size(size.width + expand * 2f, size.height + expand * 2f),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = strokePx),
        )
    }
}
