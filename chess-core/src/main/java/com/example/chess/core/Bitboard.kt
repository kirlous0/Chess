package com.example.chess.core

/**
 * 64-bit Little-Endian Rank-File (LERF) Bitboard Engine & Attack Tables.
 * Bit index = rank * 8 + file (a1 = 0, h1 = 7, a8 = 56, h8 = 63).
 * Shared as the single source of truth between :chess-core move validation,
 * :chess-engine search/evaluation, and :app tactical coach/UI threat detection.
 */
object Bitboard {
    const val EMPTY: Long = 0L
    const val UNIVERSE: Long = -1L

    const val FILE_A: Long = 0x0101010101010101L
    const val FILE_B: Long = FILE_A shl 1
    const val FILE_C: Long = FILE_A shl 2
    const val FILE_D: Long = FILE_A shl 3
    const val FILE_E: Long = FILE_A shl 4
    const val FILE_F: Long = FILE_A shl 5
    const val FILE_G: Long = FILE_A shl 6
    const val FILE_H: Long = FILE_A shl 7

    const val NOT_FILE_A: Long = FILE_A.inv()
    const val NOT_FILE_H: Long = FILE_H.inv()
    const val NOT_FILE_AB: Long = (FILE_A or FILE_B).inv()
    const val NOT_FILE_GH: Long = (FILE_G or FILE_H).inv()

    const val RANK_1: Long = 0xFFL
    const val RANK_2: Long = RANK_1 shl 8
    const val RANK_3: Long = RANK_1 shl 16
    const val RANK_4: Long = RANK_1 shl 24
    const val RANK_5: Long = RANK_1 shl 32
    const val RANK_6: Long = RANK_1 shl 40
    const val RANK_7: Long = RANK_1 shl 48
    const val RANK_8: Long = RANK_1 shl 56

    const val CENTER_4: Long = (1L shl 27) or (1L shl 28) or (1L shl 35) or (1L shl 36) // d4, e4, d5, e5

    val FILE_MASKS = longArrayOf(FILE_A, FILE_B, FILE_C, FILE_D, FILE_E, FILE_F, FILE_G, FILE_H)
    val RANK_MASKS = longArrayOf(RANK_1, RANK_2, RANK_3, RANK_4, RANK_5, RANK_6, RANK_7, RANK_8)

    val KNIGHT_ATTACKS = LongArray(64)
    val KING_ATTACKS = LongArray(64)
    val PAWN_ATTACKS = Array(2) { LongArray(64) } // 0 = WHITE, 1 = BLACK

    // Classical 8-ray lookup tables for sliding pieces
    private const val DIR_N = 0
    private const val DIR_NE = 1
    private const val DIR_E = 2
    private const val DIR_NW = 3
    private const val DIR_S = 4
    private const val DIR_SW = 5
    private const val DIR_W = 6
    private const val DIR_SE = 7
    private val RAYS = Array(8) { LongArray(64) }

    init {
        for (sq in 0 until 64) {
            val f = sq and 7
            val r = sq ushr 3
            val bb = 1L shl sq

            // Pawn attacks
            var wp = 0L
            if (r < 7 && f > 0) wp = wp or (bb shl 7)
            if (r < 7 && f < 7) wp = wp or (bb shl 9)
            PAWN_ATTACKS[0][sq] = wp

            var bp = 0L
            if (r > 0 && f > 0) bp = bp or (bb ushr 9)
            if (r > 0 && f < 7) bp = bp or (bb ushr 7)
            PAWN_ATTACKS[1][sq] = bp

            // Knight attacks
            var kn = 0L
            val knDf = intArrayOf(-2, -2, -1, -1, 1, 1, 2, 2)
            val knDr = intArrayOf(-1, 1, -2, 2, -2, 2, -1, 1)
            for (k in 0 until 8) {
                val nf = f + knDf[k]
                val nr = r + knDr[k]
                if (nf in 0..7 && nr in 0..7) kn = kn or (1L shl ((nr shl 3) or nf))
            }
            KNIGHT_ATTACKS[sq] = kn

            // King attacks
            var kg = 0L
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val nf = f + df
                    val nr = r + dr
                    if (nf in 0..7 && nr in 0..7) kg = kg or (1L shl ((nr shl 3) or nf))
                }
            }
            KING_ATTACKS[sq] = kg

