package com.example.chess.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import com.example.chess.database.FavoriteOpeningEntity
import com.example.chess.database.UserPreferences
import com.example.chess.openings.OpeningDatabase
import com.example.chess.openings.OpeningEntry
import com.example.chess.puzzles.PuzzleCategory
import com.example.chess.themes.BoardThemesStore
import com.example.chess.ui.components.InteractiveChessBoard
import com.example.chess.ui.viewmodel.PlatformHubViewModel
import com.example.chess.ui.viewmodel.PuzzleRunMode
import com.example.chess.ui.viewmodel.PuzzleUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PuzzlesScreen(
    state: PuzzleUiState,
    prefs: UserPreferences,
    hubVm: PlatformHubViewModel
) {
    val isAr = prefs.isArabic
    val boardTheme = BoardThemesStore.resolveTheme(prefs.boardThemeId, prefs.customLightSquareArgb, prefs.customDarkSquareArgb, prefs.colorblindMode)
    val pieceStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)
    var isBoardDragging by remember { mutableStateOf(false) }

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
            // Editorial Puzzle Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_puzzles_banner),
                        contentDescription = "Puzzles banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xE00E1014), Color(0x770E1014))))
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(if (isAr) "ساحة الألغاز والتكتيك" else "Tactical Puzzle Arena", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF4F1EA))
                            Text(
                                text = "${if (isAr) "التقييم" else "Rating"}: ${prefs.puzzleRating} • ${if (isAr) "السلسلة" else "Streak"}: ${state.currentStreak} • XP: ${prefs.puzzleXp}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD4AF37)
                            )
                        }
                        if (state.runMode == PuzzleRunMode.RUSH) {
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.error) {
                                Text(
                                    text = "${state.rushTimeRemainingSec / 60}:${String.format("%02d", state.rushTimeRemainingSec % 60)} (${state.rushScore})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else if (state.runMode == PuzzleRunMode.SURVIVAL) {
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = "♥ ${state.survivalLives}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Puzzle Run Modes
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PuzzleRunMode.entries) { m ->
                        FilterChip(
                            selected = state.runMode == m,
                            onClick = { hubVm.startPuzzleMode(m, state.selectedCategory) },
                            label = { Text(if (isAr) m.labelAr else m.labelEn) }
                        )
                    }
                }
            }

            // 15 Tactical Categories Filter
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedCategory == null,
                            onClick = { hubVm.startPuzzleMode(state.runMode, null) },
                            label = { Text(if (isAr) "الكل" else "All") }
                        )
                    }
                    items(PuzzleCategory.entries) { cat ->
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { hubVm.startPuzzleMode(state.runMode, cat) },
                            label = { Text(if (isAr) cat.labelAr else cat.labelEn) }
                        )
                    }
                }
            }

            // Active Puzzle Board
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isAr) state.activePuzzle.titleAr else state.activePuzzle.titleEn,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${if (isAr) state.activePuzzle.category.labelAr else state.activePuzzle.category.labelEn} • ${state.activePuzzle.rating} Elo • +${state.activePuzzle.xpReward} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            val sideEn = if (state.position.sideToMove == PieceColor.WHITE) "White to Play" else "Black to Play"
                            val sideAr = if (state.position.sideToMove == PieceColor.WHITE) "دور الأبيض" else "دور الأسود"
                            Text(
                                text = if (isAr) sideAr else sideEn,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    InteractiveChessBoard(
                        position = state.position,
                        legalMoves = state.legalMoves,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        isFlipped = FenCodec.parse(state.activePuzzle.fen).sideToMove == PieceColor.BLACK,
                        isInteractive = !state.isSolved && !state.isFailed,
                        pieceScale = prefs.pieceScale,
                        borderThicknessDp = prefs.borderThicknessDp,
                        animationSpeed = prefs.animationSpeed,
                        disableAnimations = prefs.disableAnimations,
                        hapticsEnabled = prefs.vibrationEnabled,
                        isArabic = isAr,
                        onDragStateChanged = { isBoardDragging = it },
                        onMoveSelected = { hubVm.submitPuzzleMove(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Status / Hint / Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.hintText?.let {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                    state.statusMessage?.let {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (state.isSolved) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { hubVm.requestPuzzleHint() }, modifier = Modifier.testTag("puzzle_hint_btn")) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "تلميح (${state.hintsUsed}/3)" else "Hint (${state.hintsUsed}/3)")
                        }
                        OutlinedButton(onClick = { hubVm.loadPuzzle(state.activePuzzle) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "إعادة" else "Retry")
                        }
                        Button(onClick = { hubVm.nextPuzzle() }, modifier = Modifier.testTag("puzzle_next_btn")) {
                            Text(if (isAr) "اللغز التالي" else "Next Puzzle")
                        }
                        OutlinedButton(
                            onClick = { hubVm.generateNewOfflinePuzzle() },
                            enabled = !state.isGenerating
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (state.isGenerating) (if (isAr) "يولّد..." else "Generating...") else (if (isAr) "توليد لغز محلي" else "Generate Puzzle"))
                        }
                    }
                    Text(
                        text = state.activePuzzle.sourceAttribution,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpeningsScreen(
    prefs: UserPreferences,
    favorites: List<FavoriteOpeningEntity>,
    hubVm: PlatformHubViewModel,
    onPlayFromOpening: (String) -> Unit
) {
    val isAr = prefs.isArabic
    var query by remember { mutableStateOf("") }
    var selectedOpening by remember { mutableStateOf<OpeningEntry>(OpeningDatabase.entries.first()) }
    var trainingStep by remember { mutableIntStateOf(0) }
    var isTrainingDrill by remember { mutableStateOf(false) }
    var drillFeedback by remember { mutableStateOf<String?>(null) }
    var isOpeningBoardDragging by remember { mutableStateOf(false) }

    val boardTheme = BoardThemesStore.resolveTheme(prefs.boardThemeId, prefs.customLightSquareArgb, prefs.customDarkSquareArgb, prefs.colorblindMode)
    val pieceStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) OpeningDatabase.entries
        else OpeningDatabase.entries.filter {
            it.eco.lowercase().contains(q) || it.nameEn.lowercase().contains(q) || it.nameAr.contains(q)
        }
    }

    val previewPos = remember(selectedOpening, trainingStep, isTrainingDrill) {
        var p = ChessPosition.standardStart()
        val limit = if (isTrainingDrill) trainingStep else selectedOpening.movesSan.size
        for (i in 0 until limit.coerceAtMost(selectedOpening.movesSan.size)) {
            val m = SanCodec.parseSan(p, selectedOpening.movesSan[i]) ?: break
            p = p.applyMove(m)
        }
        p
    }

    val isFav = favorites.any { it.eco == selectedOpening.eco }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            userScrollEnabled = !isOpeningBoardDragging,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(if (isAr) "مستكشف الافتتاحيات المحلي (ECO)" else "Offline Opening Explorer", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(if (isAr) "ابحث بالاسم أو رمز ECO..." else "Search by name or ECO code (e.g. C50, Sicilian)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("opening_search_input")
                )
            }

            // Horizontal Opening Selector
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { entry ->
                        val active = entry.eco == selectedOpening.eco && entry.nameEn == selectedOpening.nameEn
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedOpening = entry
                                isTrainingDrill = false
                                trainingStep = 0
                                drillFeedback = null
                            },
                            label = { Text("${entry.eco} • ${if (isAr) entry.nameAr else entry.nameEn}") }
                        )
                    }
                }
            }

            // Selected Opening Board + Drill
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${selectedOpening.eco} — ${if (isAr) selectedOpening.nameAr else selectedOpening.nameEn}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "${selectedOpening.movesSan.joinToString(" ")} • ${selectedOpening.masterGamesCount} ${if (isAr) "مباراة مرجعية" else "reference games"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { hubVm.toggleFavoriteOpening(selectedOpening.eco, selectedOpening.nameEn, selectedOpening.nameAr) }) {
                                Icon(
                                    if (isFav) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Favorite Opening",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        InteractiveChessBoard(
                            position = previewPos,
                            legalMoves = if (isTrainingDrill) MoveGenerator.generateLegalMoves(previewPos) else emptyList(),
                            boardTheme = boardTheme,
                            pieceStyle = pieceStyle,
                            isInteractive = isTrainingDrill,
                            pieceScale = prefs.pieceScale,
                            borderThicknessDp = prefs.borderThicknessDp,
                            animationSpeed = prefs.animationSpeed,
                            disableAnimations = prefs.disableAnimations,
                            hapticsEnabled = prefs.vibrationEnabled,
                            isArabic = isAr,
                            onDragStateChanged = { isOpeningBoardDragging = it },
                            onMoveSelected = { mv ->
                                val expected = selectedOpening.movesSan.getOrNull(trainingStep)
                                if (expected != null && SanCodec.toSan(previewPos, mv) == expected) {
                                    val next = trainingStep + 1
                                    trainingStep = next
                                    drillFeedback = if (next >= selectedOpening.movesSan.size) {
                                        if (isAr) "أحسنت! أتممت خط الافتتاح بنجاح." else "Opening line mastered!"
                                    } else {
                                        if (isAr) "صحيح! أكمل الخط." else "Correct! Continue the line."
                                    }
                                } else {
                                    drillFeedback = if (isAr) "النقلة النظرية المتوقعة هي $expected" else "Theory move here is $expected."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        drillFeedback?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onPlayFromOpening(selectedOpening.finalFen) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "العب ضد البوت من هنا" else "Play Bot From Here")
                            }
                            OutlinedButton(onClick = {
                                isTrainingDrill = !isTrainingDrill
                                trainingStep = 0
                                drillFeedback = if (isTrainingDrill) {
                                    if (isAr) "نفّذ نقلات الافتتاح بالترتيب على الرقعة." else "Play the opening moves in order on the board."
                                } else null
                            }) {
                                Text(if (isTrainingDrill) (if (isAr) "إنهاء التدريب" else "Exit Drill") else (if (isAr) "تدرّب على النقلات" else "Train Line"))
                            }
                        }

                        Text("${if (isAr) "الفكرة الاستراتيجية:" else "Strategic Idea:"} ${if (isAr) selectedOpening.ideaAr else selectedOpening.ideaEn}", style = MaterialTheme.typography.bodyMedium)
                        Text("${if (isAr) "أشهر الفخاخ:" else "Famous Traps:"} ${if (isAr) selectedOpening.trapAr else selectedOpening.trapEn}", style = MaterialTheme.typography.bodyMedium)
                        Text("${if (isAr) "نقاط القوة:" else "Strengths:"} ${if (isAr) selectedOpening.strengthsAr else selectedOpening.strengthsEn}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                        Text("${if (isAr) "نقاط الضعف:" else "Weaknesses:"} ${if (isAr) selectedOpening.weaknessesAr else selectedOpening.weaknessesEn}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Text("${if (isAr) "التفريعات الشائعة:" else "Popular Continuations:"} ${selectedOpening.popularContinuations.joinToString(", ")}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
