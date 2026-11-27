package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Type-safe UCI Command contract for communicating with any local chess engine backend
 * (C++ JNI Stockfish wrapper, local UCI binary, or the built-in Bitboard UCI responder).
 */
sealed class UciCommand {
    abstract fun toUciString(): String

    data object Uci : UciCommand() {
        override fun toUciString(): String = "uci"
    }

    data object IsReady : UciCommand() {
        override fun toUciString(): String = "isready"
    }

    data object UciNewGame : UciCommand() {
        override fun toUciString(): String = "ucinewgame"
    }

    data class SetOption(val name: String, val value: String) : UciCommand() {
        override fun toUciString(): String = "setoption name $name value $value"
    }

    data class Position(
        val fen: String? = null,
        val uciMoves: List<String> = emptyList()
    ) : UciCommand() {
        override fun toUciString(): String {
            val base = if (fen == null || fen == ChessPosition.INITIAL_FEN) "position startpos" else "position fen $fen"
            return if (uciMoves.isEmpty()) base else "$base moves ${uciMoves.joinToString(" ")}"
        }
    }

    data class Go(
        val depth: Int? = null,
        val moveTimeMs: Long? = null,
        val nodes: Long? = null
    ) : UciCommand() {
        override fun toUciString(): String = buildString {
            append("go")
            if (depth != null) append(" depth $depth")
            if (moveTimeMs != null) append(" movetime $moveTimeMs")
            if (nodes != null) append(" nodes $nodes")
        }
    }

    data object Stop : UciCommand() {
        override fun toUciString(): String = "stop"
    }

    data object Quit : UciCommand() {
        override fun toUciString(): String = "quit"
    }
}

sealed class UciEvent {
    data class Id(val key: String, val value: String) : UciEvent()
    data object UciOk : UciEvent()
    data object ReadyOk : UciEvent()
    data class Info(
        val depth: Int,
        val multiPv: Int,
        val centipawns: Int?,
        val mateIn: Int?,
        val nodes: Long,
        val wdl: WdlProbability?,
        val pvUci: List<String>,
        val rawLine: String
    ) : UciEvent()
    data class BestMove(val moveUci: String, val ponderUci: String? = null) : UciEvent()
}

interface UciEngineInterface {
    val backendLabel: String
    val events: Flow<UciEvent>
    val analysisUpdates: Flow<UciEvent.Info>
        get() = events.filterIsInstance()
    val bestMoveUpdates: Flow<UciEvent.BestMove>
        get() = events.filterIsInstance()

    suspend fun initialize(): Boolean
    suspend fun sendCommand(command: UciCommand)

    suspend fun setPosition(fen: String? = null, uciMoves: List<String> = emptyList()) {
        sendCommand(UciCommand.Position(fen = fen, uciMoves = uciMoves))
    }

    suspend fun startSearch(depth: Int? = null, moveTimeMs: Long? = null, nodes: Long? = null) {
        sendCommand(UciCommand.Go(depth = depth, moveTimeMs = moveTimeMs, nodes = nodes))
    }

    suspend fun stopSearch() {
        sendCommand(UciCommand.Stop)
    }

    suspend fun evaluatePosition(
        position: ChessPosition,
        config: EngineConfig = EngineConfig(),
        style: BotStyle = BotStyle.BALANCED
    ): EngineAnalysis

    fun stop()
    fun shutdown()
}

