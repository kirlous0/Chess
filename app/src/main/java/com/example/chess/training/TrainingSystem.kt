package com.example.chess.training

data class EndgameDrill(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val fen: String,
    val goalEn: String,
    val goalAr: String,
    val difficultyLabel: String,
    val targetWinForWhite: Boolean = true
)

data class AnalysisPracticeCase(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val fen: String,
    val contextEn: String,
    val contextAr: String,
    val expectedBestSan: String
)

object TrainingCatalog {
    val endgameDrills = listOf(
        EndgameDrill(
            "eg_king_pawn_opp",
            "King & Pawn Opposition",
            "مقابلة الملوك والبيدق السالك",
            "8/8/8/3k4/8/3K4/3P4/8 w - - 0 1",
            "Use opposition to shepherd the d-pawn to promotion.",
            "استخدم المقابلة لتوصيل بيدق d إلى مربع الترقية.",
            "Fundamental"
        ),
        EndgameDrill(
            "eg_lucena",
            "Lucena Bridge Position",
            "جسر لوسينا في نهايات الرخ",
            "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1",
            "Build the bridge with your rook to shield the king from checks.",
            "ابنِ الجسر بالرخ لحماية الملك من الكشات المتكررة.",
            "Intermediate"
        ),
        EndgameDrill(
            "eg_philidor",
            "Philidor 3rd Rank Defense",
            "دفاع فيليدور على الصف الثالث",
            "4k3/8/8/4P3/4K3/r7/8/5R2 b - - 0 1",
            "Hold the draw with Black using the 3rd-rank / back-rank check technique.",
            "حافظ على التعادل بالأسود عبر تقنية الصف الثالث ثم الكش الخلفي.",
            "Intermediate",
            targetWinForWhite = false
        ),
        EndgameDrill(
            "eg_queen_vs_pawn",
            "Queen vs 7th-Rank Pawn",
            "الوزيرة ضد بيدق على الصف السابع",
            "8/8/8/8/8/5K2/4p3/4k2Q w - - 0 1",
            "Force the enemy king in front of its pawn to bring your king closer.",
            "أجبر الملك الخصم على الوقوف أمام بيدقه لتقريب ملكك.",
            "Advanced"
        ),
        EndgameDrill(
            "eg_rook_mate",
            "King & Rook Checkmate",
            "كش مات بالملك والرخ",
            "8/8/8/4k3/8/8/8/R3K3 w - - 0 1",
            "Shrink the enemy king's box rank by rank and deliver mate.",
            "ضيّق المساحة على الملك الخصم صفًا تلو الآخر حتى الكش مات.",
            "Fundamental"
        ),
        EndgameDrill(
            "eg_bishop_knight",
            "Bishop & Knight Checkmate",
            "كش مات بالفيل والحصان",
            "8/8/8/4k3/8/8/2NB4/4K3 w - - 0 1",
            "Drive the king to the corner matching your bishop's square color.",
            "ادفع الملك نحو الزاوية المطابقة للون مربعات الفيل.",
            "Master"
        )
    )

    val analysisPracticeCases = listOf(
        AnalysisPracticeCase(
            "ap_1",
            "Punish Premature Queen Raid",
            "معاقبة خروج الوزير المبكر",
            "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5Q2/PPPP1PPP/RNB1K1NR b KQkq - 3 3",
            "White threatens Qxf7#. Find the calm developing defense.",
            "الأبيض يهدد بـ Qxf7#. اختر النقلة الدفاعية المطوّرة للقطع.",
            "Nf6"
        ),
        AnalysisPracticeCase(
            "ap_2",
            "Prophylactic Center Break",
            "كسر المركز الوقائي",
            "r1bq1rk1/pp2bppp/2n1pn2/2pp4/3P4/2NBPN2/PP3PPP/R1BQ1RK1 w - - 0 8",
            "Evaluate whether to release tension with dxc5 or reinforce.",
            "قيّم الموقف واختر أفضل استمرار للضغط على جناح الملك أو المركز.",
            "dxc5"
        ),
        AnalysisPracticeCase(
            "ap_3",
            "Active Rook Sacrifice in Endgame",
            "تضحية الرخ النشطة في النهاية",
            "6k1/5ppp/8/8/2B5/8/5PPP/4R1K1 w - - 0 1",
            "Spot the forcing check that seizes the back rank.",
            "اكتشف الكش الإجباري الذي يسيطر على الصف الخلفي.",
            "Re8+"
        )
    )
}
