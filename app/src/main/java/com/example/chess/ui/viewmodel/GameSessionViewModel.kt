package com.example.chess.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.RuknApplication
import com.example.chess.analysis.GameReviewReport
import com.example.chess.analysis.GameReviewer
import com.example.chess.classification.ClassifiedMove
import com.example.chess.classification.MoveClass
import com.example.chess.classification.MoveClassifier
import com.example.chess.coach.CoachChatMessage
import com.example.chess.coach.FenTacticalCoachEngine
import com.example.chess.coach.TacticalInsightReport
import com.example.chess.core.Chess960
import com.example.chess.core.ChessPosition
import com.example.chess.core.ChessVariant
import com.example.chess.core.FenCodec
import com.example.chess.core.GameController
import com.example.chess.core.GameResult
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PgnCodec
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.PlayedMoveRecord
import com.example.chess.core.SanCodec
import com.example.chess.core.Square
import com.example.chess.core.TimeControl
import com.example.chess.database.SavedGameEntity
import com.example.chess.engine.BotProfiles
import com.example.chess.engine.BotStyle
import com.example.chess.engine.EngineAnalysis
import com.example.chess.engine.EngineConfig
import com.example.chess.openings.OpeningDatabase
import com.example.chess.openings.OpeningEntry
import com.example.chess.sound.ChessSound
import com.example.chess.ui.components.BoardArrow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.pow
import kotlin.math.roundToInt

enum class PlayMode(val labelEn: String, val labelAr: String) {
    VS_COMPUTER("Play vs Computer", "اللعب ضد الكمبيوتر"),
    LOCAL_2P("Local 2 Players", "لاعبان على نفس الجهاز"),
    AI_COACH("AI Coach Mode", "وضع المدرب الذكي"),
    RATED_PRACTICE("Rated Practice", "تدريب مصنف"),
    BLINDFOLD("Blindfold Chess", "الشطرنج الأعمى"),
    CHESS960("Chess960 (Fischer Random)", "شطرنج 960"),
    HANDICAP("Handicap Mode", "وضع الأفضلية المادية"),
    SURVIVAL_BOTS("Survival Against Bots", "البقاء ضد البوتات"),
    TIME_CHALLENGE("Time Challenge", "تحدي الوقت"),
    ENDGAME_DRILL("Endgame Training", "تدريب النهايات"),
    CONTINUE_POSITION("Continue From Position", "استكمال من موقف")
}

enum class HandicapType(val labelEn: String, val labelAr: String) {
    NONE("No Handicap", "بدون أفضلية"),
    PAWN_F7("Pawn Odds (f7/f2)", "أفضلية بيدق"),
    KNIGHT("Knight Odds", "أفضلية حصان"),
    ROOK("Rook Odds", "أفضلية رخ"),
    QUEEN("Queen Odds", "أفضلية وزير")
}

data class GameSessionUiState(
    val mode: PlayMode = PlayMode.VS_COMPUTER,
    val variant: ChessVariant = ChessVariant.STANDARD,
    val position: ChessPosition = ChessPosition.standardStart(),
    val legalMoves: List<Move> = MoveGenerator.generateLegalMoves(ChessPosition.standardStart()),
    val history: List<PlayedMoveRecord> = emptyList(),
    val classifications: Map<Int, ClassifiedMove> = emptyMap(),
    val viewingPly: Int = 0, // 0..history.size
    val gameResult: GameResult = GameResult.ONGOING,
    val humanColor: PieceColor = PieceColor.WHITE,
    val isComputerOpponent: Boolean = true,
    val botElo: Int = 1200,
    val botStyle: BotStyle = BotStyle.BALANCED,
    val botName: String = "Tariq (1200)",
    val timeControl: TimeControl = TimeControl.PRESETS[6], // 10+0
    val whiteTimeMs: Long = 600_000L,
    val blackTimeMs: Long = 600_000L,
    val delayRemainingMs: Long = 0L,
    val lastMoveSpentMs: Long = 0L,
    val isPaused: Boolean = false,
    val isBotThinking: Boolean = false,
    val isFlipped: Boolean = false,
    val autoFlipLocal2P: Boolean = false,
    val blindfoldPeek: Boolean = false,
    val currentAnalysis: EngineAnalysis? = null,
    val arrows: List<BoardArrow> = emptyList(),
    val coachMessages: List<CoachChatMessage> = emptyList(),
    val latestInsightReport: TacticalInsightReport? = null,
    val selectedClassifiedInfo: ClassifiedMove? = null,
    val openingIdentified: OpeningEntry? = null,
    val activeSavedGameId: Long? = null,
    val isReviewLoading: Boolean = false,
    val reviewProgress: Float = 0f,
    val reviewReport: GameReviewReport? = null,
    val survivalStageWonBanner: String? = null
)

