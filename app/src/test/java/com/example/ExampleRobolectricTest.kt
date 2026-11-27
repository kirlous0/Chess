package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.chess.database.AppDatabase
import com.example.chess.database.ChessRepository
import com.example.chess.database.SavedGameEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appNameAndZeroInternetPermissionVerified() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Rukn Chess", appName)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toList() ?: emptyList()
        assertFalse(
            "App must never request INTERNET permission",
            requested.contains(Manifest.permission.INTERNET)
        )
    }

    @Test
    fun roomInProgressGameSavedAndRecoveredOffline() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ChessRepository(db.chessDao())
            val game = SavedGameEntity(
                whiteName = "Player",
                blackName = "Tariq (1200)",
                result = "*",
                pgn = "1. e4 e5 *",
                initialFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                currentFen = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2",
                variant = "STANDARD",
                modeLabel = "VS_COMPUTER",
                timeControlLabel = "10+0",
                whiteRemainingMs = 595000L,
                blackRemainingMs = 598000L,
                botElo = 1200,
                botStyleId = "balanced",
                playerColor = "WHITE",
                whiteAccuracy = null,
                blackAccuracy = null,
                openingEco = "C20",
                openingName = "King's Pawn Game",
                movesCount = 2,
                isInProgress = true
            )
            val id = repo.saveGame(game)
            val recovered = repo.getLatestInProgressGame()
            assertNotNull(recovered)
            assertEquals(id, recovered!!.id)
            assertEquals("1. e4 e5 *", recovered.pgn)
            assertEquals(true, recovered.isInProgress)
        } finally {
            db.close()
        }
    }
}
