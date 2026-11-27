package com.example.chess.core

data class PlayedMoveRecord(
    val ply: Int,
    val move: Move,
    val san: String,
    val positionBefore: ChessPosition,
    val positionAfter: ChessPosition,
    val timeSpentMs: Long = 0L
)

class GameController(
    initialPosition: ChessPosition = ChessPosition.standardStart()
) {
    var startPosition: ChessPosition = initialPosition
        private set

    var currentPosition: ChessPosition = initialPosition
        private set

    private val _history = mutableListOf<PlayedMoveRecord>()
    val history: List<PlayedMoveRecord> get() = _history

    private val _redoStack = mutableListOf<PlayedMoveRecord>()
    private val positionCounts = HashMap<Long, Int>()

    var manualResult: GameResult? = null
        private set

    init {
        positionCounts[initialPosition.zobristHash] = 1
    }

    fun reset(position: ChessPosition = ChessPosition.standardStart()) {
        startPosition = position
        currentPosition = position
        _history.clear()
        _redoStack.clear()
        positionCounts.clear()
        positionCounts[position.zobristHash] = 1
        manualResult = null
    }

    fun legalMoves(): List<Move> {
        if (gameResult().isFinished) return emptyList()
        return MoveGenerator.generateLegalMoves(currentPosition)
    }

    fun tryMakeMove(move: Move, timeSpentMs: Long = 0L): PlayedMoveRecord? {
        if (gameResult().isFinished) return null
        val legal = MoveGenerator.generateLegalMoves(currentPosition)
        val matched = legal.firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: return null

        val san = SanCodec.toSan(currentPosition, matched, legal)
        val next = currentPosition.applyMove(matched)
        val record = PlayedMoveRecord(
            ply = _history.size + 1,
            move = matched,
            san = san,
            positionBefore = currentPosition,
            positionAfter = next,
            timeSpentMs = timeSpentMs
        )
        _history.add(record)
        _redoStack.clear()
        currentPosition = next
        positionCounts[next.zobristHash] = (positionCounts[next.zobristHash] ?: 0) + 1
        return record
    }

    fun undo(): Boolean {
        if (_history.isEmpty()) return false
        val last = _history.removeAt(_history.lastIndex)
        val count = positionCounts[last.positionAfter.zobristHash] ?: 1
        if (count <= 1) positionCounts.remove(last.positionAfter.zobristHash)
        else positionCounts[last.positionAfter.zobristHash] = count - 1
        currentPosition = last.positionBefore
        _redoStack.add(last)
        manualResult = null
        return true
    }

    fun redo(): PlayedMoveRecord? {
        if (_redoStack.isEmpty()) return null
        val item = _redoStack.removeAt(_redoStack.lastIndex)
        _history.add(item)
        currentPosition = item.positionAfter
        positionCounts[item.positionAfter.zobristHash] = (positionCounts[item.positionAfter.zobristHash] ?: 0) + 1
        return item
    }

    fun canUndo(): Boolean = _history.isNotEmpty()
    fun canRedo(): Boolean = _redoStack.isNotEmpty()

    fun setManualResult(result: GameResult) {
        manualResult = result
    }

    fun gameResult(): GameResult {
        manualResult?.let { return it }
        val count = positionCounts[currentPosition.zobristHash] ?: 1
        return MoveGenerator.evaluateGameResult(currentPosition, count)
    }

    fun positionAtPly(ply: Int): ChessPosition {
        if (ply <= 0) return startPosition
        val idx = (ply - 1).coerceIn(0, _history.lastIndex)
        return if (_history.isEmpty()) startPosition else _history[idx].positionAfter
    }

    fun repetitionCount(hash: Long): Int = positionCounts[hash] ?: 0

    fun exportPgn(headers: Map<String, String> = emptyMap()): String {
        return PgnCodec.export(
            headers = headers,
            initialPosition = startPosition,
            moves = _history.map { it.move },
            sanMoves = _history.map { it.san },
            result = gameResult()
        )
    }
}
