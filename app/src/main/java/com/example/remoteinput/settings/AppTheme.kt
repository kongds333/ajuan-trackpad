package com.example.remoteinput.settings

import android.graphics.Color

data class AppTheme(
    val name: String,
    val displayName: String,
    val background: Int,
    val surface: Int,
    val trackpadBg: Int,
    val trackpadBorder: Int,
    val keyBg: Int,
    val keyModBg: Int,
    val keyPressed: Int,
    val keyText: Int,
    val accent: Int,
    val accentDim: Int,
    val accentText: Int,
    val textSecondary: Int,
    val glowColor: Int
) {
    companion object {
        // Flagship Bold Color-Block Theme from reference palette: 深夜黑 #0A0A0A × 涧石蓝 #66A9C9
        val STREAM_STONE = AppTheme(
            name = "StreamStone",
            displayName = "涧石撞色",
            background = Color.parseColor("#0A0A0A"),    // 深夜黑 RGB(10, 10, 10)
            surface = Color.parseColor("#0D1114"),       // 烟熏黑顶栏
            trackpadBg = Color.parseColor("#0F171E"),    // 深夜暗玻触控底
            trackpadBorder = Color.parseColor("#66A9C9"),// 极细微弱涧石蓝描边
            keyBg = Color.parseColor("#11171D"),         // 深夜黑磨砂主键
            keyModBg = Color.parseColor("#182732"),      // 烟熏青灰修饰键
            keyPressed = Color.parseColor("#7FC0DF"),    // 按下亮涧石蓝
            keyText = Color.parseColor("#8EC3DC"),       // 柔和涧石冰蓝字（告别刺眼大白字）
            accent = Color.parseColor("#66A9C9"),        // 涧石蓝 RGB(102, 169, 201) 大胆撞色块
            accentDim = Color.parseColor("#4D8CAA"),
            accentText = Color.parseColor("#0A0A0A"),    // 撞色块上的深夜黑墨字
            textSecondary = Color.parseColor("#5B889E"), // 沉静灰涧蓝副字
            glowColor = Color.parseColor("#66A9C9")      // 底部朝上涧石蓝氛围渐变
        )

        val LIQUID_GLASS = AppTheme(
            name = "LiquidGlass",
            displayName = "深海暗玻",
            background = Color.parseColor("#06080E"),
            surface = Color.parseColor("#0A0F19"),
            trackpadBg = Color.parseColor("#0D1524"),
            trackpadBorder = Color.parseColor("#4B83D8"),
            keyBg = Color.parseColor("#121B2C"),
            keyModBg = Color.parseColor("#192740"),
            keyPressed = Color.parseColor("#5C9DFF"),
            keyText = Color.parseColor("#A3C2E8"),
            accent = Color.parseColor("#4E8FE8"),
            accentDim = Color.parseColor("#2D68BE"),
            accentText = Color.parseColor("#070B12"),
            textSecondary = Color.parseColor("#6984A8"),
            glowColor = Color.parseColor("#2968C8")
        )

        val SLATE = AppTheme(
            name = "Slate",
            displayName = "钛金灰蓝",
            background = Color.parseColor("#0C0E11"),
            surface = Color.parseColor("#12161B"),
            trackpadBg = Color.parseColor("#161B22"),
            trackpadBorder = Color.parseColor("#68829E"),
            keyBg = Color.parseColor("#1A2028"),
            keyModBg = Color.parseColor("#232C37"),
            keyPressed = Color.parseColor("#88A4C0"),
            keyText = Color.parseColor("#AEBFD1"),
            accent = Color.parseColor("#7E9AB5"),
            accentDim = Color.parseColor("#5B748C"),
            accentText = Color.parseColor("#0B0E12"),
            textSecondary = Color.parseColor("#6E7F91"),
            glowColor = Color.parseColor("#4B6E8E")
        )

        val OCEAN = AppTheme(
            name = "Ocean",
            displayName = "青碧撞色",
            background = Color.parseColor("#070D12"),
            surface = Color.parseColor("#0B151D"),
            trackpadBg = Color.parseColor("#0E1D28"),
            trackpadBorder = Color.parseColor("#38A3B8"),
            keyBg = Color.parseColor("#11212E"),
            keyModBg = Color.parseColor("#172F3F"),
            keyPressed = Color.parseColor("#56C2D6"),
            keyText = Color.parseColor("#8AC9D8"),
            accent = Color.parseColor("#48B2C6"),
            accentDim = Color.parseColor("#2A899C"),
            accentText = Color.parseColor("#071015"),
            textSecondary = Color.parseColor("#598B99"),
            glowColor = Color.parseColor("#2E96AB")
        )

        val MIDNIGHT = AppTheme(
            name = "Midnight",
            displayName = "暮光灰紫",
            background = Color.parseColor("#0A0912"),
            surface = Color.parseColor("#11101E"),
            trackpadBg = Color.parseColor("#141529"),
            trackpadBorder = Color.parseColor("#7D6EC4"),
            keyBg = Color.parseColor("#17172B"),
            keyModBg = Color.parseColor("#22213D"),
            keyPressed = Color.parseColor("#9B8CE0"),
            keyText = Color.parseColor("#B4ACE0"),
            accent = Color.parseColor("#8878D4"),
            accentDim = Color.parseColor("#6353AD"),
            accentText = Color.parseColor("#0A0912"),
            textSecondary = Color.parseColor("#7871A3"),
            glowColor = Color.parseColor("#6656B8")
        )

        val FOREST = AppTheme(
            name = "Forest",
            displayName = "松石冷绿",
            background = Color.parseColor("#080D0B"),
            surface = Color.parseColor("#0E1612"),
            trackpadBg = Color.parseColor("#111E18"),
            trackpadBorder = Color.parseColor("#4FA37D"),
            keyBg = Color.parseColor("#14221B"),
            keyModBg = Color.parseColor("#1C3026"),
            keyPressed = Color.parseColor("#6BC29A"),
            keyText = Color.parseColor("#98C9B2"),
            accent = Color.parseColor("#58AE87"),
            accentDim = Color.parseColor("#3B8765"),
            accentText = Color.parseColor("#080E0B"),
            textSecondary = Color.parseColor("#628F7A"),
            glowColor = Color.parseColor("#3D8C69")
        )

        val ALL_THEMES = listOf(STREAM_STONE, LIQUID_GLASS, OCEAN, SLATE, FOREST, MIDNIGHT)

        fun fromName(name: String): AppTheme {
            return ALL_THEMES.firstOrNull { it.name == name } ?: STREAM_STONE
        }
    }
}
