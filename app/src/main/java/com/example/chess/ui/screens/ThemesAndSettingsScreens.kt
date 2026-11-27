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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.chess.core.ChessPosition
import com.example.chess.database.UserPreferences
import com.example.chess.engine.NativeStockfishBridge
import com.example.chess.engine.PerformanceMode
import com.example.chess.themes.BoardThemesStore
import com.example.chess.themes.PieceStyle
import com.example.chess.ui.components.InteractiveChessBoard
import com.example.chess.ui.viewmodel.PlatformHubViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(
    prefs: UserPreferences,
    hubVm: PlatformHubViewModel,
    onBack: () -> Unit
) {
    val isAr = prefs.isArabic
    val previewPos = remember { ChessPosition.standardStart() }
    val activeTheme = BoardThemesStore.resolveTheme(
        prefs.boardThemeId,
        prefs.customLightSquareArgb,
        prefs.customDarkSquareArgb,
        prefs.colorblindMode
    )
    val activeStyle = BoardThemesStore.resolvePieceStyle(prefs.pieceStyleId)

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
                    Text(if (isAr) "متجر الثيمات وتخصيص الرقعة" else "Offline Themes Store", style = MaterialTheme.typography.titleLarge)
                }
            }

            // Live Preview Board
            item {
                InteractiveChessBoard(
                    position = previewPos,
                    legalMoves = emptyList(),
                    boardTheme = activeTheme,
                    pieceStyle = activeStyle,
                    isInteractive = false,
                    pieceScale = prefs.pieceScale,
                    borderThicknessDp = prefs.borderThicknessDp,
                    customLightPieceColor = Color(prefs.customPieceLightArgb),
                    customDarkPieceColor = Color(prefs.customPieceDarkArgb),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 15 Board Themes
            item {
                Text(if (isAr) "أشكال الرقعة (15 ثيمًا محليًا)" else "Board Themes (15 Built-in)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(BoardThemesStore.builtInThemes) { theme ->
                        val selected = prefs.boardThemeId == theme.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    hubVm.updatePreferences { it.copy(boardThemeId = theme.id) }
                                }
                                .padding(8.dp)
                        ) {
                            Row {
                                Box(Modifier.size(22.dp).background(theme.lightSquare))
                                Box(Modifier.size(22.dp).background(theme.darkSquare))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(if (isAr) theme.nameAr else theme.nameEn, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Custom Colors Presets when Custom Theme selected
            if (prefs.boardThemeId == "custom_colors") {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAr) "تخصيص ألوان المربعات" else "Custom Square Colors", style = MaterialTheme.typography.titleMedium)
                            val lightSwatches = listOf(0xFFEED8B8, 0xFFF2F2EE, 0xFFE3ECFA, 0xFFF3E4BA, 0xFFD9EBDC)
                            val darkSwatches = listOf(0xFF9E6B47, 0xFF3E5C76, 0xFF3D6B48, 0xFF5D3A6A, 0xFF282B30)
                            Text(if (isAr) "لون المربع الفاتح" else "Light Square", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                lightSwatches.forEach { argb ->
                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            .clickable { hubVm.updatePreferences { it.copy(customLightSquareArgb = argb) } }
                                    )
                                }
                            }
                            Text(if (isAr) "لون المربع الداكن" else "Dark Square", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                darkSwatches.forEach { argb ->
                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            .clickable { hubVm.updatePreferences { it.copy(customDarkSquareArgb = argb) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 10 Piece Styles
            item {
                Text(if (isAr) "أنماط القطع (10 تصاميم)" else "Piece Styles (10 Sets)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PieceStyle.entries.forEach { st ->
                        FilterChip(
                            selected = prefs.pieceStyleId == st.id,
                            onClick = { hubVm.updatePreferences { it.copy(pieceStyleId = st.id) } },
                            label = { Text(if (isAr) st.nameAr else st.nameEn) }
                        )
                    }
                }
            }

            // Piece Scale & Border Thickness
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${if (isAr) "حجم القطع:" else "Piece Size:"} ${(prefs.pieceScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.pieceScale,
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(pieceScale = v) } },
                            valueRange = 0.68f..0.96f
                        )
                        Text("${if (isAr) "سمك الحدود:" else "Border Thickness:"} ${prefs.borderThicknessDp.roundToInt()}dp", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.borderThicknessDp,
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(borderThicknessDp = v) } },
                            valueRange = 0f..6f
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    hubVm: PlatformHubViewModel,
    onOpenThemes: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenArchive: () -> Unit
) {
    val isAr = prefs.isArabic
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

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
                Text(if (isAr) "الإعدادات والخصوصية" else "Settings & System", style = MaterialTheme.typography.headlineMedium)
            }

            // Quick Links
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenThemes, modifier = Modifier.weight(1f)) {
                        Text(if (isAr) "الثيمات" else "Themes")
                    }
                    OutlinedButton(onClick = onOpenProfile, modifier = Modifier.weight(1f)) {
                        Text(if (isAr) "الملف الشخصي" else "Profile")
                    }
                    OutlinedButton(onClick = onOpenArchive, modifier = Modifier.weight(1f)) {
                        Text(if (isAr) "الأرشيف" else "Archive")
                    }
                }
            }

            // Language & Theme Mode
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (isAr) "اللغة والمظهر" else "Language & Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isAr,
                                onClick = { hubVm.updatePreferences { it.copy(languageCode = "en") } },
                                label = { Text("English (LTR)") },
                                modifier = Modifier.testTag("settings_lang_en")
                            )
                            FilterChip(
                                selected = isAr,
                                onClick = { hubVm.updatePreferences { it.copy(languageCode = "ar") } },
                                label = { Text("العربية (RTL)") },
                                modifier = Modifier.testTag("settings_lang_ar")
                            )
                        }
                        SettingSwitchRow(
                            title = if (isAr) "الوضع الداكن الفاخر" else "Dark Editorial Mode",
                            checked = prefs.darkMode,
                            onCheckedChange = { v -> hubVm.updatePreferences { it.copy(darkMode = v) } }
                        )
                        SettingSwitchRow(
                            title = if (isAr) "ألوان متوافقة مع عمى الألوان" else "Colorblind-Friendly High Contrast",
                            checked = prefs.colorblindMode,
                            onCheckedChange = { v -> hubVm.updatePreferences { it.copy(colorblindMode = v) } }
                        )
                        Text("${if (isAr) "حجم الخط:" else "Text Scale:"} ${(prefs.fontScaleMultiplier * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.fontScaleMultiplier,
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(fontScaleMultiplier = v) } },
                            valueRange = 0.9f..1.3f
                        )
                    }
                }
            }

            // Board & Gameplay Assists
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isAr) "خيارات الرقعة والمساعدات" else "Board & Move Classification", style = MaterialTheme.typography.titleMedium)
                        SettingSwitchRow(if (isAr) "إظهار تقييم النقلات (!! / ??)" else "Show Move Classifications", prefs.showMoveClassifications) { v ->
                            hubVm.updatePreferences { it.copy(showMoveClassifications = v) }
                        }
                        SettingSwitchRow(if (isAr) "تحديد آخر نقلة" else "Highlight Last Move", prefs.showLastMove) { v ->
                            hubVm.updatePreferences { it.copy(showLastMove = v) }
                        }
                        SettingSwitchRow(if (isAr) "إظهار النقلات القانونية" else "Show Legal Moves", prefs.showLegalMoves) { v ->
                            hubVm.updatePreferences { it.copy(showLegalMoves = v) }
                        }
                        SettingSwitchRow(if (isAr) "إظهار أسهم التحليل" else "Show Engine Arrows", prefs.showArrows) { v ->
                            hubVm.updatePreferences { it.copy(showArrows = v) }
                        }
                        SettingSwitchRow(if (isAr) "إظهار مربعات التهديد" else "Highlight Threatened Pieces", prefs.showThreats) { v ->
                            hubVm.updatePreferences { it.copy(showThreats = v) }
                        }
                        SettingSwitchRow(if (isAr) "شريط التقييم بجانب الرقعة" else "Show Evaluation Bar", prefs.showEvalBar) { v ->
                            hubVm.updatePreferences { it.copy(showEvalBar = v) }
                        }
                        SettingSwitchRow(if (isAr) "تعطيل الأنيميشن (أداء اقتصادي)" else "Disable Animations", prefs.disableAnimations) { v ->
                            hubVm.updatePreferences { it.copy(disableAnimations = v) }
                        }
                    }
                }
            }

            // Sound, Haptics & Voice Coach
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "الصوت والاهتزاز والمدرب الصوتي" else "Audio, Haptics & Voice Coach", style = MaterialTheme.typography.titleMedium)
                        SettingSwitchRow(if (isAr) "تفعيل المؤثرات الصوتية" else "Sound Effects", prefs.soundEnabled) { v ->
                            hubVm.updatePreferences { it.copy(soundEnabled = v) }
                        }
                        Text("${if (isAr) "مستوى الصوت:" else "Volume:"} ${(prefs.soundVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.soundVolume,
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(soundVolume = v) } },
                            valueRange = 0f..1f
                        )
                        SettingSwitchRow(if (isAr) "الاهتزاز التفاعلي" else "Vibration Feedback", prefs.vibrationEnabled) { v ->
                            hubVm.updatePreferences { it.copy(vibrationEnabled = v) }
                        }
                        SettingSwitchRow(if (isAr) "قراءة تعليقات المدرب تلقائيًا (TTS)" else "Voice Coach Auto-Speak (Offline TTS)", prefs.voiceCoachAutoSpeak) { v ->
                            hubVm.updatePreferences { it.copy(voiceCoachAutoSpeak = v) }
                        }
                    }
                }
            }

            // Performance & Engine Management
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isAr) "الأداء وإدارة موارد المحرك" else "Engine & Thermal Performance", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PerformanceMode.entries.forEach { pm ->
                                FilterChip(
                                    selected = prefs.performanceMode == pm,
                                    onClick = { hubVm.updatePreferences { it.copy(performanceMode = pm) } },
                                    label = { Text(if (isAr) pm.labelAr else pm.labelEn) }
                                )
                            }
                        }
                        Text("${if (isAr) "خيوط المعالجة (Threads):" else "Engine Threads:"} ${prefs.engineThreads}", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.engineThreads.toFloat(),
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(engineThreads = v.roundToInt()) } },
                            valueRange = 1f..4f,
                            steps = 2
                        )
                        Text("${if (isAr) "ذاكرة Hash:" else "Hash Memory:"} ${prefs.engineHashMb} MB", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = prefs.engineHashMb.toFloat(),
                            onValueChange = { v -> hubVm.updatePreferences { it.copy(engineHashMb = v.roundToInt()) } },
                            valueRange = 4f..32f
                        )
                        Text(
                            text = if (NativeStockfishBridge.isLibraryLoaded) {
                                "Native C++ JNI Wrapper: Loaded"
                            } else {
                                if (isAr) "المحرك النشط: محرك Bitboard UCI المدمج (يعمل دون NDK)"
                                else "Active Engine: Rukn Built-in Bitboard UCI Engine (C++ JNI source bundled for NDK)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Offline Privacy Guarantee & Open Source Licenses
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.weight(1f).testTag("privacy_guarantee_btn")
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isAr) "ضمان الخصوصية" else "Offline Privacy")
                    }
                    OutlinedButton(
                        onClick = { showLicensesDialog = true },
                        modifier = Modifier.weight(1f).testTag("open_source_licenses_btn")
                    ) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isAr) "التراخيص" else "Licenses")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            icon = { Icon(Icons.Filled.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
            title = { Text(if (isAr) "ضمان العمل 100% دون إنترنت" else "100% Offline Privacy Guarantee") },
            text = {
                Text(
                    if (isAr) {
                        "• لا يحتوي التطبيق على صلاحية INTERNET في AndroidManifest.\n• جميع المباريات والإحصائيات والألغاز محفوظة محليًا عبر Room وDataStore على جهازك فقط.\n• لا إعلانات، لا تتبع، لا حسابات سحابية، ولا اتصال بأي خادم خارجي."
                    } else {
                        "• Zero INTERNET permission declared in AndroidManifest.xml.\n• All games, ratings, benchmarks, and preferences are stored strictly on-device via Room SQLite and DataStore.\n• Zero ads, zero cloud analytics, zero accounts, and zero external API calls."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text(if (isAr) "تم" else "OK") }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text(if (isAr) "تراخيص المصادر المفتوحة" else "Open Source Licenses & Attribution") },
            text = {
                Text(
                    "• Rukn Bitboard Chess Core & Engine: Original Kotlin/C++ implementation.\n" +
                        "• Stockfish C++ JNI Wrapper: Compatible with GPLv3 when linked with upstream Stockfish sources.\n" +
                        "• Jetpack Compose, Material 3, Room, DataStore, Navigation: Apache License 2.0.\n" +
                        "• Google Fonts (Playfair Display, Cairo, Plus Jakarta Sans, JetBrains Mono): SIL Open Font License 1.1.\n" +
                        "• Procedural Audio & Canvas Piece Vectors: 100% original in-app synthesis."
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text(if (isAr) "إغلاق" else "Close") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
