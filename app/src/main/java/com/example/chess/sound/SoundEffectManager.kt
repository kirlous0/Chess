package com.example.chess.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RawRes
import com.example.R
import com.example.chess.core.ChessPosition
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import java.util.EnumMap

enum class ChessSound {
    MOVE,
    CAPTURE,
    CHECK,
    CHECKMATE,
    CASTLE,
    PROMOTION,
    GAME_START,
    VICTORY,
    DEFEAT,
    DRAW,
    BRILLIANT,
    BLUNDER
}

internal interface SoundPoolDriver {
    fun setOnLoadCompleteListener(listener: (sampleId: Int, status: Int) -> Unit)
    fun load(context: Context, @RawRes resId: Int, priority: Int): Int
    fun play(
        soundId: Int,
        leftVolume: Float,
        rightVolume: Float,
        priority: Int,
        loop: Int,
        rate: Float
    ): Int

    fun release()
}

private class AndroidSoundPoolDriver(maxStreams: Int) : SoundPoolDriver {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(maxStreams)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    override fun setOnLoadCompleteListener(listener: (sampleId: Int, status: Int) -> Unit) {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            listener(sampleId, status)
        }
    }

    override fun load(context: Context, @RawRes resId: Int, priority: Int): Int =
        soundPool.load(context, resId, priority)

    override fun play(
        soundId: Int,
        leftVolume: Float,
        rightVolume: Float,
        priority: Int,
        loop: Int,
        rate: Float
    ): Int = soundPool.play(soundId, leftVolume, rightVolume, priority, loop, rate)

    override fun release() {
        soundPool.release()
    }
}

/**
 * Low-latency SoundPool-backed sound effect manager + tactile Vibrator feedback.
 * Preloads bundled WAV clips from res/raw/ so move, capture, check, and checkmate
 * cues play instantaneously offline with zero AudioTrack blocking.
 */
