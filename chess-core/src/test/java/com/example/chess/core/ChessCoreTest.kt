package com.example.chess.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessCoreTest {

    private fun perft(pos: ChessPosition, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = MoveGenerator.generateLegalMoves(pos)
        if (depth == 1) return moves.size.toLong()
        var total = 0L
        for (m in moves) {
            total += perft(pos.applyMove(m), depth - 1)
        }
        return total
    }

    @Test
    fun perftStandardStartDepth1To3() {
        val start = ChessPosition.standardStart()
        assertEquals(20L, perft(start, 1))
        assertEquals(400L, perft(start, 2))
        assertEquals(8902L, perft(start, 3))
    }

    @Test
    fun castlingBlockedWhenAttackedOrOccupied() {
        // White e1 king, h1 rook, f1 attacked by black bishop on b5
        val attackedF1 = FenCodec.parse("4k3/8/8/1b6/8/8/8/4K2R w K - 0 1")
        val movesAttacked = MoveGenerator.generateLegalMoves(attackedF1)
        assertFalse(movesAttacked.any { it.isCastleKingside })

        // White e1 king, h1 rook, f1/g1 clear and safe -> kingside castling legal
        val safeCastle = FenCodec.parse("4k3/8/8/8/8/8/8/4K2R w K - 0 1")
        val movesSafe = MoveGenerator.generateLegalMoves(safeCastle)
        assertTrue(movesSafe.any { it.isCastleKingside })
    }

    @Test
    fun enPassantIllegalWhenHorizontalPinExposed() {
        // Classic horizontal pin: White Ka5, Pb5; Black pc5, rh5 -> bxc6 e.p. exposes Ka5 to rh5!
        val pinnedEp = FenCodec.parse("8/8/8/KPp4r/8/8/8/k7 w - c6 0 1")
        val legal = MoveGenerator.generateLegalMoves(pinnedEp)
        assertFalse(legal.any { it.isEnPassant })

        // Normal legal En Passant
        val legalEp = FenCodec.parse("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val epMoves = MoveGenerator.generateLegalMoves(legalEp).filter { it.isEnPassant }
        assertEquals(1, epMoves.size)
        assertEquals("e5d6", epMoves.first().toUci())
    }

    @Test
    fun allFourPawnPromotionsSupported() {
        val pos = FenCodec.parse("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        val promos = MoveGenerator.generateLegalMoves(pos).filter { it.from == Square.fromAlgebraic("a7") }
        assertEquals(4, promos.size)
        assertEquals(
            setOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT),
            promos.mapNotNull { it.promotion }.toSet()
        )
    }

    @Test
    fun checkmateStalemateFiftyMoveThreefoldAndInsufficientMaterial() {
        // Fool's Mate
        val ctrl = GameController()
        assertNotNull(ctrl.tryMakeMove(SanCodec.parseSan(ctrl.currentPosition, "f3")!!))
        assertNotNull(ctrl.tryMakeMove(SanCodec.parseSan(ctrl.currentPosition, "e5")!!))
        assertNotNull(ctrl.tryMakeMove(SanCodec.parseSan(ctrl.currentPosition, "g4")!!))
        assertNotNull(ctrl.tryMakeMove(SanCodec.parseSan(ctrl.currentPosition, "Qh4")!!))
        assertEquals(GameResult.BLACK_WINS_CHECKMATE, ctrl.gameResult())

        // Stalemate
        val stale = FenCodec.parse("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameResult.DRAW_STALEMATE, MoveGenerator.evaluateGameResult(stale, 1))

        // 50-move rule (halfMoveClock = 100)
        val fifty = FenCodec.parse("4k3/8/8/8/8/8/4R3/4K3 w - - 100 60")
        assertEquals(GameResult.DRAW_FIFTY_MOVE_RULE, MoveGenerator.evaluateGameResult(fifty, 1))

        // Insufficient material K+N vs K
        val insuff = FenCodec.parse("4k3/8/8/8/8/4N3/8/4K3 w - - 0 1")
        assertEquals(GameResult.DRAW_INSUFFICIENT_MATERIAL, MoveGenerator.evaluateGameResult(insuff, 1))

        // Threefold repetition via Nf3-Ng1 / Nf6-Ng8 cycle
        val repCtrl = GameController()
        repeat(2) {
            repCtrl.tryMakeMove(MoveGenerator.findLegalMove(repCtrl.currentPosition, "g1f3")!!)
            repCtrl.tryMakeMove(MoveGenerator.findLegalMove(repCtrl.currentPosition, "g8f6")!!)
            repCtrl.tryMakeMove(MoveGenerator.findLegalMove(repCtrl.currentPosition, "f3g1")!!)
            repCtrl.tryMakeMove(MoveGenerator.findLegalMove(repCtrl.currentPosition, "f6g8")!!)
        }
        assertEquals(GameResult.DRAW_THREEFOLD_REPETITION, repCtrl.gameResult())
    }

    @Test
    fun illegalMoveRejectedByController() {
        val ctrl = GameController()
        val illegalKnightJump = Move(Square.fromAlgebraic("b1")!!, Square.fromAlgebraic("e4")!!)
        assertNull(ctrl.tryMakeMove(illegalKnightJump))
        assertEquals(0, ctrl.history.size)
    }

    @Test
    fun chess960AndVariantsWorkCorrectly() {
        val standardFrom960 = Chess960.generatePosition(518)
        assertEquals(PieceType.KING, standardFrom960.pieceAt(Square.fromAlgebraic("e1")!!)?.type)
        assertEquals(PieceType.ROOK, standardFrom960.pieceAt(Square.fromAlgebraic("a1")!!)?.type)
        assertEquals(PieceType.ROOK, standardFrom960.pieceAt(Square.fromAlgebraic("h1")!!)?.type)

        val random960 = Chess960.generatePosition(250)
        assertEquals(ChessVariant.CHESS960, random960.variant)
        val kingFile = random960.kingSquare(PieceColor.WHITE).file
        assertTrue(kingFile in 1..6)

        // King of the Hill win on d4
        val kothPos = FenCodec.parse("4k3/8/8/8/8/4K3/8/8 w - - 0 1", ChessVariant.KING_OF_THE_HILL)
        val ke4 = MoveGenerator.findLegalMove(kothPos, "e3e4")!!
        val afterKoth = kothPos.applyMove(ke4)
        assertEquals(GameResult.WHITE_WINS_KOTH, MoveGenerator.evaluateGameResult(afterKoth, 1))
    }

    @Test
    fun pgnExportAndParseRoundtrip() {
        val ctrl = GameController()
        listOf("e4", "e5", "Nf3", "Nc6", "Bb5").forEach { san ->
            assertNotNull(ctrl.tryMakeMove(SanCodec.parseSan(ctrl.currentPosition, san)!!))
        }
        val pgn = ctrl.exportPgn(mapOf("White" to "Rukn", "Black" to "Engine"))
        val parsed = PgnCodec.parse(pgn)
        assertEquals(5, parsed.moves.size)
    }

    @Test
    fun bitboardTablesAndOccupancyVerifyConsistency() {
        val start = ChessPosition.standardStart()
        assertEquals(16, Bitboard.popCount(start.occupancyOf(PieceColor.WHITE)))
        assertEquals(16, Bitboard.popCount(start.occupancyOf(PieceColor.BLACK)))
        assertEquals(8, Bitboard.popCount(start.bitboardOf(PieceColor.WHITE, PieceType.PAWN)))
        assertEquals(2, Bitboard.popCount(start.bitboardOf(PieceColor.BLACK, PieceType.ROOK)))

        val d4 = Square.fromAlgebraic("d4")!!.index
        assertEquals(8, Bitboard.popCount(Bitboard.knightAttacks(d4)))
        assertEquals(8, Bitboard.popCount(Bitboard.kingAttacks(d4)))

        // Rook on d4 blocked on d6 and b4: rays stop at blockers (inclusive)
        val blockers = Bitboard.squareMask(Square.fromAlgebraic("d6")!!) or
            Bitboard.squareMask(Square.fromAlgebraic("b4")!!)
        val rookAtt = Bitboard.rookAttacks(d4, blockers)
        assertTrue((rookAtt and Bitboard.squareMask(Square.fromAlgebraic("d6")!!)) != 0L)
        assertFalse((rookAtt and Bitboard.squareMask(Square.fromAlgebraic("d7")!!)) != 0L)
        assertTrue((rookAtt and Bitboard.squareMask(Square.fromAlgebraic("b4")!!)) != 0L)
        assertFalse((rookAtt and Bitboard.squareMask(Square.fromAlgebraic("a4")!!)) != 0L)

        // Bishop on d4 blocked on f6
        val bishopBlocker = Bitboard.squareMask(Square.fromAlgebraic("f6")!!)
        val bishopAtt = Bitboard.bishopAttacks(d4, bishopBlocker)
        assertTrue((bishopAtt and bishopBlocker) != 0L)
        assertFalse((bishopAtt and Bitboard.squareMask(Square.fromAlgebraic("g7")!!)) != 0L)
    }
}
