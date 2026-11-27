package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.chess.core.Piece
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.themes.PieceStyle

@Composable
fun ChessPieceGraphic(
    piece: Piece,
    style: PieceStyle,
    modifier: Modifier = Modifier,
    customLightColor: Color = Color(0xFFF6F1E7),
    customDarkColor: Color = Color(0xFF20242C)
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawChessPiece(piece, style, customLightColor, customDarkColor)
    }
}

private fun DrawScope.drawChessPiece(
    piece: Piece,
    style: PieceStyle,
    customLight: Color,
    customDark: Color
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val isWhite = piece.color == PieceColor.WHITE

    val baseFill = when (style) {
        PieceStyle.WOOD -> if (isWhite) Color(0xFFF2D9B1) else Color(0xFF6B4226)
        PieceStyle.GLASS -> if (isWhite) Color(0xD8ECF8FF) else Color(0xD8294A5E)
        PieceStyle.ROYAL -> if (isWhite) Color(0xFFFFF8E6) else Color(0xFF3A2552)
        PieceStyle.NEO -> if (isWhite) Color(0xFFFFFFFF) else Color(0xFF2D333E)
        PieceStyle.ARTISTIC -> if (isWhite) Color(0xFFFBE9CB) else Color(0xFF3F2E27)
        PieceStyle.THREE_D -> if (isWhite) Color(0xFFFCF7EC) else Color(0xFF2B2F37)
        PieceStyle.MODERN -> if (isWhite) Color(0xFFF7F5F0) else Color(0xFF242933)
        else -> if (isWhite) customLight else customDark
    }

    val accentFill = when (style) {
        PieceStyle.WOOD -> if (isWhite) Color(0xFFCFA368) else Color(0xFF3D2211)
        PieceStyle.GLASS -> if (isWhite) Color(0xA6A6D2EB) else Color(0xA6132633)
        PieceStyle.ROYAL -> if (isWhite) Color(0xFFE3CA89) else Color(0xFF1A0F28)
        PieceStyle.NEO -> if (isWhite) Color(0xFFDCE1EA) else Color(0xFF171B22)
        PieceStyle.THREE_D -> if (isWhite) Color(0xFFD5C8B1) else Color(0xFF101318)
        else -> if (isWhite) Color(0xFFDDD4C3) else Color(0xFF12151B)
    }

    val strokeColor = when {
        style == PieceStyle.FLAT -> if (isWhite) Color(0xFF424A56) else Color(0xFFD9E0EA)
        style == PieceStyle.GLASS -> if (isWhite) Color(0xFFFFFFFF) else Color(0xFF9ACCE6)
        style == PieceStyle.ROYAL -> if (isWhite) Color(0xFF8A671F) else Color(0xFFE0BA4C)
        style == PieceStyle.WOOD -> if (isWhite) Color(0xFF3C2412) else Color(0xFFE7CFAF)
        else -> if (isWhite) Color(0xFF1F242D) else Color(0xFFEDE6D8)
    }

    val detailColor = when {
        style == PieceStyle.ROYAL && !isWhite -> Color(0xFFE0BA4C)
        style == PieceStyle.GLASS -> strokeColor.copy(alpha = 0.9f)
        else -> strokeColor.copy(alpha = if (isWhite) 0.85f else 0.78f)
    }

    val fillBrush = if (style == PieceStyle.FLAT || style == PieceStyle.MINIMAL) {
        Brush.verticalGradient(listOf(baseFill, baseFill))
    } else {
        Brush.linearGradient(
            colors = listOf(baseFill, accentFill),
            start = Offset(w * 0.18f, h * 0.12f),
            end = Offset(w * 0.88f, h * 0.92f)
        )
    }

    val strokeWidth = when (style) {
        PieceStyle.MINIMAL -> w * 0.056f
        PieceStyle.FLAT -> w * 0.028f
        PieceStyle.THREE_D, PieceStyle.WOOD, PieceStyle.ROYAL -> w * 0.040f
        else -> w * 0.043f
    }

    // Soft ambient pedestal shadow on board square
    if (style != PieceStyle.MINIMAL) {
        drawOval(
            color = Color(if (style == PieceStyle.THREE_D || style == PieceStyle.ROYAL) 0x52000000 else 0x36000000),
            topLeft = Offset(w * 0.18f, h * 0.84f),
            size = Size(w * 0.64f, h * 0.11f)
        )
    }

    val path = buildSculptedPiecePath(piece.type, w, h)

    // Cast 3D drop silhouette shadow
    if (style == PieceStyle.THREE_D || style == PieceStyle.ROYAL || style == PieceStyle.WOOD) {
        drawContext.canvas.save()
        drawContext.canvas.translate(w * 0.026f, h * 0.038f)
        drawPath(path = path, color = Color(0x3E000000))
        drawContext.canvas.restore()
    }

    // Body fill
    if (style != PieceStyle.MINIMAL) {
        drawPath(path = path, brush = fillBrush)

        // Subtle volumetric sheen highlight for solid/3D/glass styles
        if (style != PieceStyle.FLAT) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isWhite) 0.34f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.41f, h * 0.38f),
                    radius = w * 0.28f
                ),
                topLeft = Offset(w * 0.22f, h * 0.18f),
                size = Size(w * 0.44f, h * 0.44f)
            )
        }
    }

    // Primary crisp outline
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Sculpted interior lines & royal details
    if (style != PieceStyle.MINIMAL && style != PieceStyle.FLAT) {
        drawSculptedDetails(piece.type, w, h, detailColor, strokeWidth * 0.68f, isWhite)
    }
}

