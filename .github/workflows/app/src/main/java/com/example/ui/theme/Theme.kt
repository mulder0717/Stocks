package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PortfolioExtendedColors(
    val gain: Color = GainRed,
    val gainContainer: Color = GainRedBg,
    val loss: Color = LossGreen,
    val lossContainer: Color = LossGreenBg,
    val flat: Color = FlatGray,
    val flatContainer: Color = FlatGrayBg,
    val gold: Color = BrokerageGold,
    val goldContainer: Color = BrokerageGoldDim,
    val cardSurface: Color = BrokerageCard,
    val cardElevated: Color = BrokerageCardElevated,
    val subtleSurface: Color = BrokerageSurfaceSubtle,
    val border: Color = BrokerageBorder,
    val divider: Color = BrokerageDivider,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textTertiary: Color = TextTertiary,
    val twBadgeBg: Color = TwBadgeBg,
    val twBadgeText: Color = TwBadgeText,
    val usBadgeBg: Color = UsBadgeBg,
    val usBadgeText: Color = UsBadgeText,
    val donutColors: List<Color> = DonutPalette
)

val LocalPortfolioColors = staticCompositionLocalOf { PortfolioExtendedColors() }

private val BrokerageDarkColorScheme = darkColorScheme(
    primary = BrokerageGold,
    onPrimary = BrokerageOnGold,
    primaryContainer = BrokerageGoldDim,
    onPrimaryContainer = BrokerageGold,
    secondary = LossGreen,
    onSecondary = BrokerageOnGold,
    secondaryContainer = LossGreenBg,
    onSecondaryContainer = LossGreen,
    tertiary = GainRed,
    onTertiary = TextPrimary,
    background = BrokerageBackground,
    onBackground = TextPrimary,
    surface = BrokerageCard,
    onSurface = TextPrimary,
    surfaceVariant = BrokerageCardElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BrokerageBackground,
    surfaceContainerLow = BrokerageSurfaceSubtle,
    surfaceContainer = BrokerageCard,
    surfaceContainerHigh = BrokerageCardElevated,
    surfaceContainerHighest = Color(0xFF2E2E2E),
    outline = BrokerageBorder,
    outlineVariant = BrokerageDivider,
    error = GainRed,
    onError = TextPrimary
)

private val BrokerageShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun StockPortfolioTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = PortfolioExtendedColors()
    CompositionLocalProvider(LocalPortfolioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = BrokerageDarkColorScheme,
            typography = Typography,
            shapes = BrokerageShapes,
            content = content
        )
    }
}

object PortfolioTheme {
    val colors: PortfolioExtendedColors
        @Composable get() = LocalPortfolioColors.current
}
