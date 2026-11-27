package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.ChessVariant
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.Square
import kotlin.math.abs

object Evaluation {
    // Tapered Midgame / Endgame Piece Values (PeSTO-inspired)
    private val MG_VALUE = intArrayOf(82, 337, 365, 477, 1025, 0)
    private val EG_VALUE = intArrayOf(94, 281, 297, 512, 936, 0)
    private val PHASE_WEIGHT = intArrayOf(0, 1, 1, 2, 4, 0)

    // Piece-square tables indexed from White's POV (rank 7 down to rank 0 -> flipped for index)
    private val MG_PAWN_PST = intArrayOf(
        0,   0,   0,   0,   0,   0,  0,   0,
        98, 134,  61,  95,  68, 126, 34, -11,
        -6,   7,  26,  31,  65,  56, 25, -20,
        -14,  13,   6,  21,  23,  12, 17, -23,
        -27,  -2,  -5,  12,  17,   6, 10, -25,
        -26,  -4,  -4, -10,   3,   3, 33, -12,
        -35,  -1, -20, -23, -15,  24, 38, -22,
        0,   0,   0,   0,   0,   0,  0,   0
    )

    private val EG_PAWN_PST = intArrayOf(
        0,   0,   0,   0,   0,   0,   0,   0,
        178, 173, 158, 134, 147, 132, 165, 187,
        94, 100,  85,  67,  56,  53,  82,  84,
        32,  24,  13,   5,  -2,   4,  17,  17,
        13,   9,  -3,  -7,  -7,  -8,   3,  -1,
        4,   7,  -6,   1,   0,  -5,  -1,  -8,
        13,   8,   8,  10,  13,   0,   2,  -7,
        0,   0,   0,   0,   0,   0,   0,   0
    )

    private val MG_KNIGHT_PST = intArrayOf(
        -167, -89, -34, -49,  61, -97, -15, -107,
        -73, -41,  72,  36,  23,  62,   7,  -17,
        -47,  60,  37,  65,  84, 129,  73,   44,
        -9,  17,  19,  53,  37,  69,  18,   22,
        -13,   4,  16,  13,  28,  19,  21,   -8,
        -23,  -9,  12,  10,  19,  17,  25,  -16,
        -29, -53, -12,  -3,  -1,  18, -14,  -19,
        -105, -21, -58, -33, -17, -28, -19,  -23
    )

    private val EG_KNIGHT_PST = intArrayOf(
        -58, -38, -13, -28, -31, -27, -63, -99,
        -25,  -8, -25,  -2,  -9, -25, -24, -52,
        -24, -20,  10,   9,  -1,  -9, -19, -41,
        -17,   3,  22,  22,  22,  11,   8, -18,
        -18,  -6,  16,  25,  16,  17,   4, -18,
        -23,  -3,  -1,  15,  10,  -3, -20, -22,
        -42, -20, -10,  -5,  -2, -20, -23, -44,
        -29, -51, -23, -15, -22, -18, -50, -64
    )

    private val MG_BISHOP_PST = intArrayOf(
        -29,   4, -82, -37, -25, -42,   7,  -8,
        -26,  16, -18, -13,  30,  59,  18, -47,
        -16,  37,  43,  40,  35,  50,  37,  -2,
        -4,   5,  19,  50,  37,  37,   7,  -2,
        -6,  13,  13,  26,  34,  12,  10,   4,
        0,  15,  15,  15,  14,  27,  18,  10,
        4,  15,  16,   0,   7,  21,  33,   1,
        -33,  -3, -14, -21, -13, -12, -39, -21
    )

    private val EG_BISHOP_PST = intArrayOf(
        -14, -21, -11,  -8, -7,  -9, -17, -24,
        -8,  -4,   7, -12, -3, -13,  -4, -14,
        2,  -8,   0,  -1, -2,   6,   0,   4,
        -3,   9,  12,   9, 14,  10,   3,   2,
        -6,   3,  13,  19,  7,  10,  -3,  -9,
        -12,  -3,   8,  10, 13,   3,  -7, -15,
        -14, -18,  -7,  -1,  4,  -9, -15, -27,
        -23,  -9, -23,  -5, -9, -16,  -5, -17
    )