object UciProtocolParser {
    fun parseLine(line: String): UciEvent? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed == "uciok" -> UciEvent.UciOk
            trimmed == "readyok" -> UciEvent.ReadyOk
            trimmed.startsWith("id ") -> {
                val rest = trimmed.removePrefix("id ").trim()
                val idx = rest.indexOf(' ')
                if (idx > 0) UciEvent.Id(rest.substring(0, idx), rest.substring(idx + 1).trim())
                else UciEvent.Id("name", rest)
            }
            trimmed.startsWith("bestmove ") -> {
                val parts = trimmed.split(Regex("\\s+"))
                val best = parts.getOrNull(1) ?: return null
                val ponderIdx = parts.indexOf("ponder")
                val ponder = if (ponderIdx != -1) parts.getOrNull(ponderIdx + 1) else null
                UciEvent.BestMove(best, ponder)
            }
            trimmed.startsWith("info ") -> parseInfo(trimmed)
            else -> null
        }
    }

    private fun parseInfo(line: String): UciEvent.Info? {
        val tokens = line.split(Regex("\\s+"))
        var depth = 0
        var multiPv = 1
        var cp: Int? = null
        var mate: Int? = null
        var nodes = 0L
        var wdl: WdlProbability? = null
        val pv = mutableListOf<String>()

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> depth = tokens.getOrNull(++i)?.toIntOrNull() ?: depth
                "multipv" -> multiPv = tokens.getOrNull(++i)?.toIntOrNull() ?: multiPv
                "nodes" -> nodes = tokens.getOrNull(++i)?.toLongOrNull() ?: nodes
                "score" -> {
                    val kind = tokens.getOrNull(++i)
                    val value = tokens.getOrNull(++i)?.toIntOrNull() ?: 0
                    if (kind == "cp") cp = value
                    else if (kind == "mate") mate = value
                }
                "wdl" -> {
                    val w = tokens.getOrNull(++i)?.toIntOrNull() ?: 0
                    val d = tokens.getOrNull(++i)?.toIntOrNull() ?: 0
                    val l = tokens.getOrNull(++i)?.toIntOrNull() ?: 0
                    val sum = (w + d + l).coerceAtLeast(1).toDouble()
                    wdl = WdlProbability(w / sum, d / sum, l / sum)
                }
                "pv" -> {
                    for (j in i + 1 until tokens.size) pv.add(tokens[j])
                    break
                }
            }
            i++
        }
        if (pv.isEmpty() && cp == null && mate == null) return null
        return UciEvent.Info(depth, multiPv, cp, mate, nodes, wdl, pv, line)
    }
}

/**
 * Full Kotlin UCI Session Manager.
 * Automatically binds to NativeStockfishBridge (C++ JNI / local UCI binary) when compiled and present,
 * and seamlessly uses the built-in Bitboard Engine speaking exact UCI protocol otherwise —
 * guaranteeing 100% offline operation and valid move calculation on every Android device.
 */
