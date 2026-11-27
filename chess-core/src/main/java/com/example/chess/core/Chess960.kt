package com.example.chess.core

import kotlin.random.Random

object Chess960 {
    /**
     * Generates a valid Fischer Random (Chess960) starting position from Scharnagl ID (0..959).
     * Standard starting chess is ID 518.
     */
    fun generatePosition(id: Int = Random.nextInt(960)): ChessPosition {
        val clamped = ((id % 960) + 960) % 960
        val backRank = arrayOfNulls<PieceType>(8)

        // 1. Light-square bishop (files 1, 3, 5, 7)
        val n1 = clamped / 4
        val b1 = clamped % 4
        backRank[b1 * 2 + 1] = PieceType.BISHOP

        // 2. Dark-square bishop (files 0, 2, 4, 6)
        val n2 = n1 / 4
        val b2 = n1 % 4
        backRank[b2 * 2] = PieceType.BISHOP

        // 3. Queen on one of remaining 6 empty squares
        val n3 = n2 / 6
        val q = n2 % 6
        placeOnNthEmpty(backRank, q, PieceType.QUEEN)

        // 4. Two knights on remaining 5 empty squares (C(5,2) = 10 combinations)
        val knightPair = KNIGHT_TABLE[n3]
        val emptyAfterQueen = backRank.indices.filter { backRank[it] == null }
        backRank[emptyAfterQueen[knightPair.first]] = PieceType.KNIGHT
        backRank[emptyAfterQueen[knightPair.second]] = PieceType.KNIGHT

        // 5. Remaining 3 empty squares must be: Rook, King, Rook
        val remaining = backRank.indices.filter { backRank[it] == null }
        val qRookFile = remaining[0]
        val kingFile = remaining[1]
        val kRookFile = remaining[2]
        backRank[qRookFile] = PieceType.ROOK
        backRank[kingFile] = PieceType.KING
        backRank[kRookFile] = PieceType.ROOK

        val board = arrayOfNulls<Piece>(64)
        for (f in 0..7) {
            val type = backRank[f]!!
            board[Square.of(f, 0).index] = Piece(PieceColor.WHITE, type)
            board[Square.of(f, 1).index] = Piece(PieceColor.WHITE, PieceType.PAWN)
            board[Square.of(f, 6).index] = Piece(PieceColor.BLACK, PieceType.PAWN)
            board[Square.of(f, 7).index] = Piece(PieceColor.BLACK, type)
        }

        val rights = CastlingRights(
            whiteKingsideRookFile = kRookFile,
            whiteQueensideRookFile = qRookFile,
            blackKingsideRookFile = kRookFile,
            blackQueensideRookFile = qRookFile
        )

        return ChessPosition.fromBoard(
            board = board,
            sideToMove = PieceColor.WHITE,
            castlingRights = rights,
            enPassantSquare = Square.NONE,
            halfMoveClock = 0,
            fullMoveNumber = 1,
            variant = ChessVariant.CHESS960
        )
    }

    private fun placeOnNthEmpty(arr: Array<PieceType?>, n: Int, piece: PieceType) {
        var count = 0
        for (i in arr.indices) {
            if (arr[i] == null) {
                if (count == n) {
                    arr[i] = piece
                    return
                }
                count++
            }
        }
    }

    private val KNIGHT_TABLE = arrayOf(
        0 to 1, 0 to 2, 0 to 3, 0 to 4,
        1 to 2, 1 to 3, 1 to 4,
        2 to 3, 2 to 4,
        3 to 4
    )
}