    private val MG_ROOK_PST = intArrayOf(
        32,  42,  32,  51, 63,  9,  31,  43,
        27,  32,  58,  62, 80, 67,  26,  44,
        -5,  19,  26,  36, 17, 45,  61,  16,
        -24, -11,   7,  26, 24, 35,  -8, -20,
        -36, -26, -12,  -1,  9, -7,   6, -23,
        -45, -25, -16, -17,  3,  0,  -5, -33,
        -44, -16, -20,  -9, -1, 11,  -6, -71,
        -19, -13,   1,  17, 16,  7, -37, -26
    )

    private val EG_ROOK_PST = intArrayOf(
        13, 10, 18, 15, 12,  12,   8,   5,
        11, 13, 13, 11, -3,   3,   8,   3,
        7,  7,  7,  5,  4,  -3,  -5,  -3,
        4,  3, 13,  1,  2,   1,  -1,   2,
        3,  5,  8,  4, -5,  -6,  -8, -11,
        -4,  0, -5, -1, -7, -12,  -8, -16,
        -6, -6,  0,  2, -9,  -9, -11,  -3,
        -9,  2,  3, -1, -5, -13,   4, -20
    )

    private val MG_QUEEN_PST = intArrayOf(
        -28,   0,  29,  12,  59,  44,  43,  45,
        -24, -39,  -5,   1, -16,  57,  28,  54,
        -13, -17,   7,   8,  29,  56,  47,  57,
        -27, -27, -16, -16,  -1,  17,  -2,   1,
        -9, -26,  -9, -10,  -2,  -4,   3,  -3,
        -14,   2, -11,  -2,  -5,   2,  14,   5,
        -35,  -8,  11,   2,   8,  15,  -3,   1,
        -1, -18,  -9,  10, -15, -25, -31, -50
    )

    private val EG_QUEEN_PST = intArrayOf(
        -9,  22,  22,  27,  27,  19,  10,  20,
        -17,  20,  32,  41,  58,  25,  30,   0,
        -20,   6,   9,  49,  47,  35,  19,   9,
        3,  22,  24,  45,  57,  40,  57,  36,
        -18,  28,  19,  47,  31,  34,  39,  23,
        -16, -27,  15,   6,   9,  17,  10,   5,
        -22, -23, -30, -16, -16, -23, -36, -32,
        -33, -28, -22, -43,  -5, -32, -20, -41
    )

    private val MG_KING_PST = intArrayOf(
        -65,  23,  16, -15, -56, -34,   2,  13,
        29,  -1, -20,  -7,  -8,  -4, -38, -29,
        -9,  24,   2, -16, -20,   6,  22, -22,
        -17, -20, -12, -27, -30, -25, -14, -36,
        -49,  -1, -27, -39, -46, -44, -33, -51,
        -14, -14, -22, -46, -44, -30, -15, -27,
        1,   7,  -8, -64, -43, -16,   9,   8,
        -15,  36,  12, -54,   8, -28,  24,  14
    )

    private val EG_KING_PST = intArrayOf(
        -74, -35, -18, -18, -11,  15,   4, -17,
        -12,  17,  14,  17,  17,  38,  23,  11,
        10,  17,  23,  15,  20,  45,  44,  13,
        -8,  22,  24,  27,  26,  33,  26,   3,
        -18,  -4,  21,  24,  27,  23,   9, -11,
        -19,  -3,  11,  21,  23,  16,   7,  -9,
        -27, -11,   4,  13,  14,   4,  -5, -17,
        -53, -34, -21, -11, -28, -14, -24, -43
    )

    private val MG_TABLES = arrayOf(MG_PAWN_PST, MG_KNIGHT_PST, MG_BISHOP_PST, MG_ROOK_PST, MG_QUEEN_PST, MG_KING_PST)
    private val EG_TABLES = arrayOf(EG_PAWN_PST, EG_KNIGHT_PST, EG_BISHOP_PST, EG_ROOK_PST, EG_QUEEN_PST, EG_KING_PST)