class GameSessionViewModel(private val app: RuknApplication) : ViewModel() {
    private val controller = GameController()
    private val _state = MutableStateFlow(GameSessionUiState())
    val state: StateFlow<GameSessionUiState> = _state.asStateFlow()

    private var clockJob: Job? = null
    private var botJob: Job? = null
    private var evalJob: Job? = null
    private var turnStartMillis: Long = System.currentTimeMillis()
    private var lowTimeAlertedWhite = false
    private var lowTimeAlertedBlack = false

    init {
        viewModelScope.launch {
            app.uciClient.initialize()
            restoreInProgressIfAny()
        }
    }

    private suspend fun restoreInProgressIfAny() {
        val saved = app.repository.getLatestInProgressGame() ?: return
        val variant = runCatching { ChessVariant.valueOf(saved.variant) }.getOrDefault(ChessVariant.STANDARD)
        val pgnParsed = runCatching { PgnCodec.parse(saved.pgn) }.getOrNull()
        val initialPos = runCatching { FenCodec.parse(saved.initialFen, variant) }
            .getOrDefault(ChessPosition.standardStart())
        controller.reset(initialPos)
        pgnParsed?.moves?.forEach { controller.tryMakeMove(it) }

        val tc = TimeControl.PRESETS.firstOrNull { it.label == saved.timeControlLabel } ?: TimeControl.PRESETS[6]
        val humanCol = if (saved.playerColor == "BLACK") PieceColor.BLACK else PieceColor.WHITE
        val mode = runCatching { PlayMode.valueOf(saved.modeLabel) }.getOrDefault(PlayMode.VS_COMPUTER)
        val style = BotStyle.entries.firstOrNull { it.id == saved.botStyleId } ?: BotStyle.BALANCED

        _state.value = GameSessionUiState(
            mode = mode,
            variant = variant,
            position = controller.currentPosition,
            legalMoves = controller.legalMoves(),
            history = controller.history.toList(),
            viewingPly = controller.history.size,
            gameResult = controller.gameResult(),
            humanColor = humanCol,
            isComputerOpponent = mode != PlayMode.LOCAL_2P,
            botElo = saved.botElo ?: 1200,
            botStyle = style,
            botName = if (humanCol == PieceColor.WHITE) saved.blackName else saved.whiteName,
            timeControl = tc,
            whiteTimeMs = saved.whiteRemainingMs,
            blackTimeMs = saved.blackRemainingMs,
            isFlipped = humanCol == PieceColor.BLACK,
            activeSavedGameId = saved.id
        )
    }

