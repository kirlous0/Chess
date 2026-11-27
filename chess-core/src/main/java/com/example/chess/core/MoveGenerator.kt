package com.example.chess.core

object MoveGenerator {
    fun generateLegalMoves(position: ChessPosition): List<Move> {
        val pseudo = generatePseudoLegalMoves(position)
        val legal = ArrayList<Move>(pseudo.size)
        val movingSide = position.sideToMove
        for (move in pseudo) {
            val next = position.applyMove(move)
            if (!isInCheck(next, movingSide)) {
                legal.add(move)
            }
        }
        return legal
    }

    fun generatePseudoLegalMoves(position: ChessPosition, capturesOnly: Boolean = false): List<Move> {
        val moves = ArrayList<Move>(if (capturesOnly) 16 else 44)
        val side = position.sideToMove
        val opponent = side.opposite()
        val friendlyOcc = position.occupancyOf(side)
        val enemyOcc = position.occupancyOf(opponent)
        val occ = position.allOccupied
        val targetMask = if (capturesOnly) enemyOcc else friendlyOcc.inv()

        // 1. Pawns (bitboard scan)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.PAWN)) { from ->
            addPawnMoves(position, from, side, opponent, capturesOnly, moves)
        }

        // 2. Knights (bitboard attack lookup)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.KNIGHT)) { from ->
            val attacks = Bitboard.knightAttacks(from.index) and targetMask
            emitNonPawnTargetMoves(position, from, attacks, moves)
        }

        // 3. Bishops (bitboard ray sliding)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.BISHOP)) { from ->
            val attacks = Bitboard.bishopAttacks(from.index, occ) and targetMask
            emitNonPawnTargetMoves(position, from, attacks, moves)
        }

        // 4. Rooks (bitboard ray sliding)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.ROOK)) { from ->
            val attacks = Bitboard.rookAttacks(from.index, occ) and targetMask
            emitNonPawnTargetMoves(position, from, attacks, moves)
        }

        // 5. Queens (bitboard ray sliding)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.QUEEN)) { from ->
            val attacks = Bitboard.queenAttacks(from.index, occ) and targetMask
            emitNonPawnTargetMoves(position, from, attacks, moves)
        }

        // 6. King (bitboard attack lookup + castling)
        Bitboard.forEachSquare(position.bitboardOf(side, PieceType.KING)) { from ->
            val attacks = Bitboard.kingAttacks(from.index) and targetMask
            emitNonPawnTargetMoves(position, from, attacks, moves)
            if (!capturesOnly) {
                addCastlingMoves(position, from, side, moves)
            }
        }

        return moves
    }

    private fun emitNonPawnTargetMoves(
        position: ChessPosition,
        from: Square,
        targetsBb: Long,
        out: MutableList<Move>
    ) {
        Bitboard.forEachSquare(targetsBb) { to ->
            val targetPiece = position.board[to.index]
            out.add(Move(from, to, capturedPiece = targetPiece))
        }
    }

    private fun addPawnMoves(
        position: ChessPosition,
        from: Square,
        side: PieceColor,
        opponent: PieceColor,
        capturesOnly: Boolean,
        out: MutableList<Move>
    ) {
        val dir = if (side == PieceColor.WHITE) 1 else -1
        val startRank = if (side == PieceColor.WHITE) 1 else 6
        val promoRank = if (side == PieceColor.WHITE) 7 else 0
        val nextRank = from.rank + dir

        if (nextRank !in 0..7) return

        // Single and double forward pushes (empty squares check via allOccupied bitboard)
        val oneStep = Square.of(from.file, nextRank)
        if ((position.allOccupied and Bitboard.squareMask(oneStep)) == 0L) {
            if (nextRank == promoRank) {
                addPromotions(from, oneStep, null, out)
            } else if (!capturesOnly) {
                out.add(Move(from, oneStep))
                if (from.rank == startRank) {
                    val twoStep = Square.of(from.file, from.rank + 2 * dir)
                    if ((position.allOccupied and Bitboard.squareMask(twoStep)) == 0L) {
                        out.add(Move(from, twoStep))
                    }
                }
            }
        }

        // Bitboard diagonal pawn captures + En Passant
        val pawnAttackBb = Bitboard.pawnAttacks(side, from.index)
        val captureBb = pawnAttackBb and position.occupancyOf(opponent)
        Bitboard.forEachSquare(captureBb) { to ->
            val target = position.board[to.index]
            if (nextRank == promoRank) {
                addPromotions(from, to, target, out)
            } else {
                out.add(Move(from, to, capturedPiece = target))
            }
        }

        if (position.enPassantSquare.isValid() &&
            (pawnAttackBb and Bitboard.squareMask(position.enPassantSquare)) != 0L
        ) {
            val capturedSq = Square.of(position.enPassantSquare.file, from.rank)
            val epTarget = position.board[capturedSq.index]
            if (epTarget != null && epTarget.color == opponent && epTarget.type == PieceType.PAWN) {
                out.add(Move(from, position.enPassantSquare, isEnPassant = true, capturedPiece = epTarget))
            }
        }
    }

    private fun addPromotions(
        from: Square,
        to: Square,
        captured: Piece?,
        out: MutableList<Move>
    ) {
        out.add(Move(from, to, promotion = PieceType.QUEEN, capturedPiece = captured))
        out.add(Move(from, to, promotion = PieceType.ROOK, capturedPiece = captured))
        out.add(Move(from, to, promotion = PieceType.BISHOP, capturedPiece = captured))
        out.add(Move(from, to, promotion = PieceType.KNIGHT, capturedPiece = captured))
    }

    private fun addCastlingMoves(
        position: ChessPosition,
        kingFrom: Square,
        side: PieceColor,
        out: MutableList<Move>
    ) {
        val homeRank = if (side == PieceColor.WHITE) 0 else 7
        if (kingFrom.rank != homeRank) return
        if (isSquareAttacked(position, kingFrom, side.opposite())) return

        val cr = position.castlingRights
        val kRookFile = if (side == PieceColor.WHITE) cr.whiteKingsideRookFile else cr.blackKingsideRookFile
        val qRookFile = if (side == PieceColor.WHITE) cr.whiteQueensideRookFile else cr.blackQueensideRookFile

        if (kRookFile in 0..7) {
            tryAddCastle(position, kingFrom, homeRank, kRookFile, kingDestFile = 6, rookDestFile = 5, isKingside = true, side = side, out = out)
        }
        if (qRookFile in 0..7) {
            tryAddCastle(position, kingFrom, homeRank, qRookFile, kingDestFile = 2, rookDestFile = 3, isKingside = false, side = side, out = out)
        }
    }

    private fun tryAddCastle(
        position: ChessPosition,
        kingFrom: Square,
        homeRank: Int,
        rookFile: Int,
        kingDestFile: Int,
        rookDestFile: Int,
        isKingside: Boolean,
        side: PieceColor,
        out: MutableList<Move>
    ) {
        val rookFrom = Square.of(rookFile, homeRank)
        val rookPiece = position.board[rookFrom.index]
        if (rookPiece == null || rookPiece.color != side || rookPiece.type != PieceType.ROOK) return

        val kingDest = Square.of(kingDestFile, homeRank)
        val rookDest = Square.of(rookDestFile, homeRank)

        val minPathFile = minOf(kingFrom.file, kingDestFile, rookFile, rookDestFile)
        val maxPathFile = maxOf(kingFrom.file, kingDestFile, rookFile, rookDestFile)
        for (f in minPathFile..maxPathFile) {
            if (f == kingFrom.file || f == rookFile) continue
            val inKingTravel = f in minOf(kingFrom.file, kingDestFile)..maxOf(kingFrom.file, kingDestFile)
            val inRookTravel = f in minOf(rookFile, rookDestFile)..maxOf(rookFile, rookDestFile)
            if ((inKingTravel || inRookTravel) && position.board[Square.of(f, homeRank).index] != null) {
                return
            }
        }

        val step = if (kingDestFile >= kingFrom.file) 1 else -1
        var f = kingFrom.file
        while (true) {
            val sq = Square.of(f, homeRank)
            if (isSquareAttacked(position, sq, side.opposite())) return
            if (f == kingDestFile) break
            f += step
        }

        out.add(
            Move(
                from = kingFrom,
                to = kingDest,
                isCastleKingside = isKingside,
                isCastleQueenside = !isKingside,
                castleRookFrom = rookFrom,
                castleRookTo = rookDest
            )
        )
    }

    fun isInCheck(position: ChessPosition, color: PieceColor): Boolean {
        val kingSq = position.kingSquare(color)
        if (!kingSq.isValid()) return false
        return isSquareAttacked(position, kingSq, color.opposite())
    }

    fun isSquareAttacked(position: ChessPosition, square: Square, byColor: PieceColor): Boolean {
        val sqIdx = square.index
        if (sqIdx !in 0..63) return false

        // 1. Pawns (reverse lookup: a white pawn attacks `square` from Black's pawn attack mask)
        val pawns = position.bitboardOf(byColor, PieceType.PAWN)
        if ((Bitboard.pawnAttacks(byColor.opposite(), sqIdx) and pawns) != 0L) return true

        // 2. Knights
        val knights = position.bitboardOf(byColor, PieceType.KNIGHT)
        if ((Bitboard.knightAttacks(sqIdx) and knights) != 0L) return true

        // 3. King
        val king = position.bitboardOf(byColor, PieceType.KING)
        if ((Bitboard.kingAttacks(sqIdx) and king) != 0L) return true

        // 4. Diagonal sliders (Bishop / Queen)
        val occ = position.allOccupied
        val queens = position.bitboardOf(byColor, PieceType.QUEEN)
        val diagSliders = position.bitboardOf(byColor, PieceType.BISHOP) or queens
        if (diagSliders != 0L && (Bitboard.bishopAttacks(sqIdx, occ) and diagSliders) != 0L) return true

        // 5. Orthogonal sliders (Rook / Queen)
        val orthoSliders = position.bitboardOf(byColor, PieceType.ROOK) or queens
        if (orthoSliders != 0L && (Bitboard.rookAttacks(sqIdx, occ) and orthoSliders) != 0L) return true

        return false
    }

    fun hasInsufficientMaterial(position: ChessPosition): Boolean {
        val pawns = position.bitboardOf(PieceColor.WHITE, PieceType.PAWN) or position.bitboardOf(PieceColor.BLACK, PieceType.PAWN)
        val rooks = position.bitboardOf(PieceColor.WHITE, PieceType.ROOK) or position.bitboardOf(PieceColor.BLACK, PieceType.ROOK)
        val queens = position.bitboardOf(PieceColor.WHITE, PieceType.QUEEN) or position.bitboardOf(PieceColor.BLACK, PieceType.QUEEN)
        if ((pawns or rooks or queens) != 0L) return false

        val whiteMinors = position.bitboardOf(PieceColor.WHITE, PieceType.KNIGHT) or position.bitboardOf(PieceColor.WHITE, PieceType.BISHOP)
        val blackMinors = position.bitboardOf(PieceColor.BLACK, PieceType.KNIGHT) or position.bitboardOf(PieceColor.BLACK, PieceType.BISHOP)
        val totalMinors = Bitboard.popCount(whiteMinors or blackMinors)
        if (totalMinors <= 1) return true

        val wb = position.bitboardOf(PieceColor.WHITE, PieceType.BISHOP)
        val bb = position.bitboardOf(PieceColor.BLACK, PieceType.BISHOP)
        if (Bitboard.popCount(whiteMinors) == 1 && Bitboard.popCount(blackMinors) == 1 && wb != 0L && bb != 0L) {
            val wSq = Square(Bitboard.lsbIndex(wb))
            val bSq = Square(Bitboard.lsbIndex(bb))
            return ((wSq.file + wSq.rank) and 1) == ((bSq.file + bSq.rank) and 1)
        }
        return false
    }

    fun evaluateGameResult(position: ChessPosition, currentPositionCount: Int): GameResult {
        if (position.variant == ChessVariant.THREE_CHECK) {
            if (position.whiteChecksGiven >= 3) return GameResult.WHITE_WINS_THREE_CHECK
            if (position.blackChecksGiven >= 3) return GameResult.BLACK_WINS_THREE_CHECK
        }
        if (position.variant == ChessVariant.KING_OF_THE_HILL) {
            val wkMask = Bitboard.squareMask(position.kingSquare(PieceColor.WHITE))
            val bkMask = Bitboard.squareMask(position.kingSquare(PieceColor.BLACK))
            if ((wkMask and Bitboard.CENTER_4) != 0L) return GameResult.WHITE_WINS_KOTH
            if ((bkMask and Bitboard.CENTER_4) != 0L) return GameResult.BLACK_WINS_KOTH
        }

        val legalMoves = generateLegalMoves(position)
        if (legalMoves.isEmpty()) {
            return if (isInCheck(position, position.sideToMove)) {
                if (position.sideToMove == PieceColor.WHITE) GameResult.BLACK_WINS_CHECKMATE else GameResult.WHITE_WINS_CHECKMATE
            } else {
                GameResult.DRAW_STALEMATE
            }
        }
        if (position.halfMoveClock >= 100) return GameResult.DRAW_FIFTY_MOVE_RULE
        if (currentPositionCount >= 3) return GameResult.DRAW_THREEFOLD_REPETITION
        if (hasInsufficientMaterial(position)) return GameResult.DRAW_INSUFFICIENT_MATERIAL
        return GameResult.ONGOING
    }

    fun findLegalMove(position: ChessPosition, uci: String): Move? {
        val parsed = Move.parseUciSquares(uci) ?: return null
        return generateLegalMoves(position).firstOrNull {
            it.from == parsed.first && it.to == parsed.second && it.promotion == parsed.third
        }
    }

    fun perft(position: ChessPosition, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = generateLegalMoves(position)
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (m in moves) {
            nodes += perft(position.applyMove(m), depth - 1)
        }
        return nodes
    }
}
