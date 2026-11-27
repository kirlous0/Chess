package com.example.chess.core

enum class TimeControlCategory(val labelEn: String, val labelAr: String) {
    BULLET("Bullet", "بولت"),
    BLITZ("Blitz", "بليتز"),
    RAPID("Rapid", "سريع"),
    CLASSICAL("Classical", "كلاسيكي"),
    UNLIMITED("Unlimited", "دون وقت"),
    CUSTOM("Custom", "مخصص")
}

data class TimeControl(
    val id: String,
    val label: String,
    val category: TimeControlCategory,
    val initialSeconds: Int,
    val incrementSeconds: Int = 0,
    val delaySeconds: Int = 0
) {
    val isUnlimited: Boolean get() = initialSeconds <= 0

    companion object {
        val PRESETS = listOf(
            TimeControl("tc_1_0", "1+0", TimeControlCategory.BULLET, 60, 0),
            TimeControl("tc_1_1", "1+1", TimeControlCategory.BULLET, 60, 1),
            TimeControl("tc_3_0", "3+0", TimeControlCategory.BLITZ, 180, 0),
            TimeControl("tc_3_2", "3+2", TimeControlCategory.BLITZ, 180, 2),
            TimeControl("tc_5_0", "5+0", TimeControlCategory.BLITZ, 300, 0),
            TimeControl("tc_5_3", "5+3", TimeControlCategory.BLITZ, 300, 3),
            TimeControl("tc_10_0", "10+0", TimeControlCategory.RAPID, 600, 0),
            TimeControl("tc_10_5", "10+5", TimeControlCategory.RAPID, 600, 5),
            TimeControl("tc_15_10", "15+10", TimeControlCategory.RAPID, 900, 10),
            TimeControl("tc_30_0", "30+0", TimeControlCategory.CLASSICAL, 1800, 0),
            TimeControl("tc_unlimited", "∞", TimeControlCategory.UNLIMITED, 0, 0)
        )

        fun formatMs(ms: Long): String {
            if (ms < 0) return "00:00"
            val totalSeconds = (ms + 999) / 1000
            val mins = totalSeconds / 60
            val secs = totalSeconds % 60
            return if (ms in 1..9999) {
                val tenths = (ms % 1000) / 100
                String.format("0:%02d.%d", secs, tenths)
            } else {
                String.format("%02d:%02d", mins, secs)
            }
        }
    }
}
