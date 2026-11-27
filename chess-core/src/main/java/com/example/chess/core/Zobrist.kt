package com.example.chess.core

object Zobrist {
    // 12 piece types (6 white, 6 black) x 64 squares
    val pieceKeys = Array(12) { LongArray(64) }
    val sideToMoveKey: Long
    val castlingKeys = LongArray(16)
    val enPassantFileKeys = LongArray(8)

    init {
        var seed = 0x9E3779B97F4A7C15UL.toLong()
        fun nextLong(): Long {
            seed = seed xor (seed ushr 12)
            seed = seed xor (seed shl 25)
            seed = seed xor (seed ushr 27)
            return seed * 0x2545F4914F6CDD1DUL.toLong()
        }
        for (p in 0 until 12) {
            for (sq in 0 until 64) {
                pieceKeys[p][sq] = nextLong()
            }
        }
        sideToMoveKey = nextLong()
        for (i in 0 until 16) {
            castlingKeys[i] = nextLong()
        }
        for (f in 0 until 8) {
            enPassantFileKeys[f] = nextLong()
        }
    }

    fun pieceIndex(piece: Piece): Int {
        val base = when (piece.type) {
            PieceType.PAWN -> 0
            PieceType.KNIGHT -> 1
            PieceType.BISHOP -> 2
            PieceType.ROOK -> 3
            PieceType.QUEEN -> 4
            PieceType.KING -> 5
        }
        return if (piece.color == PieceColor.WHITE) base else base + 6
    }

    fun computeHash(position: ChessPosition): Long {
        var h = 0L
        for (sq in 0 until 64) {
            val p = position.pieceAt(Square(sq))
            if (p != null) {
                h = h xor pieceKeys[pieceIndex(p)][sq]
            }
        }
        if (position.sideToMove == PieceColor.BLACK) {
            h = h xor sideToMoveKey
        }
        h = h xor castlingKeys[position.castlingRights.mask()]
        if (position.enPassantSquare.isValid()) {
            h = h xor enPassantFileKeys[position.enPassantSquare.file]
        }
        return h
    }
}
