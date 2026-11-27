package com.example.chess.core

object SanCodec {
    fun toSan(position: ChessPosition, move: Move, legalMoves: List<Move> = MoveGenerator.generateLegalMoves(position)): String {
        val nextPos = position.applyMove(move)
        val isCheck = MoveGenerator.isInCheck(nextPos, nextPos.sideToMove)
        val isCheckmate = isCheck && MoveGenerator.generateLegalMoves(nextPos).isEmpty()
        val suffix = when {
            isCheckmate -> "#"
            isCheck -> "+"
            else -> ""
        }

        if (move.isCastleKingside) return "O-O$suffix"
        if (move.isCastleQueenside) return "O-O-O$suffix"

        val piece = position.pieceAt(move.from) ?: return move.toUci()
        val sb = StringBuilder()

        if (piece.type == PieceType.PAWN) {
            if (move.isCapture) {
                sb.append(('a' + move.from.file))
                sb.append('x')
            }
            sb.append(move.to.toAlgebraic())
            if (move.promotion != null) {
                sb.append('=').append(move.promotion.fenChar)
            }
        } else {
            sb.append(piece.type.sanChar)
            val ambiguous = legalMoves.filter {
                it != move &&
                    it.to == move.to &&
                    position.pieceAt(it.from)?.type == piece.type
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { it.from.file == move.from.file }
                val sameRank = ambiguous.any { it.from.rank == move.from.rank }
                if (!sameFile) {
                    sb.append(('a' + move.from.file))
                } else if (!sameRank) {
                    sb.append(('1' + move.from.rank))
                } else {
                    sb.append(move.from.toAlgebraic())
                }
            }
            if (move.isCapture) sb.append('x')
            sb.append(move.to.toAlgebraic())
        }
        sb.append(suffix)
        return sb.toString()
    }

    fun parseSan(position: ChessPosition, sanToken: String): Move? {
        val cleaned = sanToken.trim()
            .replace("+", "")
            .replace("#", "")
            .replace("!", "")
            .replace("?", "")
        val legal = MoveGenerator.generateLegalMoves(position)

        if (cleaned == "O-O" || cleaned == "0-0") {
            return legal.firstOrNull { it.isCastleKingside }
        }
        if (cleaned == "O-O-O" || cleaned == "0-0-0") {
            return legal.firstOrNull { it.isCastleQueenside }
        }

        // Check UCI fallback too
        MoveGenerator.findLegalMove(position, cleaned)?.let { return it }

        var work = cleaned
        var promotion: PieceType? = null
        val eqIdx = work.indexOf('=')
        if (eqIdx != -1 && eqIdx + 1 < work.length) {
            promotion = PieceType.fromChar(work[eqIdx + 1])
            work = work.substring(0, eqIdx)
        } else if (work.length >= 3 && work.last().uppercaseChar() in charArrayOf('Q', 'R', 'B', 'N') && work[work.length - 2].isDigit()) {
            promotion = PieceType.fromChar(work.last())
            work = work.dropLast(1)
        }

        if (work.length < 2) return null
        val destStr = work.takeLast(2)
        val destSq = Square.fromAlgebraic(destStr) ?: return null
        val prefix = work.dropLast(2).replace("x", "")

        val pieceType: PieceType
        val disambig: String
        if (prefix.isNotEmpty() && prefix[0] in charArrayOf('K', 'Q', 'R', 'B', 'N')) {
            pieceType = PieceType.fromChar(prefix[0]) ?: return null
            disambig = prefix.drop(1)
        } else {
            pieceType = PieceType.PAWN
            disambig = prefix
        }

        return legal.firstOrNull { move ->
            val p = position.pieceAt(move.from) ?: return@firstOrNull false
            if (p.type != pieceType || move.to != destSq || move.promotion != promotion) return@firstOrNull false
            when (disambig.length) {
                0 -> true
                1 -> {
                    val c = disambig[0]
                    if (c in 'a'..'h') move.from.file == (c - 'a')
                    else if (c in '1'..'8') move.from.rank == (c - '1')
                    else false
                }
                2 -> move.from.toAlgebraic() == disambig
                else -> false
            }
        }
    }
}
