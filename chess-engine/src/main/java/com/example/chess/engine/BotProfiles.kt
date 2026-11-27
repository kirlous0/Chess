package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import kotlin.math.abs
import kotlin.random.Random

object BotProfiles {
    val PRESET_BOTS: List<BotProfile> = listOf(
        BotProfile("bot_250", "Zayd (Novice)", "زيد (مبتدئ جدًا)", 250, BotStyle.BEGINNER_RANDOM),
        BotProfile("bot_600", "Layla (Casual)", "ليلى (مبتدئ)", 600, BotStyle.HUMAN_LIKE),
        BotProfile("bot_1000", "Tariq (Club)", "طارق (متوسط منخفض)", 1000, BotStyle.AGGRESSIVE),
        BotProfile("bot_1400", "Nadia (Intermediate)", "نادية (متوسط)", 1400, BotStyle.POSITIONAL),
        BotProfile("bot_1800", "Karim (Advanced)", "كريم (متقدم)", 1800, BotStyle.TACTICAL),
        BotProfile("bot_2200", "Salma (Expert)", "سلمى (خبير)", 2200, BotStyle.ENDGAME),
        BotProfile("bot_2600", "Al-Mansoor (Master)", "المنصور (ماستر)", 2600, BotStyle.OPENING),
        BotProfile("bot_3000", "Rukn Grandmaster", "أستاذ ركن الأعظم", 3000, BotStyle.BALANCED),
        BotProfile("bot_adaptive", "Adaptive Mentor", "الخصم المتكيف", 1200, BotStyle.ADAPTIVE)
    )

    fun tierLabel(elo: Int, isArabic: Boolean): String = when {
        elo < 400 -> if (isArabic) "مبتدئ جدًا (100–400)" else "Novice (100–400)"
        elo < 800 -> if (isArabic) "مبتدئ (400–800)" else "Beginner (400–800)"
        elo < 1200 -> if (isArabic) "متوسط منخفض (800–1200)" else "Lower Intermediate (800–1200)"
        elo < 1600 -> if (isArabic) "متوسط (1200–1600)" else "Intermediate (1200–1600)"
        elo < 2000 -> if (isArabic) "متقدم (1600–2000)" else "Advanced (1600–2000)"
        elo < 2400 -> if (isArabic) "خبير (2000–2400)" else "Expert (2000–2400)"
        elo < 2800 -> if (isArabic) "ماستر (2400–2800)" else "Master (2400–2800)"
        else -> if (isArabic) "محرك احترافي (2800–3200)" else "Pro Engine Tier (2800–3200)"
    }

    data class StrengthParams(
        val searchDepth: Int,
        val multiPv: Int,
        val timeBudgetMs: Long,
        val maxEvalDropCp: Int,
        val tacticalOversightRate: Double,
        val openingBookDepth: Int
    )

    fun mapEloToStrengthParams(targetElo: Int, style: BotStyle): StrengthParams {
        val elo = targetElo.coerceIn(100, 3200)
        val base = when {
            elo < 400 -> StrengthParams(searchDepth = 1, multiPv = 8, timeBudgetMs = 150, maxEvalDropCp = 380, tacticalOversightRate = 0.42, openingBookDepth = 1)
            elo < 800 -> StrengthParams(searchDepth = 1, multiPv = 6, timeBudgetMs = 220, maxEvalDropCp = 240, tacticalOversightRate = 0.28, openingBookDepth = 2)
            elo < 1200 -> StrengthParams(searchDepth = 2, multiPv = 5, timeBudgetMs = 350, maxEvalDropCp = 140, tacticalOversightRate = 0.16, openingBookDepth = 4)
            elo < 1600 -> StrengthParams(searchDepth = 3, multiPv = 4, timeBudgetMs = 550, maxEvalDropCp = 80, tacticalOversightRate = 0.08, openingBookDepth = 6)
            elo < 2000 -> StrengthParams(searchDepth = 4, multiPv = 3, timeBudgetMs = 800, maxEvalDropCp = 40, tacticalOversightRate = 0.03, openingBookDepth = 8)
            elo < 2400 -> StrengthParams(searchDepth = 5, multiPv = 2, timeBudgetMs = 1200, maxEvalDropCp = 18, tacticalOversightRate = 0.01, openingBookDepth = 10)
            elo < 2800 -> StrengthParams(searchDepth = 6, multiPv = 1, timeBudgetMs = 1800, maxEvalDropCp = 5, tacticalOversightRate = 0.0, openingBookDepth = 12)
            else -> StrengthParams(searchDepth = 7, multiPv = 1, timeBudgetMs = 2600, maxEvalDropCp = 0, tacticalOversightRate = 0.0, openingBookDepth = 14)
        }
        return when (style) {
            BotStyle.OPENING -> base.copy(openingBookDepth = base.openingBookDepth + 4)
            BotStyle.TACTICAL -> base.copy(tacticalOversightRate = (base.tacticalOversightRate * 0.5))
            else -> base
        }
    }

