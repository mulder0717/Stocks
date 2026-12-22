package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsEntity
import com.example.data.local.HoldingEntity
import com.example.data.remote.StockQuote
import com.example.data.remote.StockSearchCandidate
import com.example.data.repository.PortfolioRepository
import com.example.domain.DisplayCurrency
import com.example.domain.DonutMode
import com.example.domain.DonutSlice
import com.example.domain.HoldingUiItem
import com.example.domain.MarketType
import com.example.domain.PortfolioCalculator
import com.example.domain.PortfolioSummary
import com.example.domain.PortfolioTab
import com.example.domain.SortColumn
import com.example.domain.SortDirection
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class StockSearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val candidates: List<StockSearchCandidate> = emptyList(),
    val hasSearched: Boolean = false,
    val isFetchingReferencePrice: Boolean = false,
    val referenceQuote: StockQuote? = null,
    val referenceMarket: MarketType? = null,
    val referenceSymbol: String? = null,
    val referenceError: String? = null
)

data class PortfolioUiState(
    val isInitialized: Boolean = false,
    val isRefreshing: Boolean = false,
    val selectedTab: PortfolioTab = PortfolioTab.ALL,
    val displayCurrency: DisplayCurrency = DisplayCurrency.TWD,
    val donutMode: DonutMode = DonutMode.MARKET_VALUE,
    val hideAmounts: Boolean = false,
    val sortColumn: SortColumn = SortColumn.VALUE_WEIGHT,
    val sortDirection: SortDirection = SortDirection.DESC,
    val summary: PortfolioSummary = PortfolioSummary(
        totalMarketValue = 0.0,
        totalCost = 0.0,
        todayPnL = 0.0,
        todayPnLPercent = 0.0,
        totalPnL = 0.0,
        totalPnLPercent = 0.0,
        totalAllMarketsAssets = 0.0,
        usdTwdRate = 32.5,
        fxLastUpdatedAt = null,
        fxIsManual = false,
        latestQuoteTime = null
    ),
    val holdings: List<HoldingUiItem> = emptyList(),
    val donutSlices: List<DonutSlice> = emptyList(),
    val allCount: Int = 0,
    val twCount: Int = 0,
    val usCount: Int = 0,
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val statusNotice: String? = null,
    val snackbarMessage: String? = null,
    val showHoldingEditor: Boolean = false,
    val editingHolding: HoldingEntity? = null,
    val showSettingsSheet: Boolean = false
)

private data class UiControlState(
    val isInitialized: Boolean = false,
    val isRefreshing: Boolean = false,
    val selectedTab: PortfolioTab = PortfolioTab.ALL,
    val sortColumn: SortColumn = SortColumn.VALUE_WEIGHT,
    val sortDirection: SortDirection = SortDirection.DESC,
    val statusNotice: String? = null,
    val snackbarMessage: String? = null,
    val showHoldingEditor: Boolean = false,
    val editingHolding: HoldingEntity? = null,
    val showSettingsSheet: Boolean = false
)

