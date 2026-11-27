package com.example.chess.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.chess.engine.PerformanceMode
import com.example.chess.localai.CoachingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rukn_chess_prefs")

data class UserPreferences(
    val playerName: String = "Grandmaster",
    val languageCode: String = "en", // "en" or "ar"
    val darkMode: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val boardThemeId: String = "classic_wood",
    val pieceStyleId: String = "classic_staunton",
    val customLightSquareArgb: Long = 0xFFEED8B8,
    val customDarkSquareArgb: Long = 0xFF9E6B47,
    val customPieceLightArgb: Long = 0xFFFBF8F1,
    val customPieceDarkArgb: Long = 0xFF1F232A,
    val pieceScale: Float = 0.86f,
    val borderThicknessDp: Float = 2f,
    val showLastMove: Boolean = true,
    val showLegalMoves: Boolean = true,
    val showArrows: Boolean = true,
    val showThreats: Boolean = false,
    val showEvalBar: Boolean = true,
    val showMoveClassifications: Boolean = true,
    val animationSpeed: Float = 1.0f,
    val disableAnimations: Boolean = false,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val vibrationEnabled: Boolean = true,
    val colorblindMode: Boolean = false,
    val fontScaleMultiplier: Float = 1.0f,
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val engineThreads: Int = 2,
    val engineHashMb: Int = 16,
    val coachingLevel: CoachingLevel = CoachingLevel.INTERMEDIATE,
    val voiceCoachAutoSpeak: Boolean = false,
    val localPlayerRating: Int = 1200,
    val adaptiveBotElo: Int = 1100,
    val puzzleRating: Int = 1150,
    val puzzleBestStreak: Int = 0,
    val puzzleXp: Int = 0,
    val survivalStage: Int = 1,
    val lastActiveDayEpoch: Long = 0L
) {
    val isArabic: Boolean get() = languageCode == "ar"
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val PIECE_STYLE = stringPreferencesKey("piece_style")
        val CUSTOM_LIGHT_SQ = longPreferencesKey("custom_light_sq")
        val CUSTOM_DARK_SQ = longPreferencesKey("custom_dark_sq")
        val CUSTOM_PIECE_LIGHT = longPreferencesKey("custom_piece_light")
        val CUSTOM_PIECE_DARK = longPreferencesKey("custom_piece_dark")
        val PIECE_SCALE = floatPreferencesKey("piece_scale")
        val BORDER_THICKNESS = floatPreferencesKey("border_thickness")
        val SHOW_LAST_MOVE = booleanPreferencesKey("show_last_move")
        val SHOW_LEGAL_MOVES = booleanPreferencesKey("show_legal_moves")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val SHOW_THREATS = booleanPreferencesKey("show_threats")
        val SHOW_EVAL_BAR = booleanPreferencesKey("show_eval_bar")
        val SHOW_CLASSIFICATIONS = booleanPreferencesKey("show_classifications")
        val ANIM_SPEED = floatPreferencesKey("anim_speed")
        val DISABLE_ANIM = booleanPreferencesKey("disable_anim")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val COLORBLIND_MODE = booleanPreferencesKey("colorblind_mode")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val PERF_MODE = stringPreferencesKey("perf_mode")
        val ENGINE_THREADS = intPreferencesKey("engine_threads")
        val ENGINE_HASH = intPreferencesKey("engine_hash")
        val COACHING_LEVEL = stringPreferencesKey("coaching_level")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val LOCAL_RATING = intPreferencesKey("local_rating")
        val ADAPTIVE_BOT_ELO = intPreferencesKey("adaptive_bot_elo")
        val PUZZLE_RATING = intPreferencesKey("puzzle_rating")
        val PUZZLE_STREAK = intPreferencesKey("puzzle_streak")
        val PUZZLE_XP = intPreferencesKey("puzzle_xp")
        val SURVIVAL_STAGE = intPreferencesKey("survival_stage")
        val LAST_DAY_EPOCH = longPreferencesKey("last_day_epoch")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            playerName = p[Keys.PLAYER_NAME] ?: "Player",
            languageCode = p[Keys.LANGUAGE] ?: "en",
            darkMode = p[Keys.DARK_MODE] ?: true,
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            boardThemeId = p[Keys.BOARD_THEME] ?: "classic_wood",
            pieceStyleId = p[Keys.PIECE_STYLE] ?: "classic_staunton",
            customLightSquareArgb = p[Keys.CUSTOM_LIGHT_SQ] ?: 0xFFEED8B8,
            customDarkSquareArgb = p[Keys.CUSTOM_DARK_SQ] ?: 0xFF9E6B47,
            customPieceLightArgb = p[Keys.CUSTOM_PIECE_LIGHT] ?: 0xFFFBF8F1,
            customPieceDarkArgb = p[Keys.CUSTOM_PIECE_DARK] ?: 0xFF1F232A,
            pieceScale = p[Keys.PIECE_SCALE] ?: 0.86f,
            borderThicknessDp = p[Keys.BORDER_THICKNESS] ?: 2f,
            showLastMove = p[Keys.SHOW_LAST_MOVE] ?: true,
            showLegalMoves = p[Keys.SHOW_LEGAL_MOVES] ?: true,
            showArrows = p[Keys.SHOW_ARROWS] ?: true,
            showThreats = p[Keys.SHOW_THREATS] ?: false,
            showEvalBar = p[Keys.SHOW_EVAL_BAR] ?: true,
            showMoveClassifications = p[Keys.SHOW_CLASSIFICATIONS] ?: true,
            animationSpeed = p[Keys.ANIM_SPEED] ?: 1.0f,
            disableAnimations = p[Keys.DISABLE_ANIM] ?: false,
            soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
            soundVolume = p[Keys.SOUND_VOLUME] ?: 0.85f,
            vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true,
            colorblindMode = p[Keys.COLORBLIND_MODE] ?: false,
            fontScaleMultiplier = p[Keys.FONT_SCALE] ?: 1.0f,
            performanceMode = runCatching { PerformanceMode.valueOf(p[Keys.PERF_MODE] ?: "") }.getOrDefault(PerformanceMode.BALANCED),
            engineThreads = p[Keys.ENGINE_THREADS] ?: 2,
            engineHashMb = p[Keys.ENGINE_HASH] ?: 16,
            coachingLevel = runCatching { CoachingLevel.valueOf(p[Keys.COACHING_LEVEL] ?: "") }.getOrDefault(CoachingLevel.INTERMEDIATE),
            voiceCoachAutoSpeak = p[Keys.VOICE_AUTO_SPEAK] ?: false,
            localPlayerRating = p[Keys.LOCAL_RATING] ?: 1200,
            adaptiveBotElo = p[Keys.ADAPTIVE_BOT_ELO] ?: 1100,
            puzzleRating = p[Keys.PUZZLE_RATING] ?: 1150,
            puzzleBestStreak = p[Keys.PUZZLE_STREAK] ?: 0,
            puzzleXp = p[Keys.PUZZLE_XP] ?: 0,
            survivalStage = p[Keys.SURVIVAL_STAGE] ?: 1,
            lastActiveDayEpoch = p[Keys.LAST_DAY_EPOCH] ?: 0L
        )
    }

    suspend fun update(block: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { prefs ->
            val current = UserPreferences(
                playerName = prefs[Keys.PLAYER_NAME] ?: "Player",
                languageCode = prefs[Keys.LANGUAGE] ?: "en",
                darkMode = prefs[Keys.DARK_MODE] ?: true,
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                boardThemeId = prefs[Keys.BOARD_THEME] ?: "classic_wood",
                pieceStyleId = prefs[Keys.PIECE_STYLE] ?: "classic_staunton",
                customLightSquareArgb = prefs[Keys.CUSTOM_LIGHT_SQ] ?: 0xFFEED8B8,
                customDarkSquareArgb = prefs[Keys.CUSTOM_DARK_SQ] ?: 0xFF9E6B47,
                customPieceLightArgb = prefs[Keys.CUSTOM_PIECE_LIGHT] ?: 0xFFFBF8F1,
                customPieceDarkArgb = prefs[Keys.CUSTOM_PIECE_DARK] ?: 0xFF1F232A,
                pieceScale = prefs[Keys.PIECE_SCALE] ?: 0.86f,
                borderThicknessDp = prefs[Keys.BORDER_THICKNESS] ?: 2f,
                showLastMove = prefs[Keys.SHOW_LAST_MOVE] ?: true,
                showLegalMoves = prefs[Keys.SHOW_LEGAL_MOVES] ?: true,
                showArrows = prefs[Keys.SHOW_ARROWS] ?: true,
                showThreats = prefs[Keys.SHOW_THREATS] ?: false,
                showEvalBar = prefs[Keys.SHOW_EVAL_BAR] ?: true,
                showMoveClassifications = prefs[Keys.SHOW_CLASSIFICATIONS] ?: true,
                animationSpeed = prefs[Keys.ANIM_SPEED] ?: 1.0f,
                disableAnimations = prefs[Keys.DISABLE_ANIM] ?: false,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                soundVolume = prefs[Keys.SOUND_VOLUME] ?: 0.85f,
                vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                colorblindMode = prefs[Keys.COLORBLIND_MODE] ?: false,
                fontScaleMultiplier = prefs[Keys.FONT_SCALE] ?: 1.0f,
                performanceMode = runCatching { PerformanceMode.valueOf(prefs[Keys.PERF_MODE] ?: "") }.getOrDefault(PerformanceMode.BALANCED),
                engineThreads = prefs[Keys.ENGINE_THREADS] ?: 2,
                engineHashMb = prefs[Keys.ENGINE_HASH] ?: 16,
                coachingLevel = runCatching { CoachingLevel.valueOf(prefs[Keys.COACHING_LEVEL] ?: "") }.getOrDefault(CoachingLevel.INTERMEDIATE),
                voiceCoachAutoSpeak = prefs[Keys.VOICE_AUTO_SPEAK] ?: false,
                localPlayerRating = prefs[Keys.LOCAL_RATING] ?: 1200,
                adaptiveBotElo = prefs[Keys.ADAPTIVE_BOT_ELO] ?: 1100,
                puzzleRating = prefs[Keys.PUZZLE_RATING] ?: 1150,
                puzzleBestStreak = prefs[Keys.PUZZLE_STREAK] ?: 0,
                puzzleXp = prefs[Keys.PUZZLE_XP] ?: 0,
                survivalStage = prefs[Keys.SURVIVAL_STAGE] ?: 1,
                lastActiveDayEpoch = prefs[Keys.LAST_DAY_EPOCH] ?: 0L
            )
            val updated = block(current)
            prefs[Keys.PLAYER_NAME] = updated.playerName
            prefs[Keys.LANGUAGE] = updated.languageCode
            prefs[Keys.DARK_MODE] = updated.darkMode
            prefs[Keys.ONBOARDING_DONE] = updated.onboardingCompleted
            prefs[Keys.BOARD_THEME] = updated.boardThemeId
            prefs[Keys.PIECE_STYLE] = updated.pieceStyleId
            prefs[Keys.CUSTOM_LIGHT_SQ] = updated.customLightSquareArgb
            prefs[Keys.CUSTOM_DARK_SQ] = updated.customDarkSquareArgb
            prefs[Keys.CUSTOM_PIECE_LIGHT] = updated.customPieceLightArgb
            prefs[Keys.CUSTOM_PIECE_DARK] = updated.customPieceDarkArgb
            prefs[Keys.PIECE_SCALE] = updated.pieceScale
            prefs[Keys.BORDER_THICKNESS] = updated.borderThicknessDp
            prefs[Keys.SHOW_LAST_MOVE] = updated.showLastMove
            prefs[Keys.SHOW_LEGAL_MOVES] = updated.showLegalMoves
            prefs[Keys.SHOW_ARROWS] = updated.showArrows
            prefs[Keys.SHOW_THREATS] = updated.showThreats
            prefs[Keys.SHOW_EVAL_BAR] = updated.showEvalBar
            prefs[Keys.SHOW_CLASSIFICATIONS] = updated.showMoveClassifications
            prefs[Keys.ANIM_SPEED] = updated.animationSpeed
            prefs[Keys.DISABLE_ANIM] = updated.disableAnimations
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.SOUND_VOLUME] = updated.soundVolume
            prefs[Keys.VIBRATION_ENABLED] = updated.vibrationEnabled
            prefs[Keys.COLORBLIND_MODE] = updated.colorblindMode
            prefs[Keys.FONT_SCALE] = updated.fontScaleMultiplier
            prefs[Keys.PERF_MODE] = updated.performanceMode.name
            prefs[Keys.ENGINE_THREADS] = updated.engineThreads
            prefs[Keys.ENGINE_HASH] = updated.engineHashMb
            prefs[Keys.COACHING_LEVEL] = updated.coachingLevel.name
            prefs[Keys.VOICE_AUTO_SPEAK] = updated.voiceCoachAutoSpeak
            prefs[Keys.LOCAL_RATING] = updated.localPlayerRating
            prefs[Keys.ADAPTIVE_BOT_ELO] = updated.adaptiveBotElo
            prefs[Keys.PUZZLE_RATING] = updated.puzzleRating
            prefs[Keys.PUZZLE_STREAK] = updated.puzzleBestStreak
            prefs[Keys.PUZZLE_XP] = updated.puzzleXp
            prefs[Keys.SURVIVAL_STAGE] = updated.survivalStage
            prefs[Keys.LAST_DAY_EPOCH] = updated.lastActiveDayEpoch
        }
    }
}
