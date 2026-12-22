package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.MarketType
import com.example.domain.PortfolioTab
import com.example.ui.components.AllocationDonutCard
import com.example.ui.components.EmptyHoldingsCard
import com.example.ui.components.HoldingEditorSheet
import com.example.ui.components.HoldingRowCard
import com.example.ui.components.HoldingsSortHeader
import com.example.ui.components.PortfolioTopHeader
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SummaryCardsSection
import com.example.ui.theme.PortfolioTheme
import com.example.ui.viewmodel.PortfolioUiState
import com.example.ui.viewmodel.PortfolioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioDashboardScreen(
    viewModel: PortfolioViewModel,
    windowWidthSizeClass: WindowWidthSizeClass
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val colors = PortfolioTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var pendingReplaceImport by remember { mutableStateOf(false) }

    // Zero-permission SAF CSV Export launcher
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = runCatching {
                val csvText = viewModel.generateCsvContent()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csvText.toByteArray(Charsets.UTF_8))
                    } ?: error("無法開啟輸出檔案")
                }
            }
            if (result.isSuccess) {
                viewModel.showMessage("持倉 CSV 備份已匯出")
            } else {
                viewModel.showMessage("匯出失敗：${result.exceptionOrNull()?.localizedMessage ?: "未知錯誤"}")
            }
        }
    }

    // Zero-permission SAF CSV Import launcher
    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("無法讀取所選檔案")
                }
            }
            val csvText = result.getOrNull()
            if (csvText != null) {
                viewModel.importCsvContent(csvText, replaceExisting = pendingReplaceImport)
            } else {
                viewModel.showMessage("讀取 CSV 失敗：${result.exceptionOrNull()?.localizedMessage ?: "未知錯誤"}")
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PortfolioTopHeader(
                displayCurrency = uiState.displayCurrency,
                selectedTab = uiState.selectedTab,
                allCount = uiState.allCount,
                twCount = uiState.twCount,
                usCount = uiState.usCount,
                isRefreshing = uiState.isRefreshing,
                latestQuoteTime = uiState.summary.latestQuoteTime,
                onToggleCurrency = viewModel::toggleCurrency,
                onAddClick = viewModel::openAddHoldingSheet,
                onRefreshClick = { viewModel.refreshQuotes(userInitiated = true) },
                onSettingsClick = viewModel::openSettingsSheet,
                onSelectTab = viewModel::selectTab
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    actionColor = colors.gold
                )
            }
        }
    ) { innerPadding ->
        val pullState = rememberPullToRefreshState()

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refreshQuotes(userInitiated = true) },
            state = pullState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = colors.cardElevated,
                    color = colors.gold
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Adaptive Foldable / Tablet Detection:
            // On Samsung Galaxy Z Fold unfolded inner display (~673dp-840dp+) or Medium/Expanded screens,
            // switch automatically to Dual-Pane (Left: KPI Summary + Donut; Right: Holdings List).
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isDualPane = windowWidthSizeClass != WindowWidthSizeClass.Compact && maxWidth >= 600.dp

                if (isDualPane) {
                    DualPanePortfolioContent(
                        uiState = uiState,
                        onToggleHideAmounts = viewModel::toggleHideAmounts,
                        onDonutModeSelected = viewModel::setDonutMode,
                        onSortClick = viewModel::toggleSort,
                        onHoldingClick = { viewModel.openEditHoldingSheet(it.entity) },
                        onAddClick = viewModel::openAddHoldingSheet
                    )
                } else {
                    SinglePanePortfolioContent(
                        uiState = uiState,
                        onToggleHideAmounts = viewModel::toggleHideAmounts,
                        onDonutModeSelected = viewModel::setDonutMode,
                        onSortClick = viewModel::toggleSort,
                        onHoldingClick = { viewModel.openEditHoldingSheet(it.entity) },
                        onAddClick = viewModel::openAddHoldingSheet
                    )
                }
            }
        }
    }

    // Add / Edit Holding ModalBottomSheet
    if (uiState.showHoldingEditor) {
        val defaultMarket = when (uiState.selectedTab) {
            PortfolioTab.US -> MarketType.US
            else -> MarketType.TW
        }
        HoldingEditorSheet(
            editingHolding = uiState.editingHolding,
            defaultMarket = defaultMarket,
            searchState = searchState,
            onSearchQueryChange = viewModel::onSearchQueryChanged,
            onSearchCandidateSelect = viewModel::onSearchCandidateSelected,
            onDismiss = viewModel::dismissHoldingSheet,
            onSave = viewModel::saveHolding,
            onDelete = viewModel::deleteHolding
        )
    }

    // Settings (FX / API Keys / Auto-Refresh / CSV) ModalBottomSheet
    if (uiState.showSettingsSheet) {
        SettingsSheet(
            settings = uiState.settings,
            liveUsdTwdRate = uiState.summary.usdTwdRate,
            onDismiss = viewModel::dismissSettingsSheet,
            onSaveSettings = viewModel::saveSettings,
            onExportCsvClick = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportCsvLauncher.launch("tw_us_holdings_$stamp.csv")
            },
            onImportCsvClick = { replaceExisting ->
                pendingReplaceImport = replaceExisting
                importCsvLauncher.launch(
                    arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
                )
            }
        )
    }
}

