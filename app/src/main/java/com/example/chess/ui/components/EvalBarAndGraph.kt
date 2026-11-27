package com.example.chess.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.exp

@Composable
fun VerticalEvalBar(
    centipawnsWhite: Int,
    mateInWhite: Int?,
    isFlipped: Boolean = false,
    modifier: Modifier = Modifier
) {
    val targetWhiteRatio = if (mateInWhite != null) {
        if (mateInWhite > 0) 0.97f else 0.03f
    } else {
        (1.0 / (1.0 + exp(-centipawnsWhite / 260.0))).toFloat().coerceIn(0.05f, 0.95f)
    }

    val animatedRatio by animateFloatAsState(
        targetValue = targetWhiteRatio,
        animationSpec = tween(durationMillis = 360),
        label = "eval_bar_ratio"
    )

    val labelText = when {
        mateInWhite != null -> "M${kotlin.math.abs(mateInWhite)}"
        else -> {
            val pawns = kotlin.math.abs(centipawnsWhite) / 100.0
            if (pawns >= 10.0) String.format("%.0f", pawns) else String.format("%.1f", pawns)
        }
    }

    val whiteLeading = (mateInWhite != null && mateInWhite > 0) || (mateInWhite == null && centipawnsWhite >= 0)

    Column(
        modifier = modifier
            .width(24.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .testTag("eval_bar")
    ) {
        val topFraction = if (isFlipped) animatedRatio else (1f - animatedRatio)
        val topColor = if (isFlipped) Color(0xFFF3EFE6) else Color(0xFF1A1D24)
        val bottomColor = if (isFlipped) Color(0xFF1A1D24) else Color(0xFFF3EFE6)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topFraction.coerceAtLeast(0.03f))
                .background(topColor),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!whiteLeading) {
                Text(
                    text = labelText,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isFlipped) Color(0xFF1A1D24) else Color(0xFFF3EFE6),
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight((1f - topFraction).coerceAtLeast(0.03f))
                .background(bottomColor),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (whiteLeading) {
                Text(
                    text = labelText,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isFlipped) Color(0xFFF3EFE6) else Color(0xFF1A1D24),
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }
        }
    }
}

@Composable
fun InteractiveEvalGraph(
    evalsWhiteCp: List<Int>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF12151B))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .pointerInput(evalsWhiteCp) {
                if (evalsWhiteCp.isEmpty()) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    val idx = (fraction * (evalsWhiteCp.size - 1)).toInt().coerceIn(0, evalsWhiteCp.size - 1)
                    onSelectPly(idx + 1)
                }
            }
            .testTag("eval_graph")
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            // Midline (0.00 equal)
            drawLine(zeroLineColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)
            drawLine(gridColor, Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 0.8f)
            drawLine(gridColor, Offset(0f, h * 0.75f), Offset(w, h * 0.75f), strokeWidth = 0.8f)

            if (evalsWhiteCp.isEmpty()) return@Canvas

            val points = evalsWhiteCp.mapIndexed { idx, cp ->
                val x = if (evalsWhiteCp.size == 1) w / 2f else (idx.toFloat() / (evalsWhiteCp.size - 1)) * w
                // Map cp [-800..+800] smoothly into [0..1]
                val norm = (1.0 / (1.0 + exp(-cp / 240.0))).toFloat()
                val y = (1f - norm) * h
                Offset(x, y)
            }

            // Fill White advantage area above midline & Black below
            val areaPath = Path().apply {
                moveTo(points.first().x, midY)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, midY)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x66F4F1EA), Color(0x18F4F1EA), Color(0x440B0D10))
                )
            )

            // Line path
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )

            // Selected ply marker
            val selIdx = (selectedPly - 1).coerceIn(0, points.lastIndex)
            val selPt = points[selIdx]
            drawLine(Color.White.copy(alpha = 0.6f), Offset(selPt.x, 0f), Offset(selPt.x, h), strokeWidth = 1.5f)
            drawCircle(color = lineColor, radius = 6.5f, center = selPt)
            drawCircle(color = Color.White, radius = 3.2f, center = selPt)
        }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text("White +", fontSize = 9.sp, color = Color(0xAAFFFFFF))
            Text("Tap graph to jump", fontSize = 9.sp, color = Color(0x88FFFFFF))
        }
    }
}
