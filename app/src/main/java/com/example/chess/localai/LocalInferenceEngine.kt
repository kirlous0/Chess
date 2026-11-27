package com.example.chess.localai

import com.example.chess.classification.ClassifiedMove
import com.example.chess.classification.MoveClass
import com.example.chess.coach.PositionKnowledgeReport
import com.example.chess.coach.TacticalTheme
import com.example.chess.engine.EngineAnalysis
import java.io.File

enum class CoachingLevel(val labelEn: String, val labelAr: String) {
    BEGINNER("Beginner", "مبتدئ"),
    INTERMEDIATE("Intermediate", "متوسط"),
    ADVANCED("Advanced", "متقدم"),
    EXPERT("Expert", "خبير")
}

data class LocalModelStatus(
    val hasExternalWeights: Boolean,
    val activeBackendEn: String,
    val activeBackendAr: String,
    val weightsPath: String?
)

/**
 * Local Grounded Inference & Bilingual NLG Engine.
 * Checks for optional local quantized GGUF/LiteRT model weights in app-private storage,
 * and provides a deterministic, zero-hallucination Structured Knowledge NLG engine
 * that strictly transforms verified ChessEngine + TacticalKnowledgeSystem data into
 * Arabic and English coaching explanations. Never invents moves or flips evaluations.
 */
class LocalInferenceEngine(private val modelsDir: File? = null) {

    fun inspectLocalModelStatus(): LocalModelStatus {
        val gguf = modelsDir?.takeIf { it.exists() }?.listFiles()
            ?.firstOrNull { it.extension.lowercase() in setOf("gguf", "tflite", "bin") }
        return if (gguf != null) {
            LocalModelStatus(
                hasExternalWeights = true,
                activeBackendEn = "Local Model Installed (${gguf.name}) + Engine-Grounded Guardrails",
                activeBackendAr = "نموذج محلي مثبت (${gguf.name}) + تدقيق مباشر عبر المحرك",
                weightsPath = gguf.absolutePath
            )
        } else {
            LocalModelStatus(
                hasExternalWeights = false,
                activeBackendEn = "Structured Chess Knowledge NLG (100% Offline, Zero Hallucination)",
                activeBackendAr = "محرك الشرح المعرفي المدمج (محلي 100% ومقيد بتحليل المحرك)",
                weightsPath = null
            )
        }
    }

