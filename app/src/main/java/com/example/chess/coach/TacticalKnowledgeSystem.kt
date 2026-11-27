package com.example.chess.coach

import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.Piece
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.Square
import kotlin.math.abs

enum class TacticalTheme(val nameEn: String, val nameAr: String) {
    FORK("Fork", "شوكة تكتيكية"),
    PIN("Pin", "تثبيت"),
    SKEWER("Skewer", "سيخ / اختراق"),
    DISCOVERED_ATTACK("Discovered Attack", "هجوم مكشوف"),
    DOUBLE_CHECK("Double Check", "كش مزدوج"),
    BACK_RANK_THREAT("Back Rank Threat", "تهديد الصف الخلفي"),
    HANGING_PIECE("Hanging Piece", "قطعة غير محمية"),
    OUTPOST("Strong Outpost", "نقطة ارتكاز قوية"),
    OPEN_FILE("Open File Control", "السيطرة على عمود مفتوح"),
    PASSED_PAWN("Passed Pawn", "بيدق سالك"),
    WEAK_PAWN_STRUCTURE("Weak Pawn Structure", "ضعف هيكل البيادق"),
    KING_SAFETY("King Safety", "أمان الملك"),
    OPPOSITION("Endgame Opposition", "المقابلة في النهايات"),
    ZUGZWANG("Zugzwang Pressure", "ضغط الزوغزوانغ"),
    CENTER_CONTROL("Center Control", "السيطرة على المركز"),
    DEVELOPMENT("Piece Development", "انتشار القطع")
}

data class PositionKnowledgeReport(
    val detectedThemes: List<TacticalTheme>,
    val hangingEnemySquares: List<Square>,
    val hangingFriendlySquares: List<Square>,
    val forkSquares: List<Square>,
    val openFiles: List<Int>,
    val whitePassedPawns: List<Square>,
    val blackPassedPawns: List<Square>,
    val isEndgame: Boolean,
    val kingSafetyWhiteOk: Boolean,
    val kingSafetyBlackOk: Boolean
)

