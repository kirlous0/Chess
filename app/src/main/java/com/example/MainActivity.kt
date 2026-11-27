package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.chess.core.ChessVariant
import com.example.chess.core.FenCodec
import com.example.chess.core.PieceColor
import com.example.chess.core.TimeControl
import com.example.chess.engine.BotStyle
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.GameAndCoachScreen
import com.example.chess.ui.screens.GameArchiveScreen
import com.example.chess.ui.screens.GameReviewScreen
import com.example.chess.ui.screens.HomeDashboardScreen
import com.example.chess.ui.screens.OnboardingScreen
import com.example.chess.ui.screens.OpeningsScreen
import com.example.chess.ui.screens.PRIMARY_NAV_ITEMS
import com.example.chess.ui.screens.PlayMenuScreen
import com.example.chess.ui.screens.ProfileScreen
import com.example.chess.ui.screens.PuzzlesScreen
import com.example.chess.ui.screens.Routes
import com.example.chess.ui.screens.SettingsScreen
import com.example.chess.ui.screens.SplashScreen
import com.example.chess.ui.screens.ThemesScreen
import com.example.chess.ui.screens.TrainingScreen
import com.example.chess.ui.viewmodel.GameSessionViewModel
import com.example.chess.ui.viewmodel.HandicapType
import com.example.chess.ui.viewmodel.PlatformHubViewModel
import com.example.chess.ui.viewmodel.PlayMode
import com.example.ui.theme.RuknChessTheme

class RuknViewModelFactory(private val app: RuknApplication) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(GameSessionViewModel::class.java) -> GameSessionViewModel(app) as T
            modelClass.isAssignableFrom(PlatformHubViewModel::class.java) -> PlatformHubViewModel(app) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RuknApplication
        val factory = RuknViewModelFactory(app)

        setContent {
            val gameVm: GameSessionViewModel = viewModel(factory = factory)
            val hubVm: PlatformHubViewModel = viewModel(factory = factory)
            RuknAppRoot(app = app, gameVm = gameVm, hubVm = hubVm)
        }
    }
}

