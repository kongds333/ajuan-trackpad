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
    val keyPressed: Int,
    val keyText: Int,
    val accent: Int,
    val accentDim: Int,
    val textSecondary: Int,
    val glowColor: Int
) {
    companion object {
        val LIQUID_GLASS = AppTheme(
            name = "LiquidGlass",
            displayName = "液态暗玻",
            background = Color.parseColor("#05070C"),
            surface = Color.parseColor("#0A0F1A"),
            trackpadBg = Color.parseColor("#0D1626"),
            trackpadBorder = Color.parseColor("#3B6CB8"),
            keyBg = Color.parseColor("#162236"),
            keyPressed = Color.parseColor("#2B64C8"),
            keyText = Color.parseColor("#EEF4FF"),
            accent = Color.parseColor("#4F96FF"),
            accentDim = Color.parseColor("#2864C4"),
            textSecondary = Color.parseColor("#8CA0BE"),
            glowColor = Color.parseColor("#1C5EE0")
        )

        val SLATE = AppTheme(
            name = "Slate",
            displayName = "深空灰",
            background = Color.parseColor("#0B0D10"),
            surface = Color.parseColor("#13161B"),
            trackpadBg = Color.parseColor("#171B22"),
            trackpadBorder = Color.parseColor("#4E5A6E"),
            keyBg = Color.parseColor("#222730"),
            keyPressed = Color.parseColor("#3B485C"),
            keyText = Color.parseColor("#E6ECF5"),
            accent = Color.parseColor("#A8BEDB"),
            accentDim = Color.parseColor("#788CA8"),
            textSecondary = Color.parseColor("#828D9E"),
            glowColor = Color.parseColor("#1B4EA8")
        )

        val MIDNIGHT = AppTheme(
            name = "Midnight",
            displayName = "午夜紫",
            background = Color.parseColor("#090814"),
            surface = Color.parseColor("#111124"),
            trackpadBg = Color.parseColor("#121936"),
            trackpadBorder = Color.parseColor("#58429C"),
            keyBg = Color.parseColor("#1E1E3A"),
            keyPressed = Color.parseColor("#53389E"),
            keyText = Color.parseColor("#ECE8FA"),
            accent = Color.parseColor("#8875FF"),
            accentDim = Color.parseColor("#5E4FCF"),
            textSecondary = Color.parseColor("#9692B5"),
            glowColor = Color.parseColor("#4338CA")
        )

        val OCEAN = AppTheme(
            name = "Ocean",
            displayName = "深海蓝",
            background = Color.parseColor("#040C14"),
            surface = Color.parseColor("#0B1724"),
            trackpadBg = Color.parseColor("#0E2233"),
            trackpadBorder = Color.parseColor("#0E7490"),
            keyBg = Color.parseColor("#14283B"),
            keyPressed = Color.parseColor("#0284C7"),
            keyText = Color.parseColor("#E6F4FA"),
            accent = Color.parseColor("#38BDF8"),
            accentDim = Color.parseColor("#0284C7"),
            textSecondary = Color.parseColor("#84A9C0"),
            glowColor = Color.parseColor("#0369A1")
        )

        val FOREST = AppTheme(
            name = "Forest",
            displayName = "森林绿",
            background = Color.parseColor("#060C09"),
            surface = Color.parseColor("#0E1712"),
            trackpadBg = Color.parseColor("#122119"),
            trackpadBorder = Color.parseColor("#2F6F4E"),
            keyBg = Color.parseColor("#192B21"),
            keyPressed = Color.parseColor("#2D6A4F"),
            keyText = Color.parseColor("#E4F2EA"),
            accent = Color.parseColor("#52B788"),
            accentDim = Color.parseColor("#2D6A4F"),
            textSecondary = Color.parseColor("#84A593"),
            glowColor = Color.parseColor("#1B6B48")
        )

        val CRIMSON = AppTheme(
            name = "Crimson",
            displayName = "绯红",
            background = Color.parseColor("#0D0608"),
            surface = Color.parseColor("#1A0E13"),
            trackpadBg = Color.parseColor("#241219"),
            trackpadBorder = Color.parseColor("#882348"),
            keyBg = Color.parseColor("#2A161E"),
            keyPressed = Color.parseColor("#9D174D"),
            keyText = Color.parseColor("#F5E6EC"),
            accent = Color.parseColor("#F43F5E"),
            accentDim = Color.parseColor("#BE123C"),
            textSecondary = Color.parseColor("#B08896"),
            glowColor = Color.parseColor("#881337")
        )

        val AMOLED = AppTheme(
            name = "AMOLED",
            displayName = "纯黑蓝光",
            background = Color.parseColor("#000000"),
            surface = Color.parseColor("#05080F"),
            trackpadBg = Color.parseColor("#070C17"),
            trackpadBorder = Color.parseColor("#2D5AB0"),
            keyBg = Color.parseColor("#0F1726"),
            keyPressed = Color.parseColor("#2353B8"),
            keyText = Color.parseColor("#F4F8FF"),
            accent = Color.parseColor("#4D94FF"),
            accentDim = Color.parseColor("#2563EB"),
            textSecondary = Color.parseColor("#788BA8"),
            glowColor = Color.parseColor("#164EC4")
        )

        val ALL_THEMES = listOf(LIQUID_GLASS, AMOLED, SLATE, OCEAN, MIDNIGHT, FOREST, CRIMSON)

        fun fromName(name: String): AppTheme {
            return ALL_THEMES.firstOrNull { it.name == name } ?: LIQUID_GLASS
        }
    }
}
