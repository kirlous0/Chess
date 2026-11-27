package com.example.chess.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.database.BenchmarkResultEntity
import com.example.chess.database.FavoriteOpeningEntity
import com.example.chess.database.MistakePatternEntity
import com.example.chess.database.PuzzleProgressEntity
import com.example.chess.database.SavedGameEntity
import com.example.chess.database.UserPreferences
import com.example.chess.engine.BotStyle
import com.example.chess.training.TrainingCatalog
import com.example.chess.ui.viewmodel.BenchmarkUiState
import com.example.chess.ui.viewmodel.GameSessionViewModel
import com.example.chess.ui.viewmodel.PlatformHubViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainingScreen(
    prefs: UserPreferences,
    mistakePatterns: List<MistakePatternEntity>,
    benchmarks: List<BenchmarkResultEntity>,
    benchmarkState: BenchmarkUiState,
    hubVm: PlatformHubViewModel,
    onLaunchEndgameDrill: (String) -> Unit,
    onLaunchAnalysisPractice: (String) -> Unit,
    onOpenPuzzles: () -> Unit,
    onOpenOpenings: () -> Unit
) {
    val isAr = prefs.isArabic
    var benchTargetElo by remember { mutableIntStateOf(1200) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(if (isAr) "مسار التدريب والمعايرة" else "Training & Calibration Hub", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (isAr) "تدريبات مخصصة لنقاط ضعفك، نهايات، مواقف تحليلية، ومعايرة المحرك"
                    else "Personalized journey, endgame drills, critical analysis, and bot Elo calibration",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Personalized Training Journey
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "رحلتك التدريبية الشخصية" else "Personal Training Journey", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        if (mistakePatterns.isEmpty()) {
                            Text(
                                text = if (isAr) "العب مباريات أو حل ألغازًا ليرصد المدرب نقاط ضعفك المتكررة تلقائيًا."
                                else "Play games or solve puzzles so the coach can detect your recurring mistake patterns locally.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            mistakePatterns.take(3).forEach { pat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (isAr) pat.titleAr else pat.titleEn, style = MaterialTheme.typography.bodyMedium)
                                    Text("${pat.occurrences}x", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenPuzzles, modifier = Modifier.weight(1f)) {
                                Text(if (isAr) "تدريب التكتيك" else "Tactic Drills")
                            }
                            OutlinedButton(onClick = onOpenOpenings, modifier = Modifier.weight(1f)) {
                                Text(if (isAr) "الافتتاحيات" else "Openings")
                            }
                        }
                    }
                }
            }

            // Endgame Training Drills
            item {
                Text(if (isAr) "تدريب النهايات" else "Endgame Training", style = MaterialTheme.typography.titleMedium)
            }
            items(TrainingCatalog.endgameDrills) { drill ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { onLaunchEndgameDrill(drill.fen) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (isAr) drill.titleAr else drill.titleEn, style = MaterialTheme.typography.titleMedium)
                            Text(if (isAr) drill.goalAr else drill.goalEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(drill.difficultyLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Start Drill", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Analysis Practice
            item {
                Text(if (isAr) "تدريب التحليل (اختر النقلة الأفضل)" else "Analysis Practice", style = MaterialTheme.typography.titleMedium)
            }
            items(TrainingCatalog.analysisPracticeCases) { itemCase ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { onLaunchAnalysisPractice(itemCase.fen) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isAr) itemCase.titleAr else itemCase.titleEn, style = MaterialTheme.typography.titleMedium)
                            Text(if (isAr) itemCase.contextAr else itemCase.contextEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Analytics, contentDescription = "Practice", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            // Bot Elo Calibration Benchmark Suite
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(if (isAr) "حزمة معايرة مستويات Elo" else "Elo Calibration Benchmark Suite", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (isAr) "اختبر قوة أي مستوى بوت ضد خصم مرجعي عبر افتتاحيات متنوعة لحساب التقييم المُعايَر وفاصل الثقة 95%."
                            else "Tests a bot tier across balanced ECO openings against a deterministic reference anchor to compute Verified Rating ± 95% CI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(600, 1000, 1400, 1800, 2200).forEach { elo ->
                                FilterChip(
                                    selected = benchTargetElo == elo,
                                    onClick = { benchTargetElo = elo },
                                    label = { Text("$elo Elo") }
                                )
                            }
                        }
                        if (benchmarkState.isRunning) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = if (isAr) "جاري تشغيل مباريات المعايرة (${benchmarkState.progressText})..."
                                else "Running calibration matches (${benchmarkState.progressText})...",
                                style = MaterialTheme.typography.labelMedium
                            )
                        } else {
                            Button(
                                onClick = { hubVm.runBotBenchmark(benchTargetElo, BotStyle.BALANCED) },
                                modifier = Modifier.fillMaxWidth().testTag("run_benchmark_btn")
                            ) {
                                Text(if (isAr) "تشغيل اختبار المعايرة" else "Run Calibration Benchmark")
                            }
                        }
                        benchmarks.take(4).forEach { b ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Text("Target ${b.targetElo} → Verified ${b.verifiedElo} ± ${b.confidenceMargin}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Text("${b.wins}W-${b.draws}D-${b.losses}L", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    prefs: UserPreferences,
    savedGames: List<SavedGameEntity>,
    puzzleProgress: List<PuzzleProgressEntity>,
    favorites: List<FavoriteOpeningEntity>,
    mistakePatterns: List<MistakePatternEntity>,
    onBack: () -> Unit
) {
    val isAr = prefs.isArabic
    val finished = savedGames.filter { !it.isInProgress && it.result != "*" }
    val wins = finished.count {
        (it.playerColor == "WHITE" && it.result == "1-0") || (it.playerColor == "BLACK" && it.result == "0-1")
    }
    val draws = finished.count { it.result == "1/2-1/2" }
    val losses = (finished.size - wins - draws).coerceAtLeast(0)
    val winRate = if (finished.isEmpty()) 0 else ((wins.toDouble() / finished.size) * 100.0).roundToInt()

    val avgAccuracy = finished.mapNotNull { g ->
        if (g.playerColor == "WHITE") g.whiteAccuracy else g.blackAccuracy
    }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

    val solvedCount = puzzleProgress.count { it.solved }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(prefs.playerName, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Text(if (isAr) "ملف شخصي محلي • دون تسجيل دخول" else "Local Device Profile • No Account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatBox(if (isAr) "التقييم التقديري" else "Est. Rating", "${prefs.localPlayerRating}")
                            StatBox(if (isAr) "تقييم الألغاز" else "Puzzle Rating", "${prefs.puzzleRating}")
                            StatBox(if (isAr) "نسبة الفوز" else "Win Rate", "$winRate%")
                            StatBox(if (isAr) "متوسط الدقة" else "Avg Accuracy", avgAccuracy?.let { "$it%" } ?: "—")
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatBox(if (isAr) "المباريات" else "Games", "${finished.size}")
                            StatBox(if (isAr) "فوز" else "Wins", "$wins")
                            StatBox(if (isAr) "تعادل" else "Draws", "$draws")
                            StatBox(if (isAr) "خسارة" else "Losses", "$losses")
                        }
                    }
                }
            }

            // Progress Chart (recent accuracies / ratings)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "منحنى التقدم والأداء" else "Progress & Performance Trend", style = MaterialTheme.typography.titleMedium)
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val samples = finished.take(10).reversed().map { g ->
                            val acc = if (g.playerColor == "WHITE") g.whiteAccuracy else g.blackAccuracy
                            (acc?.toFloat() ?: if ((g.playerColor == "WHITE" && g.result == "1-0") || (g.playerColor == "BLACK" && g.result == "0-1")) 82f else 55f)
                        }.ifEmpty { listOf(60f, 68f, 72f, 75f) }

                        Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                            val w = size.width
                            val h = size.height
                            val path = Path()
                            samples.forEachIndexed { idx, v ->
                                val x = if (samples.size == 1) w / 2f else (idx.toFloat() / (samples.size - 1)) * w
                                val y = h - ((v / 100f).coerceIn(0.1f, 0.95f) * h)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                drawCircle(primaryColor, radius = 5f, center = Offset(x, y))
                            }
                            drawPath(path, color = primaryColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
                        }
                        Text(
                            text = if (isAr) "ألغاز محلولة: $solvedCount • أفضل سلسلة: ${prefs.puzzleBestStreak} • XP: ${prefs.puzzleXp}"
                            else "Puzzles Solved: $solvedCount • Best Streak: ${prefs.puzzleBestStreak} • XP: ${prefs.puzzleXp}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Weakest & Strongest Areas + Favorite Openings
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "نقاط القوة والضعف" else "Strongest & Weakest Areas", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (mistakePatterns.isEmpty()) {
                                if (isAr) "نقاط الضعف: لا توجد أنماط أخطاء متكررة مرصودة بعد." else "Weakest Areas: No recurring tactical errors logged yet."
                            } else {
                                "${if (isAr) "الأكثر تكرارًا:" else "Focus Needed:"} ${mistakePatterns.take(3).joinToString(", ") { if (isAr) it.titleAr else it.titleEn }}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (favorites.isEmpty()) {
                                if (isAr) "الافتتاحيات المفضلة: لم تحفظ افتتاحيات بعد." else "Favorite Openings: None saved yet."
                            } else {
                                "${if (isAr) "الافتتاحيات المفضلة:" else "Favorite Openings:"} ${favorites.joinToString(", ") { "${it.eco} ${if (isAr) it.nameAr else it.nameEn}" }}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GameArchiveScreen(
    prefs: UserPreferences,
    savedGames: List<SavedGameEntity>,
    hubVm: PlatformHubViewModel,
    gameVm: GameSessionViewModel,
    onOpenGameReview: (SavedGameEntity) -> Unit,
    onReplayInBoard: (SavedGameEntity) -> Unit,
    onBack: () -> Unit
) {
    val isAr = prefs.isArabic
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterResult by remember { mutableStateOf("ALL") }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val filtered = remember(savedGames, searchQuery, filterResult) {
        val q = searchQuery.trim().lowercase()
        savedGames.filter { g ->
            val matchQuery = q.isEmpty() || g.whiteName.lowercase().contains(q) || g.blackName.lowercase().contains(q) || (g.openingName?.lowercase()?.contains(q) == true)
            val matchRes = when (filterResult) {
                "1-0" -> g.result == "1-0"
                "0-1" -> g.result == "0-1"
                "1/2" -> g.result == "1/2-1/2"
                else -> true
            }
            matchQuery && matchRes
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(if (isAr) "أرشيف المباريات المحلي" else "Local Game Archive", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(if (isAr) "ابحث في الأرشيف..." else "Search player or opening...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to (if (isAr) "الكل" else "All"), "1-0" to "1-0", "0-1" to "0-1", "1/2" to "½-½").forEach { (k, lbl) ->
                        FilterChip(selected = filterResult == k, onClick = { filterResult = k }, label = { Text(lbl) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = if (isAr) "لا توجد مباريات مطابقة في الأرشيف." else "No matching games in your local archive.",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { game ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${game.whiteName} vs ${game.blackName}", style = MaterialTheme.typography.titleMedium)
                                Text(game.result, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = "${game.openingName ?: game.variant} • ${game.movesCount} plies • ${dateFmt.format(Date(game.dateMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpenGameReview(game) }) {
                                    Text(if (isAr) "مراجعة" else "Review")
                                }
                                OutlinedButton(onClick = { onReplayInBoard(game) }) {
                                    Text(if (isAr) "استئناف" else "Load")
                                }
                                IconButton(onClick = { gameVm.sharePgnFile(context, game.pgn) }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share PGN")
                                }
                                IconButton(onClick = { hubVm.deleteSavedGame(game.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
