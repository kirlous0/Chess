package com.example.chess.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.classification.MoveClass
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.PgnCodec
import com.example.chess.core.Piece
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.database.UserPreferences
import com.example.chess.themes.BoardThemesStore
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.ChessPieceGraphic
import com.example.chess.ui.components.InteractiveChessBoard
import com.example.chess.ui.components.InteractiveEvalGraph
import com.example.chess.ui.components.VerticalEvalBar
import com.example.chess.ui.viewmodel.AnalysisBoardState
import com.example.chess.ui.viewmodel.GameSessionUiState
import com.example.chess.ui.viewmodel.GameSessionViewModel
import com.example.chess.ui.viewmodel.PlatformHubViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    state: AnalysisBoardState,
    prefs: UserPreferences,
    hubVm: PlatformHubViewModel,
    onContinueFromPosition: (String) -> Unit,
    onBack: () -> Unit
) {
    val isAr = prefs.isArabic
    val clipboard = LocalClipboardManager.current
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var isBoardDragging by remember { mutableStateOf(false) }

    val boardTheme = BoardThemesStore.resolveTheme(prefs.boardThemeId, prefs.customLightSquareArgb, prefs.customDarkSquareArgb, prefs.colorblindMode)
    val pieceStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)

    LaunchedEffect(Unit) {
        if (state.analysis == null) hubVm.runBoardAnalysis()
    }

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
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(if (isAr) "لوحة التحليل ومحرر المواقف" else "Analysis & Position Editor", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (state.isAnalyzing) (if (isAr) "جاري الحساب..." else "Analyzing...") else "MultiPV 3 • ${state.analysis?.nodesSearched ?: 0} nodes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    FilterChip(
                        selected = state.isEditorMode,
                        onClick = { hubVm.toggleEditorMode() },
                        label = { Text(if (isAr) "تحرير" else "Edit") },
                        leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("toggle_editor_btn")
                    )
                }
            }

            // Board + Eval Bar
            item {
                val arrows = if (!state.isEditorMode && prefs.showArrows) {
                    state.analysis?.lines?.take(2)?.mapIndexed { i, l ->
                        BoardArrow(
                            l.bestMove.from,
                            l.bestMove.to,
                            if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                    } ?: emptyList()
                } else emptyList()

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerticalEvalBar(
                        centipawnsWhite = state.analysis?.centipawnsWhite ?: 0,
                        mateInWhite = state.analysis?.mateInWhite,
                        modifier = Modifier.fillMaxHeight()
                    )
                    InteractiveChessBoard(
                        position = state.position,
                        legalMoves = state.legalMoves,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        isInteractive = !state.isEditorMode,
                        arrows = arrows,
                        pieceScale = prefs.pieceScale,
                        borderThicknessDp = prefs.borderThicknessDp,
                        animationSpeed = prefs.animationSpeed,
                        disableAnimations = prefs.disableAnimations,
                        hapticsEnabled = prefs.vibrationEnabled,
                        isArabic = isAr,
                        onDragStateChanged = { isBoardDragging = it },
                        onMoveSelected = { hubVm.makeAnalysisMove(it) },
                        onCustomSquareTap = if (state.isEditorMode) { sq -> hubVm.editSquare(sq) } else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Custom Position Editor Palette
            if (state.isEditorMode) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAr) "اختر قطعة ثم اضغط على أي مربع" else "Select a piece or Eraser, then tap any square", style = MaterialTheme.typography.labelLarge)
                            val allPieces = listOf(PieceColor.WHITE, PieceColor.BLACK).flatMap { c ->
                                listOf(PieceType.KING, PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN).map { t ->
                                    Piece(c, t)
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allPieces.forEach { p ->
                                    val sel = state.selectedEditorPiece == p
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(40.dp).clickable { hubVm.selectEditorPiece(p) }
                                    ) {
                                        Box(modifier = Modifier.padding(4.dp)) {
                                            ChessPieceGraphic(piece = p, style = pieceStyle)
                                        }
                                    }
                                }
                                FilterChip(
                                    selected = state.selectedEditorPiece == null,
                                    onClick = { hubVm.selectEditorPiece(null) },
                                    label = { Text(if (isAr) "مسح" else "Eraser") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.position.sideToMove == PieceColor.WHITE,
                                    onClick = { hubVm.setAnalysisTurn(PieceColor.WHITE) },
                                    label = { Text(if (isAr) "دور الأبيض" else "White to Move") }
                                )
                                FilterChip(
                                    selected = state.position.sideToMove == PieceColor.BLACK,
                                    onClick = { hubVm.setAnalysisTurn(PieceColor.BLACK) },
                                    label = { Text(if (isAr) "دور الأسود" else "Black to Move") }
                                )
                                OutlinedButton(onClick = { hubVm.clearAnalysisBoard() }) {
                                    Text(if (isAr) "تفريغ" else "Clear")
                                }
                            }
                        }
                    }
                }
            }

            // WDL Probability Bar + MultiPV Engine Lines
            item {
                val wdl = state.analysis?.wdlWhite
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (wdl != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("W ${(wdl.win * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Text("D ${(wdl.draw * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("L ${(wdl.loss * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
                                Box(Modifier.weight(wdl.win.toFloat().coerceAtLeast(0.02f)).fillMaxSize().background(Color(0xFFF4F1EA)))
                                Box(Modifier.weight(wdl.draw.toFloat().coerceAtLeast(0.02f)).fillMaxSize().background(Color(0xFF7B8494)))
                                Box(Modifier.weight(wdl.loss.toFloat().coerceAtLeast(0.02f)).fillMaxSize().background(Color(0xFF212630)))
                            }
                        }

                        Text(if (isAr) "عمق البحث: ${state.depth}" else "Search Depth: ${state.depth}", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = state.depth.toFloat(),
                            onValueChange = { hubVm.updateAnalysisDepth(it.roundToInt()) },
                            valueRange = 2f..8f
                        )

                        state.analysis?.lines?.forEach { line ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = line.formatEval(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = line.pvSan.take(6).joinToString(" "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons: Import FEN/PGN, Copy FEN, Reset, Continue From Position
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onContinueFromPosition(FenCodec.serialize(state.position)) },
                        modifier = Modifier.testTag("analysis_play_from_here_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "العب من هنا" else "Continue From Position")
                    }
                    OutlinedButton(onClick = { showImportDialog = true }) {
                        Text(if (isAr) "استيراد FEN / PGN" else "Import FEN / PGN")
                    }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(FenCodec.serialize(state.position))) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy FEN")
                    }
                    OutlinedButton(onClick = { hubVm.setAnalysisPosition(ChessPosition.standardStart()) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "البداية" else "Reset")
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(if (isAr) "استيراد FEN أو PGN" else "Import FEN or PGN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        label = { Text("Paste FEN or PGN") },
                        minLines = 3
                    )
                    importError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = importText.trim()
                    val parsedPos = runCatching { FenCodec.parse(trimmed) }.getOrNull()
                        ?: runCatching {
                            val pgn = PgnCodec.parse(trimmed)
                            var p = FenCodec.parse(pgn.initialFen, pgn.variant)
                            pgn.moves.forEach { p = p.applyMove(it) }
                            p
                        }.getOrNull()
                    if (parsedPos != null) {
                        hubVm.setAnalysisPosition(parsedPos)
                        showImportDialog = false
                    } else {
                        importError = if (isAr) "صيغة FEN/PGN غير صالحة" else "Invalid FEN or PGN format."
                    }
                }) { Text(if (isAr) "استيراد" else "Load") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameReviewScreen(
    state: GameSessionUiState,
    prefs: UserPreferences,
    gameVm: GameSessionViewModel,
    onRetryInPlay: () -> Unit,
    onBack: () -> Unit
) {
    val isAr = prefs.isArabic
    val boardTheme = BoardThemesStore.resolveTheme(prefs.boardThemeId, prefs.customLightSquareArgb, prefs.customDarkSquareArgb, prefs.colorblindMode)
    val pieceStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)

    LaunchedEffect(state.history.size) {
        if (state.reviewReport == null && !state.isReviewLoading && state.history.isNotEmpty()) {
            gameVm.runFullGameReview()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(if (isAr) "مراجعة المباراة الشاملة" else "Full Game Review", style = MaterialTheme.typography.titleLarge)
                }
            }

            if (state.isReviewLoading) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAr) "يقوم المحرك بمراجعة كل نقلة بعمق..." else "Engine reviewing every move...", style = MaterialTheme.typography.titleMedium)
                            LinearProgressIndicator(progress = { state.reviewProgress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            val report = state.reviewReport
            if (report != null) {
                // Interactive Eval Graph
                item {
                    val evalPoints = report.classifiedMoves.map { it.evalAfterWhiteCp }
                    InteractiveEvalGraph(
                        evalsWhiteCp = evalPoints,
                        selectedPly = state.viewingPly,
                        onSelectPly = { gameVm.jumpToPly(it) }
                    )
                }

                // Board at Selected Ply + Retry Button
                item {
                    val rec = if (state.viewingPly in 1..state.history.size) state.history[state.viewingPly - 1] else null
                    val cm = rec?.let { report.classifiedMoves.firstOrNull { m -> m.ply == it.ply } }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        InteractiveChessBoard(
                            position = state.position,
                            legalMoves = emptyList(),
                            boardTheme = boardTheme,
                            pieceStyle = pieceStyle,
                            isInteractive = false,
                            lastMove = rec?.move,
                            lastMoveClass = cm?.classification,
                            arrows = cm?.bestMoveBefore?.let { listOf(BoardArrow(it.from, it.to)) } ?: emptyList(),
                            pieceScale = prefs.pieceScale,
                            borderThicknessDp = prefs.borderThicknessDp,
                            animationSpeed = prefs.animationSpeed,
                            disableAnimations = prefs.disableAnimations,
                            isArabic = isAr,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (cm != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth().border(1.dp, cm.classification.accentColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${(cm.ply + 1) / 2}. ${cm.san} (${cm.classification.symbol} ${if (isAr) cm.classification.labelAr else cm.classification.labelEn})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cm.classification.accentColor
                                        )
                                        OutlinedButton(onClick = {
                                            gameVm.retryFromViewingPly()
                                            onRetryInPlay()
                                        }) {
                                            Text(if (isAr) "جرّب مجددًا" else "Retry")
                                        }
                                    }
                                    Text(if (isAr) cm.reasonAr else cm.reasonEn, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                // Accuracy & Performance Estimate Cards (explicitly separate metrics!)
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReviewSideCard(
                            title = if (isAr) "الأبيض" else "White",
                            accuracy = report.whiteAccuracy,
                            openAcc = report.whiteOpeningAccuracy,
                            midAcc = report.whiteMiddlegameAccuracy,
                            endAcc = report.whiteEndgameAccuracy,
                            perfElo = report.whitePerformanceEstimateElo,
                            isArabic = isAr,
                            modifier = Modifier.weight(1f)
                        )
                        ReviewSideCard(
                            title = if (isAr) "الأسود" else "Black",
                            accuracy = report.blackAccuracy,
                            openAcc = report.blackOpeningAccuracy,
                            midAcc = report.blackMiddlegameAccuracy,
                            endAcc = report.blackEndgameAccuracy,
                            perfElo = report.blackPerformanceEstimateElo,
                            isArabic = isAr,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Game Review Coach Summary
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAr) "تقرير مدرب المراجعة" else "Game Review Coach", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text(if (isAr) report.coachSummaryAr else report.coachSummaryEn, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // 11-Class Breakdown Table
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAr) "توزيع تصنيفات النقلات (11 فئة)" else "Move Classification Breakdown", style = MaterialTheme.typography.titleMedium)
                            MoveClass.entries.forEach { mc ->
                                val wC = report.whiteCounts[mc] ?: 0
                                val bC = report.blackCounts[mc] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("$wC", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(32.dp))
                                    Text("${mc.symbol} ${if (isAr) mc.labelAr else mc.labelEn}", color = mc.accentColor, style = MaterialTheme.typography.bodyMedium)
                                    Text("$bC", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(32.dp))
                                }
                            }
                        }
                    }
                }

                // Critical Moments
                if (report.criticalMoments.isNotEmpty()) {
                    item {
                        Text(if (isAr) "اللحظات الحاسمة" else "Critical Moments", style = MaterialTheme.typography.titleMedium)
                    }
                    items(report.criticalMoments) { crit ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable { gameVm.jumpToPly(crit.ply) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Move ${(crit.ply + 1) / 2} (${crit.san}) • ${if (isAr) crit.classification.labelAr else crit.classification.labelEn}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = crit.classification.accentColor
                                )
                                Text(if (isAr) crit.descriptionAr else crit.descriptionEn, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewSideCard(
    title: String,
    accuracy: Double,
    openAcc: Double,
    midAcc: Double,
    endAcc: Double,
    perfElo: Int,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${accuracy.roundToInt()}% ${if (isArabic) "دقة" else "Accuracy"}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${if (isArabic) "الأداء التقديري" else "Est. Performance"}: ~$perfElo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = if (isArabic) "افتتاح ${openAcc.roundToInt()}% • وسط ${midAcc.roundToInt()}% • نهاية ${endAcc.roundToInt()}%"
                else "Open ${openAcc.roundToInt()}% • Mid ${midAcc.roundToInt()}% • End ${endAcc.roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
