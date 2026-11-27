package com.example.chess.coach

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import com.example.chess.core.Square
import com.example.chess.engine.EngineAnalysis
import com.example.chess.engine.WdlProbability
import com.example.chess.localai.CoachingLevel
import kotlin.math.abs

enum class InsightSeverity(val labelEn: String, val labelAr: String) {
    CRITICAL("Critical", "حرج"),
    TACTICAL("Tactical", "تكتيكي"),
    STRATEGIC("Strategic", "استراتيجي"),
    POSITIVE("Strength", "نقطة قوة")
}

data class CategorizedInsight(
    val theme: TacticalTheme,
    val severity: InsightSeverity,
    val titleEn: String,
    val titleAr: String,
    val explanationEn: String,
    val explanationAr: String,
    val affectedSquares: List<Square> = emptyList()
)

data class TacticalInsightReport(
    val fen: String,
    val sideToMove: PieceColor,
    val evalDisplay: String,
    val bestMoveSan: String?,
    val wdl: WdlProbability,
    val insights: List<CategorizedInsight>,
    val summaryEn: String,
    val summaryAr: String
)

/**
 * Local Template-Based AI Coach Core.
 * Accepts raw FEN strings and EngineAnalysis data directly, analyzes board geometry + PV lines,
 * and outputs categorized bilingual (English & Arabic) tactical and strategic insights
 * with zero reliance on heavy LLMs or cloud APIs.
 */
object FenTacticalCoachEngine {

