package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.PieceType
import com.example.chess.core.SanCodec
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class SearchEngine(hashMb: Int = 8) {
    companion object {
        const val INFINITY = 1_000_000
        const val MATE_SCORE = 900_000
        private const val MAX_PLY = 64

        private const val TT_EXACT = 0
        private const val TT_LOWER = 1
        private const val TT_UPPER = 2
    }

    // Fixed-size array-backed Transposition Table to avoid object allocation churn
    private val ttSize: Int
    private val ttKeys: LongArray
    private val ttScores: IntArray
    private val ttDepths: ByteArray
    private val ttFlags: ByteArray
    private val ttMoves: IntArray // packed: from | (to << 6) | (promoOrdinal << 12)

    private val killerMoves = Array(MAX_PLY) { IntArray(2) }
    private val historyTable = Array(12) { IntArray(64) }

    private val stopFlag = AtomicBoolean(false)
    private var startTimeMs = 0L
    private var timeLimitMs = 2000L
    private var nodes = 0L
    private var activeStyle = BotStyle.BALANCED

    init {
        val entries = ((hashMb.coerceIn(2, 32) * 1024 * 1024) / 20).takeHighestOneBit().coerceAtLeast(16384)
        ttSize = entries
        ttKeys = LongArray(entries)
        ttScores = IntArray(entries)
        ttDepths = ByteArray(entries)
        ttFlags = ByteArray(entries)
        ttMoves = IntArray(entries)
    }

    fun requestStop() {
        stopFlag.set(true)
    }

    fun analyze(
        position: ChessPosition,
        config: EngineConfig = EngineConfig(),
        style: BotStyle = BotStyle.BALANCED
    ): EngineAnalysis {
        stopFlag.set(false)
        startTimeMs = System.currentTimeMillis()
        timeLimitMs = config.timeLimitMs.coerceAtLeast(50L)
        nodes = 0L
        activeStyle = style
        clearHeuristics()

        val legalMoves = MoveGenerator.generateLegalMoves(position)
        if (legalMoves.isEmpty()) {
            val isCheck = MoveGenerator.isInCheck(position, position.sideToMove)
            val mate = if (isCheck) (if (position.sideToMove == PieceColor.WHITE) -1 else 1) else null
            val cp = if (isCheck) (if (position.sideToMove == PieceColor.WHITE) -MATE_SCORE else MATE_SCORE) else 0
            return EngineAnalysis(
                lines = emptyList(),
                depthReached = 0,
                nodesSearched = 1,
                elapsedMs = System.currentTimeMillis() - startTimeMs
            )
        }

        val multiPvCount = config.multiPv.coerceIn(1, legalMoves.size)
        val rootScores = HashMap<Move, Int>(legalMoves.size)
        val rootPvs = HashMap<Move, List<Move>>(legalMoves.size)

        var completedDepth = 0
        val maxDepth = config.maxDepth.coerceIn(1, 16)

        for (depth in 1..maxDepth) {
            if (isTimeUp() && depth > 1) break
            val orderedRoot = legalMoves.sortedByDescending { move ->
                rootScores[move] ?: scoreMoveHeuristic(position, move, 0, 0)
            }
            var alpha = -INFINITY
            val beta = INFINITY
            var finishedThisDepth = true

            for (idx in orderedRoot.indices) {
                val move = orderedRoot[idx]
                val next = position.applyMove(move)
                val score = if (multiPvCount > 1 || idx == 0) {
                    -alphaBeta(next, depth - 1, -beta, -alpha, 1, allowNull = true)
                } else {
                    var s = -alphaBeta(next, depth - 1, -alpha - 1, -alpha, 1, allowNull = true)
                    if (s > alpha && !stopFlag.get()) {
                        s = -alphaBeta(next, depth - 1, -beta, -alpha, 1, allowNull = true)
                    }
                    s
                }
                if (stopFlag.get() && depth > 1) {
                    finishedThisDepth = false
                    break
                }
                rootScores[move] = score
                val pv = buildPvFromTt(next, depth - 1, listOf(move))
                rootPvs[move] = pv
                if (multiPvCount == 1 && score > alpha) {
                    alpha = score
                }
            }
            if (finishedThisDepth) {
                completedDepth = depth
            }
        }

        val sortedMoves = legalMoves.sortedByDescending { rootScores[it] ?: -INFINITY }
        val sideSign = if (position.sideToMove == PieceColor.WHITE) 1 else -1

        val lines = sortedMoves.take(multiPvCount).mapIndexed { idx, move ->
            val rawScore = rootScores[move] ?: 0
            val whiteScore = rawScore * sideSign
            val mateIn = scoreToMateIn(whiteScore)
            val pvMoves = rootPvs[move] ?: listOf(move)
            val pvSan = toSanSequence(position, pvMoves)
            EngineLine(
                multiPvRank = idx + 1,
                bestMove = move,
                pvMoves = pvMoves,
                pvSan = pvSan,
                centipawns = whiteScore,
                mateIn = mateIn,
                depth = completedDepth.coerceAtLeast(1),
                nodes = nodes,
                wdl = WdlProbability.fromCentipawns(whiteScore, mateIn)
            )
        }

        return EngineAnalysis(
            lines = lines,
            depthReached = completedDepth.coerceAtLeast(1),
            nodesSearched = nodes,
            elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
        )
    }

    private fun alphaBeta(
        position: ChessPosition,
        depth: Int,
        alphaInit: Int,
        beta: Int,
        ply: Int,
        allowNull: Boolean
    ): Int {
        if ((nodes and 2047L) == 0L && isTimeUp()) {
            stopFlag.set(true)
            return 0
        }
        if (stopFlag.get()) return 0

        if (ply >= MAX_PLY - 1) {
            return Evaluation.evaluate(position, activeStyle)
        }

        // Terminal draw checks (insufficient material / 50-move)
        if (position.halfMoveClock >= 100) return 0

        val inCheck = MoveGenerator.isInCheck(position, position.sideToMove)
        val effDepth = if (inCheck) depth + 1 else depth

        if (effDepth <= 0) {
            return quiescence(position, alphaInit, beta, ply)
        }

        nodes++

        // Transposition Table Lookup
        val ttIdx = ((position.zobristHash and 0x7FFFFFFFFFFFFFFFL) % ttSize).toInt()
        var ttBestPacked = 0
        if (ttKeys[ttIdx] == position.zobristHash) {
            ttBestPacked = ttMoves[ttIdx]
            if (ttDepths[ttIdx].toInt() >= effDepth) {
                val ttScore = adjustMateFromTt(ttScores[ttIdx], ply)
                when (ttFlags[ttIdx].toInt()) {
                    TT_EXACT -> return ttScore
                    TT_LOWER -> if (ttScore >= beta) return ttScore
                    TT_UPPER -> if (ttScore <= alphaInit) return ttScore
                }
            }
        }

        // Null-Move Pruning
        if (allowNull && !inCheck && effDepth >= 3 && hasNonPawnMaterial(position, position.sideToMove)) {
            val r = if (effDepth >= 6) 3 else 2
            val nullPos = position.makeNullMove()
            val nullScore = -alphaBeta(nullPos, effDepth - 1 - r, -beta, -beta + 1, ply + 1, allowNull = false)
            if (stopFlag.get()) return 0
            if (nullScore >= beta) return beta
        }

        val legalMoves = MoveGenerator.generateLegalMoves(position)
        if (legalMoves.isEmpty()) {
            return if (inCheck) -MATE_SCORE + ply else 0
        }

        var alpha = alphaInit
        var bestScore = -INFINITY
        var bestMovePacked = 0
        var flag = TT_UPPER

        val ordered = orderMoves(position, legalMoves, ply, ttBestPacked)

        for (i in ordered.indices) {
            val move = ordered[i]
            val next = position.applyMove(move)
            var score: Int

            // Late Move Reductions (LMR) for quiet late moves
            val canReduce = i >= 4 && effDepth >= 3 && !inCheck && !move.isCapture && move.promotion == null
            if (canReduce) {
                val reduction = if (i >= 8) 2 else 1
                score = -alphaBeta(next, effDepth - 1 - reduction, -alpha - 1, -alpha, ply + 1, allowNull = true)
                if (score > alpha && !stopFlag.get()) {
                    score = -alphaBeta(next, effDepth - 1, -beta, -alpha, ply + 1, allowNull = true)
                }
            } else if (i == 0) {
                score = -alphaBeta(next, effDepth - 1, -beta, -alpha, ply + 1, allowNull = true)
            } else {
                // PVS zero-window probe
                score = -alphaBeta(next, effDepth - 1, -alpha - 1, -alpha, ply + 1, allowNull = true)
                if (score > alpha && score < beta && !stopFlag.get()) {
                    score = -alphaBeta(next, effDepth - 1, -beta, -alpha, ply + 1, allowNull = true)
                }
            }

            if (stopFlag.get()) return 0

            if (score > bestScore) {
                bestScore = score
                bestMovePacked = packMove(move)
                if (score > alpha) {
                    alpha = score
                    flag = TT_EXACT
                    if (alpha >= beta) {
                        flag = TT_LOWER
                        if (!move.isCapture && ply < MAX_PLY) {
                            killerMoves[ply][1] = killerMoves[ply][0]
                            killerMoves[ply][0] = bestMovePacked
                            val piece = position.pieceAt(move.from)
                            if (piece != null) {
                                val pIdx = com.example.chess.core.Zobrist.pieceIndex(piece)
                                historyTable[pIdx][move.to.index] += effDepth * effDepth
                            }
                        }
                        break
                    }
                }
            }
        }

        // Store in TT
        ttKeys[ttIdx] = position.zobristHash
        ttScores[ttIdx] = adjustMateToTt(bestScore, ply)
        ttDepths[ttIdx] = effDepth.toByte()
        ttFlags[ttIdx] = flag.toByte()
        if (bestMovePacked != 0) ttMoves[ttIdx] = bestMovePacked

        return bestScore
    }

    private fun quiescence(position: ChessPosition, alphaInit: Int, beta: Int, ply: Int): Int {
        if ((nodes and 2047L) == 0L && isTimeUp()) {
            stopFlag.set(true)
            return 0
        }
        nodes++
        val standPat = Evaluation.evaluate(position, activeStyle)
        if (standPat >= beta) return beta
        var alpha = maxOf(alphaInit, standPat)
        if (ply >= MAX_PLY - 1) return standPat

        val captures = MoveGenerator.generatePseudoLegalMoves(position, capturesOnly = true)
            .sortedByDescending { scoreMoveHeuristic(position, it, ply, 0) }

        val movingSide = position.sideToMove
        for (move in captures) {
            val next = position.applyMove(move)
            if (MoveGenerator.isInCheck(next, movingSide)) continue
            val score = -quiescence(next, -beta, -alpha, ply + 1)
            if (stopFlag.get()) return 0
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(position: ChessPosition, moves: List<Move>, ply: Int, ttPacked: Int): List<Move> {
        return moves.sortedByDescending { scoreMoveHeuristic(position, it, ply, ttPacked) }
    }

    private fun scoreMoveHeuristic(position: ChessPosition, move: Move, ply: Int, ttPacked: Int): Int {
        val packed = packMove(move)
        if (ttPacked != 0 && packed == ttPacked) return 1_000_000
        var score = 0
        if (move.isCapture) {
            val victim = move.capturedPiece?.type ?: PieceType.PAWN
            val attacker = position.pieceAt(move.from)?.type ?: PieceType.PAWN
            score += 100_000 + victim.centipawnValue * 10 - attacker.centipawnValue
        }
        val promo = move.promotion
        if (promo != null) {
            score += 80_000 + promo.centipawnValue
        }
        if (ply < MAX_PLY) {
            if (packed == killerMoves[ply][0]) score += 60_000
            else if (packed == killerMoves[ply][1]) score += 50_000
        }
        val piece = position.pieceAt(move.from)
        if (piece != null) {
            val pIdx = com.example.chess.core.Zobrist.pieceIndex(piece)
            score += historyTable[pIdx][move.to.index].coerceAtMost(40_000)
        }
        return score
    }

    private fun buildPvFromTt(startPos: ChessPosition, maxSteps: Int, prefix: List<Move>): List<Move> {
        val result = prefix.toMutableList()
        var pos = startPos
        val seen = HashSet<Long>()
        for (step in 0 until maxSteps.coerceAtMost(8)) {
            if (!seen.add(pos.zobristHash)) break
            val ttIdx = ((pos.zobristHash and 0x7FFFFFFFFFFFFFFFL) % ttSize).toInt()
            if (ttKeys[ttIdx] != pos.zobristHash || ttMoves[ttIdx] == 0) break
            val packed = ttMoves[ttIdx]
            val legal = MoveGenerator.generateLegalMoves(pos)
            val m = legal.firstOrNull { packMove(it) == packed } ?: break
            result.add(m)
            pos = pos.applyMove(m)
        }
        return result
    }

    private fun toSanSequence(startPos: ChessPosition, moves: List<Move>): List<String> {
        val list = ArrayList<String>(moves.size)
        var pos = startPos
        for (m in moves) {
            val legal = MoveGenerator.generateLegalMoves(pos)
            if (m !in legal) break
            list.add(SanCodec.toSan(pos, m, legal))
            pos = pos.applyMove(m)
        }
        return list
    }

    private fun hasNonPawnMaterial(position: ChessPosition, color: PieceColor): Boolean {
        for (i in 0 until 64) {
            val p = position.board[i] ?: continue
            if (p.color == color && p.type != PieceType.KING && p.type != PieceType.PAWN) return true
        }
        return false
    }

    private fun packMove(move: Move): Int {
        val promo = (move.promotion?.ordinal ?: 0) + 1
        return (move.from.index) or (move.to.index shl 6) or (promo shl 12)
    }

    private fun adjustMateToTt(score: Int, ply: Int): Int {
        return when {
            score > MATE_SCORE - 1000 -> score + ply
            score < -MATE_SCORE + 1000 -> score - ply
            else -> score
        }
    }

    private fun adjustMateFromTt(score: Int, ply: Int): Int {
        return when {
            score > MATE_SCORE - 1000 -> score - ply
            score < -MATE_SCORE + 1000 -> score + ply
            else -> score
        }
    }

    private fun scoreToMateIn(whiteScore: Int): Int? {
        if (abs(whiteScore) <= MATE_SCORE - 1000) return null
        val plies = MATE_SCORE - abs(whiteScore)
        val moves = (plies + 1) / 2
        return if (whiteScore > 0) moves.coerceAtLeast(1) else -moves.coerceAtLeast(1)
    }

    private fun clearHeuristics() {
        for (i in 0 until MAX_PLY) {
            killerMoves[i][0] = 0
            killerMoves[i][1] = 0
        }
        for (p in 0 until 12) {
            historyTable[p].fill(0)
        }
    }

    private fun isTimeUp(): Boolean {
        return (System.currentTimeMillis() - startTimeMs) >= timeLimitMs
    }
}