object TacticalKnowledgeSystem {
    fun analyzePosition(
        positionBefore: ChessPosition?,
        positionAfter: ChessPosition,
        lastMove: Move?
    ): PositionKnowledgeReport {
        val themes = LinkedHashSet<TacticalTheme>()
        val mover = lastMove?.let { positionBefore?.sideToMove } ?: positionAfter.sideToMove.opposite()

        val hangingFriendly = findHangingPieces(positionAfter, mover)
        val hangingEnemy = findHangingPieces(positionAfter, mover.opposite())

        if (hangingFriendly.isNotEmpty()) themes.add(TacticalTheme.HANGING_PIECE)

        val forks = mutableListOf<Square>()
        if (lastMove != null) {
            val movedPiece = positionAfter.pieceAt(lastMove.to)
            if (movedPiece != null) {
                val attackedTargets = getAttackedEnemyPieces(positionAfter, lastMove.to, movedPiece)
                val highTargets = attackedTargets.filter {
                    val v = positionAfter.pieceAt(it)?.type?.centipawnValue ?: 0
                    v > movedPiece.type.centipawnValue || it in hangingEnemy
                }
                if (highTargets.size >= 2) {
                    themes.add(TacticalTheme.FORK)
                    forks.add(lastMove.to)
                }
            }
        } else {
            // Static FEN evaluation: check if any non-king/queen piece currently attacks >= 2 higher-value or hanging enemy pieces
            for (i in 0 until 64) {
                val piece = positionAfter.board[i] ?: continue
                if (piece.type == PieceType.QUEEN || piece.type == PieceType.KING) continue
                val sq = Square(i)
                val oppHanging = findHangingPieces(positionAfter, piece.color.opposite())
                val targets = getAttackedEnemyPieces(positionAfter, sq, piece).filter { targetSq ->
                    val targetPiece = positionAfter.pieceAt(targetSq)
                    (targetPiece != null && targetPiece.type.centipawnValue > piece.type.centipawnValue) ||
                        targetSq in oppHanging
                }
                if (targets.size >= 2) {
                    themes.add(TacticalTheme.FORK)
                    forks.add(sq)
                }
            }
        }
        if (lastMove != null) {
            val movedPiece = positionAfter.pieceAt(lastMove.to)
            if (positionBefore != null && isDiscoveredAttack(positionBefore, positionAfter, lastMove, mover)) {
                themes.add(TacticalTheme.DISCOVERED_ATTACK)
            }
            if (MoveGenerator.isInCheck(positionAfter, mover.opposite())) {
                val attackersOnKing = countKingAttackers(positionAfter, mover.opposite(), mover)
                if (attackersOnKing >= 2) themes.add(TacticalTheme.DOUBLE_CHECK)
            }
            // Development / Center check in opening
            if (positionAfter.fullMoveNumber <= 12 && movedPiece != null) {
                if (lastMove.to.file in 2..5 && lastMove.to.rank in 2..5) {
                    themes.add(TacticalTheme.CENTER_CONTROL)
                }
                if (movedPiece.type in setOf(PieceType.KNIGHT, PieceType.BISHOP)) {
                    themes.add(TacticalTheme.DEVELOPMENT)
                }
            }
        }

        if (hasPinOrSkewer(positionAfter, mover) || hasPinOrSkewer(positionAfter, mover.opposite())) {
            themes.add(TacticalTheme.PIN)
        }
        if (hasBackRankVulnerability(positionAfter, mover.opposite()) || hasBackRankVulnerability(positionAfter, mover)) {
            themes.add(TacticalTheme.BACK_RANK_THREAT)
        }

        val openFiles = findOpenFiles(positionAfter)
        if (openFiles.isNotEmpty() && hasRookOnFiles(positionAfter, openFiles, mover)) {
            themes.add(TacticalTheme.OPEN_FILE)
        }

        val wPassed = findPassedPawns(positionAfter, PieceColor.WHITE)
        val bPassed = findPassedPawns(positionAfter, PieceColor.BLACK)
        if (wPassed.isNotEmpty() || bPassed.isNotEmpty()) {
            themes.add(TacticalTheme.PASSED_PAWN)
        }

        if (hasOutpost(positionAfter, mover)) {
            themes.add(TacticalTheme.OUTPOST)
        }

        val isEndgame = countNonKingMinorMajor(positionAfter) <= 6
        if (isEndgame) {
            val wk = positionAfter.kingSquare(PieceColor.WHITE)
            val bk = positionAfter.kingSquare(PieceColor.BLACK)
            if (wk.isValid() && bk.isValid()) {
                val df = abs(wk.file - bk.file)
                val dr = abs(wk.rank - bk.rank)
                if ((df == 0 && dr == 2) || (dr == 0 && df == 2) || (df == 2 && dr == 2)) {
                    themes.add(TacticalTheme.OPPOSITION)
                }
            }
        }

        val wkSafe = isKingReasonablySafe(positionAfter, PieceColor.WHITE)
        val bkSafe = isKingReasonablySafe(positionAfter, PieceColor.BLACK)
        if (!wkSafe || !bkSafe) {
            themes.add(TacticalTheme.KING_SAFETY)
        }

        if (hasDoubledOrIsolatedPawns(positionAfter, mover.opposite())) {
            themes.add(TacticalTheme.WEAK_PAWN_STRUCTURE)
        }

        return PositionKnowledgeReport(
            detectedThemes = themes.toList(),
            hangingEnemySquares = hangingEnemy,
            hangingFriendlySquares = hangingFriendly,
            forkSquares = forks,
            openFiles = openFiles,
            whitePassedPawns = wPassed,
            blackPassedPawns = bPassed,
            isEndgame = isEndgame,
            kingSafetyWhiteOk = wkSafe,
            kingSafetyBlackOk = bkSafe
        )
    }

    private fun findHangingPieces(pos: ChessPosition, owner: PieceColor): List<Square> {
        val result = mutableListOf<Square>()
        val opp = owner.opposite()
        val oppTurnPos = if (pos.sideToMove == opp) pos else pos.makeNullMove()
        val ownTurnPos = if (pos.sideToMove == owner) pos else pos.makeNullMove()

        for (i in 0 until 64) {
            val p = pos.board[i] ?: continue
            if (p.color != owner || p.type == PieceType.KING || p.type == PieceType.PAWN) continue
            val sq = Square(i)
            val attacked = MoveGenerator.isSquareAttacked(oppTurnPos, sq, opp)
            val defended = MoveGenerator.isSquareAttacked(ownTurnPos, sq, owner)
            if (attacked && !defended) result.add(sq)
        }
        return result
    }

