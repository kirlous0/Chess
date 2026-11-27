package com.example.chess.classification

import androidx.compose.ui.graphics.Color
import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineAnalysis
import com.example.chess.engine.EngineConfig
import com.example.chess.engine.Evaluation
import com.example.chess.openings.OpeningDatabase
import kotlin.math.abs
import kotlin.math.exp

enum class MoveClass(
    val symbol: String,
    val labelEn: String,
    val labelAr: String,
    val accentColor: Color,
    val animationStyle: String
) {
    BRILLIANT("!!", "Brilliant", "نقلة عبقرية", Color(0xFF26C6DA), "DiamondBurst"),
    GREAT("!", "Great", "نقلة عظيمة", Color(0xFF5C9CE6), "GlowPulse"),
    BEST("★", "Best", "الأفضل", Color(0xFF7BC950), "CrispCheck"),
    EXCELLENT("✓", "Excellent", "ممتازة", Color(0xFF8FD16A), "SoftCheck"),
    GOOD("•", "Good", "جيدة", Color(0xFFA8B89A), "MinimalFade"),
    BOOK("📖", "Book", "افتتاح نظرية", Color(0xFFC8A165), "BookFlip"),
    FORCED("→", "Forced", "إجبارية", Color(0xFF94A3B8), "SlideLock"),
    INACCURACY("?!", "Inaccuracy", "عدم دقة", Color(0xFFF4B942), "AmberPulse"),
    MISTAKE("?", "Mistake", "خطأ", Color(0xFFE8833A), "WarningShake"),
    MISS("✕", "Miss", "فرصة ضائعة", Color(0xFFD96B43), "CrossFade"),
    BLUNDER("??", "Blunder", "خطأ فادح", Color(0xFFE05252), "CrimsonFlash")
}

data class ClassifiedMove(
    val ply: Int,
    val move: Move,
    val san: String,
    val classification: MoveClass,
    val evalBeforeWhiteCp: Int,
    val evalAfterWhiteCp: Int,
    val bestMoveBefore: Move?,
    val bestMoveSan: String?,
    val expectedScoreDelta: Double,
    val mateInAfter: Int? = null,
    val reasonEn: String,
    val reasonAr: String
)

/**
 * Original Rukn Chess Move Classification Algorithm.
 * Evaluates pre-move and post-move positions under unified search depth, converts centipawns
 * to expected win-score W(cp) = 1 / (1 + 10^(-cp/400)), checks opening book & forced moves,
 * verifies sound sacrifices for Brilliant (!!), detects missed opponent blunders (Miss),
 * and classifies mistakes accurately without relying solely on raw centipawn diffs.
 */
object MoveClassifier {
    fun expectedWinScore(cpFromMoverPov: Int, mateFromMoverPov: Int?): Double {
        if (mateFromMoverPov != null) {
            return if (mateFromMoverPov > 0) 1.0 else 0.0
        }
        return 1.0 / (1.0 + exp(-cpFromMoverPov / 173.7178)) // 10^(-cp/400) == e^(-cp / (400/ln(10)))
    }