    fun startNewGame(
        mode: PlayMode,
        variant: ChessVariant = ChessVariant.STANDARD,
        humanColor: PieceColor = PieceColor.WHITE,
        botElo: Int = 1200,
        botStyle: BotStyle = BotStyle.BALANCED,
        timeControl: TimeControl = TimeControl.PRESETS[6],
        customFen: String? = null,
        handicap: HandicapType = HandicapType.NONE,
        autoFlipLocal: Boolean = false
    ) {
        botJob?.cancel()
        clockJob?.cancel()
        evalJob?.cancel()
        lowTimeAlertedWhite = false
        lowTimeAlertedBlack = false

        val startPos = when {
            customFen != null -> FenCodec.parse(customFen, variant)
            variant == ChessVariant.CHESS960 -> Chess960.generatePosition()
            handicap != HandicapType.NONE -> applyHandicap(ChessPosition.standardStart(), humanColor.opposite(), handicap)
            else -> {
                val base = ChessPosition.standardStart()
                FenCodec.parse(FenCodec.serialize(base), variant)
            }
        }
        controller.reset(startPos)
        val initialMs = timeControl.initialSeconds * 1000L
        val isCpu = mode != PlayMode.LOCAL_2P

        viewModelScope.launch {
            app.repository.clearInProgressFlags()
        }

        val coachWelcome = if (mode == PlayMode.AI_COACH) {
            listOf(
                CoachChatMessage(
                    isFromCoach = true,
                    text = "Welcome! I'll analyze every move with our local engine and explain tactics, threats, and plans."
                )
            )
        } else emptyList()

        _state.value = GameSessionUiState(
            mode = mode,
            variant = variant,
            position = controller.currentPosition,
            legalMoves = controller.legalMoves(),
            history = emptyList(),
            classifications = emptyMap(),
            viewingPly = 0,
            gameResult = controller.gameResult(),
            humanColor = humanColor,
            isComputerOpponent = isCpu,
            botElo = botElo.coerceIn(100, 3200),
            botStyle = botStyle,
            botName = if (isCpu) "${botStyle.nameEn} ($botElo)" else "Player 2",
            timeControl = timeControl,
            whiteTimeMs = initialMs,
            blackTimeMs = initialMs,
            delayRemainingMs = timeControl.delaySeconds * 1000L,
            isFlipped = humanColor == PieceColor.BLACK,
            autoFlipLocal2P = autoFlipLocal,
            coachMessages = coachWelcome
        )

        app.soundEngine.play(ChessSound.GAME_START)
        turnStartMillis = System.currentTimeMillis()
        startClockLoop()
        triggerLiveEval()

        if (isCpu && controller.currentPosition.sideToMove != humanColor) {
            triggerBotMove()
        }
    }

    private fun applyHandicap(pos: ChessPosition, giverColor: PieceColor, handicap: HandicapType): ChessPosition {
        val board = pos.board.copyOf()
        val rank = if (giverColor == PieceColor.WHITE) 0 else 7
        val pawnRank = if (giverColor == PieceColor.WHITE) 1 else 6
        when (handicap) {
            HandicapType.NONE -> Unit
            HandicapType.PAWN_F7 -> board[Square.of(5, pawnRank).index] = null
            HandicapType.KNIGHT -> board[Square.of(1, rank).index] = null
            HandicapType.ROOK -> board[Square.of(0, rank).index] = null
            HandicapType.QUEEN -> board[Square.of(3, rank).index] = null
        }
        return ChessPosition.fromBoard(
            board = board,
            sideToMove = pos.sideToMove,
            castlingRights = pos.castlingRights,
            enPassantSquare = pos.enPassantSquare,
            halfMoveClock = 0,
            fullMoveNumber = 1,
            variant = pos.variant
        )
    }

    fun onUserMove(move: Move) {
        val s = _state.value
        if (s.gameResult.isFinished || s.isPaused) return
        if (s.viewingPly != s.history.size) {
            // Snap back to live position before making a move
            jumpToPly(s.history.size)
        }
        if (s.isComputerOpponent && s.position.sideToMove != s.humanColor) return

        applyPlayedMove(move, isHumanMove = true)
    }

