package com.example.chess.core

object FenCodec {
    fun parse(fen: String, variant: ChessVariant = ChessVariant.STANDARD): ChessPosition {
        val parts = fen.trim().split(Regex("\\s+"))
        require(parts.size >= 4) { "Invalid FEN: $fen" }

        val board = arrayOfNulls<Piece>(64)
        val ranks = parts[0].split("/")
        require(ranks.size == 8) { "Invalid FEN rank count: $fen" }

        for (rIdx in 0 until 8) {
            val rank = 7 - rIdx
            var file = 0
            for (ch in ranks[rIdx]) {
                if (ch.isDigit()) {
                    file += ch.digitToInt()
                } else {
                    require(file < 8) { "FEN rank overflow: $fen" }
                    val piece = Piece.fromFenChar(ch) ?: throw IllegalArgumentException("Invalid FEN piece: $ch")
                    board[Square.of(file, rank).index] = piece
                    file++
                }
            }
            require(file == 8) { "Invalid FEN rank width: ${ranks[rIdx]}" }
        }

        val sideToMove = when (parts[1]) {
            "w" -> PieceColor.WHITE
            "b" -> PieceColor.BLACK
            else -> throw IllegalArgumentException("Invalid side to move: ${parts[1]}")
        }

        val castling = parseCastlingRights(parts[2], board)
        val epSquare = if (parts[3] == "-") Square.NONE else (Square.fromAlgebraic(parts[3]) ?: Square.NONE)
        val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val fullMove = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        var whiteChecks = 0
        var blackChecks = 0
        val checkToken = parts.getOrNull(6)
        if (checkToken != null && checkToken.startsWith("+")) {
            val checkParts = checkToken.removePrefix("+").split("+")
            if (checkParts.size == 2) {
                whiteChecks = checkParts[0].toIntOrNull() ?: 0
                blackChecks = checkParts[1].toIntOrNull() ?: 0
            }
        }

        return ChessPosition.fromBoard(
            board = board,
            sideToMove = sideToMove,
            castlingRights = castling,
            enPassantSquare = epSquare,
            halfMoveClock = halfMove,
            fullMoveNumber = fullMove,
            variant = variant,
            whiteChecksGiven = whiteChecks,
            blackChecksGiven = blackChecks
        )
    }

    private fun parseCastlingRights(token: String, board: Array<Piece?>): CastlingRights {
        if (token == "-") return CastlingRights.NONE
        var wk = -1
        var wq = -1
        var bk = -1
        var bq = -1

        val whiteKingFile = (0..7).firstOrNull {
            val p = board[Square.of(it, 0).index]
            p?.color == PieceColor.WHITE && p.type == PieceType.KING
        } ?: 4
        val blackKingFile = (0..7).firstOrNull {
            val p = board[Square.of(it, 7).index]
            p?.color == PieceColor.BLACK && p.type == PieceType.KING
        } ?: 4

        for (ch in token) {
            when (ch) {
                'K' -> {
                    wk = (7 downTo whiteKingFile + 1).firstOrNull {
                        val p = board[Square.of(it, 0).index]
                        p?.color == PieceColor.WHITE && p.type == PieceType.ROOK
                    } ?: 7
                }
                'Q' -> {
                    wq = (0 until whiteKingFile).firstOrNull {
                        val p = board[Square.of(it, 0).index]
                        p?.color == PieceColor.WHITE && p.type == PieceType.ROOK
                    } ?: 0
                }
                'k' -> {
                    bk = (7 downTo blackKingFile + 1).firstOrNull {
                        val p = board[Square.of(it, 7).index]
                        p?.color == PieceColor.BLACK && p.type == PieceType.ROOK
                    } ?: 7
                }
                'q' -> {
                    bq = (0 until blackKingFile).firstOrNull {
                        val p = board[Square.of(it, 7).index]
                        p?.color == PieceColor.BLACK && p.type == PieceType.ROOK
                    } ?: 0
                }
                in 'A'..'H' -> {
                    val f = ch - 'A'
                    if (f > whiteKingFile) wk = f else if (f < whiteKingFile) wq = f
                }
                in 'a'..'h' -> {
                    val f = ch - 'a'
                    if (f > blackKingFile) bk = f else if (f < blackKingFile) bq = f
                }
            }
        }
        return CastlingRights(wk, wq, bk, bq)
    }

    fun serialize(position: ChessPosition): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0 until 8) {
                val piece = position.pieceAt(Square.of(file, rank))
                if (piece == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(piece.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }

        sb.append(' ')
        sb.append(if (position.sideToMove == PieceColor.WHITE) 'w' else 'b')
        sb.append(' ')

        val cr = position.castlingRights
        val castlingStr = buildString {
            if (position.variant == ChessVariant.CHESS960) {
                if (cr.canWhiteCastleKingside) append(('A' + cr.whiteKingsideRookFile))
                if (cr.canWhiteCastleQueenside) append(('A' + cr.whiteQueensideRookFile))
                if (cr.canBlackCastleKingside) append(('a' + cr.blackKingsideRookFile))
                if (cr.canBlackCastleQueenside) append(('a' + cr.blackQueensideRookFile))
            } else {
                if (cr.canWhiteCastleKingside) append('K')
                if (cr.canWhiteCastleQueenside) append('Q')
                if (cr.canBlackCastleKingside) append('k')
                if (cr.canBlackCastleQueenside) append('q')
            }
        }.ifEmpty { "-" }
        sb.append(castlingStr)

        sb.append(' ')
        sb.append(if (position.enPassantSquare.isValid()) position.enPassantSquare.toAlgebraic() else "-")
        sb.append(' ')
        sb.append(position.halfMoveClock)
        sb.append(' ')
        sb.append(position.fullMoveNumber)

        if (position.variant == ChessVariant.THREE_CHECK) {
            sb.append(" +${position.whiteChecksGiven}+${position.blackChecksGiven}")
        }
        return sb.toString()
    }
}
