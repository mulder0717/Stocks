package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DisplayCurrency
import com.example.domain.PortfolioSummary
import com.example.domain.PortfolioTab
import com.example.ui.theme.PortfolioTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.util.Formatters

@Composable
fun SummaryCardsSection(
    summary: PortfolioSummary,
    displayCurrency: DisplayCurrency,
    selectedTab: PortfolioTab,
    hideAmounts: Boolean,
    statusNotice: String?,
    onToggleHideAmounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Horizontal 3-Column KPI Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Card 1: Today's P&L
            val todayColor = Formatters.pnlColor(summary.todayPnL)
            val todayBg = Formatters.pnlContainerColor(summary.todayPnL)
            KpiCardShell(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = stringResource(R.string.label_today_pnl),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = Formatters.formatCompactMoney(
                        amount = summary.todayPnL,
                        currency = displayCurrency,
                        showSign = true,
                        masked = hideAmounts
                    ),
                    style = TabularNumberStyle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (hideAmounts) colors.textSecondary else todayColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(todayBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = Formatters.formatSignedPercent(summary.todayPnLPercent),
                        style = TabularNumberStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = todayColor,
                        maxLines = 1
                    )
                }
            }

            // Card 2: Cumulative P&L + Privacy Eye Button
            val totalColor = Formatters.pnlColor(summary.totalPnL)
            val totalBg = Formatters.pnlContainerColor(summary.totalPnL)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_total_pnl),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 26.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = Formatters.formatCompactMoney(
                                amount = summary.totalPnL,
                                currency = displayCurrency,
                                showSign = true,
                                masked = hideAmounts
                            ),
                            style = TabularNumberStyle.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (hideAmounts) colors.textSecondary else totalColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(totalBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = Formatters.formatSignedPercent(summary.totalPnLPercent),
                                style = TabularNumberStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = totalColor,
                                maxLines = 1
                            )
                        }
                    }

                    // Privacy Eye IconButton at top-right (full 48.dp touch target preserved)
                    IconButton(
                        onClick = onToggleHideAmounts,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("privacy_eye_button")
                    ) {
                        Icon(
                            imageVector = if (hideAmounts) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = stringResource(R.string.cd_toggle_privacy),
                            tint = if (hideAmounts) colors.gold else colors.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Card 3: Market Value & Total Cost
            KpiCardShell(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = stringResource(R.string.label_market_value),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = Formatters.formatCompactMoney(
                        amount = summary.totalMarketValue,
                        currency = displayCurrency,
                        showSign = false,
                        masked = hideAmounts
                    ),
                    style = TabularNumberStyle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${stringResource(R.string.label_total_cost)}：" +
                        Formatters.formatCompactMoney(
                            amount = summary.totalCost,
                            currency = displayCurrency,
                            showSign = false,
                            masked = hideAmounts
                        ),
                    style = TabularNumberStyle.copy(fontSize = 10.sp),
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Extra Total Assets & Live USD/TWD FX Strip for ALL Tab
        if (selectedTab == PortfolioTab.ALL) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("all_assets_fx_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.gold)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.label_total_assets),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatMoney(
                                amount = summary.totalAllMarketsAssets,
                                currency = displayCurrency,
                                showSign = false,
                                showCurrencyPrefix = true,
                                masked = hideAmounts
                            ),
                            style = TabularNumberStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.textPrimary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "USD/TWD ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Text(
                            text = Formatters.formatFxRate(summary.usdTwdRate),
                            style = TabularNumberStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colors.gold
                        )
                        if (summary.fxIsManual) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "(手動)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary
                            )
                        }
                    }
                }
            }
        }

        // Subtle Fallback Notice Banner when API partially fails
        if (!statusNotice.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.goldContainer,
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiCardShell(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = PortfolioTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            content()
        }
    }
}
