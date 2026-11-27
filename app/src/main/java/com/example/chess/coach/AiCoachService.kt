package com.example.chess.coach

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.chess.classification.ClassifiedMove
import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineAnalysis
import com.example.chess.engine.EngineConfig
import com.example.chess.localai.CoachingLevel
import com.example.chess.localai.LocalInferenceEngine
import com.example.chess.localai.LocalModelStatus
import java.io.File
import java.util.Locale

data class CoachChatMessage(
    val isFromCoach: Boolean,
    val text: String,
    val suggestedMove: Move? = null,
    val suggestedLineSan: List<String> = emptyList()
)

class OfflineVoiceCoach(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speak(text: String, isArabic: Boolean) {
        val engine = tts ?: return
        if (!ready) return
        val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.US
        engine.language = locale
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rukn_coach_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

class AiCoachService(
    private val engine: ChessEngine,
    modelsDir: File? = null
) {
    private val inference = LocalInferenceEngine(modelsDir)

    fun getLocalModelStatus(): LocalModelStatus = inference.inspectLocalModelStatus()

    fun explainLastMove(
        classified: ClassifiedMove,
        positionBefore: ChessPosition,
        positionAfter: ChessPosition,
        level: CoachingLevel,
        isArabic: Boolean
    ): CoachChatMessage {
        val knowledge = TacticalKnowledgeSystem.analyzePosition(positionBefore, positionAfter, classified.move)
        val analysis = engine.analyze(positionAfter, EngineConfig(maxDepth = 4, timeLimitMs = 450L, multiPv = 1))
        val text = inference.generateMoveCoaching(classified, knowledge, analysis, level, isArabic)
        return CoachChatMessage(
            isFromCoach = true,
            text = text,
            suggestedMove = classified.bestMoveBefore,
            suggestedLineSan = analysis.bestLine?.pvSan ?: emptyList()
        )
    }

    fun getHint(position: ChessPosition, isArabic: Boolean): CoachChatMessage {
        val analysis = engine.analyze(position, EngineConfig(maxDepth = 5, timeLimitMs = 600L, multiPv = 1))
        val best = analysis.bestMove ?: return CoachChatMessage(true, if (isArabic) "لا توجد نقلات قانونية." else "No legal moves.")
        val piece = position.pieceAt(best.from)
        val next = position.applyMove(best)
        val knowledge = TacticalKnowledgeSystem.analyzePosition(position, next, best)

        val pieceNameEn = piece?.type?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Piece"
        val pieceNameAr = when (piece?.type) {
            com.example.chess.core.PieceType.PAWN -> "بيدق"
            com.example.chess.core.PieceType.KNIGHT -> "حصان"
            com.example.chess.core.PieceType.BISHOP -> "فيل"
            com.example.chess.core.PieceType.ROOK -> "رخ"
            com.example.chess.core.PieceType.QUEEN -> "وزير"
            com.example.chess.core.PieceType.KING -> "ملك"
            null -> "قطعة"
        }
        val themeHint = knowledge.detectedThemes.firstOrNull()
        val text = if (isArabic) {
            "تلميح: حرّك ال$pieceNameAr من المربع ${best.from.toAlgebraic()}" +
                (if (themeHint != null) " بحثًا عن فكرة (${themeHint.nameAr})." else " لتحسين تنسيق قطعك.")
        } else {
            "Hint: Consider moving your $pieceNameEn from ${best.from.toAlgebraic()}" +
                (if (themeHint != null) " to exploit a ${themeHint.nameEn}." else " to strengthen your position.")
        }
        return CoachChatMessage(isFromCoach = true, text = text)
    }

    fun showBestMove(position: ChessPosition, isArabic: Boolean): CoachChatMessage {
        val analysis = engine.analyze(position, EngineConfig(maxDepth = 5, timeLimitMs = 700L, multiPv = 1))
        val line = analysis.bestLine ?: return CoachChatMessage(true, if (isArabic) "انتهت المباراة." else "Game finished.")
        val san = line.pvSan.firstOrNull() ?: line.bestMove.toUci()
        val pv = line.pvSan.take(4).joinToString(" ")
        val text = if (isArabic) {
            "أفضل نقلة هي $san (التقييم: ${line.formatEval()}). الخط المقترح: $pv"
        } else {
            "Best move: $san (Eval: ${line.formatEval()}). Continuation: $pv"
        }
        return CoachChatMessage(
            isFromCoach = true,
            text = text,
            suggestedMove = line.bestMove,
            suggestedLineSan = line.pvSan
        )
    }

    fun findThreat(position: ChessPosition, isArabic: Boolean): CoachChatMessage {
        // Evaluate what opponent threatens if current player makes a null pass
        if (MoveGenerator.isInCheck(position, position.sideToMove)) {
            return CoachChatMessage(
                isFromCoach = true,
                text = if (isArabic) "ملكك في حالة كش الآن! يجب معالجة التهديد فورًا." else "Your king is in check right now! You must resolve the check immediately."
            )
        }
        val oppPos = position.makeNullMove()
        val oppAnalysis = engine.analyze(oppPos, EngineConfig(maxDepth = 4, timeLimitMs = 500L, multiPv = 1))
        val oppBest = oppAnalysis.bestLine
        val san = oppBest?.pvSan?.firstOrNull()
        val evalStr = oppBest?.formatEval() ?: "0.00"
        val text = if (san != null) {
            if (isArabic) "تهديد الخصم الرئيسي حاليًا هو $san (تقييم الوضع بعده: $evalStr)."
            else "Opponent's main threat if left unchecked is $san (Eval: $evalStr)."
        } else {
            if (isArabic) "لا يوجد تهديد تكتيكي مباشر حاليًا." else "No immediate tactical threat detected."
        }
        return CoachChatMessage(
            isFromCoach = true,
            text = text,
            suggestedMove = oppBest?.bestMove,
            suggestedLineSan = oppBest?.pvSan ?: emptyList()
        )
    }

    fun evaluateWhatIf(position: ChessPosition, candidateInput: String, isArabic: Boolean): CoachChatMessage {
        val trimmed = candidateInput.trim()
        val move = SanCodec.parseSan(position, trimmed) ?: MoveGenerator.findLegalMove(position, trimmed)
        if (move == null) {
            return CoachChatMessage(
                isFromCoach = true,
                text = if (isArabic) "لم أتعرف على النقلة '$trimmed'. اكتبها مثل Nf3 أو e4 أو e2e4." else "Couldn't parse '$trimmed' as a legal move. Try notation like Nf3, e4, or e2e4."
            )
        }
        val san = SanCodec.toSan(position, move)
        val bestAnalysis = engine.analyze(position, EngineConfig(maxDepth = 4, timeLimitMs = 450L, multiPv = 1))
        val after = position.applyMove(move)
        val afterAnalysis = engine.analyze(after, EngineConfig(maxDepth = 4, timeLimitMs = 450L, multiPv = 1))
        val bestSan = bestAnalysis.bestLine?.pvSan?.firstOrNull() ?: "-"
        val replySan = afterAnalysis.bestLine?.pvSan?.firstOrNull() ?: "-"
        val text = if (isArabic) {
            "لو لعبت $san، فالتقييم يصبح ${afterAnalysis.bestLine?.formatEval() ?: "0.00"}، وأقوى رد للخصم هو $replySan. (الأفضل في الموقف هو $bestSan)."
        } else {
            "If you play $san, the evaluation becomes ${afterAnalysis.bestLine?.formatEval() ?: "0.00"} and the strongest reply is $replySan. (Engine's top choice was $bestSan)."
        }
        return CoachChatMessage(
            isFromCoach = true,
            text = text,
            suggestedMove = move,
            suggestedLineSan = afterAnalysis.bestLine?.pvSan ?: emptyList()
        )
    }

    fun analyzeFullPosition(position: ChessPosition, isArabic: Boolean): CoachChatMessage {
        val analysis = engine.analyze(position, EngineConfig(maxDepth = 5, timeLimitMs = 700L, multiPv = 2))
        val knowledge = TacticalKnowledgeSystem.analyzePosition(null, position, null)
        val summary = inference.generatePositionSummary(knowledge, analysis, isArabic)
        return CoachChatMessage(
            isFromCoach = true,
            text = summary,
            suggestedMove = analysis.bestMove,
            suggestedLineSan = analysis.bestLine?.pvSan ?: emptyList()
        )
    }

    fun answerFreeQuestion(position: ChessPosition, question: String, isArabic: Boolean): CoachChatMessage {
        val q = question.lowercase()
        // If user mentions a move like "Nf3" or "e4" with "what if" / "ماذا لو"
        val moveCandidate = Regex("""\b([KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](=[QRBN])?|O-O-O|O-O)\b""")
            .find(question)?.value
        if (moveCandidate != null && (q.contains("what if") || q.contains("لو") || q.contains("لماذا") || q.contains("why"))) {
            if (SanCodec.parseSan(position, moveCandidate) != null) {
                return evaluateWhatIf(position, moveCandidate, isArabic)
            }
        }
        return when {
            q.contains("threat") || q.contains("تهديد") || q.contains("danger") || q.contains("خطر") ->
                findThreat(position, isArabic)
            q.contains("best") || q.contains("أفضل") || q.contains("play") || q.contains("العب") ->
                showBestMove(position, isArabic)
            q.contains("hint") || q.contains("تلميح") || q.contains("help") || q.contains("ساعد") ->
                getHint(position, isArabic)
            else -> analyzeFullPosition(position, isArabic)
        }
    }
}
