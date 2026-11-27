package com.example.chess.puzzles

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineConfig
import java.util.Calendar
import kotlin.random.Random

enum class PuzzleCategory(val labelEn: String, val labelAr: String) {
    MATE_IN_1("Mate in 1", "كش مات في نقلة"),
    MATE_IN_2("Mate in 2", "كش مات في نقلتين"),
    MATE_IN_3("Mate in 3", "كش مات في 3 نقلات"),
    MATE_IN_4_PLUS("Mate in 4+", "كش مات في 4+ نقلات"),
    FORK("Fork", "شوكة"),
    PIN("Pin", "تثبيت"),
    SKEWER("Skewer", "اختراق / سيخ"),
    DISCOVERED_ATTACK("Discovered Attack", "هجوم مكشوف"),
    DEFLECTION("Deflection", "تشتيت المدافع"),
    ATTRACTION("Attraction", "جذب الملك"),
    SACRIFICE("Sacrifice", "تضحية"),
    DEFENSIVE_TACTICS("Defensive Tactics", "تكتيك دفاعي"),
    ENDGAME_PUZZLES("Endgame Puzzles", "ألغاز النهايات"),
    POSITIONAL_PUZZLES("Positional Puzzles", "ألغاز استراتيجية"),
    ADVANCED_COMBINATIONS("Advanced Combinations", "تركيبات متقدمة")
}

data class ChessPuzzle(
    val id: String,
    val fen: String,
    val solutionSan: List<String>,
    val category: PuzzleCategory,
    val rating: Int,
    val xpReward: Int,
    val titleEn: String,
    val titleAr: String,
    val explanationEn: String,
    val explanationAr: String,
    val sourceAttribution: String = "Rukn Chess Original Curated Offline Collection (CC0 / Public Domain Motifs)"
) {
    fun progressiveHint(stepIndex: Int, level: Int, isArabic: Boolean): String {
        val pos = runCatching {
            var p = FenCodec.parse(fen)
            for (i in 0 until stepIndex.coerceAtMost(solutionSan.size)) {
                val m = SanCodec.parseSan(p, solutionSan[i]) ?: break
                p = p.applyMove(m)
            }
            p
        }.getOrNull() ?: return ""

        val targetSan = solutionSan.getOrNull(stepIndex) ?: return ""
        val move = SanCodec.parseSan(pos, targetSan) ?: return ""
        val piece = pos.pieceAt(move.from)

        return when (level) {
            1 -> if (isArabic) "تلميح 1: الفكرة تنتمي إلى (${category.labelAr})." else "Hint 1: Look for a ${category.labelEn} motif."
            2 -> if (isArabic) "تلميح 2: حرّك القطعة الموجودة في المربع ${move.from.toAlgebraic()}." else "Hint 2: Move the ${piece?.type?.name?.lowercase() ?: "piece"} on ${move.from.toAlgebraic()}."
            else -> if (isArabic) "تلميح 3: النقلة الصحيحة هي $targetSan." else "Hint 3: The winning move is $targetSan."
        }
    }
}

