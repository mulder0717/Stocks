package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettingsEntity
import com.example.domain.QuoteProvider
import com.example.ui.theme.PortfolioTheme
import com.example.ui.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettingsEntity,
    liveUsdTwdRate: Double,
    onDismiss: () -> Unit,
    onSaveSettings: (AppSettingsEntity) -> Unit,
    onExportCsvClick: () -> Unit,
    onImportCsvClick: (replaceExisting: Boolean) -> Unit
) {
    val colors = PortfolioTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var useManualFx by remember(settings) { mutableStateOf(settings.useManualFxRate) }
    var manualFxText by remember(settings) {
        mutableStateOf(Formatters.formatFxRate(settings.manualUsdTwdRate))
    }
    var autoRefreshEnabled by remember(settings) { mutableStateOf(settings.autoRefreshEnabled) }
    var autoRefreshInterval by remember(settings) { mutableIntStateOf(settings.autoRefreshIntervalSec) }
    var selectedProvider by remember(settings) {
        mutableStateOf(QuoteProvider.fromCode(settings.quoteProvider))
    }
    var finnhubKey by remember(settings) { mutableStateOf(settings.finnhubApiKey) }
    var twelveDataKey by remember(settings) { mutableStateOf(settings.twelveDataApiKey) }
    var replaceOnImport by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedLabelColor = colors.gold,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.gold,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = colors.gold,
        uncheckedThumbColor = colors.textSecondary,
        uncheckedTrackColor = colors.cardElevated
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.sheet_settings),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )

            // Section 1: USD/TWD Exchange Rate
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "美元 / 台幣匯率 (USD/TWD)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.gold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "使用手動固定匯率",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "目前生效匯率：${Formatters.formatFxRate(liveUsdTwdRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                    Switch(
                        checked = useManualFx,
                        onCheckedChange = { useManualFx = it },
                        colors = switchColors,
                        modifier = Modifier.testTag("manual_fx_switch")
                    )
                }

                if (useManualFx) {
                    OutlinedTextField(
                        value = manualFxText,
                        onValueChange = { manualFxText = it },
                        label = { Text("手動 USD/TWD 匯率") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_fx_input")
                    )
                }
            }

            HorizontalDivider(color = colors.divider)

            // Section 2: Auto Refresh Timer
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "即時報價自動更新",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.gold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "開啟 App 內定時自動更新",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Switch(
                        checked = autoRefreshEnabled,
                        onCheckedChange = { autoRefreshEnabled = it },
                        colors = switchColors,
                        modifier = Modifier.testTag("auto_refresh_switch")
                    )
                }

                if (autoRefreshEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 60, 120, 300).forEach { sec ->
                            val selected = autoRefreshInterval == sec
                            FilterChip(
                                selected = selected,
                                onClick = { autoRefreshInterval = sec },
                                label = {
                                    Text(
                                        text = if (sec < 60) "${sec}秒" else "${sec / 60}分鐘",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.goldContainer,
                                    selectedLabelColor = colors.gold,
                                    containerColor = colors.subtleSurface,
                                    labelColor = colors.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = colors.border,
                                    selectedBorderColor = colors.gold
                                )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.divider)

            // Section 3: Quote Provider & Optional API Keys
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "報價來源與進階 API 金鑰",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.gold
                )
                Text(
                    text = "預設採用 Yahoo Finance Chart API（免金鑰，支援台股 .TW/.TWO 與匯率 TWD=X）。若選用 Finnhub 或 Twelve Data 失敗時將自動切換回 Yahoo 備援。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuoteProvider.entries.forEach { provider ->
                        val selected = selectedProvider == provider
                        FilterChip(
                            selected = selected,
                            onClick = { selectedProvider = provider },
                            label = { Text(provider.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.goldContainer,
                                selectedLabelColor = colors.gold,
                                containerColor = colors.subtleSurface,
                                labelColor = colors.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = colors.border,
                                selectedBorderColor = colors.gold
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = finnhubKey,
                    onValueChange = { finnhubKey = it },
                    label = { Text("Finnhub API Key（選填）") },
                    placeholder = { Text("輸入 Finnhub Token", color = colors.textTertiary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finnhub_key_input")
                )

                OutlinedTextField(
                    value = twelveDataKey,
                    onValueChange = { twelveDataKey = it },
                    label = { Text("Twelve Data API Key（選填）") },
                    placeholder = { Text("輸入 Twelve Data Key", color = colors.textTertiary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("twelvedata_key_input")
                )
            }

            HorizontalDivider(color = colors.divider)

            // Section 4: CSV Export & Import (Zero-Permission SAF)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "持倉備份與還原 (CSV)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.gold
                )
                Text(
                    text = "格式欄位：market,symbol,name,shares,avg_cost（例：TW,2317,鴻海,10000,180）",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "匯入時覆蓋現有全部持倉",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Switch(
                        checked = replaceOnImport,
                        onCheckedChange = { replaceOnImport = it },
                        colors = switchColors
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportCsvClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.gold),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_export_csv), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { onImportCsvClick(replaceOnImport) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_import_csv), maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Save Settings Button
            Button(
                onClick = {
                    val parsedManualRate = manualFxText.trim().toDoubleOrNull()
                        ?.takeIf { it > 0.0 }
                        ?: settings.manualUsdTwdRate

                    onSaveSettings(
                        settings.copy(
                            useManualFxRate = useManualFx,
                            manualUsdTwdRate = parsedManualRate,
                            autoRefreshEnabled = autoRefreshEnabled,
                            autoRefreshIntervalSec = autoRefreshInterval,
                            quoteProvider = selectedProvider.code,
                            finnhubApiKey = finnhubKey.trim(),
                            twelveDataApiKey = twelveDataKey.trim()
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_settings_button")
            ) {
                Text(
                    text = "儲存設定並更新報價",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