@OptIn(FlowPreview::class)
class PortfolioViewModel(
    private val repository: PortfolioRepository
) : ViewModel() {

    private val controls = MutableStateFlow(UiControlState())
    private val searchQueryFlow = MutableStateFlow("")
    private val _searchState = MutableStateFlow(StockSearchUiState())
    val searchState: StateFlow<StockSearchUiState> = _searchState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var activeRefreshJob: Job? = null
    private var referenceQuoteJob: Job? = null

    val uiState: StateFlow<PortfolioUiState> = combine(
        repository.holdingsFlow,
        repository.cachedQuotesFlow,
        repository.settingsFlow,
        controls
    ) { holdings, quotes, settings, ctrl ->
        val (summary, sortedItems, donutSlices) = PortfolioCalculator.compute(
            allHoldings = holdings,
            quotes = quotes,
            settings = settings,
            selectedTab = ctrl.selectedTab,
            sortColumn = ctrl.sortColumn,
            sortDirection = ctrl.sortDirection
        )

        val twCount = holdings.count { MarketType.fromCode(it.market) == MarketType.TW }
        val usCount = holdings.count { MarketType.fromCode(it.market) == MarketType.US }

        PortfolioUiState(
            isInitialized = ctrl.isInitialized,
            isRefreshing = ctrl.isRefreshing,
            selectedTab = ctrl.selectedTab,
            displayCurrency = DisplayCurrency.fromCode(settings.displayCurrency),
            donutMode = DonutMode.fromCode(settings.donutMode),
            hideAmounts = settings.hideAmounts,
            sortColumn = ctrl.sortColumn,
            sortDirection = ctrl.sortDirection,
            summary = summary,
            holdings = sortedItems,
            donutSlices = donutSlices,
            allCount = holdings.size,
            twCount = twCount,
            usCount = usCount,
            settings = settings,
            statusNotice = ctrl.statusNotice,
            snackbarMessage = ctrl.snackbarMessage,
            showHoldingEditor = ctrl.showHoldingEditor,
            editingHolding = ctrl.editingHolding,
            showSettingsSheet = ctrl.showSettingsSheet
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PortfolioUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            controls.update { it.copy(isInitialized = true) }
            refreshQuotes(userInitiated = false)
        }

        // Background sync of TWSE / TPEx public directory for full Chinese name search
        viewModelScope.launch {
            repository.syncTaiwanStockDirectory()
        }

        // 300ms debounced bidirectional stock search pipeline
        viewModelScope.launch {
            searchQueryFlow
                .map { it.trim() }
                .distinctUntilChanged()
                .debounce(300L)
                .collectLatest { trimmed ->
                    if (trimmed.isEmpty()) {
                        _searchState.update {
                            it.copy(
                                isSearching = false,
                                candidates = emptyList(),
                                hasSearched = false
                            )
                        }
                        return@collectLatest
                    }
                    _searchState.update { it.copy(isSearching = true) }
                    val results = runCatching { repository.searchStocks(trimmed) }
                        .getOrDefault(emptyList())
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            candidates = results,
                            hasSearched = true
                        )
                    }
                }
        }

        // Observe auto-refresh settings and schedule periodic refresh cleanly
        viewModelScope.launch {
            repository.settingsFlow
                .map { it.autoRefreshEnabled to it.autoRefreshIntervalSec }
                .distinctUntilChanged()
                .collect { (enabled, intervalSec) ->
                    restartAutoRefreshLoop(enabled, intervalSec)
                }
        }
    }

    private fun restartAutoRefreshLoop(enabled: Boolean, intervalSec: Int) {
        autoRefreshJob?.cancel()
        if (!enabled) return
        val safeIntervalMs = intervalSec.coerceIn(15, 600) * 1000L
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(safeIntervalMs)
                refreshQuotes(userInitiated = false)
            }
        }
    }

    fun refreshQuotes(userInitiated: Boolean = true) {
        if (activeRefreshJob?.isActive == true) return
        activeRefreshJob = viewModelScope.launch {
            controls.update { it.copy(isRefreshing = true) }
            try {
                val result = repository.refreshAllMarketData()
                val notice = when {
                    result.failedSymbols.isEmpty() && !result.fxFailed -> null
                    result.updatedQuotes.isEmpty() && result.fxQuote == null ->
                        "網路連線異常，目前顯示快取報價"
                    result.failedSymbols.isNotEmpty() ->
                        "部分標的報價更新失敗 (${result.failedSymbols.joinToString(", ")})，沿用上次快取"
                    else ->
                        "匯率更新失敗，暫沿用上次匯率"
                }
                controls.update {
                    it.copy(
                        isRefreshing = false,
                        statusNotice = notice,
                        snackbarMessage = if (userInitiated) {
                            if (notice == null) "即時報價與匯率已更新" else notice
                        } else {
                            it.snackbarMessage
                        }
                    )
                }
            } catch (_: Exception) {
                val msg = "無法連線報價伺服器，已保留快取數據"
                controls.update {
                    it.copy(
                        isRefreshing = false,
                        statusNotice = msg,
                        snackbarMessage = if (userInitiated) msg else it.snackbarMessage
                    )
                }
            }
        }
    }

    fun selectTab(tab: PortfolioTab) {
        controls.update { it.copy(selectedTab = tab) }
    }

    fun toggleCurrency() {
        viewModelScope.launch {
            repository.updateSettings { current ->
                val next = if (current.displayCurrency == DisplayCurrency.TWD.code) {
                    DisplayCurrency.USD.code
                } else {
                    DisplayCurrency.TWD.code
                }
                current.copy(displayCurrency = next)
            }
        }
    }

    fun toggleHideAmounts() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(hideAmounts = !it.hideAmounts) }
        }
    }

    fun setDonutMode(mode: DonutMode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(donutMode = mode.code) }
        }
    }

    fun toggleSort(column: SortColumn) {
        controls.update { current ->
            if (current.sortColumn == column) {
                val flipped = if (current.sortDirection == SortDirection.DESC) {
                    SortDirection.ASC
                } else {
                    SortDirection.DESC
                }
                current.copy(sortDirection = flipped)
            } else {
                current.copy(sortColumn = column, sortDirection = SortDirection.DESC)
            }
        }
    }

    fun openAddHoldingSheet() {
        clearSearchState()
        controls.update { it.copy(showHoldingEditor = true, editingHolding = null) }
    }

    fun openEditHoldingSheet(holding: HoldingEntity) {
        clearSearchState()
        controls.update { it.copy(showHoldingEditor = true, editingHolding = holding) }
        fetchReferencePrice(holding.symbol, MarketType.fromCode(holding.market))
    }

    fun dismissHoldingSheet() {
        clearSearchState()
        controls.update { it.copy(showHoldingEditor = false, editingHolding = null) }
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.update {
            it.copy(
                query = query,
                isSearching = query.isNotBlank(),
                hasSearched = if (query.isBlank()) false else it.hasSearched,
                candidates = if (query.isBlank()) emptyList() else it.candidates
            )
        }
        searchQueryFlow.value = query
    }

    fun onSearchCandidateSelected(candidate: StockSearchCandidate) {
        searchQueryFlow.value = ""
        _searchState.update {
            it.copy(
                query = "",
                isSearching = false,
                candidates = emptyList(),
                hasSearched = false
            )
        }
        fetchReferencePrice(candidate.symbol, candidate.market)
    }

    private fun fetchReferencePrice(symbol: String, market: MarketType) {
        referenceQuoteJob?.cancel()
        referenceQuoteJob = viewModelScope.launch {
            _searchState.update {
                it.copy(
                    isFetchingReferencePrice = true,
                    referenceQuote = null,
                    referenceMarket = market,
                    referenceSymbol = symbol,
                    referenceError = null
                )
            }
            val quote = runCatching {
                repository.fetchReferenceQuote(symbol, market.code)
            }.getOrNull()

            _searchState.update {
                it.copy(
                    isFetchingReferencePrice = false,
                    referenceQuote = quote,
                    referenceError = if (quote == null) "暫時無法取得最新市價" else null
                )
            }
        }
    }

    private fun clearSearchState() {
        referenceQuoteJob?.cancel()
        searchQueryFlow.value = ""
        _searchState.value = StockSearchUiState()
    }

    fun saveHolding(
        existingId: Long,
        market: MarketType,
        symbol: String,
        name: String,
        shares: Double,
        avgCost: Double
    ) {
        viewModelScope.launch {
            val entity = HoldingEntity(
                id = existingId,
                symbol = symbol.trim().uppercase(),
                name = name.trim().ifBlank { symbol.trim().uppercase() },
                market = market.code,
                shares = shares,
                avgCost = avgCost
            )
            repository.upsertHolding(entity)
            controls.update {
                it.copy(
                    showHoldingEditor = false,
                    editingHolding = null,
                    snackbarMessage = if (existingId == 0L) "已新增 ${entity.name} (${entity.symbol})" else "已更新 ${entity.name}"
                )
            }
            // Fetch live quote immediately for the saved stock
            repository.refreshSingleHoldingQuote(entity.symbol, entity.market)
        }
    }

    fun deleteHolding(holding: HoldingEntity) {
        viewModelScope.launch {
            repository.deleteHolding(holding.id)
            controls.update {
                it.copy(
                    showHoldingEditor = false,
                    editingHolding = null,
                    snackbarMessage = "已刪除 ${holding.name} (${holding.symbol})"
                )
            }
        }
    }

    fun openSettingsSheet() {
        controls.update { it.copy(showSettingsSheet = true) }
    }

    fun dismissSettingsSheet() {
        controls.update { it.copy(showSettingsSheet = false) }
    }

    fun saveSettings(updated: AppSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            controls.update {
                it.copy(
                    showSettingsSheet = false,
                    snackbarMessage = "設定已儲存"
                )
            }
            refreshQuotes(userInitiated = false)
        }
    }

    suspend fun generateCsvContent(): String = repository.exportHoldingsCsv()

    fun importCsvContent(csvText: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            val result = repository.importHoldingsCsv(csvText, replaceExisting)
            val msg = if (result.holdings.isEmpty()) {
                "CSV 匯入失敗：找不到有效的持倉列"
            } else if (result.skippedRows > 0) {
                "已匯入 ${result.holdings.size} 筆持倉（略過 ${result.skippedRows} 筆格式不符）"
            } else {
                "已成功匯入 ${result.holdings.size} 筆持倉"
            }
            controls.update {
                it.copy(
                    showSettingsSheet = false,
                    snackbarMessage = msg
                )
            }
            if (result.holdings.isNotEmpty()) {
                refreshQuotes(userInitiated = false)
            }
        }
    }

    fun showMessage(message: String) {
        controls.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    class Factory(private val repository: PortfolioRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PortfolioViewModel(repository) as T
        }
    }
}
