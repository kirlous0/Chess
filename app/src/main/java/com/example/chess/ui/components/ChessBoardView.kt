package com.example.chess.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.classification.MoveClass
import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.Piece
import com.example.chess.core.PieceType
import com.example.chess.core.Square
import com.example.chess.themes.BoardTheme
import com.example.chess.themes.PieceStyle
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class BoardArrow(
    val from: Square,
    val to: Square,
    val color: Color = Color(0xFFD4AF37)
)

internal data class AnimatedPieceSlide(
    val destSquare: Square,
    val startColRow: Offset,
    val endColRow: Offset,
    val rookDestSquare: Square? = null,
    val rookStartColRow: Offset? = null,
    val rookEndColRow: Offset? = null,
    val durationMs: Int
)

private class BoardSlideTracker(initialPos: ChessPosition) {
    var lastPos: ChessPosition = initialPos
    var lastHash: Long = initialPos.zobristHash
    var pendingDragDrop: Pair<Square, Offset>? = null
    var currentSlide: AnimatedPieceSlide? = null
}

internal fun squareToColRow(sq: Square, isFlipped: Boolean): Offset {
    val col = (if (isFlipped) 7 - sq.file else sq.file).toFloat()
    val row = (if (isFlipped) sq.rank else 7 - sq.rank).toFloat()
    return Offset(col, row)
}

internal fun computePieceSlideTransition(
    previous: ChessPosition,
    current: ChessPosition,
    lastMove: Move?,
    isFlipped: Boolean,
    animationSpeed: Float
): AnimatedPieceSlide? {
    val speed = animationSpeed.coerceIn(0.4f, 2.5f)
    val baseDurationMs = (175f / speed).roundToInt().coerceIn(55, 420)

    // 1. Exact transition from explicit lastMove (supports standard, castling, Chess960, EP, promotions)
    if (lastMove != null &&
        previous.pieceAt(lastMove.from) != null &&
        current.pieceAt(lastMove.to) != null &&
        (lastMove.isCastleKingside || lastMove.isCastleQueenside || current.pieceAt(lastMove.from) == null)
    ) {
        val rookDest = if ((lastMove.isCastleKingside || lastMove.isCastleQueenside) &&
            lastMove.castleRookFrom.isValid() && lastMove.castleRookTo.isValid()
        ) lastMove.castleRookTo else null

        return AnimatedPieceSlide(
            destSquare = lastMove.to,
            startColRow = squareToColRow(lastMove.from, isFlipped),
            endColRow = squareToColRow(lastMove.to, isFlipped),
            rookDestSquare = rookDest,
            rookStartColRow = rookDest?.let { squareToColRow(lastMove.castleRookFrom, isFlipped) },
            rookEndColRow = rookDest?.let { squareToColRow(it, isFlipped) },
            durationMs = baseDurationMs
        )
    }

    // 2. Fallback diff between previous and current position (covers Puzzles, Openings, Analysis, Undo)
    val vacated = mutableListOf<Int>()
    val arrived = mutableListOf<Int>()
    for (idx in 0 until 64) {
        val before = previous.board[idx]
        val after = current.board[idx]
        if (before != null && after == null) {
            vacated.add(idx)
        } else if (after != null && after != before) {
            arrived.add(idx)
        }
    }

    if (arrived.size == 1 && vacated.size in 1..2) {
        val destSq = Square(arrived.first())
        val movedPiece = current.board[destSq.index] ?: return null
        val srcIdx = vacated.firstOrNull { previous.board[it]?.color == movedPiece.color } ?: return null
        return AnimatedPieceSlide(
            destSquare = destSq,
            startColRow = squareToColRow(Square(srcIdx), isFlipped),
            endColRow = squareToColRow(destSq, isFlipped),
            durationMs = baseDurationMs
        )
    }

    if (arrived.size == 2 && vacated.size == 2) {
        val kingDestIdx = arrived.firstOrNull { current.board[it]?.type == PieceType.KING }
        val rookDestIdx = arrived.firstOrNull { current.board[it]?.type == PieceType.ROOK }
        val kingSrcIdx = vacated.firstOrNull { previous.board[it]?.type == PieceType.KING }
        val rookSrcIdx = vacated.firstOrNull { previous.board[it]?.type == PieceType.ROOK }
        if (kingDestIdx != null && rookDestIdx != null && kingSrcIdx != null && rookSrcIdx != null) {
            val kDest = Square(kingDestIdx)
            val rDest = Square(rookDestIdx)
            return AnimatedPieceSlide(
                destSquare = kDest,
                startColRow = squareToColRow(Square(kingSrcIdx), isFlipped),
                endColRow = squareToColRow(kDest, isFlipped),
                rookDestSquare = rDest,
                rookStartColRow = squareToColRow(Square(rookSrcIdx), isFlipped),
                rookEndColRow = squareToColRow(rDest, isFlipped),
                durationMs = baseDurationMs
            )
        }
    }

    return null
}