private fun buildSculptedPiecePath(type: PieceType, w: Float, h: Float): Path {
    val p = Path()
    val cx = w * 0.5f
    return when (type) {
        PieceType.PAWN -> p.apply {
            // Spherical crown head
            val r = w * 0.155f
            val cy = h * 0.29f
            moveTo(cx, cy - r)
            cubicTo(cx + r * 1.15f, cy - r, cx + r * 1.15f, cy + r, cx, cy + r)
            cubicTo(cx - r * 1.15f, cy + r, cx - r * 1.15f, cy - r, cx, cy - r)
            close()

            // Collar + concave torso + stepped Staunton pedestal
            moveTo(cx - w * 0.15f, h * 0.44f)
            lineTo(cx + w * 0.15f, h * 0.44f)
            quadraticTo(cx + w * 0.13f, h * 0.59f, cx + w * 0.25f, h * 0.72f)
            lineTo(cx + w * 0.30f, h * 0.78f)
            lineTo(cx + w * 0.32f, h * 0.87f)
            lineTo(cx - w * 0.32f, h * 0.87f)
            lineTo(cx - w * 0.30f, h * 0.78f)
            lineTo(cx - w * 0.25f, h * 0.72f)
            quadraticTo(cx - w * 0.13f, h * 0.59f, cx - w * 0.15f, h * 0.44f)
            close()
        }

        PieceType.ROOK -> p.apply {
            val battTop = h * 0.17f
            val battMid = h * 0.27f
            moveTo(w * 0.25f, battTop)
            lineTo(w * 0.35f, battTop)
            lineTo(w * 0.35f, battMid)
            lineTo(w * 0.44f, battMid)
            lineTo(w * 0.44f, battTop)
            lineTo(w * 0.56f, battTop)
            lineTo(w * 0.56f, battMid)
            lineTo(w * 0.65f, battMid)
            lineTo(w * 0.65f, battTop)
            lineTo(w * 0.75f, battTop)
            lineTo(w * 0.75f, h * 0.36f)
            lineTo(w * 0.67f, h * 0.42f)
            lineTo(w * 0.69f, h * 0.72f)
            lineTo(w * 0.76f, h * 0.78f)
            lineTo(w * 0.78f, h * 0.88f)
            lineTo(w * 0.22f, h * 0.88f)
            lineTo(w * 0.24f, h * 0.78f)
            lineTo(w * 0.31f, h * 0.72f)
            lineTo(w * 0.33f, h * 0.42f)
            lineTo(w * 0.25f, h * 0.36f)
            close()
        }

        PieceType.KNIGHT -> p.apply {
            // Expressive Staunton stallion silhouette
            moveTo(w * 0.23f, h * 0.88f)
            lineTo(w * 0.77f, h * 0.88f)
            lineTo(w * 0.75f, h * 0.77f)
            // Flowing arched mane down the back
            cubicTo(w * 0.78f, h * 0.52f, w * 0.71f, h * 0.25f, w * 0.50f, h * 0.16f)
            // Pointed ear tip
            lineTo(w * 0.45f, h * 0.10f)
            lineTo(w * 0.39f, h * 0.19f)
            // Forehead & sculpted muzzle
            quadraticTo(w * 0.27f, h * 0.27f, w * 0.20f, h * 0.41f)
            quadraticTo(w * 0.21f, h * 0.49f, w * 0.29f, h * 0.49f)
            // Jaw tuck & chest
            lineTo(w * 0.44f, h * 0.44f)
            quadraticTo(w * 0.49f, h * 0.56f, w * 0.31f, h * 0.73f)
            lineTo(w * 0.25f, h * 0.79f)
            close()
        }

        PieceType.BISHOP -> p.apply {
            // Sculpted teardrop miter + collar + base
            moveTo(cx, h * 0.15f)
            cubicTo(w * 0.64f, h * 0.25f, w * 0.71f, h * 0.48f, w * 0.62f, h * 0.64f)
            lineTo(w * 0.68f, h * 0.74f)
            lineTo(w * 0.75f, h * 0.80f)
            lineTo(w * 0.76f, h * 0.88f)
            lineTo(w * 0.24f, h * 0.88f)
            lineTo(w * 0.25f, h * 0.80f)
            lineTo(w * 0.32f, h * 0.74f)
            lineTo(w * 0.38f, h * 0.64f)
            cubicTo(w * 0.29f, h * 0.48f, w * 0.36f, h * 0.25f, cx, h * 0.15f)
            close()
        }

        PieceType.QUEEN -> p.apply {
            // 5-point royal coronet
            moveTo(w * 0.16f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.53f)
            lineTo(w * 0.34f, h * 0.21f)
            lineTo(w * 0.43f, h * 0.50f)
            lineTo(cx, h * 0.18f)
            lineTo(w * 0.57f, h * 0.50f)
            lineTo(w * 0.66f, h * 0.21f)
            lineTo(w * 0.70f, h * 0.53f)
            lineTo(w * 0.84f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.73f)
            lineTo(w * 0.76f, h * 0.80f)
            lineTo(w * 0.77f, h * 0.88f)
            lineTo(w * 0.23f, h * 0.88f)
            lineTo(w * 0.24f, h * 0.80f)
            lineTo(w * 0.28f, h * 0.73f)
            close()
        }

        PieceType.KING -> p.apply {
            // Broad arched shoulders + flared pedestal
            moveTo(cx, h * 0.25f)
            cubicTo(w * 0.66f, h * 0.24f, w * 0.80f, h * 0.36f, w * 0.72f, h * 0.58f)
            lineTo(w * 0.69f, h * 0.73f)
            lineTo(w * 0.76f, h * 0.80f)
            lineTo(w * 0.77f, h * 0.88f)
            lineTo(w * 0.23f, h * 0.88f)
            lineTo(w * 0.24f, h * 0.80f)
            lineTo(w * 0.31f, h * 0.73f)
            lineTo(w * 0.28f, h * 0.58f)
            cubicTo(w * 0.20f, h * 0.36f, w * 0.34f, h * 0.24f, cx, h * 0.25f)
            close()
        }
    }
}