    fun classifyMove(
        engine: ChessEngine,
        positionBefore: ChessPosition,
        move: Move,
        san: String,
        positionAfter: ChessPosition,
        ply: Int,
        preAnalysisOverride: EngineAnalysis? = null,
        previousOpponentDeltaW: Double = 0.0,
        deepMode: Boolean = false
    ): ClassifiedMove {
        val mover = positionBefore.sideToMove
        val sign = if (mover == PieceColor.WHITE) 1 else -1
        val legalBefore = MoveGenerator.generateLegalMoves(positionBefore)

        // 1. Book Move Check (only if both before and after sit in local ECO book)
        if (ply <= 20 && OpeningDatabase.isBookPosition(positionBefore) && OpeningDatabase.isBookPosition(positionAfter)) {
            val mat = Evaluation.materialBalanceWhiteCp(positionAfter)
            return ClassifiedMove(
                ply = ply,
                move = move,
                san = san,
                classification = MoveClass.BOOK,
                evalBeforeWhiteCp = mat,
                evalAfterWhiteCp = mat,
                bestMoveBefore = move,
                bestMoveSan = san,
                expectedScoreDelta = 0.0,
                reasonEn = "Standard opening theory move from the local ECO opening library.",
                reasonAr = "نقلة نظرية معروفة ضمن قاعدة الافتتاحيات المحلية."
            )
        }

        // 2. Unified Search Budget for Pre & Post Analysis
        val budgetDepth = if (deepMode) 5 else 3
        val budgetMs = if (deepMode) 900L else 350L

        val preAnalysis = preAnalysisOverride ?: engine.analyze(
            positionBefore,
            EngineConfig(maxDepth = budgetDepth, timeLimitMs = budgetMs, multiPv = 2)
        )

        // Check Forced Move (single legal move, or only move avoiding catastrophic loss)
        if (legalBefore.size == 1) {
            val postAnalysis = engine.analyze(
                positionAfter,
                EngineConfig(maxDepth = budgetDepth, timeLimitMs = budgetMs, multiPv = 1)
            )
            return ClassifiedMove(
                ply = ply,
                move = move,
                san = san,
                classification = MoveClass.FORCED,
                evalBeforeWhiteCp = preAnalysis.centipawnsWhite,
                evalAfterWhiteCp = postAnalysis.centipawnsWhite,
                bestMoveBefore = move,
                bestMoveSan = san,
                expectedScoreDelta = 0.0,
                mateInAfter = postAnalysis.mateInWhite,
                reasonEn = "Only legal move available in this position.",
                reasonAr = "النقلة القانونية الوحيدة المتاحة في هذا الموقف."
            )
        }

        val bestLine = preAnalysis.lines.firstOrNull()
        val secondLine = preAnalysis.lines.getOrNull(1)
        val bestMove = bestLine?.bestMove
        val bestSan = bestLine?.pvSan?.firstOrNull()

        val bestCpMover = (bestLine?.centipawns ?: 0) * sign
        val bestMateMover = bestLine?.mateIn?.let { it * sign }
        val wBest = expectedWinScore(bestCpMover, bestMateMover)

        // Evaluate resulting position (after move)
        val postLegal = MoveGenerator.generateLegalMoves(positionAfter)
        val postAnalysis = if (postLegal.isEmpty()) {
            null
        } else {
            engine.analyze(
                positionAfter,
                EngineConfig(maxDepth = budgetDepth, timeLimitMs = budgetMs, multiPv = 1)
            )
        }

        val afterCpWhite: Int
        val afterMateWhite: Int?
        if (postLegal.isEmpty()) {
            val inCheck = MoveGenerator.isInCheck(positionAfter, positionAfter.sideToMove)
            afterCpWhite = if (inCheck) sign * 900_000 else 0
            afterMateWhite = if (inCheck) sign * 1 else null
        } else {
            afterCpWhite = postAnalysis?.centipawnsWhite ?: 0
            afterMateWhite = postAnalysis?.mateInWhite
        }

        val playedCpMover = afterCpWhite * sign
        val playedMateMover = afterMateWhite?.let { it * sign }
        val wPlayed = expectedWinScore(playedCpMover, playedMateMover)

        val deltaW = (wBest - wPlayed).coerceAtLeast(0.0)

        // Check Forced by tactics (second best move drops > 0.25 expected score)
        val isOnlySavingMove = if (bestMove == move && secondLine != null) {
            val secondW = expectedWinScore(secondLine.centipawns * sign, secondLine.mateIn?.let { it * sign })
            (wBest - secondW) >= 0.25 && bestCpMover in -150..250
        } else false

        // Check Sound Sacrifice for BRILLIANT (!!)
        val matBeforeMover = Evaluation.materialBalanceWhiteCp(positionBefore) * sign
        val matAfterMover = Evaluation.materialBalanceWhiteCp(positionAfter) * sign
        val isBestOrNearBest = (bestMove == move) || (deltaW <= 0.015)
        val sacrificesMaterial = isBestOrNearBest &&
            (matAfterMover <= matBeforeMover - 100 || createsHangingPieceSacrifice(positionBefore, positionAfter, move)) &&
            playedCpMover >= -60 &&
            bestCpMover < 650 // not already trivially up a queen

        // Check GREAT (!) — finds only winning/saving move where 2nd best is much worse
        val isGreatOnlyMove = (bestMove == move) && secondLine != null && run {
            val secondW = expectedWinScore(secondLine.centipawns * sign, secondLine.mateIn?.let { it * sign })
            (wBest - secondW) >= 0.12
        }

        // Check MISS — opponent blundered, clear punishment existed, player played passive move missing it
        val isMissedOpportunity = previousOpponentDeltaW >= 0.18 &&
            deltaW in 0.12..0.28 &&
            bestMove != move &&
            playedCpMover >= -50

        val classification = when {
            isOnlySavingMove && wPlayed in 0.25..0.65 -> MoveClass.FORCED
            sacrificesMaterial && deltaW <= 0.02 -> MoveClass.BRILLIANT
            isGreatOnlyMove -> MoveClass.GREAT
            bestMove == move || deltaW <= 0.006 -> MoveClass.BEST
            deltaW <= 0.022 -> MoveClass.EXCELLENT
            deltaW <= 0.055 -> MoveClass.GOOD
            isMissedOpportunity -> MoveClass.MISS
            deltaW <= 0.105 -> MoveClass.INACCURACY
            deltaW <= 0.21 -> MoveClass.MISTAKE
            else -> MoveClass.BLUNDER
        }

        val (reasonEn, reasonAr) = buildExplanation(
            classification = classification,
            san = san,
            bestSan = bestSan,
            deltaW = deltaW,
            mateAfter = playedMateMover,
            bestMate = bestMateMover
        )

        return ClassifiedMove(
            ply = ply,
            move = move,
            san = san,
            classification = classification,
            evalBeforeWhiteCp = preAnalysis.centipawnsWhite,
            evalAfterWhiteCp = afterCpWhite,
            bestMoveBefore = bestMove,
            bestMoveSan = bestSan,
            expectedScoreDelta = deltaW,
            mateInAfter = afterMateWhite,
            reasonEn = reasonEn,
            reasonAr = reasonAr
        )
    }

