package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.MoveGenerator
import com.example.chess.core.SanCodec
import com.example.chess.sound.ChessSound
import com.example.chess.sound.SoundEffectManager
import com.example.chess.sound.SoundPoolDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundEffectManagerTest {

    private data class RecordedPlay(
        val soundId: Int,
        val leftVolume: Float,
        val rightVolume: Float,
        val priority: Int
    )

    private class FakeSoundPoolDriver(
        private val autoCompleteLoad: Boolean = true
    ) : SoundPoolDriver {
        private var listener: ((Int, Int) -> Unit)? = null
        private var nextSampleId = 1
        val loadedResIds = mutableMapOf<Int, Int>() // sampleId -> resId
        val played = mutableListOf<RecordedPlay>()
        var released = false

        override fun setOnLoadCompleteListener(listener: (sampleId: Int, status: Int) -> Unit) {
            this.listener = listener
        }

        override fun load(context: Context, resId: Int, priority: Int): Int {
            val id = nextSampleId++
            loadedResIds[id] = resId
            if (autoCompleteLoad) {
                listener?.invoke(id, 0)
            }
            return id
        }

        fun completeLoad(sampleId: Int, status: Int = 0) {
            listener?.invoke(sampleId, status)
        }

        override fun play(
            soundId: Int,
            leftVolume: Float,
            rightVolume: Float,
            priority: Int,
            loop: Int,
            rate: Float
        ): Int {
            played.add(RecordedPlay(soundId, leftVolume, rightVolume, priority))
            return played.size
        }

        override fun release() {
            released = true
        }
    }

    @Test
    fun allChessSoundsMapToDistinctExistingRawResources() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mapped = ChessSound.entries.map { SoundEffectManager.rawResourceFor(it) }
        assertEquals(
            "Every ChessSound entry must map to a unique raw clip",
            ChessSound.entries.size,
            mapped.toSet().size
        )
        mapped.forEach { resId ->
            assertNotEquals(0, resId)
            context.resources.openRawResource(resId).use { stream ->
                val header = ByteArray(4)
                assertEquals(4, stream.read(header))
                assertEquals("RIFF", String(header, Charsets.US_ASCII))
            }
        }
    }

    @Test
    fun realSoundPoolInitializesPlaysAndReleasesSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SoundEffectManager(context)
        manager.vibrationEnabled = false
        manager.volume = 0.7f
        manager.play(ChessSound.MOVE)
        manager.play(ChessSound.CAPTURE)
        manager.play(ChessSound.CHECK)
        manager.play(ChessSound.CHECKMATE)
        manager.release()
        // Calling play after release must safely no-op
        manager.play(ChessSound.MOVE)
    }

    @Test
    fun distinctClipsPlayedWithExpectedVolumeMuteAndReleaseSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val driver = FakeSoundPoolDriver(autoCompleteLoad = true)
        val manager = SoundEffectManager(context, driver)
        manager.vibrationEnabled = false
        manager.volume = 0.6f

        manager.play(ChessSound.MOVE)
        manager.play(ChessSound.CAPTURE)
        manager.play(ChessSound.CHECK)
        manager.play(ChessSound.CHECKMATE)

        assertEquals(4, driver.played.size)
        val playedIds = driver.played.map { it.soundId }.toSet()
        assertEquals("Move, capture, check, and checkmate must use distinct clips", 4, playedIds.size)
        assertTrue(driver.played.all { it.leftVolume == 0.6f && it.rightVolume == 0.6f })
        // Priority increases from MOVE -> CAPTURE -> CHECK -> CHECKMATE
        assertTrue(driver.played[0].priority < driver.played[1].priority)
        assertTrue(driver.played[1].priority < driver.played[2].priority)
        assertTrue(driver.played[2].priority < driver.played[3].priority)

        manager.enabled = false
        manager.play(ChessSound.MOVE)
        assertEquals(4, driver.played.size)

        manager.enabled = true
        manager.volume = 0.0f
        manager.play(ChessSound.CAPTURE)
        assertEquals(4, driver.played.size)

        manager.volume = 1.0f
        manager.release()
        assertTrue(driver.released)
        manager.play(ChessSound.CHECKMATE)
        assertEquals(4, driver.played.size)
    }

    @Test
    fun pendingPlayTriggersImmediatelyWhenSoundPoolLoadCompletes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val driver = FakeSoundPoolDriver(autoCompleteLoad = false)
        val manager = SoundEffectManager(context, driver)
        manager.vibrationEnabled = false
        manager.volume = 0.9f

        assertFalse(manager.isSoundLoaded(ChessSound.CHECK))
        manager.play(ChessSound.CHECK)
        assertEquals(0, driver.played.size)

        val checkSampleId = driver.loadedResIds.entries
            .first { it.value == SoundEffectManager.rawResourceFor(ChessSound.CHECK) }
            .key
        driver.completeLoad(checkSampleId, status = 0)

        assertTrue(manager.isSoundLoaded(ChessSound.CHECK))
        assertEquals(1, driver.played.size)
        assertEquals(checkSampleId, driver.played.single().soundId)
    }

    @Test
    fun playForMoveDetectsMoveCaptureCheckAndCheckmate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val driver = FakeSoundPoolDriver(autoCompleteLoad = true)
        val manager = SoundEffectManager(context, driver)
        manager.vibrationEnabled = false

        // 1. Quiet opening move
        val start = ChessPosition.standardStart()
        val e4 = SanCodec.parseSan(start, "e4")!!
        val afterE4 = start.applyMove(e4)
        assertEquals(ChessSound.MOVE, manager.playForMove(afterE4, e4))

        // 2. Capture without check
        val capturePos = FenCodec.parse("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1")
        val exd5 = MoveGenerator.generateLegalMoves(capturePos)
            .first { it.isCapture }
        assertEquals(ChessSound.CAPTURE, manager.playForMove(capturePos.applyMove(exd5), exd5))

        // 3. Check (non-mate)
        val checkPos = FenCodec.parse("4k3/8/8/8/8/8/4R3/4K3 w - - 0 1")
        val rookCheck = SanCodec.parseSan(checkPos, "Re7+")!!
        assertEquals(ChessSound.CHECK, manager.playForMove(checkPos.applyMove(rookCheck), rookCheck))

        // 4. Checkmate (Qxf7#)
        val matePos = FenCodec.parse("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
        val qxf7 = SanCodec.parseSan(matePos, "Qxf7#")!!
        assertEquals(ChessSound.CHECKMATE, manager.playForMove(matePos.applyMove(qxf7), qxf7))

        assertEquals(4, driver.played.size)
        assertEquals(4, driver.played.map { it.soundId }.toSet().size)
    }
}