private fun DrawScope.drawSculptedDetails(
    type: PieceType,
    w: Float,
    h: Float,
    color: Color,
    strokeW: Float,
    isWhite: Boolean
) {
    when (type) {
        PieceType.KING -> {
            // Royal cross + inner dome arc + base pedestal bands
            drawLine(color, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.25f), strokeWidth = strokeW * 1.25f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.40f, h * 0.145f), Offset(w * 0.60f, h * 0.145f), strokeWidth = strokeW * 1.25f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.31f, h * 0.73f), Offset(w * 0.69f, h * 0.73f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.26f, h * 0.80f), Offset(w * 0.74f, h * 0.80f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.50f, h * 0.26f), Offset(w * 0.50f, h * 0.69f), strokeWidth = strokeW * 0.7f, cap = StrokeCap.Round)
        }
        PieceType.QUEEN -> {
            val crownPearls = listOf(0.16f to 0.26f, 0.34f to 0.19f, 0.50f to 0.16f, 0.66f to 0.19f, 0.84f to 0.26f)
            for ((px, py) in crownPearls) {
                drawCircle(color = color, radius = w * 0.038f, center = Offset(w * px, h * py))
            }
            drawLine(color, Offset(w * 0.28f, h * 0.73f), Offset(w * 0.72f, h * 0.73f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.25f, h * 0.80f), Offset(w * 0.75f, h * 0.80f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.BISHOP -> {
            drawCircle(color = color, radius = w * 0.044f, center = Offset(w * 0.5f, h * 0.12f))
            // Classic miter slash
            drawLine(color, Offset(w * 0.44f, h * 0.43f), Offset(w * 0.56f, h * 0.33f), strokeWidth = strokeW * 1.15f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.37f, h * 0.64f), Offset(w * 0.63f, h * 0.64f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.29f, h * 0.76f), Offset(w * 0.71f, h * 0.76f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.KNIGHT -> {
            drawCircle(color = color, radius = w * 0.030f, center = Offset(w * 0.355f, h * 0.305f))
            drawCircle(color = color.copy(alpha = 0.75f), radius = w * 0.018f, center = Offset(w * 0.255f, h * 0.42f))
            drawLine(color, Offset(w * 0.26f, h * 0.79f), Offset(w * 0.74f, h * 0.79f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.ROOK -> {
            drawLine(color, Offset(w * 0.26f, h * 0.36f), Offset(w * 0.74f, h * 0.36f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.33f, h * 0.42f), Offset(w * 0.67f, h * 0.42f), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.30f, h * 0.73f), Offset(w * 0.70f, h * 0.73f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.25f, h * 0.79f), Offset(w * 0.75f, h * 0.79f), strokeWidth = strokeW * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.PAWN -> {
            drawRoundRect(
                color = color.copy(alpha = if (isWhite) 0.75f else 0.65f),
                topLeft = Offset(w * 0.33f, h * 0.425f),
                size = Size(w * 0.34f, h * 0.042f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawLine(color, Offset(w * 0.30f, h * 0.78f), Offset(w * 0.70f, h * 0.78f), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
        }
    }
}