    /**
     * Selects a move calibrated to Elo + BotStyle.
     * Low Elo bots do NOT pick random legal moves; they evaluate candidate moves, occasionally
     * overlook deeper tactics or choose plausible developing/capturing moves within their window.
     */
    fun selectBotMove(
        engine: ChessEngine,
        position: ChessPosition,
        targetElo: Int,
        style: BotStyle,
        baseConfig: EngineConfig,
        bookMove: Move? = null,
        plyCount: Int = 0,
        random: Random = Random.Default
    ): Pair<Move, EngineAnalysis> {
        val params = mapEloToStrengthParams(targetElo, style)

        // Use local opening book if within style's theory depth
        if (bookMove != null && plyCount < params.openingBookDepth && random.nextDouble() < 0.85) {
            val quickAnalysis = engine.analyze(
                position,
                baseConfig.copy(maxDepth = 2, timeLimitMs = 120L, multiPv = 1),
                style
            )
            return bookMove to quickAnalysis
        }

        val analysis = engine.analyze(
            position,
            baseConfig.copy(
                maxDepth = params.searchDepth,
                multiPv = params.multiPv,
                timeLimitMs = params.timeBudgetMs
            ),
            style
        )

        val lines = analysis.lines
        if (lines.isEmpty()) {
            val legal = MoveGenerator.generateLegalMoves(position)
            return legal.first() to analysis
        }

        // High strength: always play best move (unless tiny variance in Human-like)
        if (params.maxEvalDropCp == 0 || lines.size == 1) {
            return lines.first().bestMove to analysis
        }

        val sideSign = if (position.sideToMove == PieceColor.WHITE) 1 else -1
        val bestScoreFromBotPov = lines.first().centipawns * sideSign

        // If forced mate is right on the board and Elo >= 900, take the mate!
        if (lines.first().mateIn != null && targetElo >= 900) {
            return lines.first().bestMove to analysis
        }

        // Human-like novice oversight: if tacticalOversightRate triggers, pick a plausible suboptimal candidate
        val triggerOversight = random.nextDouble() < params.tacticalOversightRate
        val allowedDrop = if (triggerOversight) params.maxEvalDropCp else (params.maxEvalDropCp / 3)

        val candidates = lines.filter { line ->
            val scoreFromPov = line.centipawns * sideSign
            (bestScoreFromBotPov - scoreFromPov) <= allowedDrop
        }.ifEmpty { listOf(lines.first()) }

        // Weight candidates toward better moves (exponentially favoring higher-ranked lines)
        val chosen = if (candidates.size == 1) {
            candidates.first()
        } else {
            // Novice prefers captures/checks even when slightly inaccurate (natural beginner pattern)
            if (targetElo < 800 && triggerOversight) {
                val activeMoves = candidates.filter { it.bestMove.isCapture || it.pvSan.firstOrNull()?.contains("+") == true }
                if (activeMoves.isNotEmpty() && random.nextDouble() < 0.6) {
                    activeMoves.random(random)
                } else {
                    candidates[random.nextInt(candidates.size)]
                }
            } else {
                // Soft preference for top lines
                val weights = candidates.indices.map { idx -> 1.0 / (idx + 1.0) }
                val total = weights.sum()
                var r = random.nextDouble() * total
                var pick = candidates.first()
                for (i in candidates.indices) {
                    r -= weights[i]
                    if (r <= 0.0) {
                        pick = candidates[i]
                        break
                    }
                }
                pick
            }
        }

        return chosen.bestMove to analysis
    }
}
