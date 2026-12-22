package com.example.data.remote

import com.example.data.local.AppSettingsEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.local.HoldingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

data class StockQuote(
    val cacheKey: String,
    val currentPrice: Double,
    val previousClose: Double,
    val currency: String,
    val source: String,
    val fetchedAt: Long = System.currentTimeMillis()
) {
    fun toEntity(): CachedQuoteEntity = CachedQuoteEntity(
        cacheKey = cacheKey,
        currentPrice = currentPrice,
        previousClose = previousClose,
        currency = currency,
        source = source,
        fetchedAt = fetchedAt
    )
}

data class MarketRefreshResult(
    val updatedQuotes: List<CachedQuoteEntity>,
    val fxQuote: CachedQuoteEntity?,
    val failedSymbols: List<String>,
    val fxFailed: Boolean
)

interface MarketDataRepository {
    suspend fun fetchStockQuote(
        symbol: String,
        market: String,
        settings: AppSettingsEntity
    ): Result<StockQuote>

    suspend fun fetchUsdTwdRate(settings: AppSettingsEntity): Result<StockQuote>

    suspend fun refreshPortfolioQuotes(
        holdings: List<HoldingEntity>,
        settings: AppSettingsEntity
    ): MarketRefreshResult

    suspend fun searchStocks(query: String): List<StockSearchCandidate>

    suspend fun syncTaiwanStockDirectory()

    companion object {
        const val FX_CACHE_KEY = "FX:USDTWD"

        fun quoteCacheKey(market: String, symbol: String): String {
            return "${market.trim().uppercase()}:${normalizeSymbol(symbol, market)}"
        }

        fun normalizeSymbol(symbol: String, market: String): String {
            val cleaned = symbol.trim().uppercase()
            return if (market.equals("TW", ignoreCase = true)) {
                cleaned.removeSuffix(".TW").removeSuffix(".TWO")
            } else {
                cleaned
            }
        }
    }
}

