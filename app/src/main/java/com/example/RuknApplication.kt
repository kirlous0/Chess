package com.example

import android.app.Application
import com.example.chess.coach.AiCoachService
import com.example.chess.coach.OfflineVoiceCoach
import com.example.chess.database.AppDatabase
import com.example.chess.database.ChessRepository
import com.example.chess.database.UserPreferencesRepository
import com.example.chess.engine.RuknUciClient
import com.example.chess.sound.SoundEffectManager
import com.example.chess.sound.SoundEngine
import java.io.File

class RuknApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: ChessRepository by lazy { ChessRepository(database.chessDao()) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val uciClient: RuknUciClient by lazy {
        val bin = File(filesDir, "engines/stockfish_uci")
        RuknUciClient(localUciBinary = bin.takeIf { it.exists() }, hashMb = 16)
    }
    val soundManager: SoundEffectManager by lazy { SoundEffectManager(this) }
    val soundEngine: SoundEngine get() = soundManager
    val aiCoachService: AiCoachService by lazy {
        AiCoachService(uciClient, File(filesDir, "models"))
    }
    val voiceCoach: OfflineVoiceCoach by lazy { OfflineVoiceCoach(this) }

    override fun onTerminate() {
        soundManager.release()
        super.onTerminate()
    }
}