    private fun applyPlayedMove(move: Move, isHumanMove: Boolean) {
        val prevState = _state.value
        val mover = controller.currentPosition.sideToMove
        val elapsed = (System.currentTimeMillis() - turnStartMillis).coerceAtLeast(0L)
        val record = controller.tryMakeMove(move, elapsed) ?: return

        // Apply increment
        var wMs = prevState.whiteTimeMs
        var bMs = prevState.blackTimeMs
        if (!prevState.timeControl.isUnlimited) {
            val incMs = prevState.timeControl.incrementSeconds * 1000L
            if (mover == PieceColor.WHITE) wMs += incMs else bMs += incMs
        }

        val result = controller.gameResult()
        val posHistory = listOf(controller.startPosition) + controller.history.map { it.positionAfter }
        val opening = OpeningDatabase.identifyOpening(posHistory)

        // Sound cues
        when {
            result == GameResult.WHITE_WINS_CHECKMATE || result == GameResult.BLACK_WINS_CHECKMATE ->
                app.soundEngine.play(ChessSound.CHECKMATE)
            MoveGenerator.isInCheck(record.positionAfter, record.positionAfter.sideToMove) ->
                app.soundEngine.play(ChessSound.CHECK)
            record.move.isCastleKingside || record.move.isCastleQueenside ->
                app.soundEngine.play(ChessSound.CASTLE)
            record.move.promotion != null ->
                app.soundEngine.play(ChessSound.PROMOTION)
            record.move.isCapture ->
                app.soundEngine.play(ChessSound.CAPTURE)
            else ->
                app.soundEngine.play(ChessSound.MOVE)
        }

        val nextFlipped = if (!prevState.isComputerOpponent && prevState.autoFlipLocal2P) {
            record.positionAfter.sideToMove == PieceColor.BLACK
        } else prevState.isFlipped

        _state.update {
            it.copy(
                position = controller.currentPosition,
                legalMoves = controller.legalMoves(),
                history = controller.history.toList(),
                viewingPly = controller.history.size,
                gameResult = result,
                whiteTimeMs = wMs,
                blackTimeMs = bMs,
                delayRemainingMs = it.timeControl.delaySeconds * 1000L,
                lastMoveSpentMs = elapsed,
                isFlipped = nextFlipped,
                arrows = emptyList(),
                openingIdentified = opening ?: it.openingIdentified
            )
        }

        turnStartMillis = System.currentTimeMillis()
        persistGameSnapshot()

        // Classify move & run Coach explanation asynchronously
        classifyAndCoachAsync(record, isHumanMove)

        if (result.isFinished) {
            clockJob?.cancel()
            onGameEnded(result)
        } else {
            triggerLiveEval()
            if (_state.value.isComputerOpponent && controller.currentPosition.sideToMove != _state.value.humanColor) {
                triggerBotMove()
            }
        }
    }