@Composable
fun RuknAppRoot(
    app: RuknApplication,
    gameVm: GameSessionViewModel,
    hubVm: PlatformHubViewModel
) {
    val prefs by hubVm.prefs.collectAsStateWithLifecycle()
    val gameState by gameVm.state.collectAsStateWithLifecycle()
    val savedGames by hubVm.savedGames.collectAsStateWithLifecycle()
    val inProgressGame by hubVm.inProgressGame.collectAsStateWithLifecycle()
    val puzzleProgress by hubVm.puzzleProgress.collectAsStateWithLifecycle()
    val favoriteOpenings by hubVm.favoriteOpenings.collectAsStateWithLifecycle()
    val mistakePatterns by hubVm.mistakePatterns.collectAsStateWithLifecycle()
    val benchmarks by hubVm.benchmarks.collectAsStateWithLifecycle()
    val puzzleState by hubVm.puzzleState.collectAsStateWithLifecycle()
    val analysisState by hubVm.analysisState.collectAsStateWithLifecycle()
    val benchmarkState by hubVm.benchmarkState.collectAsStateWithLifecycle()

    LaunchedEffect(prefs.soundEnabled, prefs.soundVolume, prefs.vibrationEnabled) {
        app.soundEngine.enabled = prefs.soundEnabled
        app.soundEngine.volume = prefs.soundVolume
        app.soundEngine.vibrationEnabled = prefs.vibrationEnabled
    }

    val layoutDir = if (prefs.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    RuknChessTheme(
        darkTheme = prefs.darkMode,
        isArabic = prefs.isArabic,
        fontScale = prefs.fontScaleMultiplier
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: Routes.SPLASH

            val topLevelRoutes = PRIMARY_NAV_ITEMS.map { it.route }.toSet()
            val showPrimaryNav = currentRoute in topLevelRoutes

            fun navigateSingleTop(route: String) {
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(Routes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (showPrimaryNav && !useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                PRIMARY_NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = if (prefs.isArabic) item.labelAr else item.labelEn
                                            )
                                        },
                                        label = {
                                            Text(if (prefs.isArabic) item.labelAr else item.labelEn)
                                        },
                                        modifier = Modifier.testTag("nav_${item.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showPrimaryNav && useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                PRIMARY_NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = if (prefs.isArabic) item.labelAr else item.labelEn
                                            )
                                        },
                                        label = {
                                            Text(if (prefs.isArabic) item.labelAr else item.labelEn)
                                        },
                                        modifier = Modifier.testTag("rail_${item.route}")
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = Routes.SPLASH,
                            enterTransition = {
                                if (prefs.disableAnimations) EnterTransition.None
                                else fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 16 }
                            },
                            exitTransition = {
                                if (prefs.disableAnimations) ExitTransition.None
                                else fadeOut(tween(150))
                            },
                            popEnterTransition = {
                                if (prefs.disableAnimations) EnterTransition.None
                                else fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 16 }
                            },
                            popExitTransition = {
                                if (prefs.disableAnimations) ExitTransition.None
                                else fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 16 }
                            },
                            modifier = Modifier.weight(1f).fillMaxSize()
                        ) {
                            composable(Routes.SPLASH) {
                                SplashScreen(
                                    onboardingCompleted = prefs.onboardingCompleted,
                                    isArabic = prefs.isArabic,
                                    onNavigateNext = { nextRoute ->
                                        navController.navigate(nextRoute) {
                                            popUpTo(Routes.SPLASH) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(Routes.ONBOARDING) {
                                OnboardingScreen(
                                    initialName = prefs.playerName,
                                    isArabic = prefs.isArabic,
                                    onLanguageChange = { code ->
                                        hubVm.updatePreferences { it.copy(languageCode = code) }
                                    },
                                    onComplete = { chosenName ->
                                        hubVm.updatePreferences {
                                            it.copy(
                                                playerName = chosenName,
                                                onboardingCompleted = true
                                            )
                                        }
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(Routes.HOME) {
                                HomeDashboardScreen(
                                    prefs = prefs,
                                    inProgressGame = inProgressGame,
                                    recentGames = savedGames,
                                    solvedPuzzlesCount = puzzleProgress.count { it.solved },
                                    onContinueGame = { saved ->
                                        gameVm.loadSavedGameIntoBoard(saved)
                                        navigateSingleTop(Routes.GAME)
                                    },
                                    onQuickStartMode = { mode ->
                                        gameVm.startNewGame(
                                            mode = mode,
                                            variant = ChessVariant.STANDARD,
                                            humanColor = PieceColor.WHITE,
                                            botElo = 1200,
                                            botStyle = BotStyle.BALANCED,
                                            timeControl = TimeControl.PRESETS[6]
                                        )
                                        navigateSingleTop(if (mode == PlayMode.AI_COACH) Routes.AI_COACH else Routes.GAME)
                                    },
                                    onNavigate = { route ->
                                        if (route in topLevelRoutes) navigateTab(route)
                                        else navigateSingleTop(route)
                                    },
                                    onOpenSavedGameReview = { saved ->
                                        gameVm.runFullGameReview(saved)
                                        navigateSingleTop(Routes.GAME_REVIEW)
                                    }
                                )
                            }

                            composable(Routes.PLAY_MENU) {
                                PlayMenuScreen(
                                    prefs = prefs,
                                    benchmarks = benchmarks,
                                    onStartMatch = { mode, variant, color, elo, style, tc, handicap, autoFlip ->
                                        gameVm.startNewGame(
                                            mode = mode,
                                            variant = variant,
                                            humanColor = color,
                                            botElo = elo,
                                            botStyle = style,
                                            timeControl = tc,
                                            handicap = handicap,
                                            autoFlipLocal = autoFlip
                                        )
                                        navigateSingleTop(if (mode == PlayMode.AI_COACH) Routes.AI_COACH else Routes.GAME)
                                    }
                                )
                            }

                            composable(Routes.GAME) {
                                GameAndCoachScreen(
                                    state = gameState,
                                    prefs = prefs,
                                    isCoachFocus = false,
                                    gameVm = gameVm,
                                    onCoachingLevelChange = { lvl ->
                                        hubVm.updatePreferences { it.copy(coachingLevel = lvl) }
                                    },
                                    onBack = { navController.popBackStack() },
                                    onOpenGameReview = { navigateSingleTop(Routes.GAME_REVIEW) },
                                    onRematch = {
                                        gameVm.startNewGame(
                                            mode = gameState.mode,
                                            variant = gameState.variant,
                                            humanColor = gameState.humanColor.opposite(),
                                            botElo = gameState.botElo,
                                            botStyle = gameState.botStyle,
                                            timeControl = gameState.timeControl,
                                            handicap = HandicapType.NONE,
                                            autoFlipLocal = gameState.autoFlipLocal2P
                                        )
                                    }
                                )
                            }

                            composable(Routes.AI_COACH) {
                                GameAndCoachScreen(
                                    state = gameState,
                                    prefs = prefs,
                                    isCoachFocus = true,
                                    gameVm = gameVm,
                                    onCoachingLevelChange = { lvl ->
                                        hubVm.updatePreferences { it.copy(coachingLevel = lvl) }
                                    },
                                    onBack = { navController.popBackStack() },
                                    onOpenGameReview = { navigateSingleTop(Routes.GAME_REVIEW) },
                                    onRematch = {
                                        gameVm.startNewGame(
                                            mode = PlayMode.AI_COACH,
                                            variant = gameState.variant,
                                            humanColor = gameState.humanColor.opposite(),
                                            botElo = gameState.botElo,
                                            botStyle = gameState.botStyle,
                                            timeControl = gameState.timeControl
                                        )
                                    }
                                )
                            }

                            composable(Routes.ANALYSIS) {
                                AnalysisScreen(
                                    state = analysisState,
                                    prefs = prefs,
                                    hubVm = hubVm,
                                    onContinueFromPosition = { fen ->
                                        gameVm.startNewGame(
                                            mode = PlayMode.CONTINUE_POSITION,
                                            customFen = fen
                                        )
                                        navigateSingleTop(Routes.GAME)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.GAME_REVIEW) {
                                GameReviewScreen(
                                    state = gameState,
                                    prefs = prefs,
                                    gameVm = gameVm,
                                    onRetryInPlay = { navigateSingleTop(Routes.GAME) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.PUZZLES) {
                                PuzzlesScreen(
                                    state = puzzleState,
                                    prefs = prefs,
                                    hubVm = hubVm
                                )
                            }

                            composable(Routes.OPENINGS) {
                                OpeningsScreen(
                                    prefs = prefs,
                                    favorites = favoriteOpenings,
                                    hubVm = hubVm,
                                    onPlayFromOpening = { fen ->
                                        gameVm.startNewGame(
                                            mode = PlayMode.CONTINUE_POSITION,
                                            customFen = fen
                                        )
                                        navigateSingleTop(Routes.GAME)
                                    }
                                )
                            }

                            composable(Routes.TRAINING) {
                                TrainingScreen(
                                    prefs = prefs,
                                    mistakePatterns = mistakePatterns,
                                    benchmarks = benchmarks,
                                    benchmarkState = benchmarkState,
                                    hubVm = hubVm,
                                    onLaunchEndgameDrill = { fen ->
                                        gameVm.startNewGame(
                                            mode = PlayMode.ENDGAME_DRILL,
                                            customFen = fen,
                                            timeControl = TimeControl.PRESETS.last()
                                        )
                                        navigateSingleTop(Routes.GAME)
                                    },
                                    onLaunchAnalysisPractice = { fen ->
                                        hubVm.setAnalysisPosition(FenCodec.parse(fen))
                                        navigateSingleTop(Routes.ANALYSIS)
                                    },
                                    onOpenPuzzles = { navigateTab(Routes.PUZZLES) },
                                    onOpenOpenings = { navigateSingleTop(Routes.OPENINGS) }
                                )
                            }

                            composable(Routes.PROFILE) {
                                ProfileScreen(
                                    prefs = prefs,
                                    savedGames = savedGames,
                                    puzzleProgress = puzzleProgress,
                                    favorites = favoriteOpenings,
                                    mistakePatterns = mistakePatterns,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.ARCHIVE) {
                                GameArchiveScreen(
                                    prefs = prefs,
                                    savedGames = savedGames,
                                    hubVm = hubVm,
                                    gameVm = gameVm,
                                    onOpenGameReview = { saved ->
                                        gameVm.runFullGameReview(saved)
                                        navigateSingleTop(Routes.GAME_REVIEW)
                                    },
                                    onReplayInBoard = { saved ->
                                        gameVm.loadSavedGameIntoBoard(saved)
                                        navigateSingleTop(Routes.GAME)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.THEMES) {
                                ThemesScreen(
                                    prefs = prefs,
                                    hubVm = hubVm,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    prefs = prefs,
                                    hubVm = hubVm,
                                    onOpenThemes = { navigateSingleTop(Routes.THEMES) },
                                    onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
                                    onOpenArchive = { navigateSingleTop(Routes.ARCHIVE) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
