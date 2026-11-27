package com.example.chess.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chess.core.ChessVariant
import com.example.chess.core.PieceColor
import com.example.chess.core.TimeControl
import com.example.chess.core.TimeControlCategory
import com.example.chess.database.BenchmarkResultEntity
import com.example.chess.database.UserPreferences
import com.example.chess.engine.BotProfiles
import com.example.chess.engine.BotStyle
import com.example.chess.engine.RatingBadgeType
import com.example.chess.ui.viewmodel.HandicapType
import com.example.chess.ui.viewmodel.PlayMode
import kotlin.math.roundToInt
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayMenuScreen(
    prefs: UserPreferences,
    benchmarks: List<BenchmarkResultEntity>,
    onStartMatch: (
        mode: PlayMode,
        variant: ChessVariant,
        color: PieceColor,
        elo: Int,
        style: BotStyle,
        tc: TimeControl,
        handicap: HandicapType,
        autoFlip2P: Boolean
    ) -> Unit
) {
    val isAr = prefs.isArabic
    var selectedMode by remember { mutableStateOf(PlayMode.VS_COMPUTER) }
    var selectedVariant by remember { mutableStateOf(ChessVariant.STANDARD) }
    var eloSlider by remember { mutableFloatStateOf(1200f) }
    var manualEloText by remember { mutableStateOf("1200") }
    var selectedStyle by remember { mutableStateOf(BotStyle.BALANCED) }
    var colorChoice by remember { mutableIntStateOf(0) } // 0=White, 1=Random, 2=Black
    var selectedTc by remember { mutableStateOf(TimeControl.PRESETS[6]) } // 10+0
    var showCustomTime by remember { mutableStateOf(false) }
    var customMin by remember { mutableStateOf("7") }
    var customInc by remember { mutableStateOf("3") }
    var customDelay by remember { mutableStateOf("2") }
    var selectedHandicap by remember { mutableStateOf(HandicapType.KNIGHT) }
    var autoFlip2P by remember { mutableStateOf(true) }

    val targetElo = when (selectedMode) {
        PlayMode.SURVIVAL_BOTS -> (400 + (prefs.survivalStage - 1) * 200).coerceIn(400, 3000)
        else -> eloSlider.roundToInt().coerceIn(100, 3200)
    }

    val verifiedMatch = benchmarks.firstOrNull { kotlin.math.abs(it.targetElo - targetElo) <= 100 }
    val badgeType = if (verifiedMatch != null) RatingBadgeType.VERIFIED_RATING else RatingBadgeType.TARGET_STRENGTH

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
                Text(
                    text = if (isAr) "إعداد المباراة" else "Configure Match",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isAr) "اختر الوضع، مستوى القوة، الشخصية، والزمن" else "Choose mode, calibrated bot strength, personality, and time control",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Game Modes
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isAr) "وضع اللعب" else "Game Mode", style = MaterialTheme.typography.titleMedium)
                    val playModes = listOf(
                        PlayMode.VS_COMPUTER,
                        PlayMode.AI_COACH,
                        PlayMode.LOCAL_2P,
                        PlayMode.RATED_PRACTICE,
                        PlayMode.BLINDFOLD,
                        PlayMode.CHESS960,
                        PlayMode.HANDICAP,
                        PlayMode.SURVIVAL_BOTS,
                        PlayMode.TIME_CHALLENGE
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        playModes.forEach { m ->
                            FilterChip(
                                selected = selectedMode == m,
                                onClick = {
                                    selectedMode = m
                                    if (m == PlayMode.CHESS960) selectedVariant = ChessVariant.CHESS960
                                    else if (selectedVariant == ChessVariant.CHESS960) selectedVariant = ChessVariant.STANDARD
                                    if (m == PlayMode.TIME_CHALLENGE) selectedTc = TimeControl.PRESETS[2] // 3+0
                                },
                                label = { Text(if (isAr) m.labelAr else m.labelEn) },
                                modifier = Modifier.testTag("mode_${m.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Chess Variant
            if (selectedMode != PlayMode.CHESS960) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "متغير الشطرنج" else "Chess Rules Variant", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessVariant.entries.forEach { v ->
                                FilterChip(
                                    selected = selectedVariant == v,
                                    onClick = { selectedVariant = v },
                                    label = { Text(if (isAr) v.displayNameAr else v.displayNameEn) }
                                )
                            }
                        }
                    }
                }
            }

            // Bot Elo & Presets (hidden in Local 2P)
            if (selectedMode != PlayMode.LOCAL_2P) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isAr) "قوة البوت: $targetElo Elo" else "Bot Strength: $targetElo Elo",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = BotProfiles.tierLabel(targetElo, isAr),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (verifiedMatch != null) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (verifiedMatch != null) {
                                            Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(end = 2.dp))
                                        }
                                        Text(
                                            text = if (verifiedMatch != null) {
                                                "${if (isAr) badgeType.labelAr else badgeType.labelEn}: ${verifiedMatch.verifiedElo}±${verifiedMatch.confidenceMargin}"
                                            } else {
                                                if (isAr) badgeType.labelAr else badgeType.labelEn
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (verifiedMatch != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (selectedMode == PlayMode.SURVIVAL_BOTS) {
                                Text(
                                    text = if (isAr) "مرحلة البقاء الحالية: ${prefs.survivalStage} (تزداد القوة +200 بعد كل فوز)"
                                    else "Current Survival Stage: ${prefs.survivalStage} (climbs +200 Elo per win)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Slider(
                                    value = eloSlider,
                                    onValueChange = {
                                        val snapped = (it / 25f).roundToInt() * 25f
                                        eloSlider = snapped.coerceIn(100f, 3200f)
                                        manualEloText = eloSlider.roundToInt().toString()
                                    },
                                    valueRange = 100f..3200f,
                                    modifier = Modifier.testTag("bot_elo_slider")
                                )
                                OutlinedTextField(
                                    value = manualEloText,
                                    onValueChange = { txt ->
                                        val digits = txt.filter { it.isDigit() }.take(4)
                                        manualEloText = digits
                                        digits.toIntOrNull()?.let { v ->
                                            if (v in 100..3200) eloSlider = v.toFloat()
                                        }
                                    },
                                    label = { Text(if (isAr) "أدخل Elo يدويًا (100–3200)" else "Manual Elo (100–3200)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("manual_elo_input")
                                )
                            }

                            // Preset Bots
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BotProfiles.PRESET_BOTS) { bot ->
                                    val selected = targetElo == bot.targetElo && selectedStyle == bot.style
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .border(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                eloSlider = bot.targetElo.toFloat()
                                                manualEloText = bot.targetElo.toString()
                                                selectedStyle = bot.style
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(if (isAr) bot.nameAr else bot.nameEn, style = MaterialTheme.typography.labelLarge)
                                            Text("${bot.targetElo} Elo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 10 Bot Personalities
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "أسلوب البوت" else "Bot Personality (10 Styles)", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BotStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedStyle == st,
                                    onClick = { selectedStyle = st },
                                    label = { Text(if (isAr) st.nameAr else st.nameEn) }
                                )
                            }
                        }
                        Text(
                            text = if (isAr) selectedStyle.descAr else selectedStyle.descEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Color Selection
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "لونك" else "Play As", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val labels = if (isAr) listOf("الأبيض", "عشوائي", "الأسود") else listOf("White", "Random", "Black")
                            labels.forEachIndexed { idx, lbl ->
                                FilterChip(
                                    selected = colorChoice == idx,
                                    onClick = { colorChoice = idx },
                                    label = { Text(lbl) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                // Local 2P auto-flip option
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAr) "تدوير الرقعة تلقائيًا بعد كل نقلة" else "Auto-flip board after each move")
                        Switch(checked = autoFlip2P, onCheckedChange = { autoFlip2P = it })
                    }
                }
            }

            // Handicap options
            if (selectedMode == PlayMode.HANDICAP) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "نوع الأفضلية المادية" else "Material Handicap", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HandicapType.entries.filter { it != HandicapType.NONE }.forEach { h ->
                                FilterChip(
                                    selected = selectedHandicap == h,
                                    onClick = { selectedHandicap = h },
                                    label = { Text(if (isAr) h.labelAr else h.labelEn) }
                                )
                            }
                        }
                    }
                }
            }

            // Time Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isAr) "التحكم في الوقت" else "Time Control", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TimeControl.PRESETS.forEach { tc ->
                            FilterChip(
                                selected = !showCustomTime && selectedTc.id == tc.id,
                                onClick = {
                                    showCustomTime = false
                                    selectedTc = tc
                                },
                                label = { Text("${tc.label} (${if (isAr) tc.category.labelAr else tc.category.labelEn})") }
                            )
                        }
                        FilterChip(
                            selected = showCustomTime,
                            onClick = { showCustomTime = true },
                            label = { Text(if (isAr) "مخصص" else "Custom") }
                        )
                    }
                    if (showCustomTime) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customMin,
                                onValueChange = { customMin = it.filter(Char::isDigit).take(3) },
                                label = { Text(if (isAr) "دقائق" else "Min") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customInc,
                                onValueChange = { customInc = it.filter(Char::isDigit).take(2) },
                                label = { Text(if (isAr) "زيادة (ث)" else "Inc (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customDelay,
                                onValueChange = { customDelay = it.filter(Char::isDigit).take(2) },
                                label = { Text(if (isAr) "تأخير (ث)" else "Delay (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Start Match Button
            item {
                Button(
                    onClick = {
                        val finalColor = when (colorChoice) {
                            0 -> PieceColor.WHITE
                            2 -> PieceColor.BLACK
                            else -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
                        }
                        val finalTc = if (showCustomTime) {
                            val mins = (customMin.toIntOrNull() ?: 5).coerceIn(1, 180)
                            val inc = (customInc.toIntOrNull() ?: 0).coerceIn(0, 60)
                            val del = (customDelay.toIntOrNull() ?: 0).coerceIn(0, 30)
                            TimeControl("tc_custom", "$mins+$inc", TimeControlCategory.CUSTOM, mins * 60, inc, del)
                        } else selectedTc

                        onStartMatch(
                            selectedMode,
                            selectedVariant,
                            finalColor,
                            targetElo,
                            selectedStyle,
                            finalTc,
                            if (selectedMode == PlayMode.HANDICAP) selectedHandicap else HandicapType.NONE,
                            autoFlip2P
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_match_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "ابدأ المباراة الآن" else "Start Match",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
