package com.example.chess.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.chess.core.Bitboard
import com.example.chess.core.ChessPosition
import com.example.chess.core.ChessVariant
import com.example.chess.core.Piece
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.TimeControl
import com.example.chess.database.UserPreferences
import com.example.chess.localai.CoachingLevel
import com.example.chess.themes.BoardThemesStore
import com.example.chess.themes.PieceStyle
import com.example.chess.ui.components.ChessPieceGraphic
import com.example.chess.ui.components.InteractiveChessBoard
import com.example.chess.ui.components.VerticalEvalBar
import com.example.chess.ui.viewmodel.GameSessionUiState
import com.example.chess.ui.viewmodel.GameSessionViewModel
import com.example.chess.ui.viewmodel.PlayMode

private data class MaterialDisplay(
    val capturedByWhite: List<PieceType>,
    val capturedByBlack: List<PieceType>,
    val whiteAdvantage: Int
)

private fun computeMaterialDisplay(position: ChessPosition): MaterialDisplay {
    val startingCounts = mapOf(
        PieceType.QUEEN to 1,
        PieceType.ROOK to 2,
        PieceType.BISHOP to 2,
        PieceType.KNIGHT to 2,
        PieceType.PAWN to 8
    )
    val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
    val capturedByWhite = mutableListOf<PieceType>()
    val capturedByBlack = mutableListOf<PieceType>()

    var whiteMat = 0
    var blackMat = 0

    for (t in order) {
        val wCount = Bitboard.popCount(position.bitboardOf(PieceColor.WHITE, t))
        val bCount = Bitboard.popCount(position.bitboardOf(PieceColor.BLACK, t))
        val unit = when (t) {
            PieceType.PAWN -> 1
            PieceType.KNIGHT, PieceType.BISHOP -> 3
            PieceType.ROOK -> 5
            PieceType.QUEEN -> 9
            PieceType.KING -> 0
        }
        whiteMat += wCount * unit
        blackMat += bCount * unit

        val expected = startingCounts[t] ?: 0
        repeat((expected - bCount).coerceAtLeast(0)) { capturedByWhite.add(t) }
        repeat((expected - wCount).coerceAtLeast(0)) { capturedByBlack.add(t) }
    }

    return MaterialDisplay(
        capturedByWhite = capturedByWhite,
        capturedByBlack = capturedByBlack,
        whiteAdvantage = whiteMat - blackMat
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameAndCoachScreen(
    state: GameSessionUiState,
    prefs: UserPreferences,
    isCoachFocus: Boolean,
    gameVm: GameSessionViewModel,
    onCoachingLevelChange: (CoachingLevel) -> Unit,
    onBack: () -> Unit,
    onOpenGameReview: () -> Unit,
    onRematch: () -> Unit
) {
    val isAr = prefs.isArabic
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showFenPgnDialog by remember { mutableStateOf(false) }
    var showWhatIfDialog by remember { mutableStateOf(false) }
    var whatIfInput by remember { mutableStateOf("") }
    var coachQuestion by remember { mutableStateOf("") }
    var showCoachDrawer by remember { mutableStateOf(isCoachFocus || state.mode == PlayMode.AI_COACH) }
    var isBoardDragging by remember { mutableStateOf(false) }

    val moveListState = rememberLazyListState()
    LaunchedEffect(state.history.size) {
        if (state.history.isNotEmpty()) {
            moveListState.animateScrollToItem((state.history.size - 1).coerceAtLeast(0))
        }
    }

    val boardTheme = BoardThemesStore.resolveTheme(
        prefs.boardThemeId,
        prefs.customLightSquareArgb,
        prefs.customDarkSquareArgb,
        prefs.colorblindMode
    )
    val pieceStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)

    val topIsWhite = state.isFlipped
    val topName = if (topIsWhite) {
        if (state.humanColor == PieceColor.WHITE || !state.isComputerOpponent) prefs.playerName else state.botName
    } else {
        if (state.humanColor == PieceColor.BLACK || !state.isComputerOpponent) {
            if (isAr) "الأسود" else "Black"
        } else state.botName
    }
    val bottomName = if (!topIsWhite) {
        if (state.humanColor == PieceColor.WHITE || !state.isComputerOpponent) prefs.playerName else state.botName
    } else {
        if (state.humanColor == PieceColor.BLACK || !state.isComputerOpponent) {
            if (isAr) "الأسود" else "Black"
        } else state.botName
    }
    val topTimeMs = if (topIsWhite) state.whiteTimeMs else state.blackTimeMs
    val bottomTimeMs = if (topIsWhite) state.blackTimeMs else state.whiteTimeMs
    val topTurn = (state.position.sideToMove == PieceColor.WHITE) == topIsWhite

    val material = remember(state.position.zobristHash) { computeMaterialDisplay(state.position) }
    val topCaptured = if (topIsWhite) material.capturedByWhite else material.capturedByBlack
    val bottomCaptured = if (topIsWhite) material.capturedByBlack else material.capturedByWhite
    val topAdvantage = if (topIsWhite) material.whiteAdvantage else -material.whiteAdvantage
    val bottomAdvantage = -topAdvantage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            userScrollEnabled = !isBoardDragging,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top App Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("game_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(
                                text = if (isAr) state.mode.labelAr else state.mode.labelEn,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.openingIdentified?.let { "${it.eco} • ${if (isAr) it.nameAr else it.nameEn}" }
                                    ?: if (state.variant == ChessVariant.THREE_CHECK) {
                                        "3-Check: W ${state.position.whiteChecksGiven}/3 • B ${state.position.blackChecksGiven}/3"
                                    } else {
                                        if (isAr) state.variant.displayNameAr else state.variant.displayNameEn
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.mode == PlayMode.BLINDFOLD) {
                            IconButton(onClick = { gameVm.toggleBlindfoldPeek() }) {
                                Icon(Icons.Filled.Visibility, contentDescription = "Peek Pieces")
                            }
                        }
                        FilterChip(
                            selected = showCoachDrawer,
                            onClick = { showCoachDrawer = !showCoachDrawer },
                            label = { Text(if (isAr) "المدرب" else "Coach") },
                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("toggle_coach_panel_btn")
                        )
                    }
                }
            }

            // Opponent Bar & Clock + Material
            item {
                PlayerClockBar(
                    name = topName,
                    sideColor = if (topIsWhite) PieceColor.WHITE else PieceColor.BLACK,
                    isActiveTurn = topTurn && !state.gameResult.isFinished,
                    timeMs = topTimeMs,
                    isUnlimited = state.timeControl.isUnlimited,
                    isThinking = state.isBotThinking && topTurn,
                    capturedPieces = topCaptured,
                    materialAdvantage = topAdvantage,
                    pieceStyle = pieceStyle,
                    isArabic = isAr
                )
            }

            // Flush Eval Bar + Interactive Chessboard
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (prefs.showEvalBar) {
                        VerticalEvalBar(
                            centipawnsWhite = state.currentAnalysis?.centipawnsWhite ?: 0,
                            mateInWhite = state.currentAnalysis?.mateInWhite,
                            isFlipped = state.isFlipped,
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                    val viewingRecord = if (state.viewingPly in 1..state.history.size) state.history[state.viewingPly - 1] else null
                    val viewingClass = viewingRecord?.let { state.classifications[it.ply] }
                    InteractiveChessBoard(
                        position = state.position,
                        legalMoves = state.legalMoves,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        isFlipped = state.isFlipped,
                        isInteractive = !state.gameResult.isFinished && !state.isPaused && state.viewingPly == state.history.size,
                        blindfoldMode = state.mode == PlayMode.BLINDFOLD,
                        blindfoldRevealAll = state.blindfoldPeek,
                        showLastMove = prefs.showLastMove,
                        showLegalMoves = prefs.showLegalMoves,
                        showThreatSquares = prefs.showThreats,
                        showMoveClassification = prefs.showMoveClassifications,
                        lastMove = viewingRecord?.move,
                        lastMoveClass = viewingClass?.classification,
                        arrows = if (prefs.showArrows) state.arrows else emptyList(),
                        pieceScale = prefs.pieceScale,
                        borderThicknessDp = prefs.borderThicknessDp,
                        customLightPieceColor = Color(prefs.customPieceLightArgb),
                        customDarkPieceColor = Color(prefs.customPieceDarkArgb),
                        animationSpeed = prefs.animationSpeed,
                        disableAnimations = prefs.disableAnimations,
                        hapticsEnabled = prefs.vibrationEnabled,
                        isArabic = isAr,
                        onDragStateChanged = { isBoardDragging = it },
                        onMoveSelected = { gameVm.onUserMove(it) },
                        onClassificationBadgeClick = { gameVm.selectClassificationBadge(viewingClass) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Bottom Player Bar & Clock + Material
            item {
                PlayerClockBar(
                    name = bottomName,
                    sideColor = if (topIsWhite) PieceColor.BLACK else PieceColor.WHITE,
                    isActiveTurn = !topTurn && !state.gameResult.isFinished,
                    timeMs = bottomTimeMs,
                    isUnlimited = state.timeControl.isUnlimited,
                    isThinking = false,
                    lastMoveSpentMs = state.lastMoveSpentMs,
                    capturedPieces = bottomCaptured,
                    materialAdvantage = bottomAdvantage,
                    pieceStyle = pieceStyle,
                    isArabic = isAr
                )
            }

            // Game Over Banner + Review CTA
            item {
                AnimatedVisibility(
                    visible = state.gameResult.isFinished,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(150)) + shrinkVertically()
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "${if (isAr) "انتهت المباراة:" else "Game Over:"} ${state.gameResult.name.replace('_', ' ')} (${state.gameResult.pgnResult})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            state.survivalStageWonBanner?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        gameVm.runFullGameReview()
                                        onOpenGameReview()
                                    },
                                    modifier = Modifier.weight(1f).testTag("open_game_review_btn")
                                ) {
                                    Text(if (isAr) "مراجعة المباراة" else "Game Review")
                                }
                                OutlinedButton(
                                    onClick = onRematch,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAr) "مباراة جديدة" else "Rematch")
                                }
                            }
                        }
                    }
                }
            }

            // Auto-scrolling Move Timeline Strip with Classification Badges
            if (state.history.isNotEmpty()) {
                item {
                    LazyRow(
                        state = moveListState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.history) { rec ->
                            val cm = state.classifications[rec.ply]
                            val isSelected = state.viewingPly == rec.ply
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { gameVm.jumpToPly(rec.ply) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val moveNum = if (rec.ply % 2 == 1) "${(rec.ply + 1) / 2}." else ""
                                    Text(
                                        text = "$moveNum${rec.san}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (prefs.showMoveClassifications && cm != null) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = cm.classification.accentColor.copy(alpha = 0.22f),
                                            modifier = Modifier.clickable { gameVm.selectClassificationBadge(cm) }
                                        ) {
                                            Text(
                                                text = cm.classification.symbol,
                                                color = cm.classification.accentColor,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Ergonomic Game Action Toolbar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { gameVm.undoMove() }, modifier = Modifier.testTag("game_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { gameVm.redoMove() }, modifier = Modifier.testTag("game_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { gameVm.flipBoard() }, modifier = Modifier.testTag("game_flip_btn")) {
                        Icon(Icons.Filled.FlipCameraAndroid, contentDescription = "Flip Board")
                    }
                    IconButton(onClick = { gameVm.togglePause() }, modifier = Modifier.testTag("game_pause_btn")) {
                        Icon(if (state.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = "Pause")
                    }
                    IconButton(onClick = { gameVm.offerDraw() }, modifier = Modifier.testTag("game_draw_btn")) {
                        Icon(Icons.Filled.Handshake, contentDescription = "Offer Draw")
                    }
                    IconButton(onClick = { gameVm.resign() }, modifier = Modifier.testTag("game_resign_btn")) {
                        Icon(Icons.Filled.Flag, contentDescription = "Resign")
                    }
                    IconButton(onClick = { showFenPgnDialog = true }, modifier = Modifier.testTag("game_fen_pgn_btn")) {
                        Icon(Icons.Filled.Share, contentDescription = "FEN / PGN")
                    }
                }
            }

            // AI Coach Panel (Smoothly animated drawer)
            item {
                AnimatedVisibility(
                    visible = showCoachDrawer,
                    enter = fadeIn(tween(200)) + expandVertically(),
                    exit = fadeOut(tween(150)) + shrinkVertically()
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_coach_emblem),
                                        contentDescription = "AI Coach",
                                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Column {
                                        Text(if (isAr) "المدرب الذكي" else "AI Chess Coach", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = if (isAr) prefs.coachingLevel.labelAr else prefs.coachingLevel.labelEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { gameVm.speakLastCoachMessage(isAr) }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Voice Coach TTS", tint = MaterialTheme.colorScheme.primary)
                                }
                            }

                            // Coaching Level Chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(CoachingLevel.entries) { lvl ->
                                    FilterChip(
                                        selected = prefs.coachingLevel == lvl,
                                        onClick = { onCoachingLevelChange(lvl) },
                                        label = { Text(if (isAr) lvl.labelAr else lvl.labelEn) }
                                    )
                                }
                            }

                            // Categorized FEN Tactical Insights
                            state.latestInsightReport?.let { rep ->
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rep.insights.forEach { ins ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (isAr) ins.titleAr else ins.titleEn,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Coach Tools
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { gameVm.runCoachTool("hint") }, modifier = Modifier.testTag("coach_hint_btn")) {
                                    Text(if (isAr) "تلميح" else "Hint")
                                }
                                OutlinedButton(onClick = { gameVm.runCoachTool("best") }, modifier = Modifier.testTag("coach_best_btn")) {
                                    Text(if (isAr) "أفضل نقلة" else "Best Move")
                                }
                                OutlinedButton(onClick = { gameVm.runCoachTool("threat") }, modifier = Modifier.testTag("coach_threat_btn")) {
                                    Text(if (isAr) "كشف التهديد" else "Find Threat")
                                }
                                OutlinedButton(onClick = { gameVm.runCoachTool("analyze") }, modifier = Modifier.testTag("coach_analyze_btn")) {
                                    Text(if (isAr) "تحليل الوضع" else "Analyze")
                                }
                                OutlinedButton(onClick = { showWhatIfDialog = true }, modifier = Modifier.testTag("coach_whatif_btn")) {
                                    Text(if (isAr) "ماذا لو؟" else "What If")
                                }
                                OutlinedButton(onClick = { gameVm.undoMove() }) {
                                    Text(if (isAr) "إعادة المحاولة" else "Retry")
                                }
                                OutlinedButton(onClick = { gameVm.continueSuggestedVariation() }) {
                                    Text(if (isAr) "متابعة الخط" else "Continue Line")
                                }
                            }

                            // Latest Coach Commentary
                            val lastMessages = state.coachMessages.takeLast(3)
                            if (lastMessages.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    lastMessages.forEach { msg ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (msg.isFromCoach) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Ask Coach Input
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = coachQuestion,
                                    onValueChange = { coachQuestion = it },
                                    placeholder = { Text(if (isAr) "اسأل المدرب (مثلاً: ما التهديد؟ أو ماذا لو Nf3؟)" else "Ask Coach (e.g. What is the threat?)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("ask_coach_input")
                                )
                                IconButton(
                                    onClick = {
                                        if (coachQuestion.isNotBlank()) {
                                            gameVm.runCoachTool("ask", coachQuestion)
                                            coachQuestion = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("ask_coach_send_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Move Classification Reason Modal
    state.selectedClassifiedInfo?.let { cm ->
        AlertDialog(
            onDismissRequest = { gameVm.selectClassificationBadge(null) },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(cm.classification.symbol, color = cm.classification.accentColor, fontWeight = FontWeight.Bold)
                    Text("${cm.san} — ${if (isAr) cm.classification.labelAr else cm.classification.labelEn}")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isAr) cm.reasonAr else cm.reasonEn)
                    cm.bestMoveSan?.let {
                        Text(
                            text = if (isAr) "خيار المحرك الأفضل: $it" else "Engine Top Choice: $it",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { gameVm.selectClassificationBadge(null) }) {
                    Text(if (isAr) "حسنًا" else "OK")
                }
            }
        )
    }

    // What-If Dialog
    if (showWhatIfDialog) {
        AlertDialog(
            onDismissRequest = { showWhatIfDialog = false },
            title = { Text(if (isAr) "اختبار نقلة (ماذا لو؟)" else "What If Evaluation") },
            text = {
                OutlinedTextField(
                    value = whatIfInput,
                    onValueChange = { whatIfInput = it },
                    label = { Text(if (isAr) "اكتب النقلة (مثل Nf3 أو e4)" else "Enter move (e.g. Nf3, e4)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (whatIfInput.isNotBlank()) {
                        gameVm.runCoachTool("whatif", whatIfInput)
                        whatIfInput = ""
                    }
                    showWhatIfDialog = false
                }) {
                    Text(if (isAr) "تحليل" else "Evaluate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWhatIfDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    // FEN / PGN Export & Share Dialog
    if (showFenPgnDialog) {
        val fen = gameVm.currentFen()
        val pgn = gameVm.currentPgn()
        AlertDialog(
            onDismissRequest = { showFenPgnDialog = false },
            title = { Text(if (isAr) "مشاركة ونسخ FEN / PGN" else "FEN & PGN Export") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("FEN:", style = MaterialTheme.typography.labelLarge)
                    Text(fen, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(fen)) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy FEN")
                        }
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(pgn)) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy PGN")
                        }
                    }
                    Button(
                        onClick = {
                            gameVm.sharePgnFile(context, pgn)
                            showFenPgnDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "مشاركة ملف PGN" else "Share PGN File")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFenPgnDialog = false }) { Text(if (isAr) "إغلاق" else "Close") }
            }
        )
    }
}

@Composable
private fun PlayerClockBar(
    name: String,
    sideColor: PieceColor,
    isActiveTurn: Boolean,
    timeMs: Long,
    isUnlimited: Boolean,
    isThinking: Boolean,
    lastMoveSpentMs: Long = 0L,
    capturedPieces: List<PieceType> = emptyList(),
    materialAdvantage: Int = 0,
    pieceStyle: PieceStyle = PieceStyle.CLASSIC_STAUNTON,
    isArabic: Boolean
) {
    val isLowTime = !isUnlimited && timeMs in 1..10_000
    val turnPulse by rememberInfiniteTransition(label = "turn_dot").animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "turn_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isActiveTurn) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                if (isActiveTurn) 1.5.dp else 1.dp,
                if (isActiveTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(12.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActiveTurn) MaterialTheme.colorScheme.secondary.copy(alpha = turnPulse)
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Captured pieces & Material Advantage row
                if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val capturedPieceColor = sideColor.opposite()
                        capturedPieces.take(9).forEach { pt ->
                            Box(modifier = Modifier.size(14.dp)) {
                                ChessPieceGraphic(piece = Piece(capturedPieceColor, pt), style = pieceStyle)
                            }
                        }
                        if (materialAdvantage > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "+$materialAdvantage",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else if (isThinking) {
                    Text(
                        text = if (isArabic) "يفكر في أفضل نقلة..." else "Calculating move...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (lastMoveSpentMs > 0L) {
                    Text(
                        text = if (isArabic) "زمن النقلة: ${String.format("%.1f", lastMoveSpentMs / 1000.0)}ث" else "Last move: ${String.format("%.1fs", lastMoveSpentMs / 1000.0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = when {
                    isLowTime -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                    isActiveTurn -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = if (isUnlimited) "∞" else TimeControl.formatMs(timeMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        if (isThinking) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }
    }
}