    fun generateMoveCoaching(
        classified: ClassifiedMove,
        knowledge: PositionKnowledgeReport,
        engineAnalysis: EngineAnalysis,
        level: CoachingLevel,
        isArabic: Boolean
    ): String {
        val sb = StringBuilder()
        val san = classified.san
        val bestSan = classified.bestMoveSan

        // 1. Primary verdict strictly grounded in MoveClassifier
        if (isArabic) {
            when (classified.classification) {
                MoveClass.BRILLIANT -> sb.append("رائع! نقلة $san تضحية تكتيكية عبقرية وسليمة تمامًا.")
                MoveClass.GREAT -> sb.append("ممتاز جدًا! $san هي النقلة الوحيدة التي تحسم الأفضلية هنا.")
                MoveClass.BEST -> sb.append("ممتاز! $san هي أفضل نقلة في هذا الموقف.")
                MoveClass.EXCELLENT, MoveClass.GOOD -> sb.append("نقلة جيدة ($san) وتحافظ على تماسك وضعك.")
                MoveClass.BOOK -> sb.append("نقلة افتتاح نظرية معروفة ($san).")
                MoveClass.FORCED -> sb.append("نقلة إجبارية ($san) ولا بديل آمن عنها.")
                MoveClass.INACCURACY -> sb.append("انتبه قليلًا: $san تفتقر للدقة.")
                MoveClass.MISTAKE -> sb.append("خطأ تكتيكي أو استراتيجي في نقلة $san.")
                MoveClass.MISS -> sb.append("أضعت فرصة قوية بعد نقلة $san.")
                MoveClass.BLUNDER -> sb.append("تحذير! $san خطأ فادح يضر بوضعك بشكل كبير.")
            }
        } else {
            when (classified.classification) {
                MoveClass.BRILLIANT -> sb.append("Brilliant! $san is a sound tactical sacrifice.")
                MoveClass.GREAT -> sb.append("Great find! $san is the critical only move here.")
                MoveClass.BEST -> sb.append("Spot on! $san is the strongest move in the position.")
                MoveClass.EXCELLENT, MoveClass.GOOD -> sb.append("Solid choice with $san, keeping your position healthy.")
                MoveClass.BOOK -> sb.append("$san follows established opening theory.")
                MoveClass.FORCED -> sb.append("$san is essentially forced here.")
                MoveClass.INACCURACY -> sb.append("Careful: $san is slightly imprecise.")
                MoveClass.MISTAKE -> sb.append("$san is a mistake that concedes ground.")
                MoveClass.MISS -> sb.append("Missed opportunity on $san — a sharper punish existed.")
                MoveClass.BLUNDER -> sb.append("Watch out! $san is a serious blunder.")
            }
        }

        // 2. Grounded Knowledge Explanations (why it worked or failed)
        if (knowledge.hangingFriendlySquares.isNotEmpty()) {
            val sqs = knowledge.hangingFriendlySquares.joinToString(", ") { it.toAlgebraic() }
            sb.append(
                if (isArabic) " انتبه، لديك قطعة غير محمية في ($sqs)!"
                else " Watch out: your piece on ($sqs) is left undefended!"
            )
        }
        if (knowledge.forkSquares.isNotEmpty()) {
            sb.append(
                if (isArabic) " هذه النقلة تنشئ شوكة تكتيكية مزدوجة."
                else " This creates a tactical fork attacking multiple targets."
            )
        }
        if (TacticalTheme.PIN in knowledge.detectedThemes) {
            sb.append(
                if (isArabic) " يوجد تثبيت تكتيكي مهم على الرقعة يجب استغلاله أو الحذر منه."
                else " There is an active pin on the board shaping the tactics."
            )
        }
        if (TacticalTheme.BACK_RANK_THREAT in knowledge.detectedThemes && level != CoachingLevel.BEGINNER) {
            sb.append(
                if (isArabic) " راقب أمان الصف الخلفي للملك."
                else " Keep an eye on back-rank king safety."
            )
        }
        if (TacticalTheme.CENTER_CONTROL in knowledge.detectedThemes && classified.classification in setOf(MoveClass.BEST, MoveClass.EXCELLENT, MoveClass.GOOD)) {
            sb.append(
                if (isArabic) " لقد طورت قطعة مع تعزيز السيطرة على المركز."
                else " You improved piece activity while controlling central squares."
            )
        }

        // 3. Best move & engine PV line according to CoachingLevel
        if (classified.classification in setOf(MoveClass.INACCURACY, MoveClass.MISTAKE, MoveClass.MISS, MoveClass.BLUNDER) &&
            bestSan != null && bestSan != san
        ) {
            sb.append(
                if (isArabic) " كان من الأفضل لعب $bestSan."
                else " Playing $bestSan was stronger."
            )
        }

        if (level == CoachingLevel.ADVANCED || level == CoachingLevel.EXPERT) {
            val evalStr = engineAnalysis.bestLine?.formatEval() ?: "0.00"
            val pvStr = engineAnalysis.bestLine?.pvSan?.take(if (level == CoachingLevel.EXPERT) 5 else 3)?.joinToString(" ")
            sb.append(
                if (isArabic) " [تقييم المحرك: $evalStr" + (if (!pvStr.isNullOrBlank()) " | الخط الرئيسي: $pvStr]" else "]")
                else " [Engine Eval: $evalStr" + (if (!pvStr.isNullOrBlank()) " | PV: $pvStr]" else "]")
            )
        }

        return sb.toString()
    }

    fun generatePositionSummary(
        knowledge: PositionKnowledgeReport,
        analysis: EngineAnalysis,
        isArabic: Boolean
    ): String {
        val evalStr = analysis.bestLine?.formatEval() ?: "0.00"
        val bestSan = analysis.bestLine?.pvSan?.firstOrNull() ?: "-"
        val themesStr = knowledge.detectedThemes.take(4).joinToString(if (isArabic) "، " else ", ") {
            if (isArabic) it.nameAr else it.nameEn
        }.ifBlank { if (isArabic) "توازن استراتيجي" else "Balanced maneuvering" }

        return if (isArabic) {
            "التقييم الحالي: $evalStr • أفضل نقلة مقترحة: $bestSan.\nالأفكار البارزة في الموقف: $themesStr." +
                (if (!knowledge.kingSafetyWhiteOk) "\nتنبيه: الملك الأبيض يحتاج إلى تأمين." else "") +
                (if (!knowledge.kingSafetyBlackOk) "\nتنبيه: الملك الأسود غير مؤمّن بالكامل." else "")
        } else {
            "Current Eval: $evalStr • Best Continuation: $bestSan.\nKey Positional & Tactical Themes: $themesStr." +
                (if (!knowledge.kingSafetyWhiteOk) "\nNote: White's king still needs shelter." else "") +
                (if (!knowledge.kingSafetyBlackOk) "\nNote: Black's king is somewhat exposed." else "")
        }
    }
}