class RuknUciClient(
    private val localUciBinary: File? = null,
    hashMb: Int = 16
) : UciEngineInterface, ChessEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _events = MutableSharedFlow<UciEvent>(extraBufferCapacity = 64)
    override val events: Flow<UciEvent> = _events.asSharedFlow()

    private val builtinEngine = BuiltinBitboardEngine(hashMb)
    private var searchJob: Job? = null
    private var currentPosition: ChessPosition = ChessPosition.standardStart()
    private var activeMultiPv: Int = 1
    private var activeThreads: Int = 1
    private var activeHashMb: Int = hashMb
    private var activeEloLimit: Int? = null
    private var nativeActive = false

    override val engineName: String
        get() = backendLabel

    override val supportsNnue: Boolean
        get() = nativeActive

    override val backendLabel: String
        get() = when {
            nativeActive -> "C++ JNI Stockfish UCI Bridge"
            else -> "Rukn Bitboard UCI Engine (Kotlin Built-in)"
        }

    override suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        if (NativeStockfishBridge.isLibraryLoaded) {
            nativeActive = NativeStockfishBridge.nativeInit(localUciBinary?.absolutePath ?: "")
            if (nativeActive) {
                scope.launch { pumpNativeOutput() }
                sendCommand(UciCommand.Uci)
                sendCommand(UciCommand.SetOption("UCI_ShowWDL", "true"))
                sendCommand(UciCommand.IsReady)
                return@withContext true
            }
        }
        sendCommand(UciCommand.Uci)
        sendCommand(UciCommand.IsReady)
        true
    }

    override suspend fun sendCommand(command: UciCommand) {
        if (nativeActive) {
            NativeStockfishBridge.nativeSendCommand(command.toUciString())
            return
        }
        when (command) {
            is UciCommand.Uci -> {
                _events.emit(UciEvent.Id("name", backendLabel))
                _events.emit(UciEvent.Id("author", "Rukn Chess Engine Team"))
                _events.emit(UciEvent.UciOk)
            }
            is UciCommand.IsReady -> _events.emit(UciEvent.ReadyOk)
            is UciCommand.UciNewGame -> currentPosition = ChessPosition.standardStart()
            is UciCommand.SetOption -> handleLocalOption(command.name, command.value)
            is UciCommand.Position -> applyUciPosition(command)
            is UciCommand.Go -> {
                builtinEngine.stop()
                searchJob?.cancel()
                searchJob = scope.launch {
                    runLocalSearchAndEmitUci(command)
                }
            }
            is UciCommand.Stop -> {
                builtinEngine.stop()
                searchJob?.join()
            }
            is UciCommand.Quit -> {
                builtinEngine.stop()
                searchJob?.cancel()
            }
        }
    }

    private fun handleLocalOption(name: String, value: String) {
        when (name.lowercase()) {
            "multipv" -> activeMultiPv = value.toIntOrNull()?.coerceIn(1, 5) ?: 1
            "threads" -> activeThreads = value.toIntOrNull()?.coerceIn(1, 4) ?: 1
            "hash" -> activeHashMb = value.toIntOrNull()?.coerceIn(4, 128) ?: 16
            "uci_elo" -> activeEloLimit = value.toIntOrNull()?.coerceIn(100, 3200)
            "uci_limitstrength" -> if (value.equals("false", ignoreCase = true)) activeEloLimit = null
        }
    }

    private fun applyUciPosition(cmd: UciCommand.Position) {
        var pos = if (cmd.fen != null) FenCodec.parse(cmd.fen) else ChessPosition.standardStart()
        for (uci in cmd.uciMoves) {
            val legal = MoveGenerator.findLegalMove(pos, uci) ?: break
            pos = pos.applyMove(legal)
        }
        currentPosition = pos
    }

    private suspend fun runLocalSearchAndEmitUci(cmd: UciCommand.Go) = withContext(Dispatchers.Default) {
        val cfg = EngineConfig(
            maxDepth = cmd.depth ?: 5,
            timeLimitMs = cmd.moveTimeMs ?: 1000L,
            multiPv = activeMultiPv,
            hashMb = activeHashMb,
            threads = activeThreads
        )
        val result = builtinEngine.analyze(currentPosition, cfg)
        val sideSign = if (currentPosition.sideToMove == PieceColor.WHITE) 1 else -1
        for (line in result.lines) {
            val sideCp = line.centipawns * sideSign
            val sideMate = line.mateIn?.let { it * sideSign }
            val w = (line.wdl.win * 1000).roundToInt()
            val d = (line.wdl.draw * 1000).roundToInt()
            val l = (line.wdl.loss * 1000).roundToInt()
            val pvUci = line.pvMoves.map { it.toUci() }
            val scoreToken = if (sideMate != null) "mate $sideMate" else "cp $sideCp"
            val raw = "info depth ${line.depth} multipv ${line.multiPvRank} score $scoreToken wdl $w $d $l nodes ${line.nodes} pv ${pvUci.joinToString(" ")}"
            _events.emit(
                UciEvent.Info(
                    depth = line.depth,
                    multiPv = line.multiPvRank,
                    centipawns = sideCp,
                    mateIn = sideMate,
                    nodes = line.nodes,
                    wdl = line.wdl,
                    pvUci = pvUci,
                    rawLine = raw
                )
            )
        }
        val bestUci = result.bestMove?.toUci() ?: "(none)"
        val ponderUci = result.bestLine?.pvMoves?.getOrNull(1)?.toUci()
        _events.emit(UciEvent.BestMove(bestUci, ponderUci))
    }

    override suspend fun evaluatePosition(
        position: ChessPosition,
        config: EngineConfig,
        style: BotStyle
    ): EngineAnalysis = withContext(Dispatchers.Default) {
        currentPosition = position
        analyze(position, config, style)
    }

    override fun analyze(
        position: ChessPosition,
        config: EngineConfig,
        style: BotStyle
    ): EngineAnalysis {
        currentPosition = position
        if (nativeActive && localUciBinary != null && localUciBinary.exists()) {
            return ExternalUciProcessEngine(localUciBinary).analyze(position, config, style)
        }
        return builtinEngine.analyze(position, config, style)
    }

    override fun stop() {
        if (nativeActive) NativeStockfishBridge.nativeStop()
        builtinEngine.stop()
    }

    override fun shutdown() {
        if (nativeActive) {
            NativeStockfishBridge.nativeShutdown()
            nativeActive = false
        }
        builtinEngine.stop()
        searchJob?.cancel()
    }

    private suspend fun pumpNativeOutput() {
        while (nativeActive) {
            val line = NativeStockfishBridge.nativeReadLine(100) ?: continue
            UciProtocolParser.parseLine(line)?.let { _events.emit(it) }
        }
    }
}