    fun evaluateFen(
        fen: String,
        engineAnalysis: EngineAnalysis,
        playedMoveUci: String? = null,
        level: CoachingLevel = CoachingLevel.INTERMEDIATE
    ): TacticalInsightReport {
        val position = FenCodec.parse(fen)
        val bestLine = engineAnalysis.bestLine
        val bestMove = bestLine?.bestMove
        val bestSan = bestLine?.pvSan?.firstOrNull()
            ?: bestMove?.let { SanCodec.toSan(position, it) }

        val playedMove: Move? = playedMoveUci?.let { MoveGenerator.findLegalMove(position, it) }
        val targetPos = if (playedMove != null) position.applyMove(playedMove) else position
        val knowledge = TacticalKnowledgeSystem.analyzePosition(
            positionBefore = if (playedMove != null) position else null,
            positionAfter = targetPos,
            lastMove = playedMove
        )

        val insights = mutableListOf<CategorizedInsight>()

        // 1. Fork detection (either already created or present in best engine move)
        if (TacticalTheme.FORK in knowledge.detectedThemes || bestMoveCreatesFork(position, bestMove)) {
            val forkSqs = knowledge.forkSquares.ifEmpty { listOfNotNull(bestMove?.to) }
            insights += CategorizedInsight(
                theme = TacticalTheme.FORK,
                severity = InsightSeverity.TACTICAL,
                titleEn = "Double Attack / Fork Opportunity",
                titleAr = "فرصة شوكة تكتيكية (هجوم مزدوج)",
                explanationEn = buildForkTemplateEn(bestSan, forkSqs, level),
                explanationAr = buildForkTemplateAr(bestSan, forkSqs, level),
                affectedSquares = forkSqs
            )
        }

        // 2. Pin & Skewer
        if (TacticalTheme.PIN in knowledge.detectedThemes) {
            insights += CategorizedInsight(
                theme = TacticalTheme.PIN,
                severity = InsightSeverity.TACTICAL,
                titleEn = "Active Pin Alignment",
                titleAr = "تثبيت تكتيكي نشط",
                explanationEn = "A piece is pinned along an open line toward the king. Avoid moving the pinned defender or pile up extra attackers on it.",
                explanationAr = "توجد قطعة مثبتة على خط مفتوح باتجاه الملك؛ استغل تقييد حركتها بزيادة الضغط عليها أو تجنّب تحريكها إن كانت لك."
            )
        }

        // 3. Hanging Pieces
        if (knowledge.hangingFriendlySquares.isNotEmpty()) {
            val sqText = knowledge.hangingFriendlySquares.joinToString(", ") { it.toAlgebraic() }
            insights += CategorizedInsight(
                theme = TacticalTheme.HANGING_PIECE,
                severity = InsightSeverity.CRITICAL,
                titleEn = "Undefended Piece Alert",
                titleAr = "تنبيه: قطعة غير محمية",
                explanationEn = "The piece on $sqText is attacked without adequate protection. Defend it or relocate it immediately.",
                explanationAr = "القطعة في $sqText مهددة دون حماية كافية؛ دافع عنها أو اسحبها فورًا.",
                affectedSquares = knowledge.hangingFriendlySquares
            )
        }
        if (knowledge.hangingEnemySquares.isNotEmpty()) {
            val sqText = knowledge.hangingEnemySquares.joinToString(", ") { it.toAlgebraic() }
            insights += CategorizedInsight(
                theme = TacticalTheme.HANGING_PIECE,
                severity = InsightSeverity.TACTICAL,
                titleEn = "Loose Enemy Target",
                titleAr = "هدف خصم مكشوف",
                explanationEn = "Opponent has an undefended piece on $sqText — look for forcing tactics targeting it.",
                explanationAr = "لدى الخصم قطعة غير محمية في $sqText؛ ابحث عن نقلة إجبارية لاستغلالها.",
                affectedSquares = knowledge.hangingEnemySquares
            )
        }

        // 4. King Safety & Back Rank
        if (!knowledge.kingSafetyWhiteOk || !knowledge.kingSafetyBlackOk) {
            val exposedSideEn = if (!knowledge.kingSafetyWhiteOk && !knowledge.kingSafetyBlackOk) "Both kings"
            else if (!knowledge.kingSafetyWhiteOk) "White's king" else "Black's king"
            val exposedSideAr = if (!knowledge.kingSafetyWhiteOk && !knowledge.kingSafetyBlackOk) "كلا الملكين"
            else if (!knowledge.kingSafetyWhiteOk) "الملك الأبيض" else "الملك الأسود"

            insights += CategorizedInsight(
                theme = TacticalTheme.KING_SAFETY,
                severity = InsightSeverity.CRITICAL,
                titleEn = "King Safety Warning",
                titleAr = "تحذير أمان الملك",
                explanationEn = "$exposedSideEn lacks full shelter in the center or has an exposed pawn shield. Prioritize castling or Luft before launching flank attacks.",
                explanationAr = "$exposedSideAr يفتقر إلى المأوى الكافي أو يعاني من انكشاف غطاء البيادق؛ أمّن الملك أولًا قبل الهجوم.",
                affectedSquares = listOfNotNull(
                    targetPos.kingSquare(PieceColor.WHITE).takeIf { !knowledge.kingSafetyWhiteOk && it.isValid() },
                    targetPos.kingSquare(PieceColor.BLACK).takeIf { !knowledge.kingSafetyBlackOk && it.isValid() }
                )
            )
        }
        if (TacticalTheme.BACK_RANK_THREAT in knowledge.detectedThemes) {
            insights += CategorizedInsight(
                theme = TacticalTheme.BACK_RANK_THREAT,
                severity = InsightSeverity.TACTICAL,
                titleEn = "Back Rank Vulnerability",
                titleAr = "حساسية الصف الخلفي",
                explanationEn = "The king is boxed behind three unmoved pawns on the back rank. Watch for heavy-piece infiltrations or create an escape square (luft).",
                explanationAr = "الملك محصور خلف ثلاثة بيادق على الصف الخلفي؛ احذر اختراق الرخ أو الوزير واصنع متنفسًا عند الحاجة."
            )
        }

        // 5. Positional & Endgame Themes
        if (TacticalTheme.PASSED_PAWN in knowledge.detectedThemes) {
            val passedSqs = knowledge.whitePassedPawns + knowledge.blackPassedPawns
            insights += CategorizedInsight(
                theme = TacticalTheme.PASSED_PAWN,
                severity = InsightSeverity.STRATEGIC,
                titleEn = "Passed Pawn Asset",
                titleAr = "بيدق سالك حاسم",
                explanationEn = "Passed pawns on ${passedSqs.joinToString(", ") { it.toAlgebraic() }} must be pushed with rook/king support or blockaded immediately.",
                explanationAr = "البيادق السالكة في ${passedSqs.joinToString("، ") { it.toAlgebraic() }} يجب دفعها بدعم الرخ والملك أو إيقافها فورًا.",
                affectedSquares = passedSqs
            )
        }
        if (TacticalTheme.OPEN_FILE in knowledge.detectedThemes) {
            val filesStr = knowledge.openFiles.joinToString(", ") { ('a' + it).toString() }
            insights += CategorizedInsight(
                theme = TacticalTheme.OPEN_FILE,
                severity = InsightSeverity.POSITIVE,
                titleEn = "Open File Control",
                titleAr = "السيطرة على الأعمدة المفتوحة",
                explanationEn = "Heavy pieces are activating along open file(s) ($filesStr). Contest or double rooks to invade the 7th rank.",
                explanationAr = "القطع الثقيلة تنشط على العمود المفتوح ($filesStr)؛ ضاعف الرخين للاختراق نحو الصف السابع."
            )
        }
        if (TacticalTheme.OPPOSITION in knowledge.detectedThemes) {
            insights += CategorizedInsight(
                theme = TacticalTheme.OPPOSITION,
                severity = InsightSeverity.STRATEGIC,
                titleEn = "Endgame King Opposition",
                titleAr = "مقابلة الملوك في النهاية",
                explanationEn = "Kings face each other in opposition; holding the critical squares ahead of pawns decides the endgame.",
                explanationAr = "الملكان في وضع مقابلة؛ السيطرة على المربعات الحرجة أمام البيدق تحسم نتيجة النهاية."
            )
        }
        if (TacticalTheme.OUTPOST in knowledge.detectedThemes) {
            insights += CategorizedInsight(
                theme = TacticalTheme.OUTPOST,
                severity = InsightSeverity.POSITIVE,
                titleEn = "Central Knight Outpost",
                titleAr = "نقطة ارتكاز قوية للحصان",
                explanationEn = "An advanced knight occupies a strong central outpost where enemy pawns struggle to dislodge it.",
                explanationAr = "الحصان يحتل مربع ارتكاز متقدم يصعب طرده منه بالبيادق."
            )
        }

        // Always provide at least one grounded Engine Plan insight if board is quiet
        if (insights.isEmpty()) {
            insights += CategorizedInsight(
                theme = TacticalTheme.CENTER_CONTROL,
                severity = InsightSeverity.STRATEGIC,
                titleEn = "Positional Balance & Plan",
                titleAr = "توازن استراتيجي وخطة مقترحة",
                explanationEn = "The position is solid without immediate tactical blunders. Best plan: ${bestSan ?: "improve your least active piece"} (${bestLine?.formatEval() ?: "0.00"}).",
                explanationAr = "الموقف متماسك دون أخطاء تكتيكية فورية. الخطة الأفضل: ${bestSan ?: "تحسين أنشط قطعة"} (${bestLine?.formatEval() ?: "0.00"})."
            )
        }

        val evalStr = bestLine?.formatEval() ?: "0.00"
        val pvTail = bestLine?.pvSan?.take(if (level == CoachingLevel.EXPERT) 5 else 3)?.joinToString(" ") ?: ""
        val sideEn = if (position.sideToMove == PieceColor.WHITE) "White" else "Black"
        val sideAr = if (position.sideToMove == PieceColor.WHITE) "الأبيض" else "الأسود"

        val summaryEn = "$sideEn to move • Eval $evalStr" +
            (if (bestSan != null) " • Best: $bestSan" else "") +
            (if (pvTail.isNotBlank() && level != CoachingLevel.BEGINNER) " ($pvTail)" else "") +
            ". Primary focus: ${insights.first().titleEn}."

        val summaryAr = "الدور على $sideAr • التقييم $evalStr" +
            (if (bestSan != null) " • الأفضل: $bestSan" else "") +
            (if (pvTail.isNotBlank() && level != CoachingLevel.BEGINNER) " ($pvTail)" else "") +
            ". التركيز الأساسي: ${insights.first().titleAr}."

        return TacticalInsightReport(
            fen = fen,
            sideToMove = position.sideToMove,
            evalDisplay = evalStr,
            bestMoveSan = bestSan,
            wdl = engineAnalysis.wdlWhite,
            insights = insights,
            summaryEn = summaryEn,
            summaryAr = summaryAr
        )
    }

