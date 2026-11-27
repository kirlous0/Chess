package com.example.chess.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onboardingCompleted: Boolean,
    isArabic: Boolean,
    onNavigateNext: (String) -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.88f) }

    LaunchedEffect(onboardingCompleted) {
        alpha.animateTo(1f, animationSpec = tween(420))
        scale.animateTo(1f, animationSpec = tween(420))
        delay(650L)
        onNavigateNext(if (onboardingCompleted) Routes.HOME else Routes.ONBOARDING)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alpha.value)
                .scale(scale.value)
                .padding(24.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_art),
                contentDescription = "Rukn Chess Crest",
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (isArabic) "ركن للشطرنج" else "RUKN CHESS",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isArabic) "منصة شطرنج ذكية بالكامل دون إنترنت" else "100% Offline Grandmaster Studio",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    initialName: String,
    isArabic: Boolean,
    onLanguageChange: (String) -> Unit,
    onComplete: (String) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var playerName by remember { mutableStateOf(if (initialName == "Player") "" else initialName) }

    val slides = listOf(
        Triple(
            R.drawable.img_hero_chess_editorial,
            if (isArabic) "محرك محلي 100% دون إنترنت" else "Pure Offline Engine Power",
            if (isArabic) "محرك بحث سريع يعتمد على Bitboard وAlpha-Beta ومستويات مُعايَرة من 100 إلى 3200 Elo دون الحاجة لأي اتصال."
            else "Fast local Bitboard Alpha-Beta/PVS engine with 100–3200 Elo bot calibration, zero ads, and zero internet access."
        ),
        Triple(
            R.drawable.img_coach_emblem,
            if (isArabic) "مدرب ذكي ثنائي اللغة" else "Bilingual AI Chess Coach",
            if (isArabic) "شروحات عربية وإنجليزية مبنية على تحليل المحرك وقواعد التكتيك: الشوكات، التثبيت، أمان الملك، وتصنيف كل نقلة."
            else "Real-time English & Arabic coaching grounded in engine evaluations, tactical motif detection, and 11 move classifications."
        ),
        Triple(
            R.drawable.img_puzzles_banner,
            if (isArabic) "ألغاز، افتتاحيات، ومراجعة شاملة" else "Puzzles, Openings & Deep Review",
            if (isArabic) "ألغاز غير متصلة في 15 فئة، مستكشف ECO للافتتاحيات، مراجعة كاملة للمباريات، وتخزين محلي آمن على جهازك."
            else "Offline puzzles across 15 tactical categories, ECO Opening Explorer, interactive Evaluation Graphs, and Room local archives."
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top language switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "ركن" else "RUKN",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isArabic,
                        onClick = { onLanguageChange("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                    FilterChip(
                        selected = isArabic,
                        onClick = { onLanguageChange("ar") },
                        label = { Text("العربية") },
                        modifier = Modifier.testTag("lang_ar_chip")
                    )
                }
            }

            // Slide showcase
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                val (imgRes, title, desc) = slides[step]
                Image(
                    painter = painterResource(id = imgRes),
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (step == slides.lastIndex) {
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text(if (isArabic) "اسمك المحلي (اختياري)" else "Your Local Player Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )
                }
            }

            // Step indicator + Navigation
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    slides.indices.forEach { idx ->
                        Surface(
                            shape = CircleShape,
                            color = if (idx == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(width = if (idx == step) 22.dp else 8.dp, height = 8.dp)
                        ) {}
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text(if (isArabic) "السابق" else "Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (step < slides.lastIndex) step++
                            else onComplete(playerName.trim().ifBlank { if (isArabic) "لاعب" else "Player" })
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        Text(
                            text = if (step < slides.lastIndex) {
                                if (isArabic) "التالي" else "Continue"
                            } else {
                                if (isArabic) "ابدأ اللعب دون إنترنت" else "Enter Offline Studio"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
