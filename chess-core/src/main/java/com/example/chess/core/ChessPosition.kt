package com.example.chess.core

class ChessPosition private constructor(
    val board: Array<Piece?>,
    val sideToMove: PieceColor,
    val castlingRights: CastlingRights,
    val enPassantSquare: Square,
    val halfMoveClock: Int,
    val fullMoveNumber: Int,
    val variant: ChessVariant,
    val whiteChecksGiven: Int,
    val blackChecksGiven: Int,
    val bitboards: LongArray,
    val whiteOccupied: Long,
    val blackOccupied: Long,
    val allOccupied: Long,
    val zobristHash: Long
) {
    fun pieceAt(square: Square): Piece? = if (square.isValid()) board[square.index] else null

    fun bitboardOf(color: PieceColor, type: PieceType): Long {
        val idx = Zobrist.pieceIndex(Piece(color, type))
        return bitboards[idx]
    }

    fun occupancyOf(color: PieceColor): Long =
        if (color == PieceColor.WHITE) whiteOccupied else blackOccupied

    fun kingSquare(color: PieceColor): Square {
        val bb = bitboards[if (color == PieceColor.WHITE) 5 else 11]
        if (bb == 0L) return Square.NONE
        return Square(java.lang.Long.numberOfTrailingZeros(bb))
    }

    fun applyMove(move: Move): ChessPosition {
        val newBoard = board.copyOf()
        val movingPiece = newBoard[move.from.index]
            ?: throw IllegalArgumentException("No piece on ${move.from.toAlgebraic()}")

        // Remove moving piece
        newBoard[move.from.index] = null

        // Handle en passant capture
        if (move.isEnPassant) {
            val capturedPawnSq = Square.of(move.to.file, move.from.rank)
            newBoard[capturedPawnSq.index] = null
        }

        // Handle castling (supports both Standard and Chess960)
        if (move.isCastleKingside || move.isCastleQueenside) {
            val rookFrom = move.castleRookFrom
            val rookTo = move.castleRookTo
            val rookPiece = if (rookFrom.isValid()) newBoard[rookFrom.index] else null
            if (rookFrom.isValid()) newBoard[rookFrom.index] = null
            val placedPiece = Piece(movingPiece.color, move.promotion ?: movingPiece.type)
            newBoard[move.to.index] = placedPiece
            if (rookTo.isValid()) {
                newBoard[rookTo.index] = rookPiece ?: Piece(movingPiece.color, PieceType.ROOK)
            }
        } else {
            val placedPiece = Piece(movingPiece.color, move.promotion ?: movingPiece.type)
            newBoard[move.to.index] = placedPiece
        }

        // Update castling rights
        var newRights = castlingRights
        if (movingPiece.type == PieceType.KING) {
            newRights = if (movingPiece.color == PieceColor.WHITE) {
                newRights.copy(whiteKingsideRookFile = -1, whiteQueensideRookFile = -1)
            } else {
                newRights.copy(blackKingsideRookFile = -1, blackQueensideRookFile = -1)
            }
        } else if (movingPiece.type == PieceType.ROOK) {
            if (movingPiece.color == PieceColor.WHITE && move.from.rank == 0) {
                if (move.from.file == newRights.whiteKingsideRookFile) {
                    newRights = newRights.copy(whiteKingsideRookFile = -1)
                }
                if (move.from.file == newRights.whiteQueensideRookFile) {
                    newRights = newRights.copy(whiteQueensideRookFile = -1)
                }
            } else if (movingPiece.color == PieceColor.BLACK && move.from.rank == 7) {
                if (move.from.file == newRights.blackKingsideRookFile) {
                    newRights = newRights.copy(blackKingsideRookFile = -1)
                }
                if (move.from.file == newRights.blackQueensideRookFile) {
                    newRights = newRights.copy(blackQueensideRookFile = -1)
                }
            }
        }
        // Captured rook revokes opponent castling right on that rook's corner/file
        if (move.capturedPiece?.type == PieceType.ROOK) {
            if (move.to.rank == 0) {
                if (move.to.file == newRights.whiteKingsideRookFile) {
                    newRights = newRights.copy(whiteKingsideRookFile = -1)
                }
                if (move.to.file == newRights.whiteQueensideRookFile) {
                    newRights = newRights.copy(whiteQueensideRookFile = -1)
                }
            } else if (move.to.rank == 7) {
                if (move.to.file == newRights.blackKingsideRookFile) {
                    newRights = newRights.copy(blackKingsideRookFile = -1)
                }
                if (move.to.file == newRights.blackQueensideRookFile) {
                    newRights = newRights.copy(blackQueensideRookFile = -1)
                }
            }
        }

        // En passant square
        val newEp = if (movingPiece.type == PieceType.PAWN && kotlin.math.abs(move.to.rank - move.from.rank) == 2) {
            Square.of(move.from.file, (move.from.rank + move.to.rank) / 2)
        } else {
            Square.NONE
        }

        val newHalfMove = if (movingPiece.type == PieceType.PAWN || move.isCapture) 0 else halfMoveClock + 1
        val newFullMove = if (sideToMove == PieceColor.BLACK) fullMoveNumber + 1 else fullMoveNumber

        val intermediate = fromBoard(
            board = newBoard,
            sideToMove = sideToMove.opposite(),
            castlingRights = newRights,
            enPassantSquare = newEp,
            halfMoveClock = newHalfMove,
            fullMoveNumber = newFullMove,
            variant = variant,
            whiteChecksGiven = whiteChecksGiven,
            blackChecksGiven = blackChecksGiven
        )

        if (variant == ChessVariant.THREE_CHECK && MoveGenerator.isInCheck(intermediate, intermediate.sideToMove)) {
            return if (sideToMove == PieceColor.WHITE) {
                intermediate.withCheckCounts(whiteChecksGiven + 1, blackChecksGiven)
            } else {
                intermediate.withCheckCounts(whiteChecksGiven, blackChecksGiven + 1)
            }
        }
        return intermediate
    }

    fun withCheckCounts(whiteChecks: Int, blackChecks: Int): ChessPosition {
        return ChessPosition(
            board = board,
            sideToMove = sideToMove,
            castlingRights = castlingRights,
            enPassantSquare = enPassantSquare,
            halfMoveClock = halfMoveClock,
            fullMoveNumber = fullMoveNumber,
            variant = variant,
            whiteChecksGiven = whiteChecks,
            blackChecksGiven = blackChecks,
            bitboards = bitboards,
            whiteOccupied = whiteOccupied,
            blackOccupied = blackOccupied,
            allOccupied = allOccupied,
            zobristHash = zobristHash
        )
    }

    fun makeNullMove(): ChessPosition {
        return fromBoard(
            board = board.copyOf(),
            sideToMove = sideToMove.opposite(),
            castlingRights = castlingRights,
            enPassantSquare = Square.NONE,
            halfMoveClock = halfMoveClock + 1,
            fullMoveNumber = if (sideToMove == PieceColor.BLACK) fullMoveNumber + 1 else fullMoveNumber,
            variant = variant,
            whiteChecksGiven = whiteChecksGiven,
            blackChecksGiven = blackChecksGiven
        )
    }

    companion object {
        const val INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun standardStart(): ChessPosition = FenCodec.parse(INITIAL_FEN)

        fun fromBoard(
            board: Array<Piece?>,
            sideToMove: PieceColor,
            castlingRights: CastlingRights,
            enPassantSquare: Square,
            halfMoveClock: Int,
            fullMoveNumber: Int,
            variant: ChessVariant = ChessVariant.STANDARD,
            whiteChecksGiven: Int = 0,
            blackChecksGiven: Int = 0
        ): ChessPosition {
            val bitboards = LongArray(12)
            var whiteOcc = 0L
            var blackOcc = 0L
            for (sq in 0 until 64) {
                val p = board[sq] ?: continue
                val bit = 1L shl sq
                bitboards[Zobrist.pieceIndex(p)] = bitboards[Zobrist.pieceIndex(p)] or bit
                if (p.color == PieceColor.WHITE) whiteOcc = whiteOcc or bit else blackOcc = blackOcc or bit
            }
            val temp = ChessPosition(
                board = board,
                sideToMove = sideToMove,
                castlingRights = castlingRights,
                enPassantSquare = enPassantSquare,
                halfMoveClock = halfMoveClock,
                fullMoveNumber = fullMoveNumber,
                variant = variant,
                whiteChecksGiven = whiteChecksGiven,
                blackChecksGiven = blackChecksGiven,
                bitboards = bitboards,
                whiteOccupied = whiteOcc,
                blackOccupied = blackOcc,
                allOccupied = whiteOcc or blackOcc,
                zobristHash = 0L
            )
            val hash = Zobrist.computeHash(temp)
            return ChessPosition(
                board = board,
                sideToMove = sideToMove,
                castlingRights = castlingRights,
                enPassantSquare = enPassantSquare,
                halfMoveClock = halfMoveClock,
                fullMoveNumber = fullMoveNumber,
                variant = variant,
                whiteChecksGiven = whiteChecksGiven,
                blackChecksGiven = blackChecksGiven,
                bitboards = bitboards,
                whiteOccupied = whiteOcc,
                blackOccupied = blackOcc,
                allOccupied = whiteOcc or blackOcc,
                zobristHash = hash
            )
        }
    }
}
