package com.example.data.repository

import com.example.data.local.AppSettingsEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.local.HoldingEntity
import com.example.data.local.PortfolioDao
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.MarketRefreshResult
import com.example.data.remote.StockQuote
import com.example.data.remote.StockSearchCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PortfolioRepository(
    private val dao: PortfolioDao,
    private val marketDataRepository: MarketDataRepository
) {
    private val seedMutex = Mutex()
    private var seededChecked = false

    val holdingsFlow: Flow<List<HoldingEntity>> = dao.observeHoldings()

    val cachedQuotesFlow: Flow<Map<String, CachedQuoteEntity>> =
        dao.observeCachedQuotes().map { list -> list.associateBy { it.cacheKey } }

    val settingsFlow: Flow<AppSettingsEntity> =
        dao.observeSettings().map { it ?: AppSettingsEntity() }

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            if (seededChecked) return@withLock
            if (dao.getSettingsOnce() == null) {
                dao.upsertSettings(AppSettingsEntity())
            }
            if (dao.getHoldingCount() == 0) {
                dao.insertHoldings(defaultSampleHoldings())
            }
            seededChecked = true
        }
    }

    suspend fun upsertHolding(holding: HoldingEntity) = withContext(Dispatchers.IO) {
        val cleanMarket = holding.market.trim().uppercase()
        val normalizedSymbol = MarketDataRepository.normalizeSymbol(holding.symbol, cleanMarket)
        val sanitized = holding.copy(
            symbol = normalizedSymbol,
            name = holding.name.trim().ifBlank { normalizedSymbol },
            market = cleanMarket,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertHolding(sanitized)
    }

    suspend fun deleteHolding(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteHoldingById(id)
    }

    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) =
        withContext(Dispatchers.IO) {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(transform(current).copy(id = 1))
        }

    suspend fun saveSettings(settings: AppSettingsEntity) = withContext(Dispatchers.IO) {
        dao.upsertSettings(settings.copy(id = 1))
    }

    suspend fun refreshAllMarketData(): MarketRefreshResult = withContext(Dispatchers.IO) {
        val holdings = dao.getHoldingsOnce()
        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        val result = marketDataRepository.refreshPortfolioQuotes(holdings, settings)

        val toSave = buildList {
            addAll(result.updatedQuotes)
            result.fxQuote?.let { add(it) }
        }
        if (toSave.isNotEmpty()) {
            dao.upsertQuotes(toSave)
        }
        result
    }

    suspend fun refreshSingleHoldingQuote(symbol: String, market: String) =
        withContext(Dispatchers.IO) {
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val quote = marketDataRepository.fetchStockQuote(symbol, market, settings).getOrNull()
            if (quote != null) {
                dao.upsertQuote(quote.toEntity())
            }
        }

    suspend fun syncTaiwanStockDirectory() {
        marketDataRepository.syncTaiwanStockDirectory()
    }

    suspend fun searchStocks(query: String): List<StockSearchCandidate> {
        return marketDataRepository.searchStocks(query)
    }

    suspend fun fetchReferenceQuote(symbol: String, market: String): StockQuote? =
        withContext(Dispatchers.IO) {
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val quote = marketDataRepository.fetchStockQuote(symbol, market, settings).getOrNull()
            if (quote != null) {
                dao.upsertQuote(quote.toEntity())
            }
            quote
        }

    suspend fun exportHoldingsCsv(): String = withContext(Dispatchers.IO) {
        CsvPortfolioManager.exportToCsv(dao.getHoldingsOnce())
    }

    suspend fun importHoldingsCsv(csvText: String, replaceExisting: Boolean = false): CsvImportResult =
        withContext(Dispatchers.IO) {
            val parsed = CsvPortfolioManager.parseCsv(csvText)
            if (parsed.holdings.isNotEmpty()) {
                if (replaceExisting) {
                    dao.clearAllHoldings()
                }
                dao.insertHoldings(parsed.holdings)
            }
            parsed
        }

    companion object {
        fun defaultSampleHoldings(): List<HoldingEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                // Taiwan Stocks
                HoldingEntity(
                    symbol = "2317",
                    name = "鴻海",
                    market = "TW",
                    shares = 10000.0,
                    avgCost = 180.0,
                    createdAt = now,
                    updatedAt = now
                ),
                HoldingEntity(
                    symbol = "0050",
                    name = "元大台灣50",
                    market = "TW",
                    shares = 5000.0,
                    avgCost = 175.0,
                    createdAt = now + 1,
                    updatedAt = now + 1
                ),
                HoldingEntity(
                    symbol = "00713",
                    name = "元大台灣高息低波",
                    market = "TW",
                    shares = 8000.0,
                    avgCost = 54.0,
                    createdAt = now + 2,
                    updatedAt = now + 2
                ),
                HoldingEntity(
                    symbol = "6411",
                    name = "晶焱",
                    market = "TW",
                    shares = 3000.0,
                    avgCost = 65.0,
                    createdAt = now + 3,
                    updatedAt = now + 3
                ),
                // US Stocks
                HoldingEntity(
                    symbol = "TSLA",
                    name = "特斯拉",
                    market = "US",
                    shares = 100.0,
                    avgCost = 338.96,
                    createdAt = now + 4,
                    updatedAt = now + 4
                ),
                HoldingEntity(
                    symbol = "MRVL",
                    name = "邁威爾科技",
                    market = "US",
                    shares = 50.0,
                    avgCost = 170.0,
                    createdAt = now + 5,
                    updatedAt = now + 5
                ),
                HoldingEntity(
                    symbol = "GLW",
                    name = "康寧",
                    market = "US",
                    shares = 40.0,
                    avgCost = 105.0,
                    createdAt = now + 6,
                    updatedAt = now + 6
                )
            )
        }
    }
}