    /**
     * Evaluates position from the sideToMove's perspective in centipawns.
     */
    fun evaluate(position: ChessPosition, style: BotStyle = BotStyle.BALANCED): Int {
        var mgWhite = 0
        var mgBlack = 0
        var egWhite = 0
        var egBlack = 0
        var gamePhase = 0

        val whitePawnFiles = IntArray(8)
        val blackPawnFiles = IntArray(8)
        var whiteBishops = 0
        var blackBishops = 0

        for (sqIdx in 0 until 64) {
            val piece = position.board[sqIdx] ?: continue
            val typeIdx = piece.type.ordinal
            val file = sqIdx and 7
            val rank = sqIdx ushr 3
            val pstIdx = if (piece.color == PieceColor.WHITE) {
                (7 - rank) * 8 + file
            } else {
                rank * 8 + file
            }

            if (piece.color == PieceColor.WHITE) {
                mgWhite += MG_VALUE[typeIdx] + MG_TABLES[typeIdx][pstIdx]
                egWhite += EG_VALUE[typeIdx] + EG_TABLES[typeIdx][pstIdx]
                if (piece.type == PieceType.PAWN) whitePawnFiles[file]++
                if (piece.type == PieceType.BISHOP) whiteBishops++
            } else {
                mgBlack += MG_VALUE[typeIdx] + MG_TABLES[typeIdx][pstIdx]
                egBlack += EG_VALUE[typeIdx] + EG_TABLES[typeIdx][pstIdx]
                if (piece.type == PieceType.PAWN) blackPawnFiles[file]++
                if (piece.type == PieceType.BISHOP) blackBishops++
            }
            gamePhase += PHASE_WEIGHT[typeIdx]
        }

        // Bishop pair bonus
        val bishopPairBonus = if (style == BotStyle.POSITIONAL) 48 else 32
        if (whiteBishops >= 2) {
            mgWhite += bishopPairBonus
            egWhite += bishopPairBonus + 12
        }
        if (blackBishops >= 2) {
            mgBlack += bishopPairBonus
            egBlack += bishopPairBonus + 12
        }

        // Pawn structure & Rook files
        val passedMultiplier = if (style == BotStyle.ENDGAME) 150 else 100
        for (sqIdx in 0 until 64) {
            val piece = position.board[sqIdx] ?: continue
            val file = sqIdx and 7
            val rank = sqIdx ushr 3
            when (piece.type) {
                PieceType.PAWN -> {
                    val friendlyFiles = if (piece.color == PieceColor.WHITE) whitePawnFiles else blackPawnFiles
                    val enemyFiles = if (piece.color == PieceColor.WHITE) blackPawnFiles else whitePawnFiles
                    // Doubled pawn penalty
                    if (friendlyFiles[file] > 1) {
                        if (piece.color == PieceColor.WHITE) { mgWhite -= 12; egWhite -= 18 }
                        else { mgBlack -= 12; egBlack -= 18 }
                    }
                    // Isolated pawn penalty
                    val hasLeft = file > 0 && friendlyFiles[file - 1] > 0
                    val hasRight = file < 7 && friendlyFiles[file + 1] > 0
                    if (!hasLeft && !hasRight) {
                        if (piece.color == PieceColor.WHITE) { mgWhite -= 15; egWhite -= 18 }
                        else { mgBlack -= 15; egBlack -= 18 }
                    }
                    // Passed pawn bonus
                    val isPassed = isPassedPawn(position, file, rank, piece.color)
                    if (isPassed) {
                        val adv = if (piece.color == PieceColor.WHITE) rank else (7 - rank)
                        val bonus = (adv * adv * 4 * passedMultiplier) / 100
                        if (piece.color == PieceColor.WHITE) { mgWhite += bonus / 2; egWhite += bonus }
                        else { mgBlack += bonus / 2; egBlack += bonus }
                    }
                }
                PieceType.ROOK -> {
                    val friendlyFiles = if (piece.color == PieceColor.WHITE) whitePawnFiles else blackPawnFiles
                    val enemyFiles = if (piece.color == PieceColor.WHITE) blackPawnFiles else whitePawnFiles
                    if (friendlyFiles[file] == 0) {
                        val bonus = if (enemyFiles[file] == 0) 24 else 12
                        if (piece.color == PieceColor.WHITE) { mgWhite += bonus; egWhite += bonus }
                        else { mgBlack += bonus; egBlack += bonus }
                    }
                }
                PieceType.KNIGHT -> {
                    // Outpost bonus on ranks 4-6 (for white) / 3-5 (for black)
                    val isAdvanced = if (piece.color == PieceColor.WHITE) rank in 3..5 else rank in 2..4
                    if (isAdvanced && style != BotStyle.BEGINNER_RANDOM) {
                        val outpostBonus = if (style == BotStyle.POSITIONAL) 26 else 16
                        if (piece.color == PieceColor.WHITE) mgWhite += outpostBonus else mgBlack += outpostBonus
                    }
                }
                else -> Unit
            }
        }

        // King safety (pawn shield)
        val wk = position.kingSquare(PieceColor.WHITE)
        val bk = position.kingSquare(PieceColor.BLACK)
        val shieldWeight = if (style == BotStyle.DEFENSIVE) 22 else if (style == BotStyle.AGGRESSIVE) 10 else 15
        if (wk.isValid()) mgWhite += kingShieldScore(position, wk, PieceColor.WHITE, shieldWeight)
        if (bk.isValid()) mgBlack += kingShieldScore(position, bk, PieceColor.BLACK, shieldWeight)

        // King of the Hill center proximity bonus
        if (position.variant == ChessVariant.KING_OF_THE_HILL) {
            if (wk.isValid()) {
                val dist = abs(wk.file - 3.5) + abs(wk.rank - 3.5)
                val bonus = ((7.0 - dist) * 45).toInt()
                mgWhite += bonus; egWhite += bonus
            }
            if (bk.isValid()) {
                val dist = abs(bk.file - 3.5) + abs(bk.rank - 3.5)
                val bonus = ((7.0 - dist) * 45).toInt()
                mgBlack += bonus; egBlack += bonus
            }
        }

        // Three-check bonus
        if (position.variant == ChessVariant.THREE_CHECK) {
            mgWhite += position.whiteChecksGiven * 220
            mgBlack += position.blackChecksGiven * 220
        }

        val mgScore = mgWhite - mgBlack
        val egScore = egWhite - egBlack
        val clampedPhase = gamePhase.coerceIn(0, 24)
        val tapered = (mgScore * clampedPhase + egScore * (24 - clampedPhase)) / 24

        // Small tempo bonus
        val sideSign = if (position.sideToMove == PieceColor.WHITE) 1 else -1
        return tapered * sideSign + 10
    }

