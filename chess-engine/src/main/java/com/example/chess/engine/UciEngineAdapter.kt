package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.PieceColor
import com.example.chess.core.SanCodec
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicBoolean

interface ChessEngine {
    val engineName: String
    val supportsNnue: Boolean
    fun analyze(position: ChessPosition, config: EngineConfig, style: BotStyle = BotStyle.BALANCED): EngineAnalysis
    fun stop()
}

class BuiltinBitboardEngine(hashMb: Int = 16) : ChessEngine {
    private val search = SearchEngine(hashMb)

    override val engineName: String = "Rukn Bitboard PVS/TT Engine"
    override val supportsNnue: Boolean = false

    override fun analyze(position: ChessPosition, config: EngineConfig, style: BotStyle): EngineAnalysis {
        val adjustedConfig = when (config.performanceMode) {
            PerformanceMode.LOW_POWER -> config.copy(
                maxDepth = config.maxDepth.coerceAtMost(4),
                timeLimitMs = config.timeLimitMs.coerceAtMost(700L)
            )
            PerformanceMode.BALANCED -> config
            PerformanceMode.HIGH_PERFORMANCE -> config.copy(
                maxDepth = (config.maxDepth + 1).coerceAtMost(10),
                timeLimitMs = (config.timeLimitMs * 1.3).toLong().coerceAtMost(8000L)
            )
        }
        return search.analyze(position, adjustedConfig, style)
    }

    override fun stop() {
        search.requestStop()
    }
}

/**
 * Optional UCI external process adapter (e.g., if an Android device has a locally-imported
 * ARM64 Stockfish UCI binary in app-private storage). Falls back cleanly to BuiltinBitboardEngine
 * when no external binary is present.
 */
class ExternalUciProcessEngine(
    private val binaryFile: File
) : ChessEngine {
    override val engineName: String = "External UCI (${binaryFile.name})"
    override val supportsNnue: Boolean = true
    private val stopped = AtomicBoolean(false)
    private var process: Process? = null

    fun isAvailable(): Boolean = binaryFile.exists() && binaryFile.canExecute()

    override fun analyze(position: ChessPosition, config: EngineConfig, style: BotStyle): EngineAnalysis {
        stopped.set(false)
        val startMs = System.currentTimeMillis()
        val p = ProcessBuilder(binaryFile.absolutePath).redirectErrorStream(true).start()
        process = p
        val writer = BufferedWriter(OutputStreamWriter(p.outputStream))
        val reader = BufferedReader(InputStreamReader(p.inputStream))

        fun send(cmd: String) {
            writer.write(cmd)
            writer.newLine()
            writer.flush()
        }

        val linesMap = LinkedHashMap<Int, EngineLine>()
        var maxDepthSeen = 1
        var maxNodesSeen = 0L

        try {
            send("uci")
            send("setoption name Threads value ${config.threads.coerceIn(1, 4)}")
            send("setoption name Hash value ${config.hashMb.coerceIn(8, 128)}")
            send("setoption name MultiPV value ${config.multiPv.coerceIn(1, 5)}")
            send("isready")
            while (true) {
                val line = reader.readLine() ?: break
                if (line.trim() == "readyok") break
            }
            send("position fen ${FenCodec.serialize(position)}")
            send("go depth ${config.maxDepth.coerceIn(1, 20)} movetime ${config.timeLimitMs.coerceAtLeast(100L)}")

            while (!stopped.get()) {
                val line = reader.readLine() ?: break
                if (line.startsWith("info ")) {
                    parseUciInfo(position, line)?.let { parsed ->
                        linesMap[parsed.multiPvRank] = parsed
                        maxDepthSeen = maxOf(maxDepthSeen, parsed.depth)
                        maxNodesSeen = maxOf(maxNodesSeen, parsed.nodes)
                    }
                } else if (line.startsWith("bestmove ")) {
                    break
                }
            }
            send("quit")
        } finally {
            p.destroy()
            process = null
        }

        return EngineAnalysis(
            lines = linesMap.values.sortedBy { it.multiPvRank },
            depthReached = maxDepthSeen,
            nodesSearched = maxNodesSeen,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            engineName = engineName
        )
    }

    override fun stop() {
        stopped.set(true)
        process?.destroy()
    }

    private fun parseUciInfo(position: ChessPosition, line: String): EngineLine? {
        val tokens = line.split(Regex("\\s+"))
        var multiPv = 1
        var depth = 1
        var nodes = 0L
        var cp = 0
        var mateIn: Int? = null
        val pvMoves = mutableListOf<Move>()
        val pvSan = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            when (tokens[i]) {
                "multipv" -> multiPv = tokens.getOrNull(++i)?.toIntOrNull() ?: 1
                "depth" -> depth = tokens.getOrNull(++i)?.toIntOrNull() ?: 1
                "nodes" -> nodes = tokens.getOrNull(++i)?.toLongOrNull() ?: 0L
                "cp" -> {
                    val raw = tokens.getOrNull(++i)?.toIntOrNull() ?: 0
                    cp = if (position.sideToMove == PieceColor.WHITE) raw else -raw
                }
                "mate" -> {
                    val raw = tokens.getOrNull(++i)?.toIntOrNull() ?: 1
                    val mateScore = if (position.sideToMove == PieceColor.WHITE) raw else -raw
                    mateIn = mateScore
                    cp = if (mateScore > 0) SearchEngine.MATE_SCORE else -SearchEngine.MATE_SCORE
                }
                "pv" -> {
                    var pos = position
                    for (j in i + 1 until tokens.size) {
                        val m = MoveGenerator.findLegalMove(pos, tokens[j]) ?: break
                        pvMoves.add(m)
                        pvSan.add(SanCodec.toSan(pos, m))
                        pos = pos.applyMove(m)
                    }
                    break
                }
            }
            i++
        }
        val first = pvMoves.firstOrNull() ?: return null
        return EngineLine(
            multiPvRank = multiPv,
            bestMove = first,
            pvMoves = pvMoves,
            pvSan = pvSan,
            centipawns = cp,
            mateIn = mateIn,
            depth = depth,
            nodes = nodes,
            wdl = WdlProbability.fromCentipawns(cp, mateIn)
        )
    }
}