@Composable
private fun SinglePanePortfolioContent(
    uiState: PortfolioUiState,
    onToggleHideAmounts: () -> Unit,
    onDonutModeSelected: (com.example.domain.DonutMode) -> Unit,
    onSortClick: (com.example.domain.SortColumn) -> Unit,
    onHoldingClick: (com.example.domain.HoldingUiItem) -> Unit,
    onAddClick: () -> Unit
) {
    val colors = PortfolioTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary_cards") {
            SummaryCardsSection(
                summary = uiState.summary,
                displayCurrency = uiState.displayCurrency,
                selectedTab = uiState.selectedTab,
                hideAmounts = uiState.hideAmounts,
                statusNotice = uiState.statusNotice,
                onToggleHideAmounts = onToggleHideAmounts
            )
        }

        item(key = "donut_chart") {
            AllocationDonutCard(
                slices = uiState.donutSlices,
                donutMode = uiState.donutMode,
                onModeSelected = onDonutModeSelected
            )
        }

        if (uiState.holdings.isEmpty()) {
            item(key = "empty_state") {
                EmptyHoldingsCard(onAddClick = onAddClick)
            }
        } else {
            item(key = "holdings_table") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSurface)
                ) {
                    HoldingsSortHeader(
                        sortColumn = uiState.sortColumn,
                        sortDirection = uiState.sortDirection,
                        onSortClick = onSortClick
                    )
                    uiState.holdings.forEach { item ->
                        HoldingRowCard(
                            item = item,
                            displayCurrency = uiState.displayCurrency,
                            hideAmounts = uiState.hideAmounts,
                            onClick = { onHoldingClick(item) }
                        )
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DualPanePortfolioContent(
    uiState: PortfolioUiState,
    onToggleHideAmounts: () -> Unit,
    onDonutModeSelected: (com.example.domain.DonutMode) -> Unit,
    onSortClick: (com.example.domain.SortColumn) -> Unit,
    onHoldingClick: (com.example.domain.HoldingUiItem) -> Unit,
    onAddClick: () -> Unit
) {
    val colors = PortfolioTheme.colors

    Row(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        // Left Pane (~44%): Summary KPI Cards + Allocation Donut Chart
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryCardsSection(
                summary = uiState.summary,
                displayCurrency = uiState.displayCurrency,
                selectedTab = uiState.selectedTab,
                hideAmounts = uiState.hideAmounts,
                statusNotice = uiState.statusNotice,
                onToggleHideAmounts = onToggleHideAmounts
            )

            AllocationDonutCard(
                slices = uiState.donutSlices,
                donutMode = uiState.donutMode,
                onModeSelected = onDonutModeSelected
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        VerticalDivider(color = colors.divider, thickness = 1.dp)

        // Right Pane (~55%): Sortable Header + Scrollable Stock Holdings List
        Box(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            if (uiState.holdings.isEmpty()) {
                EmptyHoldingsCard(onAddClick = onAddClick)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSurface)
                ) {
                    HoldingsSortHeader(
                        sortColumn = uiState.sortColumn,
                        sortDirection = uiState.sortDirection,
                        onSortClick = onSortClick
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(
                            items = uiState.holdings,
                            key = { it.entity.id }
                        ) { item ->
                            HoldingRowCard(
                                item = item,
                                displayCurrency = uiState.displayCurrency,
                                hideAmounts = uiState.hideAmounts,
                                onClick = { onHoldingClick(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}
