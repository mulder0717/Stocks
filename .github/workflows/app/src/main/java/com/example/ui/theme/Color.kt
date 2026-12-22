package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Dark Brokerage Surfaces
val BrokerageBackground = Color(0xFF121212)
val BrokerageCard = Color(0xFF1E1E1E)
val BrokerageCardElevated = Color(0xFF262626)
val BrokerageSurfaceSubtle = Color(0xFF181818)
val BrokerageBorder = Color(0xFF2E2E2E)
val BrokerageDivider = Color(0xFF282828)

// Primary Accent (Brokerage Gold)
val BrokerageGold = Color(0xFFFFC107)
val BrokerageGoldDim = Color(0x33FFC107)
val BrokerageOnGold = Color(0xFF121212)

// Taiwan Investor Market Semantics (Up/Gain = Red, Down/Loss = Teal-Green, Flat = Gray)
val GainRed = Color(0xFFEF5350)
val GainRedBg = Color(0x26EF5350)
val LossGreen = Color(0xFF26A69A)
val LossGreenBg = Color(0x2626A69A)
val FlatGray = Color(0xFF9E9E9E)
val FlatGrayBg = Color(0x249E9E9E)

// Typography Hierarchy
val TextPrimary = Color(0xFFF5F5F5)
val TextSecondary = Color(0xFFB0B3B8)
val TextTertiary = Color(0xFF7A7F88)

// Market Badges
val TwBadgeBg = Color(0x28FF7043)
val TwBadgeText = Color(0xFFFF8A65)
val UsBadgeBg = Color(0x2842A5F5)
val UsBadgeText = Color(0xFF64B5F6)

// Donut Chart High-Contrast Palette (Top 5 + Other)
val DonutPalette = listOf(
    Color(0xFFFFC107), // #1 Gold
    Color(0xFF42A5F5), // #2 Sky Blue
    Color(0xFFEF5350), // #3 Crimson
    Color(0xFFAB47BC), // #4 Amethyst
    Color(0xFF26A69A), // #5 Teal
    Color(0xFF78909C)  // Other Slate
)
