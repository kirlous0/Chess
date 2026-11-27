package com.example.chess.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val whiteName: String,
    val blackName: String,
    val result: String,
    val pgn: String,
    val initialFen: String,
    val currentFen: String,
    val variant: String,
    val modeLabel: String,
    val timeControlLabel: String,
    val whiteRemainingMs: Long,
    val blackRemainingMs: Long,
    val botElo: Int?,
    val botStyleId: String?,
    val playerColor: String, // "WHITE" or "BLACK"
    val whiteAccuracy: Double?,
    val blackAccuracy: Double?,
    val openingEco: String?,
    val openingName: String?,
    val movesCount: Int,
    val isInProgress: Boolean,
    val dateMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "puzzle_progress")
data class PuzzleProgressEntity(
    @PrimaryKey val puzzleId: String,
    val solved: Boolean,
    val attempts: Int,
    val hintsUsed: Int,
    val lastPlayedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_openings")
data class FavoriteOpeningEntity(
    @PrimaryKey val eco: String,
    val nameEn: String,
    val nameAr: String,
    val savedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "mistake_patterns")
data class MistakePatternEntity(
    @PrimaryKey val categoryKey: String,
    val titleEn: String,
    val titleAr: String,
    val occurrences: Int,
    val lastSeenMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "benchmark_results")
data class BenchmarkResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetElo: Int,
    val verifiedElo: Int,
    val confidenceMargin: Int,
    val gamesPlayed: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val referenceBaselineElo: Int,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lightSquareArgb: Long,
    val darkSquareArgb: Long,
    val highlightArgb: Long,
    val borderArgb: Long,
    val backgroundArgb: Long
)

@Dao
interface ChessDao {
    @Query("SELECT * FROM saved_games ORDER BY dateMillis DESC")
    fun observeAllGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT * FROM saved_games WHERE isInProgress = 1 ORDER BY dateMillis DESC LIMIT 1")
    fun observeInProgressGame(): Flow<SavedGameEntity?>

    @Query("SELECT * FROM saved_games WHERE isInProgress = 1 ORDER BY dateMillis DESC LIMIT 1")
    suspend fun getLatestInProgressGame(): SavedGameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: SavedGameEntity): Long

    @Query("DELETE FROM saved_games WHERE id = :id")
    suspend fun deleteGameById(id: Long)

    @Query("UPDATE saved_games SET isInProgress = 0 WHERE isInProgress = 1")
    suspend fun clearInProgressFlags()

    @Query("SELECT * FROM puzzle_progress")
    fun observePuzzleProgress(): Flow<List<PuzzleProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPuzzleProgress(progress: PuzzleProgressEntity)

    @Query("SELECT * FROM favorite_openings ORDER BY savedMillis DESC")
    fun observeFavoriteOpenings(): Flow<List<FavoriteOpeningEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteOpening(opening: FavoriteOpeningEntity)

    @Query("DELETE FROM favorite_openings WHERE eco = :eco")
    suspend fun removeFavoriteOpening(eco: String)

    @Query("SELECT * FROM mistake_patterns ORDER BY occurrences DESC")
    fun observeMistakePatterns(): Flow<List<MistakePatternEntity>>

    @Query("SELECT * FROM mistake_patterns WHERE categoryKey = :key LIMIT 1")
    suspend fun getMistakePattern(key: String): MistakePatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistakePattern(pattern: MistakePatternEntity)

    @Query("SELECT * FROM benchmark_results ORDER BY timestampMillis DESC")
    fun observeBenchmarks(): Flow<List<BenchmarkResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBenchmark(result: BenchmarkResultEntity)

    @Query("SELECT * FROM custom_themes")
    fun observeCustomThemes(): Flow<List<CustomThemeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomTheme(theme: CustomThemeEntity)
}

@Database(
    entities = [
        SavedGameEntity::class,
        PuzzleProgressEntity::class,
        FavoriteOpeningEntity::class,
        MistakePatternEntity::class,
        BenchmarkResultEntity::class,
        CustomThemeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chessDao(): ChessDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rukn_chess_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class ChessRepository(private val dao: ChessDao) {
    val allGames: Flow<List<SavedGameEntity>> = dao.observeAllGames()
    val inProgressGame: Flow<SavedGameEntity?> = dao.observeInProgressGame()
    val puzzleProgress: Flow<List<PuzzleProgressEntity>> = dao.observePuzzleProgress()
    val favoriteOpenings: Flow<List<FavoriteOpeningEntity>> = dao.observeFavoriteOpenings()
    val mistakePatterns: Flow<List<MistakePatternEntity>> = dao.observeMistakePatterns()
    val benchmarks: Flow<List<BenchmarkResultEntity>> = dao.observeBenchmarks()
    val customThemes: Flow<List<CustomThemeEntity>> = dao.observeCustomThemes()

    suspend fun saveGame(game: SavedGameEntity): Long = dao.upsertGame(game)
    suspend fun getLatestInProgressGame(): SavedGameEntity? = dao.getLatestInProgressGame()
    suspend fun clearInProgressFlags() = dao.clearInProgressFlags()
    suspend fun deleteGame(id: Long) = dao.deleteGameById(id)

    suspend fun recordPuzzleAttempt(puzzleId: String, solved: Boolean, hintsUsed: Int) {
        dao.upsertPuzzleProgress(
            PuzzleProgressEntity(
                puzzleId = puzzleId,
                solved = solved,
                attempts = 1,
                hintsUsed = hintsUsed
            )
        )
    }

    suspend fun toggleFavoriteOpening(eco: String, nameEn: String, nameAr: String, currentlyFav: Boolean) {
        if (currentlyFav) dao.removeFavoriteOpening(eco)
        else dao.insertFavoriteOpening(FavoriteOpeningEntity(eco, nameEn, nameAr))
    }

    suspend fun recordMistakePattern(key: String, titleEn: String, titleAr: String) {
        val existing = dao.getMistakePattern(key)
        dao.upsertMistakePattern(
            MistakePatternEntity(
                categoryKey = key,
                titleEn = titleEn,
                titleAr = titleAr,
                occurrences = (existing?.occurrences ?: 0) + 1
            )
        )
    }

    suspend fun saveBenchmark(result: BenchmarkResultEntity) = dao.insertBenchmark(result)
    suspend fun saveCustomTheme(theme: CustomThemeEntity) = dao.upsertCustomTheme(theme)
}