    private fun isPassedPawn(position: ChessPosition, file: Int, rank: Int, color: PieceColor): Boolean {
        val dir = if (color == PieceColor.WHITE) 1 else -1
        var r = rank + dir
        while (r in 1..6) {
            for (df in -1..1) {
                val f = file + df
                if (f in 0..7) {
                    val p = position.board[Square.of(f, r).index]
                    if (p != null && p.color != color && p.type == PieceType.PAWN) return false
                }
            }
            r += dir
        }
        return true
    }

    private fun kingShieldScore(position: ChessPosition, kingSq: Square, color: PieceColor, weight: Int): Int {
        val shieldRank = if (color == PieceColor.WHITE) kingSq.rank + 1 else kingSq.rank - 1
        if (shieldRank !in 0..7) return 0
        var score = 0
        for (df in -1..1) {
            val f = kingSq.file + df
            if (f in 0..7) {
                val p = position.board[Square.of(f, shieldRank).index]
                if (p != null && p.color == color && p.type == PieceType.PAWN) {
                    score += weight
                }
            }
        }
        return score
    }

    fun materialBalanceWhiteCp(position: ChessPosition): Int {
        var score = 0
        for (i in 0 until 64) {
            val p = position.board[i] ?: continue
            val v = p.type.centipawnValue
            if (p.type != PieceType.KING) {
                score += if (p.color == PieceColor.WHITE) v else -v
            }
        }
        return score
    }
}