    private fun classifyAndCoachAsync(record: PlayedMoveRecord, isHumanMove: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val prevDelta = _state.value.classifications[record.ply - 1]?.expectedScoreDelta ?: 0.0
            val classified = MoveClassifier.classifyMove(
                engine = app.uciClient,
                positionBefore = record.positionBefore,
                move = record.move,
                san = record.san,
                positionAfter = record.positionAfter,
                ply = record.ply,
                previousOpponentDeltaW = prevDelta,
                deepMode = false
            )

            if (classified.classification == MoveClass.BRILLIANT) {
                app.soundEngine.play(ChessSound.BRILLIANT)
            } else if (classified.classification == MoveClass.BLUNDER && isHumanMove) {
                app.soundEngine.play(ChessSound.BLUNDER)
                app.repository.recordMistakePattern(
                    key = "blunder",
                    titleEn = "Tactical Blunders & Hanging Pieces",
                    titleAr = "الأخطاء التكتيكية وترك القطع دون حماية"
                )
            }

            _state.update { s ->
                s.copy(classifications = s.classifications + (record.ply to classified))
            }

            if (_state.value.mode == PlayMode.AI_COACH || isHumanMove) {
                val analysis = app.uciClient.analyze(
                    record.positionAfter,
                    EngineConfig(maxDepth = 3, timeLimitMs = 300L, multiPv = 1)
                )
                val fenReport = FenTacticalCoachEngine.evaluateFen(
                    fen = FenCodec.serialize(record.positionBefore),
                    engineAnalysis = analysis,
                    playedMoveUci = record.move.toUci(),
                    level = prefs.coachingLevel
                )
                if (_state.value.mode == PlayMode.AI_COACH) {
                    val coachMsg = app.aiCoachService.explainLastMove(
                        classified = classified,
                        positionBefore = record.positionBefore,
                        positionAfter = record.positionAfter,
                        level = prefs.coachingLevel,
                        isArabic = prefs.isArabic
                    )
                    _state.update {
                        it.copy(
                            coachMessages = (it.coachMessages + coachMsg).takeLast(30),
                            latestInsightReport = fenReport
                        )
                    }
                    if (prefs.voiceCoachAutoSpeak && isHumanMove) {
                        app.voiceCoach.speak(coachMsg.text, prefs.isArabic)
                    }
                } else {
                    _state.update { it.copy(latestInsightReport = fenReport) }
                }
            }
        }
    }

    private fun triggerBotMove() {
        botJob?.cancel()
        botJob = viewModelScope.launch(Dispatchers.Default) {
            _state.update { it.copy(isBotThinking = true) }
            val s = _state.value
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val pos = controller.currentPosition
            if (MoveGenerator.generateLegalMoves(pos).isEmpty()) {
                _state.update { it.copy(isBotThinking = false) }
                return@launch
            }
            val effectiveElo = if (s.botStyle == BotStyle.ADAPTIVE) prefs.adaptiveBotElo else s.botElo
            val bookCandidates = OpeningDatabase.getBookMoves(pos)
            val bookMove = bookCandidates.randomOrNull()
            val cfg = EngineConfig(
                threads = prefs.engineThreads,
                hashMb = prefs.engineHashMb,
                performanceMode = prefs.performanceMode
            )
            // Small natural thinking feel
            delay(220L)
            val (chosenMove, _) = BotProfiles.selectBotMove(
                engine = app.uciClient,
                position = pos,
                targetElo = effectiveElo,
                style = s.botStyle,
                baseConfig = cfg,
                bookMove = bookMove,
                plyCount = s.history.size
            )
            withContext(Dispatchers.Main) {
                _state.update { it.copy(isBotThinking = false) }
                applyPlayedMove(chosenMove, isHumanMove = false)
            }
        }
    }

    private fun triggerLiveEval() {
        evalJob?.cancel()
        evalJob = viewModelScope.launch(Dispatchers.Default) {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val pos = _state.value.position
            val analysis = app.uciClient.analyze(
                pos,
                EngineConfig(
                    maxDepth = 4,
                    timeLimitMs = 420L,
                    multiPv = 2,
                    performanceMode = prefs.performanceMode
                )
            )
            _state.update { it.copy(currentAnalysis = analysis) }
        }
    }

    private fun startClockLoop() {
        clockJob?.cancel()
        if (_state.value.timeControl.isUnlimited) return
        clockJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val s = _state.value
                if (s.gameResult.isFinished || s.isPaused) continue
                val turn = s.position.sideToMove
                if (s.delayRemainingMs > 0L) {
                    _state.update { it.copy(delayRemainingMs = (it.delayRemainingMs - 100L).coerceAtLeast(0L)) }
                    continue
                }
                if (turn == PieceColor.WHITE) {
                    val next = (s.whiteTimeMs - 100L).coerceAtLeast(0L)
                    if (next in 1..10_000 && !lowTimeAlertedWhite) {
                        lowTimeAlertedWhite = true
                        app.soundEngine.play(ChessSound.CHECK)
                    }
                    _state.update { it.copy(whiteTimeMs = next) }
                    if (next == 0L) {
                        controller.setManualResult(GameResult.BLACK_WINS_TIME)
                        _state.update { it.copy(gameResult = GameResult.BLACK_WINS_TIME) }
                        onGameEnded(GameResult.BLACK_WINS_TIME)
                        break
                    }
                } else {
                    val next = (s.blackTimeMs - 100L).coerceAtLeast(0L)
                    if (next in 1..10_000 && !lowTimeAlertedBlack) {
                        lowTimeAlertedBlack = true
                        app.soundEngine.play(ChessSound.CHECK)
                    }
                    _state.update { it.copy(blackTimeMs = next) }
                    if (next == 0L) {
                        controller.setManualResult(GameResult.WHITE_WINS_TIME)
                        _state.update { it.copy(gameResult = GameResult.WHITE_WINS_TIME) }
                        onGameEnded(GameResult.WHITE_WINS_TIME)
                        break
                    }
                }
            }
        }
    }

    private fun onGameEnded(result: GameResult) {
        val s = _state.value
        val humanWon = (s.humanColor == PieceColor.WHITE && result in setOf(GameResult.WHITE_WINS_CHECKMATE, GameResult.WHITE_WINS_TIME, GameResult.WHITE_WINS_RESIGNATION, GameResult.WHITE_WINS_THREE_CHECK, GameResult.WHITE_WINS_KOTH)) ||
            (s.humanColor == PieceColor.BLACK && result in setOf(GameResult.BLACK_WINS_CHECKMATE, GameResult.BLACK_WINS_TIME, GameResult.BLACK_WINS_RESIGNATION, GameResult.BLACK_WINS_THREE_CHECK, GameResult.BLACK_WINS_KOTH))
        val isDraw = result.pgnResult == "1/2-1/2"

        val isCheckmate = result == GameResult.WHITE_WINS_CHECKMATE || result == GameResult.BLACK_WINS_CHECKMATE
        if (!isCheckmate) {
            when {
                humanWon -> app.soundEngine.play(ChessSound.VICTORY)
                isDraw -> app.soundEngine.play(ChessSound.DRAW)
                else -> app.soundEngine.play(ChessSound.DEFEAT)
            }
        }

        viewModelScope.launch {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val score = when {
                humanWon -> 1.0
                isDraw -> 0.5
                else -> 0.0
            }
            if (s.mode == PlayMode.RATED_PRACTICE) {
                val expected = 1.0 / (1.0 + 10.0.pow((s.botElo - prefs.localPlayerRating) / 400.0))
                val newRating = (prefs.localPlayerRating + 32.0 * (score - expected)).roundToInt().coerceIn(200, 3000)
                app.preferencesRepository.update { it.copy(localPlayerRating = newRating) }
            }
            if (s.botStyle == BotStyle.ADAPTIVE) {
                val delta = when {
                    humanWon -> 75
                    isDraw -> 15
                    else -> -60
                }
                app.preferencesRepository.update {
                    it.copy(adaptiveBotElo = (it.adaptiveBotElo + delta).coerceIn(250, 2800))
                }
            }
            if (s.mode == PlayMode.SURVIVAL_BOTS && humanWon) {
                app.preferencesRepository.update {
                    it.copy(survivalStage = it.survivalStage + 1)
                }
                _state.update { it.copy(survivalStageWonBanner = "Stage Cleared! Next bot strength unlocked.") }
            }
            persistGameSnapshot(markFinished = true)
        }
    }

    private fun persistGameSnapshot(markFinished: Boolean = false) {
        val s = _state.value
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val whiteName = if (s.humanColor == PieceColor.WHITE) prefs.playerName else s.botName
            val blackName = if (s.humanColor == PieceColor.BLACK) prefs.playerName else s.botName
            val entity = SavedGameEntity(
                id = s.activeSavedGameId ?: 0L,
                whiteName = whiteName,
                blackName = blackName,
                result = s.gameResult.pgnResult,
                pgn = controller.exportPgn(mapOf("White" to whiteName, "Black" to blackName)),
                initialFen = FenCodec.serialize(controller.startPosition),
                currentFen = FenCodec.serialize(controller.currentPosition),
                variant = s.variant.name,
                modeLabel = s.mode.name,
                timeControlLabel = s.timeControl.label,
                whiteRemainingMs = s.whiteTimeMs,
                blackRemainingMs = s.blackTimeMs,
                botElo = if (s.isComputerOpponent) s.botElo else null,
                botStyleId = if (s.isComputerOpponent) s.botStyle.id else null,
                playerColor = s.humanColor.name,
                whiteAccuracy = s.reviewReport?.whiteAccuracy,
                blackAccuracy = s.reviewReport?.blackAccuracy,
                openingEco = s.openingIdentified?.eco,
                openingName = s.openingIdentified?.nameEn,
                movesCount = controller.history.size,
                isInProgress = !markFinished && !s.gameResult.isFinished
            )
            val newId = app.repository.saveGame(entity)
            _state.update { it.copy(activeSavedGameId = newId) }
        }
    }

    fun undoMove() {
        botJob?.cancel()
        val s = _state.value
        val steps = if (s.isComputerOpponent && s.history.size >= 2 && s.position.sideToMove == s.humanColor) 2 else 1
        repeat(steps) { controller.undo() }
        _state.update {
            it.copy(
                position = controller.currentPosition,
                legalMoves = controller.legalMoves(),
                history = controller.history.toList(),
                viewingPly = controller.history.size,
                gameResult = controller.gameResult(),
                arrows = emptyList(),
                isBotThinking = false
            )
        }
        triggerLiveEval()
        persistGameSnapshot()
    }

    fun redoMove() {
        val item = controller.redo() ?: return
        _state.update {
            it.copy(
                position = controller.currentPosition,
                legalMoves = controller.legalMoves(),
                history = controller.history.toList(),
                viewingPly = controller.history.size,
                gameResult = controller.gameResult()
            )
        }
        app.soundEngine.playForMove(item.positionAfter, item.move)
        triggerLiveEval()
    }

    fun jumpToPly(ply: Int) {
        val clamped = ply.coerceIn(0, controller.history.size)
        val pos = controller.positionAtPly(clamped)
        _state.update {
            it.copy(
                viewingPly = clamped,
                position = pos,
                legalMoves = if (clamped == controller.history.size) controller.legalMoves() else emptyList()
            )
        }
    }

    fun flipBoard() {
        _state.update { it.copy(isFlipped = !it.isFlipped) }
    }

    fun togglePause() {
        _state.update { it.copy(isPaused = !it.isPaused) }
    }

    fun toggleBlindfoldPeek() {
        _state.update { it.copy(blindfoldPeek = !it.blindfoldPeek) }
    }

    fun resign() {
        if (_state.value.gameResult.isFinished) return
        val res = if (_state.value.position.sideToMove == PieceColor.WHITE && !_state.value.isComputerOpponent) {
            GameResult.BLACK_WINS_RESIGNATION
        } else if (_state.value.humanColor == PieceColor.WHITE) {
            GameResult.BLACK_WINS_RESIGNATION
        } else {
            GameResult.WHITE_WINS_RESIGNATION
        }
        controller.setManualResult(res)
        _state.update { it.copy(gameResult = res) }
        onGameEnded(res)
    }

    fun offerDraw() {
        if (_state.value.gameResult.isFinished) return
        val s = _state.value
        if (!s.isComputerOpponent) {
            controller.setManualResult(GameResult.DRAW_AGREED)
            _state.update { it.copy(gameResult = GameResult.DRAW_AGREED) }
            onGameEnded(GameResult.DRAW_AGREED)
        } else {
            // Bot accepts draw if eval is near equal or bot is worse after move 15
            val eval = s.currentAnalysis?.centipawnsWhite ?: 0
            val botIsWhite = s.humanColor == PieceColor.BLACK
            val botEval = if (botIsWhite) eval else -eval
            if (s.history.size >= 24 && botEval <= 30) {
                controller.setManualResult(GameResult.DRAW_AGREED)
                _state.update { it.copy(gameResult = GameResult.DRAW_AGREED) }
                onGameEnded(GameResult.DRAW_AGREED)
            } else {
                _state.update {
                    it.copy(
                        coachMessages = it.coachMessages + CoachChatMessage(
                            isFromCoach = true,
                            text = "Opponent declined the draw offer — keep fighting!"
                        )
                    )
                }
            }
        }
    }

    fun selectClassificationBadge(cm: ClassifiedMove?) {
        _state.update { it.copy(selectedClassifiedInfo = cm) }
    }

    // --- AI Coach Tools ---
    fun runCoachTool(tool: String, extraInput: String = "") {
        viewModelScope.launch(Dispatchers.Default) {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val pos = _state.value.position
            val msg = when (tool) {
                "hint" -> app.aiCoachService.getHint(pos, prefs.isArabic)
                "best" -> app.aiCoachService.showBestMove(pos, prefs.isArabic)
                "threat" -> app.aiCoachService.findThreat(pos, prefs.isArabic)
                "analyze" -> app.aiCoachService.analyzeFullPosition(pos, prefs.isArabic)
                "whatif" -> app.aiCoachService.evaluateWhatIf(pos, extraInput, prefs.isArabic)
                "ask" -> app.aiCoachService.answerFreeQuestion(pos, extraInput, prefs.isArabic)
                else -> app.aiCoachService.analyzeFullPosition(pos, prefs.isArabic)
            }
            val newArrows = msg.suggestedMove?.let {
                listOf(BoardArrow(it.from, it.to))
            } ?: emptyList()

            _state.update {
                val appended = if (extraInput.isNotBlank() && tool == "ask") {
                    it.coachMessages + CoachChatMessage(isFromCoach = false, text = extraInput) + msg
                } else {
                    it.coachMessages + msg
                }
                it.copy(coachMessages = appended.takeLast(30), arrows = newArrows)
            }
            if (prefs.voiceCoachAutoSpeak) {
                app.voiceCoach.speak(msg.text, prefs.isArabic)
            }
        }
    }

    fun continueSuggestedVariation() {
        val move = _state.value.coachMessages.lastOrNull { it.suggestedMove != null }?.suggestedMove ?: return
        applyPlayedMove(move, isHumanMove = false)
    }

    fun speakLastCoachMessage(isArabic: Boolean) {
        val text = _state.value.coachMessages.lastOrNull { it.isFromCoach }?.text ?: return
        app.voiceCoach.speak(text, isArabic)
    }

    // --- Full Game Review ---
    fun runFullGameReview(savedGame: SavedGameEntity? = null) {
        viewModelScope.launch(Dispatchers.Default) {
            if (savedGame != null) {
                val variant = runCatching { ChessVariant.valueOf(savedGame.variant) }.getOrDefault(ChessVariant.STANDARD)
                val parsed = PgnCodec.parse(savedGame.pgn)
                val start = FenCodec.parse(savedGame.initialFen, variant)
                controller.reset(start)
                parsed.moves.forEach { controller.tryMakeMove(it) }
                _state.update {
                    it.copy(
                        position = controller.currentPosition,
                        history = controller.history.toList(),
                        viewingPly = controller.history.size,
                        variant = variant,
                        gameResult = controller.gameResult(),
                        activeSavedGameId = savedGame.id
                    )
                }
            }
            val hist = controller.history.toList()
            if (hist.isEmpty()) return@launch

            _state.update { it.copy(isReviewLoading = true, reviewProgress = 0f) }
            val report = GameReviewer.reviewGame(app.uciClient, hist) { cur, total ->
                val prog = if (total == 0) 1f else cur.toFloat() / total.toFloat()
                _state.update { it.copy(reviewProgress = prog) }
            }
            val classMap = report.classifiedMoves.associateBy { it.ply }
            _state.update {
                it.copy(
                    isReviewLoading = false,
                    reviewProgress = 1f,
                    reviewReport = report,
                    classifications = classMap
                )
            }
        }
    }

    fun retryFromViewingPly() {
        val ply = _state.value.viewingPly
        val targetPos = controller.positionAtPly(ply)
        startNewGame(
            mode = PlayMode.CONTINUE_POSITION,
            variant = _state.value.variant,
            humanColor = targetPos.sideToMove,
            botElo = _state.value.botElo,
            botStyle = _state.value.botStyle,
            customFen = FenCodec.serialize(targetPos)
        )
    }

    fun currentFen(): String = FenCodec.serialize(_state.value.position)
    fun currentPgn(): String = controller.exportPgn()

    fun sharePgnFile(context: Context, pgn: String = currentPgn()) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "rukn_game_${System.currentTimeMillis()}.pgn")
            file.writeText(pgn)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-chess-pgn"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, pgn)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PGN").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun loadSavedGameIntoBoard(saved: SavedGameEntity) {
        val variant = runCatching { ChessVariant.valueOf(saved.variant) }.getOrDefault(ChessVariant.STANDARD)
        val parsed = PgnCodec.parse(saved.pgn)
        val start = runCatching { FenCodec.parse(saved.initialFen, variant) }.getOrDefault(ChessPosition.standardStart())
        controller.reset(start)
        parsed.moves.forEach { controller.tryMakeMove(it) }
        _state.update {
            it.copy(
                position = controller.currentPosition,
                legalMoves = controller.legalMoves(),
                history = controller.history.toList(),
                viewingPly = controller.history.size,
                variant = variant,
                gameResult = controller.gameResult(),
                activeSavedGameId = saved.id,
                reviewReport = null
            )
        }
    }
}