object PuzzleCatalog {
    val puzzles: List<ChessPuzzle> = listOf(
        // Mate in 1
        ChessPuzzle(
            "pz_m1_1", "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", listOf("Re8#"),
            PuzzleCategory.MATE_IN_1, 650, 15, "Back Rank Strike", "ضربة الصف الخلفي",
            "Black's pawns block the king on g8, leaving the 8th rank fatally exposed to Re8#.",
            "بيادق الأسود تحبس الملك في g8، مما يترك الصف الثامن مكشوفًا أمام Re8#."
        ),
        ChessPuzzle(
            "pz_m1_2", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", listOf("Qxf7#"),
            PuzzleCategory.MATE_IN_1, 550, 15, "Scholar's Finale", "نهاية نابليون",
            "Both the queen and bishop coordinate on f7 for immediate checkmate.",
            "تتعاون الوزيرة والفيل على مربع f7 لتنفيذ كش مات فوري."
        ),
        // Mate in 2
        ChessPuzzle(
            "pz_m2_1", "r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 10", listOf("Nf6+", "gxf6", "Bxf7#"),
            PuzzleCategory.MATE_IN_2, 1350, 30, "Légal's Legacy", "إرث ليغال",
            "1.Nf6+ forces 1...gxf6, allowing 2.Bxf7# supported by the e5 knight.",
            "تجبر نقلة 1.Nf6+ الخصم على 1...gxf6، لتنفذ 2.Bxf7# بدعم حصان e5."
        ),
        ChessPuzzle(
            "pz_m2_2", "5rk1/5ppp/8/8/8/3Q4/5PPP/4R1K1 w - - 0 1", listOf("Qd8", "Rxd8", "Rxd8#"),
            PuzzleCategory.MATE_IN_2, 1150, 25, "Back Rank Deflection", "تشتيت الصف الخلفي",
            "Sacrificing the queen on d8 decoys the rook away from protecting the back rank.",
            "التضحية بالوزيرة على d8 تجبر الرخ على ترك حماية الصف الخلفي."
        ),
        // Mate in 3
        ChessPuzzle(
            "pz_m3_1", "6k1/5ppp/4p3/8/8/2B5/5PPP/2Q3K1 w - - 0 1", listOf("Qc8+", "Kh7", "Qc7", "Kg8", "Qxf7#"),
            PuzzleCategory.MATE_IN_3, 1450, 40, "Diagonal & Rank Net", "شبكة الوتر والصف",
            "Coordinating the bishop on c3 and queen slices the king's escape squares.",
            "تنسيق الفيل والوزيرة يغلق مربعات هروب الملك ويفرض المات."
        ),
        // Mate in 4+
        ChessPuzzle(
            "pz_m4_1", "6k1/3R1ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", listOf("Re8+", "Kh7", "Rxf7", "Kg6", "Ree7", "Kg5", "Rxg7+"),
            PuzzleCategory.MATE_IN_4_PLUS, 1750, 55, "Pigs on the 7th", "تعاون الرخين على الصف السابع",
            "Doubled rooks on the 7th rank systematically hunt down the king.",
            "رخان متعاونان على الصف السابع يطاردان الملك بدقة حتى الإماتة."
        ),
        // Fork
        ChessPuzzle(
            "pz_fork_1", "r1bqkb1r/pppp1ppp/2n5/4p3/4P3/3P1N2/PPP2PPP/RNBQKB1R w KQkq - 0 4", listOf("Nxe5"),
            PuzzleCategory.FORK, 850, 20, "Central Fork Setup", "انتزاع البيدق المركزي",
            "Capturing e5 exploits the undefended tactical tension in the center.",
            "أخذ بيدق e5 يستغل التوتر المركزي غير المحمي."
        ),
        ChessPuzzle(
            "pz_fork_2", "4r1k1/pp3ppp/8/3N4/8/8/PP3PPP/4R1K1 w - - 0 1", listOf("Ne7+", "Kf8", "Nxc8"),
            PuzzleCategory.FORK, 1050, 25, "Royal Knight Fork", "شوكة الحصان الملكية",
            "Check on e7 forks the king and targets the back rank.",
            "كش الحصان على e7 يربح تفوقًا حاسمًا بشوكة أو ضغط خلفي."
        ),
        // Pin
        ChessPuzzle(
            "pz_pin_1", "r1bqkbnr/ppp2ppp/2np4/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 4", listOf("Bg5"),
            PuzzleCategory.PIN, 950, 20, "Absolute Queen Pin", "تثبيت الوزيرة",
            "Pinning a piece against the queen or king paralyzes the defender.",
            "تثبيت قطعة أمام الوزيرة أو الملك يشل حركة المدافع."
        ),
        ChessPuzzle(
            "pz_pin_2", "3r2k1/5ppp/8/8/3B4/8/5PPP/3R2K1 w - - 0 1", listOf("Bf6"),
            PuzzleCategory.PIN, 1250, 30, "Cross Pin", "تثبيت متقاطع",
            "Exploiting the pin along the d-file wins decisive material.",
            "استغلال التثبيت على عمود d يربح تفوقًا ماديًا حاسمًا."
        ),
        // Skewer
        ChessPuzzle(
            "pz_skewer_1", "6k1/8/8/8/4B3/8/1q6/3R2K1 w - - 0 1", listOf("Rd8+", "Kg7", "Rb8"),
            PuzzleCategory.SKEWER, 1300, 30, "Rook Skewer", "سيخ الرخ",
            "Driving the king onto the same rank/file allows a winning skewer.",
            "دفع الملك عبر الكش يسمح بسيخ يربح الوزيرة."
        ),
        // Discovered Attack
        ChessPuzzle(
            "pz_disc_1", "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R w KQkq - 0 5", listOf("Bg5"),
            PuzzleCategory.DISCOVERED_ATTACK, 1100, 25, "Developing Pin & Discovery", "ضغط مكشوف",
            "Creating alignment on the e-file or diagonal sets up discovered threats.",
            "اصطفاف القطع على الوتر يفتح تهديدات هجوم مكشوف."
        ),
        // Deflection
        ChessPuzzle(
            "pz_defl_1", "3r2k1/5ppp/8/8/8/4Q3/5PPP/4R1K1 w - - 0 1", listOf("Qe8+", "Rxe8", "Rxe8#"),
            PuzzleCategory.DEFLECTION, 1200, 25, "Rook Deflection", "تشتيت الرخ المدافع",
            "1.Qe8+ forces Black's rook away from defending the e8 mating square.",
            "1.Qe8+ تجبر رخ الأسود على ترك دفاع مربع المات."
        ),
        // Attraction
        ChessPuzzle(
            "pz_attr_1", "5rk1/5ppp/8/8/2B5/8/5PPP/4Q1K1 w - - 0 1", listOf("Qe7"),
            PuzzleCategory.ATTRACTION, 1400, 30, "Target f7 Weakness", "مهاجمة مربع f7",
            "Coordinating heavy pieces with the c4 bishop forces decisive concessions.",
            "تنسيق القطع الثقيلة مع فيل c4 يفرض تنازلات دفاعية حاسمة."
        ),
        // Sacrifice
        ChessPuzzle(
            "pz_sac_1", "r1bq1rk1/ppp2ppp/2np1n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 w - - 0 7", listOf("Bxf7+", "Rxf7", "Ng5"),
            PuzzleCategory.SACRIFICE, 1550, 35, "f7 Breakthrough", "اختراق مربع f7",
            "Sacrificing on f7 exposes the king before jumping with Ng5.",
            "التضحية على f7 تكشف الملك تمهيدًا لقفزة Ng5 القوية."
        ),
        // Defensive Tactics
        ChessPuzzle(
            "pz_def_1", "6k1/5ppp/8/8/8/5q2/5PPP/4R1K1 w - - 0 1", listOf("Re8#"),
            PuzzleCategory.DEFENSIVE_TACTICS, 1200, 25, "Counter-Mate Defense", "الدفاع بالهجوم المضاد",
            "Instead of passively defending f2, counterattack with an immediate back-rank mate!",
            "بدلًا من الدفاع السلبي، نفذ كش مات مضادًا على الصف الخلفي فورًا!"
        ),
        // Endgame Puzzles
        ChessPuzzle(
            "pz_end_1", "8/8/8/4k3/4P3/4K3/8/8 w - - 0 1", listOf("Kd3"),
            PuzzleCategory.ENDGAME_PUZZLES, 1150, 25, "Shoulder & Opposition", "مقابلة الملوك",
            "Keeping the king in front of or alongside the pawn secures promotion.",
            "التحكم بالمربعات الحاسمة أمام البيدق يضمن الترقية."
        ),
        ChessPuzzle(
            "pz_end_2", "8/3P4/8/8/8/5k2/8/4K3 w - - 0 1", listOf("d8=Q"),
            PuzzleCategory.ENDGAME_PUZZLES, 700, 15, "Promote to Win", "ترقية البيدق السالك",
            "Promote the passed d-pawn immediately to claim decisive material.",
            "رقّ البيدق السالك فورًا لحسم النهاية."
        ),
        // Positional Puzzles
        ChessPuzzle(
            "pz_pos_1", "r1bq1rk1/pp2bppp/2n1pn2/3p4/2PP4/2N1PN2/PP2BPPP/R1BQ1RK1 w - - 0 8", listOf("cxd5"),
            PuzzleCategory.POSITIONAL_PUZZLES, 1300, 25, "Clarify Center Tension", "حسم التوتر المركزي",
            "Resolving the center at the right moment opens files for your pieces.",
            "حسم التوتر في التوقيت الصحيح يفتح الأعمدة لقطعك."
        ),
        // Advanced Combinations
        ChessPuzzle(
            "pz_adv_1", "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/2NP1N2/PPP1QPPP/R4RK1 w - - 0 10", listOf("Nd5"),
            PuzzleCategory.ADVANCED_COMBINATIONS, 1850, 50, "Central Outpost Strike", "ضربة الارتكاز المركزي",
            "Planting the knight on d5 attacks the queen and exploits the pin on f6.",
            "تثبيت الحصان في d5 يهاجم الوزيرة ويستغل التثبيت على f6."
        )
    )

