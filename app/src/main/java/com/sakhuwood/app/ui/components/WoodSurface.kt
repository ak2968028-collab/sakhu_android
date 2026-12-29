package com.sakhuwood.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sakhuwood.app.model.CadBar
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Polished sal-wood surface drawn in code: gradient, wavy grain lines and a top sheen. */
fun Modifier.woodGrain(
    light: Color = AppColors.WoodMid,
    dark: Color = AppColors.WoodDark,
    seed: Int = 7,
): Modifier = drawWithCache {
    val random = Random(seed)
    val step = 5.dp.toPx()
    val count = (size.height / step).toInt() + 2
    val grain = List(count) { i ->
        val y = i * step + random.nextFloat() * step
        val bend = (random.nextFloat() - 0.5f) * step * 4f
        val path = Path().apply {
            moveTo(0f, y)
            cubicTo(size.width * 0.3f, y + bend, size.width * 0.65f, y - bend, size.width, y + bend * 0.4f)
        }
        Triple(path, 0.6f + random.nextFloat() * 2.2f, random.nextBoolean())
    }
    val base = Brush.linearGradient(listOf(dark, light, dark), Offset.Zero, Offset(size.width, size.height))
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.16f),
        0.45f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.22f),
    )
    onDrawBehind {
        drawRect(base)
        grain.forEach { (path, width, isDark) ->
            val tone = if (isDark) Color.Black.copy(alpha = 0.17f) else AppColors.Peach.copy(alpha = 0.10f)
            drawPath(path, tone, style = Stroke(width = width.dp.toPx()))
        }
        drawRect(sheen)
    }
}

/** A small front view of a frame, rendered as timber with a shadow and highlight edge. */
@Composable
fun FramePreview(bars: List<CadBar>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val points = bars.flatMap { it.geometryPoints }
        if (points.isEmpty()) return@Canvas
        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val timber = 6.dp.toPx()
        val room = Size(size.width - timber * 2, size.height - timber * 2)
        val scale = min(
            room.width / max(1.0, maxX - minX).toFloat(),
            room.height / max(1.0, maxY - minY).toFloat(),
        )
        val left = (size.width - (maxX - minX).toFloat() * scale) / 2f
        val top = (size.height - (maxY - minY).toFloat() * scale) / 2f
        val path = Path()
        bars.forEach { bar ->
            bar.samplePoints(if (bar.isCurved) 28 else 2).forEachIndexed { i, p ->
                val x = left + (p.x - minX).toFloat() * scale
                val y = top + (maxY - p.y).toFloat() * scale
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        fun style(width: Float) = Stroke(width, cap = StrokeCap.Square, join = StrokeJoin.Round)
        val shadow = Path().apply { addPath(path, Offset(1.5.dp.toPx(), 2.dp.toPx())) }
        drawPath(shadow, Color.Black.copy(alpha = 0.22f), style = style(timber))
        drawPath(path, AppColors.WoodDark, style = style(timber))
        drawPath(path, AppColors.WoodLight, style = style(timber * 0.62f))
        drawPath(path, AppColors.Peach.copy(alpha = 0.55f), style = style(timber * 0.14f))
    }
}
