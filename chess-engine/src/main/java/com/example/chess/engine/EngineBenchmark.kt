package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.GameController
import com.example.chess.core.GameResult
import com.example.chess.core.PieceColor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class BenchmarkSummary(
    val targetElo: Int,
    val verifiedElo: Int,
    val confidenceMargin: Int,
    val gamesPlayed: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val referenceBaselineElo: Int,
    val openingsTested: Int,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val scorePercent: Int
        get() = if (gamesPlayed == 0) 0 else (((wins + draws * 0.5) / gamesPlayed) * 100.0).roundToInt()
}

/**
 * Standardized offline Benchmark Suite that pits a bot strength configuration against
 * a deterministic fixed-depth reference baseline across diverse opening FENs (balanced colors),
 * computing actual win/draw/loss scores, estimated Elo offset, and 95% confidence interval.
 */
object EngineBenchmark {
    private val BENCHMARK_OPENINGS = listOf(
        "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1",          // 1. e4
        "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq - 0 1",          // 1. d4
        "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2",        // Sicilian
        "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",    // Open Game
        "rnbqkb1r/ppp2ppp/4pn2/3p4/2PP4/2N5/PP2PPPP/R1BQKBNR w KQkq - 0 4",    // QGD
        "rnbqk2r/pppp1ppp/4pn2/8/1bPP4/2N5/PP2PPPP/R1BQKBNR w KQkq - 2 4"     // Nimzo-Indian
    )

    fun runCalibrationMatch(
        targetElo: Int,
        style: BotStyle = BotStyle.BALANCED,
        gamesToPlay: Int = 6,
        maxMovesPerGame: Int = 48,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): BenchmarkSummary {
        val engine = BuiltinBitboardEngine(hashMb = 8)
        val config = EngineConfig(performanceMode = PerformanceMode.BALANCED)
        // Reference baseline anchors: depth-2 deterministic anchor (~1150 Elo), depth-4 (~1750 Elo)
        val referenceElo = when {
            targetElo < 900 -> 700
            targetElo < 1500 -> 1150
            targetElo < 2200 -> 1750
            else -> 2250
        }

        var wins = 0
        var draws = 0
        var losses = 0
        val rng = Random(42 + targetElo)

        for (g in 0 until gamesToPlay) {
            onProgress(g, gamesToPlay)
            val openingFen = BENCHMARK_OPENINGS[g % BENCHMARK_OPENINGS.size]
            val testIsWhite = (g % 2 == 0)
            val controller = GameController(FenCodec.parse(openingFen))

            var ply = 0
            while (!controller.gameResult().isFinished && ply < maxMovesPerGame) {
                val sideIsTest = (controller.currentPosition.sideToMove == PieceColor.WHITE) == testIsWhite
                val eloForTurn = if (sideIsTest) targetElo else referenceElo
                val styleForTurn = if (sideIsTest) style else BotStyle.BALANCED
                val (move, _) = BotProfiles.selectBotMove(
                    engine = engine,
                    position = controller.currentPosition,
                    targetElo = eloForTurn,
                    style = styleForTurn,
                    baseConfig = config,
                    plyCount = ply,
                    random = rng
                )
                controller.tryMakeMove(move)
                ply++
            }

            val res = controller.gameResult()
            when {
                res == GameResult.WHITE_WINS_CHECKMATE -> if (testIsWhite) wins++ else losses++
                res == GameResult.BLACK_WINS_CHECKMATE -> if (!testIsWhite) wins++ else losses++
                res.isFinished -> draws++
                else -> {
                    // Adjudicate unfinished test games by static material/eval margin (>150 cp win)
                    val evalWhite = Evaluation.evaluate(controller.currentPosition) *
                        (if (controller.currentPosition.sideToMove == PieceColor.WHITE) 1 else -1)
                    val evalForTest = if (testIsWhite) evalWhite else -evalWhite
                    when {
                        evalForTest >= 150 -> wins++
                        evalForTest <= -150 -> losses++
                        else -> draws++
                    }
                }
            }
        }
        onProgress(gamesToPlay, gamesToPlay)

        val n = gamesToPlay.coerceAtLeast(1)
        val rawScore = (wins + 0.5 * draws) / n.toDouble()
        // Regularize 0% or 100% via Bayes/Laplace smoothing to keep log-odds finite
        val s = rawScore.coerceIn(0.08, 0.92)
        val eloDiff = (-400.0 * ln((1.0 / s) - 1.0) / ln(10.0)).roundToInt()
        val estimatedElo = (referenceElo + eloDiff).coerceIn(100, 3200)
        // Standard error of score p: sqrt(p*(1-p)/n) -> convert to ~95% Elo CI
        val se = sqrt((s * (1.0 - s)) / n)
        val ciMargin = (1.96 * se * 650.0).roundToInt().coerceIn(45, 320)

        return BenchmarkSummary(
            targetElo = targetElo,
            verifiedElo = estimatedElo,
            confidenceMargin = ciMargin,
            gamesPlayed = gamesToPlay,
            wins = wins,
            draws = draws,
            losses = losses,
            referenceBaselineElo = referenceElo,
            openingsTested = minOf(gamesToPlay, BENCHMARK_OPENINGS.size)
        )
    }
}
