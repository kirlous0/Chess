package com.example.chess.engine

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.MoveGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    @Test
    fun uciProtocolParserParsesInfoAndBestMove() {
        val infoLine = "info depth 14 multipv 2 score cp 48 wdl 540 410 50 nodes 42000 pv e2e4 c7c5 g1f3"
        val parsedInfo = UciProtocolParser.parseLine(infoLine) as? UciEvent.Info
        assertNotNull(parsedInfo)
        assertEquals(14, parsedInfo!!.depth)
        assertEquals(2, parsedInfo.multiPv)
        assertEquals(48, parsedInfo.centipawns)
        assertEquals(listOf("e2e4", "c7c5", "g1f3"), parsedInfo.pvUci)
        assertNotNull(parsedInfo.wdl)

        val bestLine = "bestmove e2e4 ponder c7c5"
        val parsedBest = UciProtocolParser.parseLine(bestLine) as? UciEvent.BestMove
        assertNotNull(parsedBest)
        assertEquals("e2e4", parsedBest!!.moveUci)
        assertEquals("c7c5", parsedBest.ponderUci)
    }

    @Test
    fun uciClientHandshakeAndBestMoveAreLegal() = runTest {
        val client = RuknUciClient(localUciBinary = null, hashMb = 8)
        val collected = mutableListOf<UciEvent>()
        val job = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            client.events.collect { ev ->
                collected.add(ev)
                if (ev is UciEvent.BestMove) throw kotlinx.coroutines.CancellationException("done")
            }
        }

        assertTrue(client.initialize())
        client.sendCommand(UciCommand.SetOption("MultiPV", "2"))
        client.sendCommand(UciCommand.Position(fen = ChessPosition.INITIAL_FEN, uciMoves = listOf("e2e4")))
        client.sendCommand(UciCommand.Go(depth = 2, moveTimeMs = 400L))
        job.join()

        assertTrue(collected.any { it is UciEvent.UciOk })
        assertTrue(collected.any { it is UciEvent.ReadyOk })
        assertTrue(collected.any { it is UciEvent.Info })
        val best = collected.filterIsInstance<UciEvent.BestMove>().firstOrNull()
        assertNotNull(best)

        val posAfterE4 = ChessPosition.standardStart().applyMove(
            MoveGenerator.findLegalMove(ChessPosition.standardStart(), "e2e4")!!
        )
        assertNotNull(MoveGenerator.findLegalMove(posAfterE4, best!!.moveUci))
        client.shutdown()
    }

    @Test
    fun engineFindsForcedMateInOneAndMultiPvLines() {
        val client = RuknUciClient(localUciBinary = null, hashMb = 8)
        val mateInOne = FenCodec.parse("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1")
        val analysis = client.analyze(mateInOne, EngineConfig(maxDepth = 3, timeLimitMs = 600L, multiPv = 2))
        assertEquals("e1e8", analysis.bestMove?.toUci())
        assertTrue(analysis.lines.size >= 2)
        assertEquals(1, analysis.mateInWhite)
    }

    @Test
    fun botProfilesGenerateLegalMovesAcrossAllStylesAndEloTiers() {
        val engine = BuiltinBitboardEngine(hashMb = 4)
        val pos = FenCodec.parse("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val legal = MoveGenerator.generateLegalMoves(pos)

        for (elo in listOf(200, 800, 1400, 2200)) {
            val (move, _) = BotProfiles.selectBotMove(
                engine = engine,
                position = pos,
                targetElo = elo,
                style = BotStyle.BALANCED,
                baseConfig = EngineConfig(maxDepth = 2, timeLimitMs = 250L),
                plyCount = 4
            )
            assertTrue("Move must be legal for Elo $elo", move in legal)
        }

        BotStyle.entries.forEach { style ->
            val (move, _) = BotProfiles.selectBotMove(
                engine = engine,
                position = pos,
                targetElo = 1200,
                style = style,
                baseConfig = EngineConfig(maxDepth = 2, timeLimitMs = 250L),
                plyCount = 4
            )
            assertTrue("Move must be legal for style ${style.id}", move in legal)
        }
    }

    @Test
    fun engineBenchmarkProducesFiniteRatingAndConfidenceInterval() {
        val summary = EngineBenchmark.runCalibrationMatch(
            targetElo = 1000,
            style = BotStyle.BALANCED,
            gamesToPlay = 2,
            maxMovesPerGame = 16
        )
        assertEquals(2, summary.gamesPlayed)
        assertEquals(2, summary.wins + summary.draws + summary.losses)
        assertTrue(summary.verifiedElo in 100..3200)
        assertTrue(summary.confidenceMargin in 45..320)
    }

    @Test
    fun asyncUciFlowsStreamAnalysisAndBestMove() = runTest {
        val engine: UciEngineInterface = RuknUciClient(localUciBinary = null, hashMb = 8)
        assertTrue(engine.initialize())

        val infoCollected = mutableListOf<UciEvent.Info>()
        var bestCollected: UciEvent.BestMove? = null

        val infoJob = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            engine.analysisUpdates.collect { infoCollected.add(it) }
        }
        val bestJob = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            bestCollected = engine.bestMoveUpdates.first()
        }

        // Forced mate in 1 position: Re1-e8#
        engine.setPosition(fen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1")
        engine.startSearch(depth = 3, moveTimeMs = 500L)
        bestJob.join()
        engine.stopSearch()
        infoJob.cancel()

        assertNotNull(bestCollected)
        assertEquals("e1e8", bestCollected!!.moveUci)
        assertTrue(infoCollected.isNotEmpty())
        assertEquals(1, infoCollected.first().mateIn)
        engine.shutdown()
    }
}