class MarketDataRepositoryImpl(
    private val yahooPrimaryApi: YahooFinanceApi,
    private val yahooBackupApi: YahooFinanceApi,
    private val finnhubApi: FinnhubApi,
    private val twelveDataApi: TwelveDataApi,
    private val twseOpenApi: TwseOpenApi,
    private val tpexOpenApi: TpexOpenApi,
    private val symbolDirectory: StockSymbolDirectory
) : MarketDataRepository {

    override suspend fun fetchStockQuote(
        symbol: String,
        market: String,
        settings: AppSettingsEntity
    ): Result<StockQuote> = withContext(Dispatchers.IO) {
        val cleanMarket = market.trim().uppercase()
        val normalized = MarketDataRepository.normalizeSymbol(symbol, cleanMarket)
        val cacheKey = MarketDataRepository.quoteCacheKey(cleanMarket, normalized)

        // Attempt optional configured provider first if selected & key present
        when (settings.quoteProvider) {
            "FINNHUB" -> {
                if (settings.finnhubApiKey.isNotBlank()) {
                    val finnhubResult = fetchFromFinnhub(normalized, cleanMarket, cacheKey, settings.finnhubApiKey.trim())
                    if (finnhubResult.isSuccess) return@withContext finnhubResult
                }
            }
            "TWELVE_DATA" -> {
                if (settings.twelveDataApiKey.isNotBlank()) {
                    val tdResult = fetchFromTwelveData(normalized, cleanMarket, cacheKey, settings.twelveDataApiKey.trim())
                    if (tdResult.isSuccess) return@withContext tdResult
                }
            }
        }

        // Default & resilient fallback: Yahoo Finance Chart API (no API key required)
        fetchFromYahoo(symbol.trim().uppercase(), normalized, cleanMarket, cacheKey)
    }

    override suspend fun fetchUsdTwdRate(settings: AppSettingsEntity): Result<StockQuote> =
        withContext(Dispatchers.IO) {
            if (settings.quoteProvider == "TWELVE_DATA" && settings.twelveDataApiKey.isNotBlank()) {
                val tdFx = runCatching {
                    val resp = twelveDataApi.getExchangeRate(
                        symbol = "USD/TWD",
                        apiKey = settings.twelveDataApiKey.trim()
                    )
                    val rate = resp.rate?.takeIf { it > 0.0 }
                        ?: error("Invalid Twelve Data FX rate")
                    StockQuote(
                        cacheKey = MarketDataRepository.FX_CACHE_KEY,
                        currentPrice = rate,
                        previousClose = rate,
                        currency = "TWD",
                        source = "TwelveData"
                    )
                }
                if (tdFx.isSuccess) return@withContext tdFx
            }

            fetchYahooSymbol("TWD=X", MarketDataRepository.FX_CACHE_KEY, "TWD")
        }

    override suspend fun refreshPortfolioQuotes(
        holdings: List<HoldingEntity>,
        settings: AppSettingsEntity
    ): MarketRefreshResult = coroutineScope {
        val semaphore = Semaphore(permits = 4)

        val fxDeferred = async {
            if (settings.useManualFxRate) {
                null to false
            } else {
                val res = fetchUsdTwdRate(settings)
                res.getOrNull()?.toEntity() to res.isFailure
            }
        }

        val uniqueTargets = holdings
            .distinctBy { MarketDataRepository.quoteCacheKey(it.market, it.symbol) }

        val quoteDeferreds = uniqueTargets.map { holding ->
            async {
                semaphore.withPermit {
                    val res = fetchStockQuote(holding.symbol, holding.market, settings)
                    holding to res
                }
            }
        }

        val (fxEntity, fxFailed) = fxDeferred.await()
        val quoteResults = quoteDeferreds.awaitAll()

        val updated = mutableListOf<CachedQuoteEntity>()
        val failed = mutableListOf<String>()
        for ((holding, result) in quoteResults) {
            val quote = result.getOrNull()
            if (quote != null) {
                updated += quote.toEntity()
            } else {
                failed += holding.symbol
            }
        }

        MarketRefreshResult(
            updatedQuotes = updated,
            fxQuote = fxEntity,
            failedSymbols = failed,
            fxFailed = fxFailed
        )
    }

    override suspend fun syncTaiwanStockDirectory() = withContext(Dispatchers.IO) {
        if (symbolDirectory.isOfficialSynced) return@withContext
        coroutineScope {
            val twseDeferred = async {
                runCatching { twseOpenApi.getAllListedStocks() }.getOrNull().orEmpty()
            }
            val tpexDeferred = async {
                runCatching { tpexOpenApi.getAllOtcStocks() }.getOrNull().orEmpty()
            }

            val twseCandidates = twseDeferred.await().mapNotNull { entry ->
                val code = entry.code?.trim()?.uppercase()
                val name = entry.name?.trim()
                if (code.isNullOrBlank() || name.isNullOrBlank()) null
                else StockSearchCandidate(
                    symbol = code,
                    name = name,
                    market = com.example.domain.MarketType.TW,
                    exchange = "TWSE"
                )
            }

            val tpexCandidates = tpexDeferred.await().mapNotNull { entry ->
                val code = entry.code?.trim()?.uppercase()
                val name = entry.name?.trim()
                if (code.isNullOrBlank() || name.isNullOrBlank()) null
                else StockSearchCandidate(
                    symbol = code,
                    name = name,
                    market = com.example.domain.MarketType.TW,
                    exchange = "TPEx"
                )
            }

            if (twseCandidates.isNotEmpty()) {
                symbolDirectory.mergeTaiwanEntries(twseCandidates)
            }
            if (tpexCandidates.isNotEmpty()) {
                symbolDirectory.mergeTaiwanEntries(tpexCandidates)
            }
            if (twseCandidates.isNotEmpty() || tpexCandidates.isNotEmpty()) {
                symbolDirectory.markOfficialSynced()
            }
        }
    }

    override suspend fun searchStocks(query: String): List<StockSearchCandidate> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()

            val localMatches = symbolDirectory.searchLocal(trimmed, limit = 10)
            val remoteMatches = fetchYahooSearchMatches(trimmed)

            // Merge & deduplicate while preserving priority (local bilingual matches first, then Yahoo remote)
            val merged = LinkedHashMap<String, StockSearchCandidate>()
            for (item in localMatches) {
                merged[item.key] = item
            }
            for (item in remoteMatches) {
                val existing = merged[item.key]
                if (existing == null) {
                    merged[item.key] = item
                } else if (existing.secondaryName.isBlank() && item.secondaryName.isNotBlank()) {
                    merged[item.key] = existing.copy(secondaryName = item.secondaryName)
                }
            }
            merged.values.take(12)
        }

    private suspend fun fetchYahooSearchMatches(query: String): List<StockSearchCandidate> {
        val apis = listOf(yahooPrimaryApi, yahooBackupApi)
        for (api in apis) {
            val attempt = runCatching {
                val resp = api.searchSymbols(query = query, quotesCount = 10)
                resp.quotes.orEmpty().mapNotNull { mapYahooQuoteToCandidate(it) }
            }
            if (attempt.isSuccess) return attempt.getOrDefault(emptyList())
        }
        return emptyList()
    }

    private fun mapYahooQuoteToCandidate(quote: YahooSearchQuote): StockSearchCandidate? {
        val rawSymbol = quote.symbol?.trim()?.uppercase().orEmpty()
        if (rawSymbol.isBlank()) return null

        val quoteType = quote.quoteType?.uppercase().orEmpty()
        if (quoteType.isNotBlank() && quoteType !in setOf("EQUITY", "ETF", "MUTUALFUND")) {
            return null
        }

        val exchangeCode = quote.exchange?.uppercase().orEmpty()
        val isTw = rawSymbol.endsWith(".TW") ||
            rawSymbol.endsWith(".TWO") ||
            exchangeCode in setOf("TAI", "TWO")

        val isUs = !rawSymbol.contains('.') &&
            exchangeCode in setOf("NMS", "NYQ", "NGM", "NCM", "PCX", "BTS", "ASE", "NAS", "NYSE", "NASDAQ")

        if (!isTw && !isUs) return null

        val market = if (isTw) com.example.domain.MarketType.TW else com.example.domain.MarketType.US
        val cleanSymbol = MarketDataRepository.normalizeSymbol(rawSymbol, market.code)
        val yahooName = quote.shortName?.takeIf { it.isNotBlank() }
            ?: quote.longName?.takeIf { it.isNotBlank() }
            ?: cleanSymbol

        val preferredChineseName = symbolDirectory.lookupPreferredName(cleanSymbol, market)
        val displayName = preferredChineseName ?: yahooName
        val secondary = if (preferredChineseName != null && !yahooName.equals(preferredChineseName, ignoreCase = true)) {
            yahooName
        } else {
            quote.longName?.takeIf { it.isNotBlank() && !it.equals(displayName, ignoreCase = true) } ?: ""
        }

        val exchangeLabel = when {
            rawSymbol.endsWith(".TWO") || exchangeCode == "TWO" -> "TPEx"
            isTw -> "TWSE"
            else -> quote.exchangeDisplay?.takeIf { it.isNotBlank() } ?: exchangeCode
        }

        return StockSearchCandidate(
            symbol = cleanSymbol,
            name = displayName,
            market = market,
            secondaryName = secondary,
            exchange = exchangeLabel
        )
    }

    private suspend fun fetchFromFinnhub(
        normalized: String,
        market: String,
        cacheKey: String,
        apiKey: String
    ): Result<StockQuote> = runCatching {
        // Finnhub free tier covers US equities directly; TW uses .TW suffix
        val querySymbol = if (market == "TW") "$normalized.TW" else normalized
        val resp = finnhubApi.getQuote(symbol = querySymbol, apiKey = apiKey)
        val price = resp.currentPrice?.takeIf { it > 0.0 } ?: error("Finnhub returned empty quote")
        val prevClose = resp.previousClose?.takeIf { it > 0.0 } ?: price
        StockQuote(
            cacheKey = cacheKey,
            currentPrice = price,
            previousClose = prevClose,
            currency = if (market == "TW") "TWD" else "USD",
            source = "Finnhub"
        )
    }

    private suspend fun fetchFromTwelveData(
        normalized: String,
        market: String,
        cacheKey: String,
        apiKey: String
    ): Result<StockQuote> = runCatching {
        val querySymbol = if (market == "TW") "$normalized:TWSE" else normalized
        val resp = twelveDataApi.getQuote(symbol = querySymbol, apiKey = apiKey)
        if (resp.errorCode != null) error(resp.message ?: "Twelve Data error ${resp.errorCode}")
        val price = resp.close?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: error("Twelve Data returned empty close")
        val prevClose = resp.previousClose?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: price
        StockQuote(
            cacheKey = cacheKey,
            currentPrice = price,
            previousClose = prevClose,
            currency = resp.currency ?: if (market == "TW") "TWD" else "USD",
            source = "TwelveData"
        )
    }

    private suspend fun fetchFromYahoo(
        rawSymbol: String,
        normalized: String,
        market: String,
        cacheKey: String
    ): Result<StockQuote> {
        val expectedCurrency = if (market == "TW") "TWD" else "USD"
        val candidates = if (market == "TW") {
            when {
                rawSymbol.endsWith(".TW") -> listOf(rawSymbol, "$normalized.TWO")
                rawSymbol.endsWith(".TWO") -> listOf(rawSymbol, "$normalized.TW")
                else -> listOf("$normalized.TW", "$normalized.TWO")
            }
        } else {
            listOf(rawSymbol.replace('.', '-'))
        }

        var lastError: Throwable? = null
        for (candidate in candidates) {
            val res = fetchYahooSymbol(candidate, cacheKey, expectedCurrency)
            if (res.isSuccess) return res
            lastError = res.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("無法取得 $rawSymbol 報價"))
    }

    private suspend fun fetchYahooSymbol(
        yahooSymbol: String,
        cacheKey: String,
        fallbackCurrency: String
    ): Result<StockQuote> {
        val apis = listOf(yahooPrimaryApi, yahooBackupApi)
        var lastError: Throwable? = null

        for (api in apis) {
            val attempt = runCatching {
                val resp = api.getChart(symbol = yahooSymbol, range = "1d", interval = "15m")
                val result = resp.chart?.result?.firstOrNull()
                    ?: error(resp.chart?.error?.description ?: "Empty Yahoo chart result")
                val meta = result.meta ?: error("Missing Yahoo meta")

                val closes = result.indicators?.quote?.firstOrNull()?.close?.filterNotNull().orEmpty()
                val currentPrice = meta.regularMarketPrice?.takeIf { it > 0.0 }
                    ?: closes.lastOrNull()?.takeIf { it > 0.0 }
                    ?: error("No valid price for $yahooSymbol")

                val previousClose = meta.previousClose?.takeIf { it > 0.0 }
                    ?: meta.chartPreviousClose?.takeIf { it > 0.0 }
                    ?: currentPrice

                StockQuote(
                    cacheKey = cacheKey,
                    currentPrice = currentPrice,
                    previousClose = previousClose,
                    currency = meta.currency ?: fallbackCurrency,
                    source = "Yahoo"
                )
            }
            if (attempt.isSuccess) return attempt
            lastError = attempt.exceptionOrNull()
        }

        return Result.failure(lastError ?: IllegalStateException("Yahoo API error for $yahooSymbol"))
    }

    companion object {
        fun createDefault(): MarketDataRepository {
            val userAgentInterceptor = Interceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val okHttpClient = OkHttpClient.Builder()
                .addInterceptor(userAgentInterceptor)
                .addInterceptor(logging)
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()

            val gsonFactory = GsonConverterFactory.create()

            val yahooPrimary = Retrofit.Builder()
                .baseUrl("https://query1.finance.yahoo.com/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(YahooFinanceApi::class.java)

            val yahooBackup = Retrofit.Builder()
                .baseUrl("https://query2.finance.yahoo.com/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(YahooFinanceApi::class.java)

            val finnhub = Retrofit.Builder()
                .baseUrl("https://finnhub.io/api/v1/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(FinnhubApi::class.java)

            val twelveData = Retrofit.Builder()
                .baseUrl("https://api.twelvedata.com/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(TwelveDataApi::class.java)

            val twseOpenApi = Retrofit.Builder()
                .baseUrl("https://openapi.twse.com.tw/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(TwseOpenApi::class.java)

            val tpexOpenApi = Retrofit.Builder()
                .baseUrl("https://www.tpex.org.tw/")
                .client(okHttpClient)
                .addConverterFactory(gsonFactory)
                .build()
                .create(TpexOpenApi::class.java)

            return MarketDataRepositoryImpl(
                yahooPrimaryApi = yahooPrimary,
                yahooBackupApi = yahooBackup,
                finnhubApi = finnhub,
                twelveDataApi = twelveData,
                twseOpenApi = twseOpenApi,
                tpexOpenApi = tpexOpenApi,
                symbolDirectory = StockSymbolDirectory()
            )
        }
    }
}
