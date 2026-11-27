package com.example.chess.core

enum class PieceColor {
    WHITE, BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val fenChar: Char, val sanChar: String, val centipawnValue: Int) {
    PAWN('P', "", 100),
    KNIGHT('N', "N", 320),
    BISHOP('B', "B", 330),
    ROOK('R', "R", 500),
    QUEEN('Q', "Q", 900),
    KING('K', "K", 20000);

    companion object {
        fun fromChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }
    }
}

data class Piece(
    val color: PieceColor,
    val type: PieceType
) {
    fun toFenChar(): Char = if (color == PieceColor.WHITE) type.fenChar else type.fenChar.lowercaseChar()

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromChar(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return Piece(color, type)
        }
    }
}

@JvmInline
value class Square(val index: Int) {
    val file: Int get() = index and 7
    val rank: Int get() = index ushr 3

    fun isValid(): Boolean = index in 0..63

    fun toAlgebraic(): String {
        val f = ('a' + file)
        val r = ('1' + rank)
        return "$f$r"
    }

    companion object {
        fun of(file: Int, rank: Int): Square = Square((rank shl 3) or file)

        fun fromAlgebraic(str: String): Square? {
            if (str.length != 2) return null
            val f = str[0] - 'a'
            val r = str[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return of(f, r)
        }

        val NONE = Square(-1)
    }
}

data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
    val isCastleKingside: Boolean = false,
    val isCastleQueenside: Boolean = false,
    val isEnPassant: Boolean = false,
    val capturedPiece: Piece? = null,
    val castleRookFrom: Square = Square.NONE,
    val castleRookTo: Square = Square.NONE
) {
    val isCapture: Boolean get() = capturedPiece != null || isEnPassant

    fun toUci(): String {
        val promo = promotion?.fenChar?.lowercaseChar()?.toString() ?: ""
        return "${from.toAlgebraic()}${to.toAlgebraic()}$promo"
    }

    companion object {
        fun parseUciSquares(uci: String): Triple<Square, Square, PieceType?>? {
            if (uci.length < 4) return null
            val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
            val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
            val promo = if (uci.length >= 5) PieceType.fromChar(uci[4]) else null
            return Triple(from, to, promo)
        }
    }
}

data class CastlingRights(
    val whiteKingsideRookFile: Int = -1,
    val whiteQueensideRookFile: Int = -1,
    val blackKingsideRookFile: Int = -1,
    val blackQueensideRookFile: Int = -1
) {
    val canWhiteCastleKingside: Boolean get() = whiteKingsideRookFile in 0..7
    val canWhiteCastleQueenside: Boolean get() = whiteQueensideRookFile in 0..7
    val canBlackCastleKingside: Boolean get() = blackKingsideRookFile in 0..7
    val canBlackCastleQueenside: Boolean get() = blackQueensideRookFile in 0..7

    fun mask(): Int {
        var m = 0
        if (canWhiteCastleKingside) m = m or 1
        if (canWhiteCastleQueenside) m = m or 2
        if (canBlackCastleKingside) m = m or 4
        if (canBlackCastleQueenside) m = m or 8
        return m
    }

    companion object {
        val STANDARD = CastlingRights(7, 0, 7, 0)
        val NONE = CastlingRights(-1, -1, -1, -1)
    }
}

enum class ChessVariant(val displayNameEn: String, val displayNameAr: String) {
    STANDARD("Standard", "كلاسيكي"),
    CHESS960("Chess960", "شطرنج 960"),
    THREE_CHECK("Three-Check", "ثلاث كشات"),
    KING_OF_THE_HILL("King of the Hill", "ملك التل")
}

enum class GameResult(val pgnResult: String, val isFinished: Boolean) {
    ONGOING("*", false),
    WHITE_WINS_CHECKMATE("1-0", true),
    BLACK_WINS_CHECKMATE("0-1", true),
    DRAW_STALEMATE("1/2-1/2", true),
    DRAW_THREEFOLD_REPETITION("1/2-1/2", true),
    DRAW_FIFTY_MOVE_RULE("1/2-1/2", true),
    DRAW_INSUFFICIENT_MATERIAL("1/2-1/2", true),
    WHITE_WINS_TIME("1-0", true),
    BLACK_WINS_TIME("0-1", true),
    WHITE_WINS_RESIGNATION("1-0", true),
    BLACK_WINS_RESIGNATION("0-1", true),
    DRAW_AGREED("1/2-1/2", true),
    WHITE_WINS_THREE_CHECK("1-0", true),
    BLACK_WINS_THREE_CHECK("0-1", true),
    WHITE_WINS_KOTH("1-0", true),
    BLACK_WINS_KOTH("0-1", true)
}
