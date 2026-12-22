package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DisplayCurrency
import com.example.domain.HoldingUiItem
import com.example.domain.MarketType
import com.example.domain.SortColumn
import com.example.domain.SortDirection
import com.example.ui.theme.PortfolioTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.util.Formatters

@Composable
fun HoldingsSortHeader(
    sortColumn: SortColumn,
    sortDirection: SortDirection,
    onSortClick: (SortColumn) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors

    Surface(
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SortableHeaderCell(
                label = stringResource(R.string.sort_price_change),
                active = sortColumn == SortColumn.PRICE_CHANGE,
                direction = sortDirection,
                alignment = Alignment.CenterStart,
                onClick = { onSortClick(SortColumn.PRICE_CHANGE) },
                modifier = Modifier
                    .weight(1.05f)
                    .testTag("sort_price_change")
            )
            SortableHeaderCell(
                label = stringResource(R.string.sort_value_weight),
                active = sortColumn == SortColumn.VALUE_WEIGHT,
                direction = sortDirection,
                alignment = Alignment.CenterEnd,
                onClick = { onSortClick(SortColumn.VALUE_WEIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sort_value_weight")
            )
            SortableHeaderCell(
                label = stringResource(R.string.sort_pnl_return),
                active = sortColumn == SortColumn.PNL_RETURN,
                direction = sortDirection,
                alignment = Alignment.CenterEnd,
                onClick = { onSortClick(SortColumn.PNL_RETURN) },
                modifier = Modifier
                    .weight(1.05f)
                    .testTag("sort_pnl_return")
            )
        }
    }
}

@Composable
private fun SortableHeaderCell(
    label: String,
    active: Boolean,
    direction: SortDirection,
    alignment: Alignment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors
    val arrow = when {
        !active -> ""
        direction == SortDirection.DESC -> " ▼"
        else -> " ▲"
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = alignment
    ) {
        Text(
            text = "$label$arrow",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (active) colors.gold else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun HoldingRowCard(
    item: HoldingUiItem,
    displayCurrency: DisplayCurrency,
    hideAmounts: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors
    val dailyColor = Formatters.pnlColor(item.nativeDailyChange)
    val totalPnLColor = Formatters.pnlColor(item.displayTotalPnL)
    val totalPnLBg = Formatters.pnlContainerColor(item.displayTotalPnL)

    val dayArrow = when {
        item.nativeDailyChange > 0.0001 -> "▲"
        item.nativeDailyChange < -0.0001 -> "▼"
        else -> "─"
    }

    val isTw = item.marketType == MarketType.TW

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.cardSurface)
            .clickable(onClick = onClick)
            .testTag("holding_row_${item.entity.symbol}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Row 1: Market Badge + Stock Name + Symbol + Shares & Avg Cost
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isTw) colors.twBadgeBg else colors.usBadgeBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.marketType.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isTw) colors.twBadgeText else colors.usBadgeText
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = item.entity.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = item.entity.symbol,
                        style = TabularNumberStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.textTertiary,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${Formatters.formatShares(item.entity.shares)}股 · 均 ${
                        Formatters.formatNativePrice(item.entity.avgCost, item.marketType)
                    }",
                    style = TabularNumberStyle.copy(fontSize = 11.sp),
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 2: 3-Column Metrics matching Sort Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Col 1: Live Price & Daily Change
                Column(modifier = Modifier.weight(1.05f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = Formatters.formatNativePrice(item.nativeCurrentPrice, item.marketType),
                            style = TabularNumberStyle.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (item.hasLiveQuote) colors.textPrimary else colors.textSecondary
                        )
                        if (!item.hasLiveQuote) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "估算",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$dayArrow ${Formatters.formatSignedPercent(item.dailyChangePercent)}",
                        style = TabularNumberStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = dailyColor,
                        maxLines = 1
                    )
                }

                // Col 2: Converted Market Value & Weight %
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = Formatters.formatCompactMoney(
                            amount = item.displayMarketValue,
                            currency = displayCurrency,
                            showSign = false,
                            masked = hideAmounts
                        ),
                        style = TabularNumberStyle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "占比 ${Formatters.formatPlainPercent(item.weightPercent)}",
                        style = TabularNumberStyle.copy(fontSize = 11.sp),
                        color = colors.textTertiary,
                        maxLines = 1
                    )
                }

                // Col 3: Cumulative P&L & Return %
                Column(
                    modifier = Modifier.weight(1.05f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = Formatters.formatCompactMoney(
                            amount = item.displayTotalPnL,
                            currency = displayCurrency,
                            showSign = true,
                            masked = hideAmounts
                        ),
                        style = TabularNumberStyle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (hideAmounts) colors.textSecondary else totalPnLColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(totalPnLBg)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = Formatters.formatSignedPercent(item.totalReturnPercent),
                            style = TabularNumberStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = totalPnLColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.divider, thickness = 1.dp)
    }
}

@Composable
fun EmptyHoldingsCard(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.AccountBalanceWallet,
                contentDescription = null,
                tint = colors.gold.copy(alpha = 0.8f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.empty_holdings_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_holdings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("empty_add_holding_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sheet_add_holding),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