    private fun bestMoveCreatesFork(position: ChessPosition, bestMove: Move?): Boolean {
        bestMove ?: return false
        val after = position.applyMove(bestMove)
        val report = TacticalKnowledgeSystem.analyzePosition(position, after, bestMove)
        return TacticalTheme.FORK in report.detectedThemes
    }

    private fun buildForkTemplateEn(bestSan: String?, squares: List<Square>, level: CoachingLevel): String {
        val sqStr = squares.joinToString(", ") { it.toAlgebraic() }
        return when (level) {
            CoachingLevel.BEGINNER -> "A piece can attack two targets at once${if (sqStr.isNotBlank()) " from $sqStr" else ""}!"
            CoachingLevel.INTERMEDIATE -> "Tactical fork detected${if (bestSan != null) " with $bestSan" else ""}: one piece attacks two high-value or undefended targets simultaneously."
            CoachingLevel.ADVANCED, CoachingLevel.EXPERT -> "Double-attack geometry${if (sqStr.isNotBlank()) " on $sqStr" else ""}${if (bestSan != null) " ($bestSan)" else ""} forces material gain because the defender cannot rescue both targets."
        }
    }

    private fun buildForkTemplateAr(bestSan: String?, squares: List<Square>, level: CoachingLevel): String {
        val sqStr = squares.joinToString("، ") { it.toAlgebraic() }
        return when (level) {
            CoachingLevel.BEGINNER -> "توجد نقلة تهاجم قطعتين للخصم في وقت واحد${if (sqStr.isNotBlank()) " من مربع $sqStr" else ""}!"
            CoachingLevel.INTERMEDIATE -> "شوكة تكتيكية${if (bestSan != null) " عبر $bestSan" else ""}: قطعة واحدة تهدد هدفين مهمين في اللحظة نفسها."
            CoachingLevel.ADVANCED, CoachingLevel.EXPERT -> "هندسة الشوكة${if (sqStr.isNotBlank()) " على $sqStr" else ""}${if (bestSan != null) " ($bestSan)" else ""} تفرض ربحًا ماديًا لاستحالة حماية الهدفين معًا."
        }
    }
}