    private fun createsHangingPieceSacrifice(
        before: ChessPosition,
        after: ChessPosition,
        move: Move
    ): Boolean {
        val movedPiece = after.pieceAt(move.to) ?: return false
        if (movedPiece.type.centipawnValue < 300) return false
        // Check if the moved piece can be captured by a lesser-value piece or is undefended on an attacked square
        val opp = after.sideToMove
        val attackers = MoveGenerator.generateLegalMoves(after).filter { it.to == move.to }
        if (attackers.isEmpty()) return false
        val cheapestAttackerValue = attackers.minOf { after.pieceAt(it.from)?.type?.centipawnValue ?: 9999 }
        val capturedGain = move.capturedPiece?.type?.centipawnValue ?: 0
        return (movedPiece.type.centipawnValue - capturedGain) >= 150 &&
            (cheapestAttackerValue < movedPiece.type.centipawnValue || !isDefended(after, move.to, before.sideToMove))
    }

    private fun isDefended(pos: ChessPosition, sq: com.example.chess.core.Square, byColor: PieceColor): Boolean {
        val copy = pos.makeNullMove()
        return MoveGenerator.isSquareAttacked(copy, sq, byColor)
    }

    private fun buildExplanation(
        classification: MoveClass,
        san: String,
        bestSan: String?,
        deltaW: Double,
        mateAfter: Int?,
        bestMate: Int?
    ): Pair<String, String> {
        val pctLoss = (deltaW * 100).toInt()
        val bestHintEn = if (bestSan != null && bestSan != san) " $bestSan was stronger." else ""
        val bestHintAr = if (bestSan != null && bestSan != san) " كانت النقلة $bestSan أقوى." else ""

        return when (classification) {
            MoveClass.BRILLIANT -> Pair(
                "$san is a sound tactical sacrifice that maintains or sharpens your winning edge!",
                "$san تضحية تكتيكية سليمة تحافظ على تفوقك أو تعزز هجومك!"
            )
            MoveClass.GREAT -> Pair(
                "$san finds the critical only move that secures the advantage.",
                "$san هي النقلة الحاسمة الوحيدة التي تثبّت الأفضلية في الموقف."
            )
            MoveClass.BEST -> Pair(
                if (mateAfter != null && mateAfter > 0) "$san leads cleanly toward checkmate in $mateAfter."
                else "$san matches the engine's top choice in this position.",
                if (mateAfter != null && mateAfter > 0) "$san تقود إلى كش مات إجباري خلال $mateAfter نقلات."
                else "$san تطابق الخيار الأفضل للمحرك في هذا الموقف."
            )
            MoveClass.EXCELLENT -> Pair(
                "$san is very accurate (only $pctLoss% expected score difference).$bestHintEn",
                "$san نقلة دقيقة جدًا (فارق $pctLoss% فقط في النتيجة المتوقعة).$bestHintAr"
            )
            MoveClass.GOOD -> Pair(
                "$san is a solid, playable move.$bestHintEn",
                "$san نقلة جيدة وقابلة للعب.$bestHintAr"
            )
            MoveClass.BOOK -> Pair(
                "$san follows established opening theory.",
                "$san تتبع نظرية الافتتاحيات المعتمدة."
            )
            MoveClass.FORCED -> Pair(
                "$san is forced to keep the position intact.",
                "$san نقلة إجبارية للحفاظ على تماسك الموقف."
            )
            MoveClass.INACCURACY -> Pair(
                "$san slips slightly (-$pctLoss% win expectation).$bestHintEn",
                "$san تفتقر للدقة (-$pctLoss% من النتيجة المتوقعة).$bestHintAr"
            )
            MoveClass.MISTAKE -> Pair(
                "$san is a clear mistake (-$pctLoss% win expectation).$bestHintEn",
                "$san خطأ واضح يضعف الموقف (-$pctLoss%).$bestHintAr"
            )
            MoveClass.MISS -> Pair(
                "$san missed an immediate tactical punishment.$bestHintEn",
                "$san فوّتت فرصة عقاب تكتيكي مباشر على خطأ الخصم.$bestHintAr"
            )
            MoveClass.BLUNDER -> Pair(
                if (bestMate != null && bestMate > 0 && (mateAfter == null || mateAfter <= 0)) {
                    "$san misses a forced checkmate.$bestHintEn"
                } else if (mateAfter != null && mateAfter < 0) {
                    "$san walks into a forced checkmate.$bestHintEn"
                } else {
                    "$san is a severe blunder (-$pctLoss% win expectation).$bestHintEn"
                },
                if (bestMate != null && bestMate > 0 && (mateAfter == null || mateAfter <= 0)) {
                    "$san تضيع كش مات إجباري.$bestHintAr"
                } else if (mateAfter != null && mateAfter < 0) {
                    "$san تسمح بكش مات إجباري للخصم.$bestHintAr"
                } else {
                    "$san خطأ فادح يغير تقييم المباراة (-$pctLoss%).$bestHintAr"
                }
            )
        }
    }
}
