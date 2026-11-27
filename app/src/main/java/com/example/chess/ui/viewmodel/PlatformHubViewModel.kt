package com.example.chess.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.RuknApplication
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.Piece
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.SanCodec
import com.example.chess.core.Square
import com.example.chess.database.BenchmarkResultEntity
import com.example.chess.database.FavoriteOpeningEntity
import com.example.chess.database.MistakePatternEntity
import com.example.chess.database.PuzzleProgressEntity
import com.example.chess.database.SavedGameEntity
import com.example.chess.database.UserPreferences
import com.example.chess.engine.BotStyle
import com.example.chess.engine.EngineAnalysis
import com.example.chess.engine.EngineBenchmark
import com.example.chess.engine.EngineConfig
import com.example.chess.puzzles.ChessPuzzle
import com.example.chess.puzzles.PuzzleCatalog
import com.example.chess.puzzles.PuzzleCategory
import com.example.chess.puzzles.PuzzleGenerator
import com.example.chess.sound.ChessSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PuzzleRunMode(val labelEn: String, val labelAr: String) {
    STANDARD("Standard", "ألغاز مصنفة"),
    DAILY("Daily Offline", "اللغز اليومي"),
    RUSH("Puzzle Rush (3m)", "سباق الألغاز"),
    SURVIVAL("Puzzle Survival", "البقاء"),
    STREAK("Puzzle Streak", "سلسلة متواصلة")
}

data class PuzzleUiState(
    val runMode: PuzzleRunMode = PuzzleRunMode.STANDARD,
    val selectedCategory: PuzzleCategory? = null,
    val activePuzzle: ChessPuzzle = PuzzleCatalog.puzzles.first(),
    val position: ChessPosition = FenCodec.parse(PuzzleCatalog.puzzles.first().fen),
    val legalMoves: List<Move> = MoveGenerator.generateLegalMoves(FenCodec.parse(PuzzleCatalog.puzzles.first().fen)),
    val stepIndex: Int = 0,
    val hintsUsed: Int = 0,
    val hintText: String? = null,
    val statusMessage: String? = null,
    val isSolved: Boolean = false,
    val isFailed: Boolean = false,
    val currentStreak: Int = 0,
    val rushScore: Int = 0,
    val rushTimeRemainingSec: Int = 180,
    val survivalLives: Int = 3,
    val generatedPuzzles: List<ChessPuzzle> = emptyList(),
    val isGenerating: Boolean = false
)

data class AnalysisBoardState(
    val position: ChessPosition = ChessPosition.standardStart(),
    val legalMoves: List<Move> = MoveGenerator.generateLegalMoves(ChessPosition.standardStart()),
    val analysis: EngineAnalysis? = null,
    val isAnalyzing: Boolean = false,
    val isEditorMode: Boolean = false,
    val selectedEditorPiece: Piece? = Piece(PieceColor.WHITE, PieceType.QUEEN),
    val depth: Int = 5
)

data class BenchmarkUiState(
    val isRunning: Boolean = false,
    val progressText: String = "",
    val targetElo: Int = 1200,
    val style: BotStyle = BotStyle.BALANCED
)

class PlatformHubViewModel(private val app: RuknApplication) : ViewModel() {
    val prefs: StateFlow<UserPreferences> = app.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val savedGames: StateFlow<List<SavedGameEntity>> = app.repository.allGames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inProgressGame: StateFlow<SavedGameEntity?> = app.repository.inProgressGame
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val puzzleProgress: StateFlow<List<PuzzleProgressEntity>> = app.repository.puzzleProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteOpenings: StateFlow<List<FavoriteOpeningEntity>> = app.repository.favoriteOpenings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mistakePatterns: StateFlow<List<MistakePatternEntity>> = app.repository.mistakePatterns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val benchmarks: StateFlow<List<BenchmarkResultEntity>> = app.repository.benchmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _puzzleState = MutableStateFlow(PuzzleUiState())
    val puzzleState: StateFlow<PuzzleUiState> = _puzzleState.asStateFlow()

    private val _analysisState = MutableStateFlow(AnalysisBoardState())
    val analysisState: StateFlow<AnalysisBoardState> = _analysisState.asStateFlow()

    private val _benchmarkState = MutableStateFlow(BenchmarkUiState())
    val benchmarkState: StateFlow<BenchmarkUiState> = _benchmarkState.asStateFlow()

