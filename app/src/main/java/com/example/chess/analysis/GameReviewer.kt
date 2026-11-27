package com.example.chess.analysis

import com.example.chess.classification.ClassifiedMove
import com.example.chess.classification.MoveClass
import com.example.chess.classification.MoveClassifier
import com.example.chess.core.ChessPosition
import com.example.chess.core.PlayedMoveRecord
import com.example.chess.core.PieceColor
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineConfig
import kotlin.math.exp
import kotlin.math.roundToInt

data class CriticalMoment(
    val ply: Int,
    val san: String,
    val mover: PieceColor,
    val evalSwingCp: Int,
    val classification: MoveClass,
    val bestMoveSan: String?,
    val descriptionEn: String,
    val descriptionAr: String
)

data class GameReviewReport(
    val classifiedMoves: List<ClassifiedMove>,
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val whiteOpeningAccuracy: Double,
    val whiteMiddlegameAccuracy: Double,
    val whiteEndgameAccuracy: Double,
    val blackOpeningAccuracy: Double,
    val blackMiddlegameAccuracy: Double,
    val blackEndgameAccuracy: Double,
    val whiteCounts: Map<MoveClass, Int>,
    val blackCounts: Map<MoveClass, Int>,
    val bestMove: ClassifiedMove?,
    val worstMove: ClassifiedMove?,
    val criticalMoments: List<CriticalMoment>,
    val whitePerformanceEstimateElo: Int,
    val blackPerformanceEstimateElo: Int,
    val coachSummaryEn: String,
    val coachSummaryAr: String
)

object GameReviewer {
    suspend fun reviewGame(
        engine: ChessEngine,
        history: List<PlayedMoveRecord>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): GameReviewReport {
        val results = ArrayList<ClassifiedMove>(history.size)
        var prevOppDeltaW = 0.0

        for (i in history.indices) {
            onProgress(i, history.size)
            val rec = history[i]
            val pre = engine.analyze(
                rec.positionBefore,
                EngineConfig(maxDepth = 4, timeLimitMs = 400L, multiPv = 2)
            )
            val classified = MoveClassifier.classifyMove(
                engine = engine,
                positionBefore = rec.positionBefore,
                move = rec.move,
                san = rec.san,
                positionAfter = rec.positionAfter,
                ply = rec.ply,
                preAnalysisOverride = pre,
                previousOpponentDeltaW = prevOppDeltaW,
                deepMode = true
            )
            results.add(classified)
            prevOppDeltaW = classified.expectedScoreDelta
        }
        onProgress(history.size, history.size)

        val whiteMoves = results.filterIndexed { idx, _ -> idx % 2 == 0 }
        val blackMoves = results.filterIndexed { idx, _ -> idx % 2 == 1 }

        val whiteAcc = computeAccuracy(whiteMoves)
        val blackAcc = computeAccuracy(blackMoves)

        val (wOpen, wMid, wEnd) = phaseAccuracies(whiteMoves, history.size)
        val (bOpen, bMid, bEnd) = phaseAccuracies(blackMoves, history.size)

        val whiteCounts = MoveClass.entries.associateWith { mc -> whiteMoves.count { it.classification == mc } }
        val blackCounts = MoveClass.entries.associateWith { mc -> blackMoves.count { it.classification == mc } }

        val bestMove = results.filter {
            it.classification in setOf(MoveClass.BRILLIANT, MoveClass.GREAT, MoveClass.BEST)
        }.maxByOrNull { it.classification.ordinal * -1 } ?: results.minByOrNull { it.expectedScoreDelta }

        val worstMove = results.maxByOrNull { it.expectedScoreDelta }

        val criticals = results.filter { it.expectedScoreDelta >= 0.10 || it.classification == MoveClass.BRILLIANT }
            .sortedByDescending { it.expectedScoreDelta }
            .take(5)
            .map { cm ->
                val mover = if (cm.ply % 2 == 1) PieceColor.WHITE else PieceColor.BLACK
                CriticalMoment(
                    ply = cm.ply,
                    san = cm.san,
                    mover = mover,
                    evalSwingCp = cm.evalAfterWhiteCp - cm.evalBeforeWhiteCp,
                    classification = cm.classification,
                    bestMoveSan = cm.bestMoveSan,
                    descriptionEn = cm.reasonEn,
                    descriptionAr = cm.reasonAr
                )
            }

        // Performance Estimate is clearly distinct from Accuracy Score (uses non-linear accuracy-to-Elo mapping)
        val wPerf = (500 + (whiteAcc * 21.0)).roundToInt().coerceIn(400, 2850)
        val bPerf = (500 + (blackAcc * 21.0)).roundToInt().coerceIn(400, 2850)

        val wBlunders = whiteCounts[MoveClass.BLUNDER] ?: 0
        val bBlunders = blackCounts[MoveClass.BLUNDER] ?: 0
        val summaryEn = "White achieved ${whiteAcc.roundToInt()}% accuracy ($wBlunders blunders) vs Black's ${blackAcc.roundToInt()}% ($bBlunders blunders). " +
            (if (criticals.isNotEmpty()) "The turning point came around move ${(criticals.first().ply + 1) / 2} (${criticals.first().san})." else "Both sides kept mistakes minimal.")
        val summaryAr = "حقق الأبيض دقة ${whiteAcc.roundToInt()}% ($wBlunders أخطاء فادحة) مقابل ${blackAcc.roundToInt()}% للأسود ($bBlunders أخطاء فادحة). " +
            (if (criticals.isNotEmpty()) "نقطة التحول الأبرز كانت عند النقلة ${(criticals.first().ply + 1) / 2} (${criticals.first().san})." else "حافظ الطرفان على توازن دقيق طوال المباراة.")

        return GameReviewReport(
            classifiedMoves = results,
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc,
            whiteOpeningAccuracy = wOpen,
            whiteMiddlegameAccuracy = wMid,
            whiteEndgameAccuracy = wEnd,
            blackOpeningAccuracy = bOpen,
            blackMiddlegameAccuracy = bMid,
            blackEndgameAccuracy = bEnd,
            whiteCounts = whiteCounts,
            blackCounts = blackCounts,
            bestMove = bestMove,
            worstMove = worstMove,
            criticalMoments = criticals,
            whitePerformanceEstimateElo = wPerf,
            blackPerformanceEstimateElo = bPerf,
            coachSummaryEn = summaryEn,
            coachSummaryAr = summaryAr
        )
    }

    private fun computeAccuracy(moves: List<ClassifiedMove>): Double {
        if (moves.isEmpty()) return 100.0
        val perMove = moves.map { cm ->
            // Exponential decay from expected score loss (0.0 loss -> 100%, 0.25 loss -> ~35%)
            (103.1668 * exp(-4.354 * cm.expectedScoreDelta) - 3.1668).coerceIn(0.0, 100.0)
        }
        return perMove.average()
    }

    private fun phaseAccuracies(moves: List<ClassifiedMove>, totalPlies: Int): Triple<Double, Double, Double> {
        val open = moves.filter { it.ply <= 16 }
        val mid = moves.filter { it.ply in 17..44 }
        val end = moves.filter { it.ply > 44 }
        return Triple(
            if (open.isEmpty()) 100.0 else computeAccuracy(open),
            if (mid.isEmpty()) computeAccuracy(moves) else computeAccuracy(mid),
            if (end.isEmpty()) computeAccuracy(moves) else computeAccuracy(end)
        )
    }
}