    private fun getAttackedEnemyPieces(pos: ChessPosition, from: Square, piece: Piece): List<Square> {
        val targets = mutableListOf<Square>()
        val opp = piece.color.opposite()
        val testPos = if (pos.sideToMove == piece.color) pos else pos.makeNullMove()
        for (i in 0 until 64) {
            val p = pos.board[i] ?: continue
            if (p.color != opp) continue
            val sq = Square(i)
            if (canPieceDirectlyAttack(testPos, from, sq, piece)) {
                targets.add(sq)
            }
        }
        return targets
    }

    private fun canPieceDirectlyAttack(pos: ChessPosition, from: Square, to: Square, piece: Piece): Boolean {
        val df = to.file - from.file
        val dr = to.rank - from.rank
        return when (piece.type) {
            PieceType.KNIGHT -> (abs(df) == 1 && abs(dr) == 2) || (abs(df) == 2 && abs(dr) == 1)
            PieceType.KING -> abs(df) <= 1 && abs(dr) <= 1 && (df != 0 || dr != 0)
            PieceType.PAWN -> {
                val dir = if (piece.color == PieceColor.WHITE) 1 else -1
                dr == dir && abs(df) == 1
            }
            PieceType.BISHOP -> abs(df) == abs(dr) && df != 0 && isLineClear(pos, from, to)
            PieceType.ROOK -> (df == 0 || dr == 0) && (df != 0 || dr != 0) && isLineClear(pos, from, to)
            PieceType.QUEEN -> (abs(df) == abs(dr) || df == 0 || dr == 0) && (df != 0 || dr != 0) && isLineClear(pos, from, to)
        }
    }

    private fun isLineClear(pos: ChessPosition, from: Square, to: Square): Boolean {
        val stepF = Integer.signum(to.file - from.file)
        val stepR = Integer.signum(to.rank - from.rank)
        var f = from.file + stepF
        var r = from.rank + stepR
        while (f != to.file || r != to.rank) {
            if (pos.pieceAt(Square.of(f, r)) != null) return false
            f += stepF
            r += stepR
        }
        return true
    }

    private fun isDiscoveredAttack(before: ChessPosition, after: ChessPosition, move: Move, mover: PieceColor): Boolean {
        val opp = mover.opposite()
        val beforeOppTurn = if (before.sideToMove == opp) before else before.makeNullMove()
        val afterOppTurn = if (after.sideToMove == opp) after else after.makeNullMove()
        for (i in 0 until 64) {
            val p = after.board[i] ?: continue
            if (p.color == opp && p.type.centipawnValue >= 320) {
                val sq = Square(i)
                if (!MoveGenerator.isSquareAttacked(beforeOppTurn, sq, mover) &&
                    MoveGenerator.isSquareAttacked(afterOppTurn, sq, mover) &&
                    after.pieceAt(move.to)?.let { !canPieceDirectlyAttack(after, move.to, sq, it) } == true
                ) {
                    return true
                }
            }
        }
        return false
    }

    private fun countKingAttackers(pos: ChessPosition, kingOwner: PieceColor, attacker: PieceColor): Int {
        val kingSq = pos.kingSquare(kingOwner)
        if (!kingSq.isValid()) return 0
        var count = 0
        for (i in 0 until 64) {
            val p = pos.board[i] ?: continue
            if (p.color == attacker && canPieceDirectlyAttack(pos, Square(i), kingSq, p)) count++
        }
        return count
    }

