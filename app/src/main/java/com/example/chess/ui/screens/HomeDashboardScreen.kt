package com.example.chess.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.database.SavedGameEntity
import com.example.chess.database.UserPreferences
import com.example.chess.ui.viewmodel.PlayMode

@Composable
fun HomeDashboardScreen(
    prefs: UserPreferences,
    inProgressGame: SavedGameEntity?,
    recentGames: List<SavedGameEntity>,
    solvedPuzzlesCount: Int,
    onContinueGame: (SavedGameEntity) -> Unit,
    onQuickStartMode: (PlayMode) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSavedGameReview: (SavedGameEntity) -> Unit
) {
    val isAr = prefs.isArabic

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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isAr) "ركن للشطرنج" else "RUKN CHESS",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.WifiOff,
                                        contentDescription = "Offline",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isAr) "دون اتصال" else "OFFLINE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isAr) "مرحبًا، ${prefs.playerName}" else "Welcome back, ${prefs.playerName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onNavigate(Routes.THEMES) },
                            modifier = Modifier.testTag("home_themes_btn")
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = "Themes", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { onNavigate(Routes.PROFILE) },
                            modifier = Modifier.testTag("home_profile_btn")
                        ) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }

            // Editorial Hero Banner + Continue Game
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_chess_editorial),
                        contentDescription = "Chess studio hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xE80E1014), Color(0xAA0E1014), Color(0x440E1014))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (inProgressGame != null) {
                                    if (isAr) "مباراة جارية • ${inProgressGame.movesCount} نقلة"
                                    else "GAME IN PROGRESS • ${inProgressGame.movesCount} PLIES"
                                } else {
                                    if (isAr) "استوديو الشطرنج الشخصي" else "PERSONAL GRANDMASTER STUDIO"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD4AF37)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (inProgressGame != null) {
                                    "${inProgressGame.whiteName} vs ${inProgressGame.blackName}"
                                } else {
                                    if (isAr) "العب، حلل، وتدرّب بذكاء محلي حقيقي" else "Play, Analyze & Train Locally"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFF4F1EA),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (inProgressGame != null) {
                                Button(
                                    onClick = { onContinueGame(inProgressGame) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color(0xFF0E1014)),
                                    modifier = Modifier.testTag("home_continue_game_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "استكمال المباراة" else "Continue Game", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = { onNavigate(Routes.PLAY_MENU) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color(0xFF0E1014)),
                                    modifier = Modifier.testTag("home_play_computer_hero_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "ابدأ اللعب" else "New Match", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Quick Mode Grid (Play Computer, Local 2P, AI Coach, Puzzles, Training, Analysis, Openings, Archive)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardActionTile(
                            title = if (isAr) "ضد الكمبيوتر" else "Play Computer",
                            subtitle = if (isAr) "100–3200 Elo" else "100–3200 Elo",
                            icon = Icons.Filled.SmartToy,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate(Routes.PLAY_MENU) },
                            modifier = Modifier.weight(1f).testTag("tile_play_computer")
                        )
                        DashboardActionTile(
                            title = if (isAr) "المدرب الذكي" else "AI Coach",
                            subtitle = if (isAr) "شرح تفاعلي مباشر" else "Live Move Coaching",
                            icon = Icons.Filled.AutoAwesome,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = { onQuickStartMode(PlayMode.AI_COACH) },
                            modifier = Modifier.weight(1f).testTag("tile_ai_coach")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardActionTile(
                            title = if (isAr) "لاعبان محليًا" else "Local 2 Players",
                            subtitle = if (isAr) "على نفس الهاتف" else "Pass & Play",
                            icon = Icons.Filled.Group,
                            accent = Color(0xFF5C9CE6),
                            onClick = { onQuickStartMode(PlayMode.LOCAL_2P) },
                            modifier = Modifier.weight(1f).testTag("tile_local_2p")
                        )
                        DashboardActionTile(
                            title = if (isAr) "الألغاز" else "Puzzles",
                            subtitle = if (isAr) "15 فئة تكتيكية" else "15 Tactical Themes",
                            icon = Icons.Filled.Extension,
                            accent = Color(0xFFF4B942),
                            onClick = { onNavigate(Routes.PUZZLES) },
                            modifier = Modifier.weight(1f).testTag("tile_puzzles")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardActionTile(
                            title = if (isAr) "التدريب والمعايرة" else "Training",
                            subtitle = if (isAr) "نهايات ومعايرة Elo" else "Endgames & Benchmark",
                            icon = Icons.Filled.School,
                            accent = Color(0xFFE8833A),
                            onClick = { onNavigate(Routes.TRAINING) },
                            modifier = Modifier.weight(1f).testTag("tile_training")
                        )
                        DashboardActionTile(
                            title = if (isAr) "لوحة التحليل" else "Analysis",
                            subtitle = if (isAr) "MultiPV ومحرر وضع" else "MultiPV & Board Editor",
                            icon = Icons.Filled.Analytics,
                            accent = Color(0xFF26C6DA),
                            onClick = { onNavigate(Routes.ANALYSIS) },
                            modifier = Modifier.weight(1f).testTag("tile_analysis")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardActionTile(
                            title = if (isAr) "مستكشف الافتتاحيات" else "Openings",
                            subtitle = if (isAr) "قاعدة ECO محلية" else "Offline ECO Explorer",
                            icon = Icons.Filled.MenuBook,
                            accent = Color(0xFFC8A165),
                            onClick = { onNavigate(Routes.OPENINGS) },
                            modifier = Modifier.weight(1f).testTag("tile_openings")
                        )
                        DashboardActionTile(
                            title = if (isAr) "أرشيف المباريات" else "Archive",
                            subtitle = if (isAr) "${recentGames.size} مباراة محفوظة" else "${recentGames.size} Saved Games",
                            icon = Icons.Filled.History,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = { onNavigate(Routes.ARCHIVE) },
                            modifier = Modifier.weight(1f).testTag("tile_archive")
                        )
                    }
                }
            }

            // Player Progress Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable { onNavigate(Routes.PROFILE) }
                        .testTag("home_progress_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAr) "تقدمك المحلي" else "Player Progress (Device Only)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ProgressStatPill(
                                label = if (isAr) "تقييم اللعب التقديري" else "Est. Rating",
                                value = "${prefs.localPlayerRating}"
                            )
                            ProgressStatPill(
                                label = if (isAr) "تقييم الألغاز" else "Puzzle Rating",
                                value = "${prefs.puzzleRating}"
                            )
                            ProgressStatPill(
                                label = if (isAr) "ألغاز محلولة" else "Solved",
                                value = "$solvedPuzzlesCount"
                            )
                            ProgressStatPill(
                                label = if (isAr) "الخبرة XP" else "XP",
                                value = "${prefs.puzzleXp}"
                            )
                        }
                    }
                }
            }

            // Recent Games Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isAr) "أحدث المباريات" else "Recent Games",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (recentGames.isNotEmpty()) {
                            Text(
                                text = if (isAr) "عرض الكل" else "See all",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onNavigate(Routes.ARCHIVE) }
                            )
                        }
                    }
                    if (recentGames.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = if (isAr) "لم تُلعب مباريات بعد. ابدأ مباراتك الأولى ضد البوت أو مع المدرب الذكي!"
                                else "No games recorded yet. Launch a match against a bot or the AI Coach to build your local archive.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recentGames.take(6)) { game ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .width(210.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                        .clickable { onOpenSavedGameReview(game) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = game.result,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "${game.movesCount} plies",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${game.whiteName} vs ${game.blackName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = game.openingName ?: game.variant,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
private fun DashboardActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.18f),
                modifier = Modifier
                    .size(42.dp)
                    .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ProgressStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