@Composable
fun InteractiveChessBoard(
    position: ChessPosition,
    legalMoves: List<Move>,
    boardTheme: BoardTheme,
    pieceStyle: PieceStyle,
    modifier: Modifier = Modifier,
    isFlipped: Boolean = false,
    isInteractive: Boolean = true,
    blindfoldMode: Boolean = false,
    blindfoldRevealAll: Boolean = false,
    showCoordinates: Boolean = true,
    showLastMove: Boolean = true,
    showLegalMoves: Boolean = true,
    showThreatSquares: Boolean = false,
    showMoveClassification: Boolean = true,
    lastMove: Move? = null,
    lastMoveClass: MoveClass? = null,
    arrows: List<BoardArrow> = emptyList(),
    pieceScale: Float = 0.86f,
    borderThicknessDp: Float = 2f,
    customLightPieceColor: Color = Color(0xFFF6F1E7),
    customDarkPieceColor: Color = Color(0xFF20242C),
    animationSpeed: Float = 1.0f,
    disableAnimations: Boolean = false,
    hapticsEnabled: Boolean = true,
    isArabic: Boolean = false,
    onDragStateChanged: (Boolean) -> Unit = {},
    onMoveSelected: (Move) -> Unit = {},
    onClassificationBadgeClick: () -> Unit = {},
    onCustomSquareTap: ((Square) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current

    var selectedSquare by remember(position.zobristHash) { mutableStateOf<Square?>(null) }
    var pendingPromotionMoves by remember(position.zobristHash) { mutableStateOf<List<Move>?>(null) }
    var dragOriginSquare by remember { mutableStateOf<Square?>(null) }
    var dragHoverSquare by remember { mutableStateOf<Square?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    val slideTracker = remember { BoardSlideTracker(position) }
    if (position.zobristHash != slideTracker.lastHash) {
        if (disableAnimations) {
            slideTracker.currentSlide = null
            slideTracker.pendingDragDrop = null
        } else {
            val dragDrop = slideTracker.pendingDragDrop
            if (dragDrop != null &&
                position.pieceAt(dragDrop.first) != null &&
                slideTracker.lastPos.pieceAt(dragDrop.first) != position.pieceAt(dragDrop.first)
            ) {
                val settleDurationMs = (95f / animationSpeed.coerceIn(0.4f, 2.5f)).roundToInt().coerceIn(45, 180)
                slideTracker.currentSlide = AnimatedPieceSlide(
                    destSquare = dragDrop.first,
                    startColRow = dragDrop.second,
                    endColRow = squareToColRow(dragDrop.first, isFlipped),
                    durationMs = settleDurationMs
                )
            } else {
                slideTracker.currentSlide = computePieceSlideTransition(
                    previous = slideTracker.lastPos,
                    current = position,
                    lastMove = lastMove,
                    isFlipped = isFlipped,
                    animationSpeed = animationSpeed
                )
            }
            slideTracker.pendingDragDrop = null
        }
        slideTracker.lastPos = position
        slideTracker.lastHash = position.zobristHash
    }

    val moveAnimProgress = remember { Animatable(1f) }
    var settledHash by remember { mutableLongStateOf(position.zobristHash) }

    LaunchedEffect(position.zobristHash) {
        val slide = slideTracker.currentSlide
        if (slide != null && !disableAnimations) {
            moveAnimProgress.snapTo(0f)
            settledHash = position.zobristHash
            moveAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = slide.durationMs, easing = FastOutSlowInEasing)
            )
            slideTracker.currentSlide = null
        } else {
            settledHash = position.zobristHash
            moveAnimProgress.snapTo(1f)
            slideTracker.currentSlide = null
        }
    }

    val checkSquare = remember(position.zobristHash) {
        if (MoveGenerator.isInCheck(position, position.sideToMove)) {
            position.kingSquare(position.sideToMove)
        } else Square.NONE
    }

    val checkPulse by rememberInfiniteTransition(label = "check_pulse").animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "check_alpha"
    )

    val threatSquares: Set<Square> = remember(position.zobristHash, showThreatSquares) {
        if (!showThreatSquares) emptySet()
        else {
            val opp = position.sideToMove.opposite()
            val oppPos = position.makeNullMove()
            (0 until 64).map { Square(it) }.filter { sq ->
                val p = position.pieceAt(sq)
                p != null && p.color == position.sideToMove &&
                    MoveGenerator.isSquareAttacked(oppPos, sq, opp)
            }.toSet()
        }
    }

    val movesFromSelected = remember(selectedSquare, legalMoves) {
        val sel = selectedSquare ?: return@remember emptyList()
        legalMoves.filter { it.from == sel }
    }

    val legalTargetSetFromDrag = remember(dragOriginSquare, legalMoves) {
        val origin = dragOriginSquare ?: return@remember emptySet()
        legalMoves.asSequence().filter { it.from == origin }.map { it.to }.toSet()
    }

    fun triggerMoveHaptic(move: Move) {
        if (!hapticsEnabled) return
        val type = if (move.isCapture || move.promotion != null) {
            HapticFeedbackType.LongPress
        } else {
            HapticFeedbackType.TextHandleMove
        }
        haptics.performHapticFeedback(type)
    }

    fun dispatchSquareTap(sq: Square) {
        if (onCustomSquareTap != null) {
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCustomSquareTap(sq)
            return
        }
        if (!isInteractive) return

        val sel = selectedSquare
        if (sel != null) {
            val matching = legalMoves.filter { it.from == sel && it.to == sq }
            if (matching.isNotEmpty()) {
                if (matching.size > 1 && matching.any { it.promotion != null }) {
                    pendingPromotionMoves = matching
                } else {
                    val chosen = matching.first()
                    triggerMoveHaptic(chosen)
                    onMoveSelected(chosen)
                }
                selectedSquare = null
                return
            }
        }

        val piece = position.pieceAt(sq)
        if (piece != null && piece.color == position.sideToMove && legalMoves.any { it.from == sq }) {
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedSquare = if (selectedSquare == sq) null else sq
        } else {
            selectedSquare = null
        }
    }

    val frameRadius = 14.dp
    val innerRadius = 8.dp
    val bezelPadding = (borderThicknessDp.coerceIn(1f, 6f) + 2f).dp

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(10.dp, RoundedCornerShape(frameRadius), clip = false)
            .clip(RoundedCornerShape(frameRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        boardTheme.borderColor.copy(alpha = 0.96f),
                        boardTheme.borderColor.copy(alpha = 0.72f),
                        boardTheme.borderColor
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(frameRadius))
            .padding(bezelPadding)
            .clip(RoundedCornerShape(innerRadius))
            .border(1.dp, Color.Black.copy(alpha = 0.35f), RoundedCornerShape(innerRadius))
            .testTag("chess_board")
    ) {
        val density = LocalDensity.current
        val boardPx = with(density) { maxWidth.toPx() }
        val sqPx = boardPx / 8f
        val dragThresholdPx = viewConfig.touchSlop * 0.45f

        fun offsetToSquare(offset: Offset): Square {
            val col = (offset.x / sqPx).toInt().coerceIn(0, 7)
            val row = (offset.y / sqPx).toInt().coerceIn(0, 7)
            val file = if (isFlipped) 7 - col else col
            val rank = if (isFlipped) row else 7 - row
            return Square.of(file, rank)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(position.zobristHash, isFlipped, isInteractive, legalMoves, onCustomSquareTap) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        val downSq = offsetToSquare(downPos)
                        val downPiece = position.pieceAt(downSq)
                        val canDragFromDown = isInteractive &&
                            onCustomSquareTap == null &&
                            downPiece != null &&
                            downPiece.color == position.sideToMove &&
                            legalMoves.any { it.from == downSq }

                        if (canDragFromDown) {
                            onDragStateChanged(true)
                        }

                        var dragging = false
                        var latestPos = downPos

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    latestPos = change.position
                                    change.consume()
                                    break
                                }
                                latestPos = change.position
                                val dist = hypot((latestPos.x - downPos.x).toDouble(), (latestPos.y - downPos.y).toDouble()).toFloat()

                                if (canDragFromDown && !dragging && dist > dragThresholdPx) {
                                    dragging = true
                                    dragOriginSquare = downSq
                                    selectedSquare = downSq
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }

                                if (dragging) {
                                    dragOffset = latestPos
                                    dragHoverSquare = offsetToSquare(latestPos)
                                    if (change.positionChanged()) change.consume()
                                }
                            }

                            if (dragging) {
                                val origin = dragOriginSquare
                                val dest = offsetToSquare(latestPos)
                                if (origin != null && dest != origin) {
                                    val matching = legalMoves.filter { it.from == origin && it.to == dest }
                                    if (matching.isNotEmpty()) {
                                        if (matching.size > 1 && matching.any { it.promotion != null }) {
                                            pendingPromotionMoves = matching
                                        } else {
                                            val chosen = matching.first()
                                            val floatSizePx = sqPx * 1.24f
                                            val releaseNormCol = (latestPos.x / sqPx) - 0.5f
                                            val releaseNormRow = ((latestPos.y - floatSizePx * 0.18f) / sqPx) - 0.5f
                                            slideTracker.pendingDragDrop = dest to Offset(releaseNormCol, releaseNormRow)
                                            triggerMoveHaptic(chosen)
                                            onMoveSelected(chosen)
                                        }
                                        selectedSquare = null
                                    }
                                } else if (origin != null && dest == origin) {
                                    selectedSquare = origin
                                }
                            } else {
                                dispatchSquareTap(downSq)
                            }
                        } finally {
                            dragOriginSquare = null
                            dragHoverSquare = null
                            onDragStateChanged(false)
                        }
                    }
                }
        ) {
            // 1. Render 64 squares, highlights, check aura, coordinates & legal markers
            Column(modifier = Modifier.fillMaxSize()) {
                for (row in 0 until 8) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (col in 0 until 8) {
                            val file = if (isFlipped) 7 - col else col
                            val rank = if (isFlipped) row else 7 - row
                            val sq = Square.of(file, rank)
                            val isLight = ((file + rank) and 1) == 1
                            val isLast = showLastMove && (lastMove?.from == sq || lastMove?.to == sq)
                            val isSel = selectedSquare == sq
                            val isCheckSq = checkSquare == sq
                            val isThreatSq = sq in threatSquares
                            val isDragHover = dragOriginSquare != null && dragHoverSquare == sq
                            val isLegalDragHover = isDragHover && sq in legalTargetSetFromDrag

                            val baseSqColor = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
                            val targetDotMove = movesFromSelected.firstOrNull { it.to == sq }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(baseSqColor)
                                    .then(
                                        if (isLast) Modifier.background(boardTheme.highlightSquare.copy(alpha = 0.55f))
                                        else Modifier
                                    )
                                    .then(
                                        if (isSel) {
                                            Modifier
                                                .background(boardTheme.highlightSquare.copy(alpha = 0.85f))
                                                .border(1.5.dp, Color(0xFFD4AF37).copy(alpha = 0.9f))
                                        } else Modifier
                                    )
                                    .then(
                                        if (isCheckSq) Modifier.background(
                                            Brush.radialGradient(
                                                listOf(
                                                    Color(0xFFE53935).copy(alpha = 0.85f * checkPulse),
                                                    Color(0xFFE53935).copy(alpha = 0.35f * checkPulse),
                                                    Color.Transparent
                                                )
                                            )
                                        ) else Modifier
                                    )
                                    .then(
                                        if (isDragHover) {
                                            Modifier
                                                .background(
                                                    if (isLegalDragHover) Color(0x4438B27A) else Color(0x28FFFFFF)
                                                )
                                                .border(
                                                    width = if (isLegalDragHover) 2.5.dp else 1.5.dp,
                                                    color = if (isLegalDragHover) Color(0xFF38B27A) else Color.White.copy(alpha = 0.6f)
                                                )
                                        } else Modifier
                                    )
                                    .then(
                                        if (isThreatSq) Modifier.border(2.dp, Color(0xFFFF9800)) else Modifier
                                    )
                                    .semantics {
                                        val piece = position.pieceAt(sq)
                                        contentDescription = if (piece != null) "${sq.toAlgebraic()} ${piece.color} ${piece.type}" else sq.toAlgebraic()
                                    }
                            ) {
                                // Coordinates
                                if (showCoordinates) {
                                    val coordColor = if (isLight) boardTheme.coordinateColorLight else boardTheme.coordinateColorDark
                                    if (col == 0) {
                                        Text(
                                            text = ('1' + rank).toString(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = coordColor.copy(alpha = 0.88f),
                                            modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                        )
                                    }
                                    if (row == 7) {
                                        Text(
                                            text = ('a' + file).toString(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = coordColor.copy(alpha = 0.88f),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                        )
                                    }
                                }

                                // Legal move indicators
                                if (showLegalMoves && targetDotMove != null) {
                                    val hasPieceOnTarget = position.pieceAt(sq) != null || targetDotMove.isEnPassant
                                    if (hasPieceOnTarget) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize(0.86f)
                                                .align(Alignment.Center)
                                                .border(3.dp, boardTheme.legalMoveDot.copy(alpha = 0.72f), CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize(0.28f)
                                                .align(Alignment.Center)
                                                .clip(CircleShape)
                                                .background(boardTheme.legalMoveDot.copy(alpha = 0.65f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Subtle board surface lighting gradient for luxury depth
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.045f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.06f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
            }

            // 2. Render Pieces with zero-flicker coordinate interpolation via Compose Animatable
            if (!blindfoldMode || blindfoldRevealAll) {
                val sqSizeDp = with(density) { sqPx.toDp() }
                val activeSlide = slideTracker.currentSlide
                val progress = if (settledHash != position.zobristHash) 0f else moveAnimProgress.value

                for (sqIdx in 0 until 64) {
                    val piece = position.board[sqIdx] ?: continue
                    val sq = Square(sqIdx)
                    if (sq == dragOriginSquare) continue

                    val renderColRow: Offset = when {
                        activeSlide != null && !disableAnimations && progress < 1f && sq == activeSlide.destSquare ->
                            lerp(activeSlide.startColRow, activeSlide.endColRow, progress)
                        activeSlide != null && !disableAnimations && progress < 1f &&
                            sq == activeSlide.rookDestSquare &&
                            activeSlide.rookStartColRow != null && activeSlide.rookEndColRow != null ->
                            lerp(activeSlide.rookStartColRow, activeSlide.rookEndColRow, progress)
                        else -> squareToColRow(sq, isFlipped)
                    }

                    val isPieceSelected = selectedSquare == sq
                    val selectLiftScale by animateFloatAsState(
                        targetValue = if (isPieceSelected && !disableAnimations) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "selected_piece_scale"
                    )

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (renderColRow.x * sqPx).roundToInt(),
                                    (renderColRow.y * sqPx).roundToInt()
                                )
                            }
                            .size(sqSizeDp)
                            .graphicsLayer {
                                scaleX = selectLiftScale
                                scaleY = selectLiftScale
                            }
                            .padding(((1f - pieceScale.coerceIn(0.65f, 0.98f)) * 0.5f * sqSizeDp.value).dp)
                    ) {
                        ChessPieceGraphic(
                            piece = piece,
                            style = pieceStyle,
                            customLightColor = customLightPieceColor,
                            customDarkColor = customDarkPieceColor
                        )
                    }
                }
            }

            // 3. Elevated Floating Dragged Piece
            val draggingFrom = dragOriginSquare
            val draggingPiece = draggingFrom?.let { position.pieceAt(it) }
            if (draggingFrom != null && draggingPiece != null && (!blindfoldMode || blindfoldRevealAll)) {
                val floatSizePx = sqPx * 1.24f
                val floatSizeDp = with(density) { floatSizePx.toDp() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (dragOffset.x - floatSizePx * 0.5f).roundToInt(),
                                (dragOffset.y - floatSizePx * 0.68f).roundToInt()
                            )
                        }
                        .size(floatSizeDp)
                ) {
                    ChessPieceGraphic(
                        piece = draggingPiece,
                        style = pieceStyle,
                        customLightColor = customLightPieceColor,
                        customDarkColor = customDarkPieceColor
                    )
                }
            }

            // 4. Arrow Overlay
            if (arrows.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (arrow in arrows) {
                        val fCol = if (isFlipped) 7 - arrow.from.file else arrow.from.file
                        val fRow = if (isFlipped) arrow.from.rank else 7 - arrow.from.rank
                        val tCol = if (isFlipped) 7 - arrow.to.file else arrow.to.file
                        val tRow = if (isFlipped) arrow.to.rank else 7 - arrow.to.rank

                        val start = Offset((fCol + 0.5f) * sqPx, (fRow + 0.5f) * sqPx)
                        val end = Offset((tCol + 0.5f) * sqPx, (tRow + 0.5f) * sqPx)
                        val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                        val headLen = sqPx * 0.34f
                        val shortenedEnd = Offset(
                            end.x - (cos(angle) * headLen * 0.55f).toFloat(),
                            end.y - (sin(angle) * headLen * 0.55f).toFloat()
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = 0.25f),
                            start = start + Offset(2f, 2f),
                            end = shortenedEnd + Offset(2f, 2f),
                            strokeWidth = sqPx * 0.145f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = arrow.color.copy(alpha = 0.88f),
                            start = start,
                            end = shortenedEnd,
                            strokeWidth = sqPx * 0.135f,
                            cap = StrokeCap.Round
                        )
                        val headPath = Path().apply {
                            moveTo(end.x, end.y)
                            lineTo(
                                end.x - (headLen * cos(angle - 0.45)).toFloat(),
                                end.y - (headLen * sin(angle - 0.45)).toFloat()
                            )
                            lineTo(
                                end.x - (headLen * cos(angle + 0.45)).toFloat(),
                                end.y - (headLen * sin(angle + 0.45)).toFloat()
                            )
                            close()
                        }
                        drawPath(headPath, color = arrow.color.copy(alpha = 0.94f))
                    }
                }
            }

            // 5. Move Classification Badge
            if (showMoveClassification && lastMove != null && lastMoveClass != null) {
                val dest = lastMove.to
                val col = if (isFlipped) 7 - dest.file else dest.file
                val row = if (isFlipped) dest.rank else 7 - dest.rank
                val badgeSizeDp = with(density) { (sqPx * 0.42f).toDp().coerceAtLeast(18.dp) }
                val badgeOffsetX = ((col + 0.66f) * sqPx).roundToInt()
                val badgeOffsetY = ((row + 0.04f) * sqPx).roundToInt()

                val badgeScale by animateFloatAsState(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "badge_scale"
                )

                Surface(
                    shape = CircleShape,
                    color = lastMoveClass.accentColor,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .offset { IntOffset(badgeOffsetX, badgeOffsetY) }
                        .size(badgeSizeDp * badgeScale)
                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .clickable { onClassificationBadgeClick() }
                        .testTag("board_move_class_badge")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = lastMoveClass.symbol,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }

    // Promotion Picker Dialog
    val promoChoices = pendingPromotionMoves
    if (promoChoices != null) {
        AlertDialog(
            onDismissRequest = { pendingPromotionMoves = null },
            title = { Text(if (isArabic) "ترقية البيدق" else "Promote Pawn") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val types = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
                    for (t in types) {
                        val mv = promoChoices.firstOrNull { it.promotion == t } ?: continue
                        val label = when (t) {
                            PieceType.QUEEN -> if (isArabic) "وزير" else "Q"
                            PieceType.ROOK -> if (isArabic) "رخ" else "R"
                            PieceType.BISHOP -> if (isArabic) "فيل" else "B"
                            PieceType.KNIGHT -> if (isArabic) "حصان" else "N"
                            else -> ""
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .size(62.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        pendingPromotionMoves = null
                                        triggerMoveHaptic(mv)
                                        onMoveSelected(mv)
                                    }
                                    .testTag("promote_${t.fenChar}")
                            ) {
                                Box(modifier = Modifier.padding(8.dp)) {
                                    ChessPieceGraphic(
                                        piece = Piece(position.sideToMove, t),
                                        style = pieceStyle,
                                        customLightColor = customLightPieceColor,
                                        customDarkColor = customDarkPieceColor
                                    )
                                }
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingPromotionMoves = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
