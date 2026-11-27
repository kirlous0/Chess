package com.example

import com.example.chess.classification.MoveClass
import com.example.chess.classification.MoveClassifier
import com.example.chess.coach.FenTacticalCoachEngine
import com.example.chess.coach.TacticalTheme
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.MoveGenerator
import com.example.chess.core.SanCodec
import com.example.chess.engine.BuiltinBitboardEngine
import com.example.chess.engine.EngineConfig
import com.example.chess.localai.CoachingLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachAndClassificationTest {

    private val engine = BuiltinBitboardEngine(hashMb = 8)

    @Test
    fun fenCoachDetectsForkPinAndKingSafetyInEnglishAndArabic() {
        // 1. Fork position: Knight on c7 forks Black King on e8 and Rook on a8
        val forkFen = "r3k3/2N5/8/8/8/8/8/4K3 b q - 0 1"
        val forkPos = FenCodec.parse(forkFen)
        val forkAnalysis = engine.analyze(forkPos, EngineConfig(maxDepth = 2, timeLimitMs = 250L))
        val forkReport = FenTacticalCoachEngine.evaluateFen(forkFen, forkAnalysis, level = CoachingLevel.INTERMEDIATE)

        assertTrue(forkReport.insights.any { it.theme == TacticalTheme.FORK })
        val forkInsight = forkReport.insights.first { it.theme == TacticalTheme.FORK }
        assertTrue(forkInsight.explanationEn.isNotBlank())
        assertTrue(forkInsight.explanationAr.contains("شوكة"))

        // 2. Pin position: White Queen on e2 pinned to White King on e1 by Black Rook on e8
        val pinFen = "4r1k1/8/8/8/8/8/4Q3/4K3 w - - 0 1"
        val pinPos = FenCodec.parse(pinFen)
        val pinAnalysis = engine.analyze(pinPos, EngineConfig(maxDepth = 2, timeLimitMs = 250L))
        val pinReport = FenTacticalCoachEngine.evaluateFen(pinFen, pinAnalysis, level = CoachingLevel.ADVANCED)

        assertTrue(pinReport.insights.any { it.theme == TacticalTheme.PIN })
        val pinInsight = pinReport.insights.first { it.theme == TacticalTheme.PIN }
        assertTrue(pinInsight.explanationEn.contains("pinned", ignoreCase = true))
        assertTrue(pinInsight.explanationAr.contains("مثبتة"))

        // 3. Exposed King Safety: Black king on e5 with open center
        val kingSafetyFen = "rnbq1bnr/pppp1ppp/8/4k3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQ - 0 4"
        val ksPos = FenCodec.parse(kingSafetyFen)
        val ksAnalysis = engine.analyze(ksPos, EngineConfig(maxDepth = 2, timeLimitMs = 250L))
        val ksReport = FenTacticalCoachEngine.evaluateFen(kingSafetyFen, ksAnalysis, level = CoachingLevel.BEGINNER)

        assertTrue(ksReport.insights.any { it.theme == TacticalTheme.KING_SAFETY })
        assertTrue(ksReport.summaryAr.isNotBlank())
        assertTrue(ksReport.summaryEn.isNotBlank())
    }

    @Test
    fun moveClassifierDetectsBookBestAndBlunder() {
        // Book move: 1. e4
        val start = ChessPosition.standardStart()
        val e4 = MoveGenerator.findLegalMove(start, "e2e4")!!
        val afterE4 = start.applyMove(e4)
        val bookClass = MoveClassifier.classifyMove(engine, start, e4, "e4", afterE4, ply = 1)
        assertEquals(MoveClass.BOOK, bookClass.classification)

        // Blunder: leaving White Queen hanging to a pawn on c6
        val beforeBlunder = FenCodec.parse("rnbqkbnr/pp1ppppp/2p5/8/4P3/3Q4/PPPP1PPP/RNB1KBNR w KQkq - 0 3")
        val qd5 = MoveGenerator.findLegalMove(beforeBlunder, "d3d5")!!
        val afterBlunder = beforeBlunder.applyMove(qd5)
        val blunderClass = MoveClassifier.classifyMove(
            engine = engine,
            positionBefore = beforeBlunder,
            move = qd5,
            san = SanCodec.toSan(beforeBlunder, qd5),
            positionAfter = afterBlunder,
            ply = 12
        )
        assertEquals(MoveClass.BLUNDER, blunderClass.classification)
    }
}
