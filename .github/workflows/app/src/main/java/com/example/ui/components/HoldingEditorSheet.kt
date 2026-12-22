package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HoldingEntity
import com.example.data.remote.StockSearchCandidate
import com.example.domain.MarketType
import com.example.ui.theme.PortfolioTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.util.Formatters
import com.example.ui.viewmodel.StockSearchUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoldingEditorSheet(
    editingHolding: HoldingEntity?,
    defaultMarket: MarketType,
    searchState: StockSearchUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchCandidateSelect: (StockSearchCandidate) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        market: MarketType,
        symbol: String,
        name: String,
        shares: Double,
        avgCost: Double
    ) -> Unit,
    onDelete: (HoldingEntity) -> Unit
) {
    val colors = PortfolioTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var market by remember(editingHolding) {
        mutableStateOf(
            editingHolding?.let { MarketType.fromCode(it.market) } ?: defaultMarket
        )
    }
    var symbol by remember(editingHolding) {
        mutableStateOf(editingHolding?.symbol ?: "")
    }
    var name by remember(editingHolding) {
        mutableStateOf(editingHolding?.name ?: "")
    }
    var sharesText by remember(editingHolding) {
        mutableStateOf(
            editingHolding?.shares?.let { s ->
                if (s % 1.0 == 0.0) s.toLong().toString()
                else s.toBigDecimal().stripTrailingZeros().toPlainString()
            } ?: ""
        )
    }
    var avgCostText by remember(editingHolding) {
        mutableStateOf(
            editingHolding?.avgCost?.let { c ->
                c.toBigDecimal().stripTrailingZeros().toPlainString()
            } ?: ""
        )
    }

    var errorText by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedLabelColor = colors.gold,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.gold,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingHolding == null) {
                    stringResource(R.string.sheet_add_holding)
                } else {
                    stringResource(R.string.sheet_edit_holding)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )

            // 1. Smart Bidirectional Stock Search Box (300ms debounced in ViewModel)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = onSearchQueryChange,
                    label = { Text(stringResource(R.string.label_smart_search)) },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.placeholder_smart_search),
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.gold,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchState.isSearching) {
                                CircularProgressIndicator(
                                    color = colors.gold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp)
                                )
                            }
                            if (searchState.query.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_smart_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_smart_search_input")
                )

                // Live Candidate Dropdown List
                val showDropdown = searchState.query.isNotBlank() &&
                    (searchState.candidates.isNotEmpty() || (!searchState.isSearching && searchState.hasSearched))

                AnimatedVisibility(
                    visible = showDropdown,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_candidates_dropdown")
                    ) {
                        if (searchState.candidates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "查無符合的台美股標的，您仍可直接於下方手動輸入代號與名稱。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textTertiary
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                searchState.candidates.forEachIndexed { index, candidate ->
                                    SearchCandidateRow(
                                        candidate = candidate,
                                        onClick = {
                                            market = candidate.market
                                            symbol = candidate.symbol
                                            name = candidate.name
                                            errorText = null
                                            onSearchCandidateSelect(candidate)
                                        }
                                    )
                                    if (index < searchState.candidates.lastIndex) {
                                        HorizontalDivider(color = colors.divider, thickness = 1.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Reference Market Price Banner (shown after picking a candidate or editing)
                val showRefBanner = searchState.isFetchingReferencePrice ||
                    searchState.referenceQuote != null ||
                    searchState.referenceError != null

                AnimatedVisibility(
                    visible = showRefBanner,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ReferencePriceBanner(
                        searchState = searchState,
                        onApplyToAvgCost = { price ->
                            avgCostText = price.toBigDecimal().stripTrailingZeros().toPlainString()
                            errorText = null
                        }
                    )
                }
            }

            // 2. Market Selector (TW / US)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "市場別",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MarketType.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = market == option,
                            onClick = { market = option },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = MarketType.entries.size
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = colors.goldContainer,
                                activeContentColor = colors.gold,
                                activeBorderColor = colors.gold,
                                inactiveContainerColor = colors.subtleSurface,
                                inactiveContentColor = colors.textSecondary,
                                inactiveBorderColor = colors.border
                            ),
                            modifier = Modifier.testTag("market_option_${option.code.lowercase()}")
                        ) {
                            Text(
                                text = "${option.label} (${option.code})",
                                fontWeight = if (market == option) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 3. Stock Symbol
            OutlinedTextField(
                value = symbol,
                onValueChange = {
                    symbol = it.uppercase()
                    errorText = null
                },
                label = { Text("股票代號") },
                placeholder = {
                    Text(
                        if (market == MarketType.TW) "例如：2317、0050、6411" else "例如：TSLA、MRVL、NVDA",
                        color = colors.textTertiary
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("holding_symbol_input")
            )

            // 4. Stock Name (Remains manually editable even after auto-fill)
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                label = { Text("股票名稱（可自訂中英文）") },
                placeholder = {
                    Text(
                        if (market == MarketType.TW) "例如：鴻海、元大台灣50" else "例如：特斯拉、邁威爾科技",
                        color = colors.textTertiary
                    )
                },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("holding_name_input")
            )

            // 5. Shares + Avg Cost Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = sharesText,
                    onValueChange = {
                        sharesText = it
                        errorText = null
                    },
                    label = { Text("持有股數") },
                    placeholder = { Text("支援小數點", color = colors.textTertiary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_shares_input")
                )

                val nativeUnit = if (market == MarketType.TW) "TWD" else "USD"
                OutlinedTextField(
                    value = avgCostText,
                    onValueChange = {
                        avgCostText = it
                        errorText = null
                    },
                    label = { Text("買入均價 ($nativeUnit)") },
                    placeholder = { Text("原幣別單價", color = colors.textTertiary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_cost_input")
                )
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.gain
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Save Button
            Button(
                onClick = {
                    val cleanSymbol = symbol.trim().uppercase()
                    val parsedShares = sharesText.trim().replace(",", "").toDoubleOrNull()
                    val parsedCost = avgCostText.trim().replace(",", "").toDoubleOrNull()

                    when {
                        cleanSymbol.isBlank() -> errorText = "請輸入股票代號"
                        parsedShares == null || parsedShares <= 0.0 -> errorText = "請輸入大於 0 的持有股數"
                        parsedCost == null || parsedCost <= 0.0 -> errorText = "請輸入大於 0 的買入成本均價"
                        else -> onSave(
                            editingHolding?.id ?: 0L,
                            market,
                            cleanSymbol,
                            name.trim().ifBlank { cleanSymbol },
                            parsedShares,
                            parsedCost
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_holding_button")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Delete Button when Editing Existing Holding
            if (editingHolding != null) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.gain.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.gain),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_holding_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && editingHolding != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.cardElevated,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("確認刪除持倉？") },
            text = {
                Text("將從本地資料庫移除「${editingHolding.name} (${editingHolding.symbol})」，此操作無法復原。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingHolding)
                    },
                    modifier = Modifier.testTag("confirm_delete_holding_button")
                ) {
                    Text("刪除", color = colors.gain, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SearchCandidateRow(
    candidate: StockSearchCandidate,
    onClick: () -> Unit
) {
    val colors = PortfolioTheme.colors
    val isTw = candidate.market == MarketType.TW

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("search_candidate_${candidate.symbol}"),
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
                    text = candidate.market.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isTw) colors.twBadgeText else colors.usBadgeText
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = candidate.symbol,
                style = TabularNumberStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.gold,
                maxLines = 1
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (candidate.secondaryName.isNotBlank()) {
                    Text(
                        text = candidate.secondaryName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (candidate.exchange.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = candidate.exchange,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReferencePriceBanner(
    searchState: StockSearchUiState,
    onApplyToAvgCost: (Double) -> Unit
) {
    val colors = PortfolioTheme.colors
    val quote = searchState.referenceQuote
    val refMarket = searchState.referenceMarket ?: MarketType.TW
    val refSymbol = searchState.referenceSymbol.orEmpty()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reference_price_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            when {
                searchState.isFetchingReferencePrice -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = colors.gold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "正在查詢 $refSymbol 最新市價…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                quote != null -> {
                    val delta = quote.currentPrice - quote.previousClose
                    val deltaPct = if (quote.previousClose > 0.0) (delta / quote.previousClose) * 100.0 else 0.0
                    val deltaColor = Formatters.pnlColor(delta)
                    val arrow = when {
                        delta > 0.0001 -> "▲"
                        delta < -0.0001 -> "▼"
                        else -> "─"
                    }
                    val currencyUnit = if (refMarket == MarketType.TW) "TWD" else "USD"

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${stringResource(R.string.label_latest_reference_price)} ($refSymbol)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$currencyUnit ${Formatters.formatNativePrice(quote.currentPrice, refMarket)}",
                                style = TabularNumberStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "$arrow ${Formatters.formatSignedPercent(deltaPct)}",
                                style = TabularNumberStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = deltaColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.goldContainer)
                            .clickable { onApplyToAvgCost(quote.currentPrice) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("apply_reference_price_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "帶入均價",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.gold
                        )
                    }
                }
                else -> {
                    Text(
                        text = searchState.referenceError ?: "暫時無法取得最新市價",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
            }
        }
    }
}