    fun dailyOfflinePuzzle(): ChessPuzzle {
        val cal = Calendar.getInstance()
        val dayKey = cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)
        return puzzles[dayKey % puzzles.size]
    }
}

/**
 * Offline Tactical Puzzle Generator:
 * Given any position (including user's own critical mistakes from saved games or perturbed tactical boards),
 * uses ChessEngine MultiPV=2 to verify that there is a single clear winning tactical move
 * (bestEval - secondBestEval >= 180cp or forced mate) and constructs a playable ChessPuzzle.
 */
object PuzzleGenerator {
    fun generateFromPosition(
        engine: ChessEngine,
        position: ChessPosition,
        category: PuzzleCategory = PuzzleCategory.ADVANCED_COMBINATIONS
    ): ChessPuzzle? {
        val analysis = engine.analyze(position, EngineConfig(maxDepth = 5, timeLimitMs = 700L, multiPv = 2))
        if (analysis.lines.size < 2) return null
        val best = analysis.lines[0]
        val second = analysis.lines[1]
        val sign = if (position.sideToMove == PieceColor.WHITE) 1 else -1
        val bestCp = best.centipawns * sign
        val secondCp = second.centipawns * sign
        val gap = bestCp - secondCp
        if (best.mateIn == null && gap < 180) return null

        val lineSan = best.pvSan.take(3).ifEmpty { listOf(SanCodec.toSan(position, best.bestMove)) }
        val isMate = best.mateIn != null
        val cat = if (isMate && lineSan.size <= 1) PuzzleCategory.MATE_IN_1
        else if (isMate && lineSan.size <= 3) PuzzleCategory.MATE_IN_2
        else category

        return ChessPuzzle(
            id = "gen_${System.currentTimeMillis()}_${Random.nextInt(1000)}",
            fen = FenCodec.serialize(position),
            solutionSan = lineSan,
            category = cat,
            rating = (1100 + (gap.coerceAtMost(600) / 2)).coerceIn(900, 2200),
            xpReward = 35,
            titleEn = "Generated Tactical Challenge",
            titleAr = "تحدٍ تكتيكي مُولّد محليًا",
            explanationEn = "Verified by local engine: ${lineSan.first()} wins by ${if (isMate) "forced mate" else "+${gap / 100.0} pawns"} over alternatives.",
            explanationAr = "مُتحقق منه بالمحرك المحلي: ${lineSan.first()} تحسم الموقف بفارق واضح عن البدائل.",
            sourceAttribution = "Generated Offline by Rukn Engine Analysis"
        )
    }
}
