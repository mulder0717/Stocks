package com.example.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.domain.DisplayCurrency
import com.example.domain.MarketType
import com.example.ui.theme.PortfolioTheme
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val intFormat = DecimalFormat("#,##0")
    private val dec2Format = DecimalFormat("#,##0.00")
    private val dec4Format = DecimalFormat("#,##0.####")
    private val fxFormat = DecimalFormat("0.000")

    fun formatMoney(
        amount: Double,
        currency: DisplayCurrency,
        showSign: Boolean = false,
        showCurrencyPrefix: Boolean = false,
        masked: Boolean = false
    ): String {
        if (masked) return "••••••"
        val prefix = if (showCurrencyPrefix) "${currency.symbol} " else ""
        val sign = when {
            !showSign -> if (amount < -0.0001) "-" else ""
            amount > 0.0001 -> "+"
            amount < -0.0001 -> "-"
            else -> ""
        }
        val absVal = abs(amount)
        val formatted = when (currency) {
            DisplayCurrency.TWD -> if (absVal >= 100.0 || absVal == 0.0) {
                intFormat.format(absVal)
            } else {
                dec2Format.format(absVal)
            }
            DisplayCurrency.USD -> dec2Format.format(absVal)
        }
        return "$sign$prefix$formatted"
    }

    fun formatCompactMoney(
        amount: Double,
        currency: DisplayCurrency,
        showSign: Boolean = false,
        masked: Boolean = false
    ): String {
        if (masked) return "••••••"
        return formatMoney(
            amount = amount,
            currency = currency,
            showSign = showSign,
            showCurrencyPrefix = false,
            masked = false
        )
    }

    fun formatNativePrice(price: Double, market: MarketType): String {
        return when (market) {
            MarketType.TW -> if (price >= 1000.0) {
                intFormat.format(price)
            } else {
                dec2Format.format(price)
            }
            MarketType.US -> dec2Format.format(price)
        }
    }

    fun formatShares(shares: Double): String {
        return if (shares % 1.0 == 0.0) {
            intFormat.format(shares)
        } else {
            dec4Format.format(shares)
        }
    }

    fun formatSignedPercent(percent: Double): String {
        val sign = when {
            percent > 0.0005 -> "+"
            percent < -0.0005 -> "-"
            else -> ""
        }
        return String.format(Locale.US, "%s%.2f%%", sign, abs(percent))
    }

    fun formatPlainPercent(percent: Double): String {
        return String.format(Locale.US, "%.2f%%", percent)
    }

    fun formatFxRate(rate: Double): String {
        return fxFormat.format(rate)
    }

    fun formatTimestamp(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return "尚未更新"
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    @Composable
    fun pnlColor(value: Double): Color {
        val colors = PortfolioTheme.colors
        return when {
            value > 0.0001 -> colors.gain
            value < -0.0001 -> colors.loss
            else -> colors.flat
        }
    }

    @Composable
    fun pnlContainerColor(value: Double): Color {
        val colors = PortfolioTheme.colors
        return when {
            value > 0.0001 -> colors.gainContainer
            value < -0.0001 -> colors.lossContainer
            else -> colors.flatContainer
        }
    }
}