class SoundEffectManager internal constructor(
    private val context: Context,
    private val driver: SoundPoolDriver
) {
    constructor(context: Context) : this(
        context = context.applicationContext ?: context,
        driver = AndroidSoundPoolDriver(maxStreams = MAX_STREAMS)
    )

    private val lock = Any()
    private val soundToSampleId = EnumMap<ChessSound, Int>(ChessSound::class.java)
    private val sampleIdToSound = HashMap<Int, ChessSound>()
    private val loadedSamples = HashSet<Int>()
    private val pendingSamples = HashMap<Int, Float>()

    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.85f
    @Volatile var vibrationEnabled: Boolean = true
    @Volatile private var released: Boolean = false

    init {
        runCatching {
            driver.setOnLoadCompleteListener { sampleId, status ->
                val pendingVolume: Float?
                val soundForSample: ChessSound?
                synchronized(lock) {
                    if (released || status != 0) {
                        pendingSamples.remove(sampleId)
                        return@setOnLoadCompleteListener
                    }
                    loadedSamples.add(sampleId)
                    pendingVolume = pendingSamples.remove(sampleId)
                    soundForSample = sampleIdToSound[sampleId]
                }
                if (pendingVolume != null && enabled && !released) {
                    val priority = soundForSample?.let(::priorityFor) ?: 1
                    runCatching {
                        driver.play(sampleId, pendingVolume, pendingVolume, priority, 0, 1.0f)
                    }
                }
            }

            ChessSound.entries.forEach { sound ->
                val resId = rawResourceFor(sound)
                val sampleId = driver.load(context, resId, 1)
                if (sampleId > 0) {
                    synchronized(lock) {
                        soundToSampleId[sound] = sampleId
                        sampleIdToSound[sampleId] = sound
                    }
                }
            }
        }
    }

    fun play(sound: ChessSound) {
        if (released) return
        if (vibrationEnabled) triggerHaptic(sound)
        val clampedVol = volume.coerceIn(0f, 1f)
        if (!enabled || clampedVol <= 0.01f) return

        val sampleId: Int?
        val isReady: Boolean
        synchronized(lock) {
            if (released) return
            sampleId = soundToSampleId[sound]
            isReady = sampleId != null && loadedSamples.contains(sampleId)
            if (sampleId != null && !isReady) {
                pendingSamples[sampleId] = clampedVol
            }
        }

        if (sampleId != null && isReady) {
            val priority = priorityFor(sound)
            runCatching {
                driver.play(sampleId, clampedVol, clampedVol, priority, 0, 1.0f)
            }
        }
    }

    /**
     * Resolves the highest-priority chess event sound for a move that has just been applied
     * to produce [positionAfter] and plays it immediately.
     */
    fun playForMove(positionAfter: ChessPosition, move: Move): ChessSound {
        val sound = soundForMove(positionAfter, move)
        play(sound)
        return sound
    }

    fun soundForMove(positionAfter: ChessPosition, move: Move): ChessSound {
        val inCheck = MoveGenerator.isInCheck(positionAfter, positionAfter.sideToMove)
        return when {
            inCheck && MoveGenerator.generateLegalMoves(positionAfter).isEmpty() -> ChessSound.CHECKMATE
            inCheck -> ChessSound.CHECK
            move.isCastleKingside || move.isCastleQueenside -> ChessSound.CASTLE
            move.promotion != null -> ChessSound.PROMOTION
            move.isCapture -> ChessSound.CAPTURE
            else -> ChessSound.MOVE
        }
    }

    fun isSoundLoaded(sound: ChessSound): Boolean = synchronized(lock) {
        val sampleId = soundToSampleId[sound] ?: return false
        loadedSamples.contains(sampleId)
    }

    fun release() {
        synchronized(lock) {
            if (released) return
            released = true
            pendingSamples.clear()
            loadedSamples.clear()
            soundToSampleId.clear()
            sampleIdToSound.clear()
        }
        runCatching { driver.release() }
    }

    private fun priorityFor(sound: ChessSound): Int = when (sound) {
        ChessSound.CHECKMATE -> 10
        ChessSound.VICTORY, ChessSound.DEFEAT -> 9
        ChessSound.CHECK -> 8
        ChessSound.BRILLIANT, ChessSound.BLUNDER -> 7
        ChessSound.PROMOTION -> 6
        ChessSound.CASTLE -> 5
        ChessSound.CAPTURE -> 4
        ChessSound.GAME_START, ChessSound.DRAW -> 3
        ChessSound.MOVE -> 2
    }

    @Suppress("DEPRECATION")
    private fun triggerHaptic(sound: ChessSound) {
        val ms = when (sound) {
            ChessSound.CAPTURE, ChessSound.CHECK, ChessSound.BRILLIANT -> 28L
            ChessSound.CHECKMATE, ChessSound.VICTORY, ChessSound.BLUNDER -> 45L
            else -> 14L
        }
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator?.vibrate(ms)
            }
        }
    }

    companion object {
        private const val MAX_STREAMS = 6

        @RawRes
        fun rawResourceFor(sound: ChessSound): Int = when (sound) {
            ChessSound.MOVE -> R.raw.snd_move
            ChessSound.CAPTURE -> R.raw.snd_capture
            ChessSound.CHECK -> R.raw.snd_check
            ChessSound.CHECKMATE -> R.raw.snd_checkmate
            ChessSound.CASTLE -> R.raw.snd_castle
            ChessSound.PROMOTION -> R.raw.snd_promote
            ChessSound.GAME_START -> R.raw.snd_game_start
            ChessSound.VICTORY -> R.raw.snd_victory
            ChessSound.DEFEAT -> R.raw.snd_defeat
            ChessSound.DRAW -> R.raw.snd_draw
            ChessSound.BRILLIANT -> R.raw.snd_brilliant
            ChessSound.BLUNDER -> R.raw.snd_blunder
        }
    }
}
