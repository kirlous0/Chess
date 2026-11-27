package com.example.chess.themes

import androidx.compose.ui.graphics.Color

data class BoardTheme(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val lightSquare: Color,
    val darkSquare: Color,
    val highlightSquare: Color,
    val legalMoveDot: Color,
    val borderColor: Color,
    val coordinateColorLight: Color,
    val coordinateColorDark: Color
)

enum class PieceStyle(
    val id: String,
    val nameEn: String,
    val nameAr: String
) {
    CLASSIC_STAUNTON("classic_staunton", "Classic Staunton", "ستونتون الكلاسيكي"),
    MODERN("modern", "Modern", "عصري"),
    MINIMAL("minimal", "Minimal", "تبسيطي"),
    NEO("neo", "Neo", "نيو"),
    GLASS("glass", "Glass", "زجاجي"),
    WOOD("wood", "Wood", "خشبي"),
    THREE_D("3d_pieces", "3D Pieces", "مجسم ثلاثي الأبعاد"),
    FLAT("flat_pieces", "Flat Pieces", "مسطح"),
    ROYAL("royal", "Royal", "ملكي"),
    ARTISTIC("artistic", "Artistic", "فني")
}

object BoardThemesStore {
    val builtInThemes: List<BoardTheme> = listOf(
        BoardTheme("classic_wood", "Classic Wood", "خشب كلاسيكي", Color(0xFFEED8B8), Color(0xFF9C6944), Color(0x88E5B94C), Color(0x55222222), Color(0xFF5A3B24), Color(0xFF6E472B), Color(0xFFF3E2C7)),
        BoardTheme("dark_wood", "Dark Wood", "خشب داكن", Color(0xFFC49E76), Color(0xFF5B3A24), Color(0x88D4AF37), Color(0x66151515), Color(0xFF3A2314), Color(0xFF472B19), Color(0xFFE5CFAF)),
        BoardTheme("marble", "Marble", "رخام", Color(0xFFF0EFEA), Color(0xFF6B7B86), Color(0x884AA3BA), Color(0x551E2A32), Color(0xFF44525B), Color(0xFF47555F), Color(0xFFF4F4F0)),
        BoardTheme("glass", "Glass", "زجاج", Color(0xFFD7E6EE), Color(0xFF567A8E), Color(0x8852C9E8), Color(0x55123142), Color(0xFF345263), Color(0xFF314D5C), Color(0xFFE8F3F8)),
        BoardTheme("stone", "Stone", "حجر", Color(0xFFDAD5CD), Color(0xFF7B766E), Color(0x88C8A165), Color(0x552A2824), Color(0xFF4A4742), Color(0xFF4E4B45), Color(0xFFEFECE6)),
        BoardTheme("metal", "Metal", "معدن", Color(0xFFCFD6DE), Color(0xFF5C6672), Color(0x887BA7D6), Color(0x551E242B), Color(0xFF3A424B), Color(0xFF3D454F), Color(0xFFE3E8EE)),
        BoardTheme("modern_minimal", "Modern Minimal", "حديث بسيط", Color(0xFFF2F2EE), Color(0xFFA0A8B0), Color(0x885E9CE6), Color(0x5520262E), Color(0xFF6B737B), Color(0xFF5A626B), Color(0xFFF8F8F5)),
        BoardTheme("emerald", "Emerald", "زمردي", Color(0xFFEEEED2), Color(0xFF4F8758), Color(0x88B8D953), Color(0x551B331E), Color(0xFF2E5434), Color(0xFF335E39), Color(0xFFF4F4DF)),
        BoardTheme("midnight", "Midnight", "منتصف الليل", Color(0xFF8C9BB3), Color(0xFF283347), Color(0x884D88FF), Color(0x660B111A), Color(0xFF1A2230), Color(0xFF1F2838), Color(0xFFB5C3D9)),
        BoardTheme("royal", "Royal", "ملكي", Color(0xFFECE2D0), Color(0xFF583D72), Color(0x88D4AF37), Color(0x5529193A), Color(0xFF3B2650), Color(0xFF402A57), Color(0xFFF4ECE0)),
        BoardTheme("carbon", "Carbon", "كربون", Color(0xFF5C6168), Color(0xFF282B30), Color(0x88D4AF37), Color(0x66EAEAEA), Color(0xFF17191C), Color(0xFF1E2024), Color(0xFFB0B6BF)),
        BoardTheme("premium_gold", "Premium Gold", "ذهبي فاخر", Color(0xFFF3E4BA), Color(0xFF9C7A33), Color(0x88FFF0A8), Color(0x552E2209), Color(0xFF664E1C), Color(0xFF6E5420), Color(0xFFFAF0D4)),
        BoardTheme("light_chess", "Light Chess", "شطرنج فاتح", Color(0xFFFAF8F5), Color(0xFFC4B9A5), Color(0x88E0B44C), Color(0x55362E22), Color(0xFF968B78), Color(0xFF7D7260), Color(0xFFFCFBF9)),
        BoardTheme("dark_chess", "Dark Chess", "شطرنج داكن", Color(0xFF4D5259), Color(0xFF212429), Color(0x88D4AF37), Color(0x66F0F0F0), Color(0xFF141619), Color(0xFF1C1E22), Color(0xFFA0A7B2)),
        BoardTheme("custom_colors", "Custom Colors", "ألوان مخصصة", Color(0xFFEED8B8), Color(0xFF9E6B47), Color(0x88D4AF37), Color(0x551F232A), Color(0xFF5C422C), Color(0xFF5C422C), Color(0xFFF3E2C7))
    )

    fun resolveTheme(
        themeId: String,
        customLightArgb: Long,
        customDarkArgb: Long,
        colorblindMode: Boolean
    ): BoardTheme {
        if (colorblindMode) {
            return BoardTheme(
                id = "colorblind_safe",
                nameEn = "High-Contrast Safe",
                nameAr = "تباين عالٍ لعمى الألوان",
                lightSquare = Color(0xFFF5F2EB),
                darkSquare = Color(0xFF2D5B88),
                highlightSquare = Color(0x99F5A623),
                legalMoveDot = Color(0x88111111),
                borderColor = Color(0xFF1B3A57),
                coordinateColorLight = Color(0xFF1B3A57),
                coordinateColorDark = Color(0xFFF5F2EB)
            )
        }
        val base = builtInThemes.firstOrNull { it.id == themeId } ?: builtInThemes.first()
        return if (themeId == "custom_colors") {
            base.copy(
                lightSquare = Color(customLightArgb),
                darkSquare = Color(customDarkArgb)
            )
        } else {
            base
        }
    }

    fun resolvePieceStyle(styleId: String): PieceStyle {
        return PieceStyle.entries.firstOrNull { it.id == styleId } ?: PieceStyle.CLASSIC_STAUNTON
    }
}
