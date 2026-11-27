package com.example.chess.engine

import com.example.chess.core.Move
import kotlin.math.exp

data class WdlProbability(
    val win: Double,
    val draw: Double,
    val loss: Double
) {
    companion object {
        fun fromCentipawns(cp: Int, mateIn: Int? = null): WdlProbability {
            if (mateIn != null) {
                return if (mateIn > 0) WdlProbability(1.0, 0.0, 0.0) else WdlProbability(0.0, 0.0, 1.0)
            }
            // Calibrated logistic WDL curve
            val absCp = kotlin.math.abs(cp).toDouble()
            val expected = 1.0 / (1.0 + exp(-cp / 145.0))
            // Draw probability peaks around 0 cp (~35%) and tapers smoothly as eval widens
            val draw = (0.36 * exp(-(absCp * absCp) / (2.0 * 180.0 * 180.0))).coerceIn(0.02, 0.45)
            val win = (expected - draw * 0.5).coerceIn(0.0, 1.0 - draw)
            val loss = (1.0 - win - draw).coerceIn(0.0, 1.0)
            return WdlProbability(win, draw, loss)
        }
    }
}

data class EngineLine(
    val multiPvRank: Int,
    val bestMove: Move,
    val pvMoves: List<Move>,
    val pvSan: List<String>,
    val centipawns: Int, // From White's perspective!
    val mateIn: Int? = null, // Positive = White mates, Negative = Black mates
    val depth: Int,
    val nodes: Long,
    val wdl: WdlProbability
) {
    fun formatEval(): String {
        if (mateIn != null) {
            return if (mateIn > 0) "M$mateIn" else "-M${kotlin.math.abs(mateIn)}"
        }
        val pawns = centipawns / 100.0
        return if (pawns >= 0) String.format("+%.2f", pawns) else String.format("%.2f", pawns)
    }
}

data class EngineAnalysis(
    val lines: List<EngineLine>,
    val depthReached: Int,
    val nodesSearched: Long,
    val elapsedMs: Long,
    val engineName: String = "Rukn Bitboard Engine v1.0"
) {
    val bestLine: EngineLine? get() = lines.firstOrNull()
    val bestMove: Move? get() = bestLine?.bestMove
    val centipawnsWhite: Int get() = bestLine?.centipawns ?: 0
    val mateInWhite: Int? get() = bestLine?.mateIn
    val wdlWhite: WdlProbability get() = bestLine?.wdl ?: WdlProbability.fromCentipawns(0)
}

enum class PerformanceMode(val labelEn: String, val labelAr: String) {
    LOW_POWER("Low Power", "توفير الطاقة"),
    BALANCED("Balanced", "متوازن"),
    HIGH_PERFORMANCE("High Performance", "أداء عالٍ")
}

data class EngineConfig(
    val maxDepth: Int = 6,
    val timeLimitMs: Long = 1200L,
    val multiPv: Int = 1,
    val hashMb: Int = 16,
    val threads: Int = 1,
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED
)

enum class BotStyle(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val descEn: String,
    val descAr: String
) {
    AGGRESSIVE("aggressive", "Aggressive Attacker", "مهاجم شرس", "Prioritizes king attacks, open lines, and initiative.", "يفضل الهجوم على الملك والخطوط المفتوحة والمبادرة."),
    DEFENSIVE("defensive", "Defensive Player", "لاعب دفاعي", "Prioritizes king safety, solid pawn chains, and prophylaxis.", "يركز على أمان الملك وتماسك الهيكل البيدقي."),
    POSITIONAL("positional", "Positional Player", "لاعب استراتيجي", "Targets weak squares, outposts, and the bishop pair.", "يستهدف المربعات الضعيفة ونقاط الارتكاز وزوج الفيلة."),
    TACTICAL("tactical", "Tactical Master", "أستاذ التكتيك", "Sharp calculation seeking forks, pins, and combinations.", "حساب دقيق يبحث عن الشوكات والتثبيت والتركيبات."),
    ENDGAME("endgame", "Endgame Specialist", "خبير النهايات", "Guides games toward favorable endgames and passed pawns.", "يوجه اللعب نحو نهايات رابحة وبيادق سالكة."),
    OPENING("opening", "Opening Specialist", "خبير الافتتاحيات", "Follows classical opening theory deeply before diverging.", "يلتزم بنظرية الافتتاحيات الكلاسيكية بدقة."),
    BALANCED("balanced", "Balanced Player", "لاعب متوازن", "Well-rounded universal grandmaster style.", "أسلوب شامل ومتوازن في كل مراحل اللعب."),
    ADAPTIVE("adaptive", "Adaptive Opponent", "خصم متكيف", "Adjusts strength dynamically to match your performance.", "يتكيف تدريجيًا مع مستواك وأخطائك."),
    BEGINNER_RANDOM("beginner", "Randomized Beginner", "مبتدئ متقلب", "Plays natural novice moves with occasional tactical oversights.", "يلعب نقلات مبتدئين طبيعية مع هفوات تكتيكية واقعية."),
    HUMAN_LIKE("human", "Human-like Opponent", "أسلوب بشري", "Simulates human time management and natural positional choices.", "يحاكي التفكير البشري وتفاوت الدقة تحت الضغط.")
}

enum class RatingBadgeType(val labelEn: String, val labelAr: String) {
    TARGET_STRENGTH("Target Strength", "القوة المستهدفة"),
    ESTIMATED_RATING("Estimated Rating", "التقييم التقديري"),
    VERIFIED_RATING("Verified Rating", "تقييم مُعايَر")
}

data class BotProfile(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val targetElo: Int,
    val style: BotStyle,
    val ratingBadge: RatingBadgeType = RatingBadgeType.TARGET_STRENGTH,
    val verifiedElo: Int? = null,
    val confidenceMargin: Int? = null
)