    private var rushTimerJob: Job? = null
    private var analysisJob: Job? = null

    fun updatePreferences(block: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            app.preferencesRepository.update(block)
            val updated = block(prefs.value)
            app.soundEngine.enabled = updated.soundEnabled
            app.soundEngine.volume = updated.soundVolume
            app.soundEngine.vibrationEnabled = updated.vibrationEnabled
        }
    }

    fun deleteSavedGame(id: Long) {
        viewModelScope.launch { app.repository.deleteGame(id) }
    }

    fun toggleFavoriteOpening(eco: String, nameEn: String, nameAr: String) {
        viewModelScope.launch {
            val isFav = favoriteOpenings.value.any { it.eco == eco }
            app.repository.toggleFavoriteOpening(eco, nameEn, nameAr, isFav)
        }
    }

    // --- Puzzle System ---
    fun startPuzzleMode(mode: PuzzleRunMode, category: PuzzleCategory? = null) {
        rushTimerJob?.cancel()
        val pool = (PuzzleCatalog.puzzles + _puzzleState.value.generatedPuzzles).let { all ->
            if (category != null) all.filter { it.category == category }.ifEmpty { all } else all
        }
        val first = when (mode) {
            PuzzleRunMode.DAILY -> PuzzleCatalog.dailyOfflinePuzzle()
            else -> pool.first()
        }
        loadPuzzle(first, mode, category, resetCounters = true)
        if (mode == PuzzleRunMode.RUSH) {
            rushTimerJob = viewModelScope.launch {
                while (_puzzleState.value.rushTimeRemainingSec > 0 && _puzzleState.value.runMode == PuzzleRunMode.RUSH) {
                    delay(1000L)
                    _puzzleState.update { it.copy(rushTimeRemainingSec = (it.rushTimeRemainingSec - 1).coerceAtLeast(0)) }
                }
            }
        }
    }

    fun loadPuzzle(
        puzzle: ChessPuzzle,
        mode: PuzzleRunMode = _puzzleState.value.runMode,
        category: PuzzleCategory? = _puzzleState.value.selectedCategory,
        resetCounters: Boolean = false
    ) {
        val pos = FenCodec.parse(puzzle.fen)
        _puzzleState.update { prev ->
            prev.copy(
                runMode = mode,
                selectedCategory = category,
                activePuzzle = puzzle,
                position = pos,
                legalMoves = MoveGenerator.generateLegalMoves(pos),
                stepIndex = 0,
                hintsUsed = 0,
                hintText = null,
                statusMessage = null,
                isSolved = false,
                isFailed = false,
                currentStreak = if (resetCounters) 0 else prev.currentStreak,
                rushScore = if (resetCounters) 0 else prev.rushScore,
                rushTimeRemainingSec = if (resetCounters) 180 else prev.rushTimeRemainingSec,
                survivalLives = if (resetCounters) 3 else prev.survivalLives
            )
        }
    }

    fun submitPuzzleMove(move: Move) {
        val s = _puzzleState.value
        if (s.isSolved || s.isFailed) return
        if (s.runMode == PuzzleRunMode.RUSH && s.rushTimeRemainingSec <= 0) return

        val expectedSan = s.activePuzzle.solutionSan.getOrNull(s.stepIndex) ?: return
        val expectedMove = SanCodec.parseSan(s.position, expectedSan)
        val isArabic = prefs.value.isArabic

        if (move == expectedMove || SanCodec.toSan(s.position, move) == expectedSan) {
            val nextPos = s.position.applyMove(move)
            val nextStep = s.stepIndex + 1
            val moveSound = app.soundEngine.playForMove(nextPos, move)

            if (nextStep >= s.activePuzzle.solutionSan.size) {
                // Solved! Keep checkmate clip distinct when puzzle ends in mate
                if (moveSound != ChessSound.CHECKMATE) {
                    app.soundEngine.play(ChessSound.VICTORY)
                }
                _puzzleState.update {
                    it.copy(
                        position = nextPos,
                        legalMoves = emptyList(),
                        stepIndex = nextStep,
                        isSolved = true,
                        currentStreak = it.currentStreak + 1,
                        rushScore = if (it.runMode == PuzzleRunMode.RUSH) it.rushScore + 1 else it.rushScore,
                        statusMessage = if (isArabic) s.activePuzzle.explanationAr else s.activePuzzle.explanationEn
                    )
                }
                viewModelScope.launch {
                    app.repository.recordPuzzleAttempt(s.activePuzzle.id, solved = true, hintsUsed = s.hintsUsed)
                    app.preferencesRepository.update { p ->
                        p.copy(
                            puzzleRating = (p.puzzleRating + 14).coerceAtMost(2900),
                            puzzleXp = p.puzzleXp + s.activePuzzle.xpReward,
                            puzzleBestStreak = maxOf(p.puzzleBestStreak, _puzzleState.value.currentStreak)
                        )
                    }
                }
            } else {
                // Play opponent's forced puzzle reply automatically after short delay
                _puzzleState.update { it.copy(position = nextPos, stepIndex = nextStep) }
                viewModelScope.launch {
                    delay(320L)
                    val replySan = s.activePuzzle.solutionSan.getOrNull(nextStep)
                    val replyMove = replySan?.let { SanCodec.parseSan(nextPos, it) }
                    if (replyMove != null) {
                        val afterReply = nextPos.applyMove(replyMove)
                        app.soundEngine.playForMove(afterReply, replyMove)
                        _puzzleState.update {
                            it.copy(
                                position = afterReply,
                                legalMoves = MoveGenerator.generateLegalMoves(afterReply),
                                stepIndex = nextStep + 1
                            )
                        }
                    }
                }
            }
        } else {
            app.soundEngine.play(ChessSound.BLUNDER)
            val newLives = if (s.runMode == PuzzleRunMode.SURVIVAL) s.survivalLives - 1 else s.survivalLives
            val failed = (s.runMode == PuzzleRunMode.STREAK) || (s.runMode == PuzzleRunMode.SURVIVAL && newLives <= 0)
            _puzzleState.update {
                it.copy(
                    currentStreak = if (s.runMode == PuzzleRunMode.STREAK) 0 else it.currentStreak,
                    survivalLives = newLives,
                    isFailed = failed,
                    statusMessage = if (isArabic) "ليست أفضل نقلة — حاول مجددًا أو اطلب تلميحًا." else "Not the winning move — try again or use a hint."
                )
            }
            viewModelScope.launch {
                app.repository.recordPuzzleAttempt(s.activePuzzle.id, solved = false, hintsUsed = s.hintsUsed)
                app.repository.recordMistakePattern(
                    key = "puzzle_${s.activePuzzle.category.name.lowercase()}",
                    titleEn = s.activePuzzle.category.labelEn,
                    titleAr = s.activePuzzle.category.labelAr
                )
            }
        }
    }

    fun requestPuzzleHint() {
        val s = _puzzleState.value
        val nextLevel = (s.hintsUsed + 1).coerceAtMost(3)
        val txt = s.activePuzzle.progressiveHint(s.stepIndex, nextLevel, prefs.value.isArabic)
        _puzzleState.update { it.copy(hintsUsed = nextLevel, hintText = txt) }
    }

    fun nextPuzzle() {
        val s = _puzzleState.value
        val pool = (PuzzleCatalog.puzzles + s.generatedPuzzles).let { all ->
            if (s.selectedCategory != null) all.filter { it.category == s.selectedCategory }.ifEmpty { all } else all
        }
        val idx = pool.indexOfFirst { it.id == s.activePuzzle.id }
        val next = pool[(idx + 1) % pool.size]
        loadPuzzle(next)
    }

    fun generateNewOfflinePuzzle() {
        viewModelScope.launch(Dispatchers.Default) {
            _puzzleState.update { it.copy(isGenerating = true) }
            // Sample tactical seeds + saved games positions to generate verified puzzles
            val candidateFens = listOf(
                "r2q1rk1/ppp2ppp/2n1bn2/3p4/3P4/2NBPN2/PP3PPP/R1BQ1RK1 w - - 0 9",
                "4rrk1/ppp2ppp/3p1n2/3Pn3/4P3/2N2N2/PPP1BPPP/R2Q1RK1 w - - 0 11",
                "6k1/5ppp/3r4/8/2B5/8/5PPP/3QR1K1 w - - 0 1"
            )
            var created: ChessPuzzle? = null
            for (fen in candidateFens.shuffled()) {
                created = PuzzleGenerator.generateFromPosition(app.uciClient, FenCodec.parse(fen))
                if (created != null) break
            }
            _puzzleState.update { prev ->
                if (created != null) {
                    prev.copy(
                        isGenerating = false,
                        generatedPuzzles = prev.generatedPuzzles + created
                    )
                } else prev.copy(isGenerating = false)
            }
            if (created != null) loadPuzzle(created)
        }
    }

    // --- Free Analysis & Custom Position Editor ---
    fun setAnalysisPosition(pos: ChessPosition) {
        _analysisState.update {
            it.copy(
                position = pos,
                legalMoves = MoveGenerator.generateLegalMoves(pos)
            )
        }
        runBoardAnalysis()
    }

    fun makeAnalysisMove(move: Move) {
        val pos = _analysisState.value.position
        val legal = MoveGenerator.generateLegalMoves(pos)
        if (move !in legal) return
        val nextPos = pos.applyMove(move)
        app.soundEngine.playForMove(nextPos, move)
        setAnalysisPosition(nextPos)
    }

    fun toggleEditorMode() {
        _analysisState.update { it.copy(isEditorMode = !it.isEditorMode) }
    }

    fun selectEditorPiece(piece: Piece?) {
        _analysisState.update { it.copy(selectedEditorPiece = piece) }
    }

    fun editSquare(square: Square) {
        val s = _analysisState.value
        val newBoard = s.position.board.copyOf()
        newBoard[square.index] = s.selectedEditorPiece
        val newPos = ChessPosition.fromBoard(
            board = newBoard,
            sideToMove = s.position.sideToMove,
            castlingRights = s.position.castlingRights,
            enPassantSquare = Square.NONE,
            halfMoveClock = 0,
            fullMoveNumber = 1
        )
        setAnalysisPosition(newPos)
    }

    fun setAnalysisTurn(color: PieceColor) {
        val p = _analysisState.value.position
        val newPos = ChessPosition.fromBoard(
            board = p.board.copyOf(),
            sideToMove = color,
            castlingRights = p.castlingRights,
            enPassantSquare = Square.NONE,
            halfMoveClock = p.halfMoveClock,
            fullMoveNumber = p.fullMoveNumber
        )
        setAnalysisPosition(newPos)
    }

    fun clearAnalysisBoard() {
        val board = arrayOfNulls<Piece>(64)
        board[Square.of(4, 0).index] = Piece(PieceColor.WHITE, PieceType.KING)
        board[Square.of(4, 7).index] = Piece(PieceColor.BLACK, PieceType.KING)
        setAnalysisPosition(
            ChessPosition.fromBoard(board, PieceColor.WHITE, com.example.chess.core.CastlingRights.NONE, Square.NONE, 0, 1)
        )
    }

    fun updateAnalysisDepth(depth: Int) {
        _analysisState.update { it.copy(depth = depth.coerceIn(2, 9)) }
        runBoardAnalysis()
    }

    fun runBoardAnalysis() {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch(Dispatchers.Default) {
            _analysisState.update { it.copy(isAnalyzing = true) }
            val s = _analysisState.value
            val p = prefs.value
            val result = app.uciClient.analyze(
                s.position,
                EngineConfig(
                    maxDepth = s.depth,
                    timeLimitMs = 1200L,
                    multiPv = 3,
                    threads = p.engineThreads,
                    hashMb = p.engineHashMb,
                    performanceMode = p.performanceMode
                )
            )
            _analysisState.update { it.copy(analysis = result, isAnalyzing = false) }
        }
    }

    // --- Engine Calibration Benchmark Suite ---
    fun runBotBenchmark(targetElo: Int, style: BotStyle) {
        if (_benchmarkState.value.isRunning) return
        viewModelScope.launch(Dispatchers.Default) {
            _benchmarkState.update { it.copy(isRunning = true, targetElo = targetElo, style = style, progressText = "0 / 4") }
            val summary = EngineBenchmark.runCalibrationMatch(
                targetElo = targetElo,
                style = style,
                gamesToPlay = 4,
                maxMovesPerGame = 36
            ) { cur, total ->
                _benchmarkState.update { it.copy(progressText = "$cur / $total") }
            }
            app.repository.saveBenchmark(
                BenchmarkResultEntity(
                    targetElo = summary.targetElo,
                    verifiedElo = summary.verifiedElo,
                    confidenceMargin = summary.confidenceMargin,
                    gamesPlayed = summary.gamesPlayed,
                    wins = summary.wins,
                    draws = summary.draws,
                    losses = summary.losses,
                    referenceBaselineElo = summary.referenceBaselineElo
                )
            )
            _benchmarkState.update { it.copy(isRunning = false, progressText = "") }
        }
    }
}