    private fun hasPinOrSkewer(pos: ChessPosition, attacker: PieceColor): Boolean {
        val opp = attacker.opposite()
        val oppKing = pos.kingSquare(opp)
        if (!oppKing.isValid()) return false
        val dirs = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for ((df, dr) in dirs) {
            var f = oppKing.file + df
            var r = oppKing.rank + dr
            var blocker: Piece? = null
            while (f in 0..7 && r in 0..7) {
                val p = pos.pieceAt(Square.of(f, r))
                if (p != null) {
                    if (blocker == null) {
                        if (p.color == opp) blocker = p else break
                    } else {
                        if (p.color == attacker) {
                            val isDiag = df != 0 && dr != 0
                            if ((isDiag && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) ||
                                (!isDiag && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN))
                            ) return true
                        }
                        break
                    }
                }
                f += df
                r += dr
            }
        }
        return false
    }

    private fun hasBackRankVulnerability(pos: ChessPosition, color: PieceColor): Boolean {
        val homeRank = if (color == PieceColor.WHITE) 0 else 7
        val shieldRank = if (color == PieceColor.WHITE) 1 else 6
        val kingSq = pos.kingSquare(color)
        if (!kingSq.isValid() || kingSq.rank != homeRank) return false
        for (df in -1..1) {
            val f = kingSq.file + df
            if (f in 0..7) {
                val p = pos.pieceAt(Square.of(f, shieldRank))
                if (p == null || p.color != color || p.type != PieceType.PAWN) return false
            }
        }
        return true
    }

    private fun findOpenFiles(pos: ChessPosition): List<Int> {
        val list = mutableListOf<Int>()
        for (f in 0..7) {
            var hasPawn = false
            for (r in 1..6) {
                if (pos.pieceAt(Square.of(f, r))?.type == PieceType.PAWN) {
                    hasPawn = true
                    break
                }
            }
            if (!hasPawn) list.add(f)
        }
        return list
    }

    private fun hasRookOnFiles(pos: ChessPosition, files: List<Int>, color: PieceColor): Boolean {
        for (f in files) {
            for (r in 0..7) {
                val p = pos.pieceAt(Square.of(f, r))
                if (p != null && p.color == color && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                    return true
                }
            }
        }
        return false
    }

    private fun findPassedPawns(pos: ChessPosition, color: PieceColor): List<Square> {
        val list = mutableListOf<Square>()
        val dir = if (color == PieceColor.WHITE) 1 else -1
        for (i in 0 until 64) {
            val p = pos.board[i] ?: continue
            if (p.color != color || p.type != PieceType.PAWN) continue
            val sq = Square(i)
            var passed = true
            var r = sq.rank + dir
            while (r in 1..6) {
                for (df in -1..1) {
                    val f = sq.file + df
                    if (f in 0..7) {
                        val ep = pos.pieceAt(Square.of(f, r))
                        if (ep != null && ep.color != color && ep.type == PieceType.PAWN) {
                            passed = false
                            break
                        }
                    }
                }
                if (!passed) break
                r += dir
            }
            if (passed) list.add(sq)
        }
        return list
    }

    private fun hasOutpost(pos: ChessPosition, color: PieceColor): Boolean {
        val targetRanks = if (color == PieceColor.WHITE) 4..5 else 2..3
        for (r in targetRanks) {
            for (f in 2..5) {
                val p = pos.pieceAt(Square.of(f, r))
                if (p != null && p.color == color && p.type == PieceType.KNIGHT) return true
            }
        }
        return false
    }

    private fun countNonKingMinorMajor(pos: ChessPosition): Int {
        var c = 0
        for (i in 0 until 64) {
            val t = pos.board[i]?.type ?: continue
            if (t != PieceType.KING && t != PieceType.PAWN) c++
        }
        return c
    }

    private fun isKingReasonablySafe(pos: ChessPosition, color: PieceColor): Boolean {
        val k = pos.kingSquare(color)
        if (!k.isValid()) return true
        // Castled or tucked on edge in opening/middlegame
        val homeRank = if (color == PieceColor.WHITE) 0 else 7
        return if (countNonKingMinorMajor(pos) <= 4) true else k.rank == homeRank && (k.file <= 2 || k.file >= 6)
    }

    private fun hasDoubledOrIsolatedPawns(pos: ChessPosition, color: PieceColor): Boolean {
        val counts = IntArray(8)
        for (i in 0 until 64) {
            val p = pos.board[i] ?: continue
            if (p.color == color && p.type == PieceType.PAWN) counts[i and 7]++
        }
        for (f in 0..7) {
            if (counts[f] > 1) return true
            if (counts[f] == 1 && (f == 0 || counts[f - 1] == 0) && (f == 7 || counts[f + 1] == 0)) return true
        }
        return false
    }
}