            // 8 directional rays (excluding origin square)
            RAYS[DIR_N][sq] = buildRay(f, r, 0, 1)
            RAYS[DIR_NE][sq] = buildRay(f, r, 1, 1)
            RAYS[DIR_E][sq] = buildRay(f, r, 1, 0)
            RAYS[DIR_NW][sq] = buildRay(f, r, -1, 1)
            RAYS[DIR_S][sq] = buildRay(f, r, 0, -1)
            RAYS[DIR_SW][sq] = buildRay(f, r, -1, -1)
            RAYS[DIR_W][sq] = buildRay(f, r, -1, 0)
            RAYS[DIR_SE][sq] = buildRay(f, r, 1, -1)
        }
    }

    private fun buildRay(f0: Int, r0: Int, df: Int, dr: Int): Long {
        var mask = 0L
        var f = f0 + df
        var r = r0 + dr
        while (f in 0..7 && r in 0..7) {
            mask = mask or (1L shl ((r shl 3) or f))
            f += df
            r += dr
        }
        return mask
    }

    fun squareMask(square: Square): Long = 1L shl square.index

    fun squareMask(index: Int): Long = 1L shl index

    fun popCount(bb: Long): Int = java.lang.Long.bitCount(bb)

    fun lsbIndex(bb: Long): Int = java.lang.Long.numberOfTrailingZeros(bb)

    fun msbIndex(bb: Long): Int = 63 - java.lang.Long.numberOfLeadingZeros(bb)

    inline fun forEachSquare(bb: Long, action: (Square) -> Unit) {
        var b = bb
        while (b != 0L) {
            val idx = java.lang.Long.numberOfTrailingZeros(b)
            action(Square(idx))
            b = b and (b - 1L) // clear LSB
        }
    }

    fun pawnAttacks(color: PieceColor, square: Int): Long =
        PAWN_ATTACKS[if (color == PieceColor.WHITE) 0 else 1][square]

    fun knightAttacks(square: Int): Long = KNIGHT_ATTACKS[square]

    fun kingAttacks(square: Int): Long = KING_ATTACKS[square]

    fun positiveRayAttacks(dir: Int, square: Int, occupied: Long): Long {
        val attacks = RAYS[dir][square]
        val blockers = attacks and occupied
        if (blockers == 0L) return attacks
        val firstBlocker = java.lang.Long.numberOfTrailingZeros(blockers)
        return attacks xor RAYS[dir][firstBlocker]
    }

    fun negativeRayAttacks(dir: Int, square: Int, occupied: Long): Long {
        val attacks = RAYS[dir][square]
        val blockers = attacks and occupied
        if (blockers == 0L) return attacks
        val firstBlocker = 63 - java.lang.Long.numberOfLeadingZeros(blockers)
        return attacks xor RAYS[dir][firstBlocker]
    }

    fun bishopAttacks(square: Int, occupied: Long): Long =
        positiveRayAttacks(DIR_NE, square, occupied) or
            positiveRayAttacks(DIR_NW, square, occupied) or
            negativeRayAttacks(DIR_SE, square, occupied) or
            negativeRayAttacks(DIR_SW, square, occupied)

    fun rookAttacks(square: Int, occupied: Long): Long =
        positiveRayAttacks(DIR_N, square, occupied) or
            positiveRayAttacks(DIR_E, square, occupied) or
            negativeRayAttacks(DIR_S, square, occupied) or
            negativeRayAttacks(DIR_W, square, occupied)

    fun queenAttacks(square: Int, occupied: Long): Long =
        bishopAttacks(square, occupied) or rookAttacks(square, occupied)
}
