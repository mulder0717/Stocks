package com.example.domain

import com.example.data.local.AppSettingsEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.local.HoldingEntity
import com.example.data.remote.MarketDataRepository

enum class MarketType(val code: String, val label: String) {
    TW("TW", "台股"),
    US("US", "美股");

    companion object {
        fun fromCode(code: String): MarketType =
            if (code.equals("US", ignoreCase = true)) US else TW
    }
}

enum class DisplayCurrency(val code: String, val symbol: String) {
    TWD("TWD", "NT$"),
    USD("USD", "US$");

    companion object {
        fun fromCode(code: String): DisplayCurrency =
            if (code.equals("USD", ignoreCase = true)) USD else TWD
    }
}

enum class PortfolioTab(val label: String) {
    ALL("全部庫存"),
    TW("台股庫存"),
    US("美股庫存")
}

enum class DonutMode(val code: String, val label: String) {
    COST("COST", "成本"),
    MARKET_VALUE("MARKET_VALUE", "市值");

    companion object {
        fun fromCode(code: String): DonutMode =
            if (code.equals("COST", ignoreCase = true)) COST else MARKET_VALUE
    }
}

enum class SortColumn {
    PRICE_CHANGE,
    VALUE_WEIGHT,
    PNL_RETURN
}

enum class SortDirection {
    DESC,
    ASC
}

enum class QuoteProvider(val code: String, val displayName: String) {
    YAHOO("YAHOO", "Yahoo Finance (免 API Key)"),
    FINNHUB("FINNHUB", "Finnhub (備援 Yahoo)"),
    TWELVE_DATA("TWELVE_DATA", "Twelve Data (備援 Yahoo)");

    companion object {
        fun fromCode(code: String): QuoteProvider =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: YAHOO
    }
}

data class HoldingUiItem(
    val entity: HoldingEntity,
    val marketType: MarketType,
    val nativeCurrentPrice: Double,
    val nativePreviousClose: Double,
    val nativeDailyChange: Double,
    val dailyChangePercent: Double,
    val hasLiveQuote: Boolean,
    val quoteSource: String,
    val quoteFetchedAt: Long?,
    // Values converted into active DisplayCurrency
    val displayMarketValue: Double,
    val displayTotalCost: Double,
    val displayTodayPnL: Double,
    val displayTotalPnL: Double,
    val totalReturnPercent: Double,
    val weightPercent: Double
)

data class PortfolioSummary(
    val totalMarketValue: Double,
    val totalCost: Double,
    val todayPnL: Double,
    val todayPnLPercent: Double,
    val totalPnL: Double,
    val totalPnLPercent: Double,
    val totalAllMarketsAssets: Double,
    val usdTwdRate: Double,
    val fxLastUpdatedAt: Long?,
    val fxIsManual: Boolean,
    val latestQuoteTime: Long?
)

data class DonutSlice(
    val label: String,
    val subLabel: String,
    val amount: Double,
    val percentage: Double, // 0.0..100.0
    val colorIndex: Int,
    val isOther: Boolean = false
)

object PortfolioCalculator {

    fun resolveEffectiveFxRate(
        settings: AppSettingsEntity,
        quotes: Map<String, CachedQuoteEntity>
    ): Triple<Double, Long?, Boolean> {
        if (settings.useManualFxRate && settings.manualUsdTwdRate > 0.0) {
            return Triple(settings.manualUsdTwdRate, null, true)
        }
        val cachedFx = quotes[MarketDataRepository.FX_CACHE_KEY]
        if (cachedFx != null && cachedFx.currentPrice > 0.0) {
            return Triple(cachedFx.currentPrice, cachedFx.fetchedAt, false)
        }
        val fallback = settings.manualUsdTwdRate.takeIf { it > 0.0 } ?: 32.5
        return Triple(fallback, null, false)
    }

    fun convertAmount(
        nativeAmount: Double,
        market: MarketType,
        targetCurrency: DisplayCurrency,
        usdTwdRate: Double
    ): Double {
        val safeRate = usdTwdRate.takeIf { it > 0.0 } ?: 32.5
        return when {
            market == MarketType.TW && targetCurrency == DisplayCurrency.TWD -> nativeAmount
            market == MarketType.TW && targetCurrency == DisplayCurrency.USD -> nativeAmount / safeRate
            market == MarketType.US && targetCurrency == DisplayCurrency.USD -> nativeAmount
            else -> nativeAmount * safeRate
        }
    }

    fun compute(
        allHoldings: List<HoldingEntity>,
        quotes: Map<String, CachedQuoteEntity>,
        settings: AppSettingsEntity,
        selectedTab: PortfolioTab,
        sortColumn: SortColumn,
        sortDirection: SortDirection
    ): Triple<PortfolioSummary, List<HoldingUiItem>, List<DonutSlice>> {
        val targetCurrency = DisplayCurrency.fromCode(settings.displayCurrency)
        val donutMode = DonutMode.fromCode(settings.donutMode)
        val (usdTwdRate, fxFetchedAt, fxIsManual) = resolveEffectiveFxRate(settings, quotes)

        fun mapHolding(entity: HoldingEntity): HoldingUiItem {
            val market = MarketType.fromCode(entity.market)
            val cacheKey = MarketDataRepository.quoteCacheKey(entity.market, entity.symbol)
            val cached = quotes[cacheKey]

            val hasLive = cached != null && cached.currentPrice > 0.0
            val nativePrice = if (hasLive) cached!!.currentPrice else entity.avgCost
            val nativePrevClose = if (hasLive && cached!!.previousClose > 0.0) {
                cached.previousClose
            } else {
                nativePrice
            }

            val nativeDailyChange = nativePrice - nativePrevClose
            val dailyChangePct = if (nativePrevClose > 0.0) {
                (nativeDailyChange / nativePrevClose) * 100.0
            } else {
                0.0
            }

            val nativeMarketValue = nativePrice * entity.shares
            val nativeCost = entity.avgCost * entity.shares
            val nativeTodayPnL = (nativePrice - nativePrevClose) * entity.shares
            val nativeTotalPnL = (nativePrice - entity.avgCost) * entity.shares

            val displayMarketValue = convertAmount(nativeMarketValue, market, targetCurrency, usdTwdRate)
            val displayCost = convertAmount(nativeCost, market, targetCurrency, usdTwdRate)
            val displayTodayPnL = convertAmount(nativeTodayPnL, market, targetCurrency, usdTwdRate)
            val displayTotalPnL = convertAmount(nativeTotalPnL, market, targetCurrency, usdTwdRate)
            val totalReturnPct = if (nativeCost > 0.0) (nativeTotalPnL / nativeCost) * 100.0 else 0.0

            return HoldingUiItem(
                entity = entity,
                marketType = market,
                nativeCurrentPrice = nativePrice,
                nativePreviousClose = nativePrevClose,
                nativeDailyChange = nativeDailyChange,
                dailyChangePercent = dailyChangePct,
                hasLiveQuote = hasLive,
                quoteSource = cached?.source ?: "待更新",
                quoteFetchedAt = cached?.fetchedAt,
                displayMarketValue = displayMarketValue,
                displayTotalCost = displayCost,
                displayTodayPnL = displayTodayPnL,
                displayTotalPnL = displayTotalPnL,
                totalReturnPercent = totalReturnPct,
                weightPercent = 0.0
            )
        }

        val mappedAll = allHoldings.map(::mapHolding)
        val totalAllAssets = mappedAll.sumOf { it.displayMarketValue }

        val filtered = when (selectedTab) {
            PortfolioTab.ALL -> mappedAll
            PortfolioTab.TW -> mappedAll.filter { it.marketType == MarketType.TW }
            PortfolioTab.US -> mappedAll.filter { it.marketType == MarketType.US }
        }

        val tabMarketValue = filtered.sumOf { it.displayMarketValue }
        val tabTotalCost = filtered.sumOf { it.displayTotalCost }
        val tabTodayPnL = filtered.sumOf { it.displayTodayPnL }
        val tabPrevValue = filtered.sumOf { item ->
            convertAmount(
                item.nativePreviousClose * item.entity.shares,
                item.marketType,
                targetCurrency,
                usdTwdRate
            )
        }
        val tabTodayPnLPct = if (tabPrevValue > 0.0) (tabTodayPnL / tabPrevValue) * 100.0 else 0.0
        val tabTotalPnL = filtered.sumOf { it.displayTotalPnL }
        val tabTotalPnLPct = if (tabTotalCost > 0.0) (tabTotalPnL / tabTotalCost) * 100.0 else 0.0

        val weightedItems = filtered.map { item ->
            val weight = if (tabMarketValue > 0.0) {
                (item.displayMarketValue / tabMarketValue) * 100.0
            } else {
                0.0
            }
            item.copy(weightPercent = weight)
        }

        val comparator: Comparator<HoldingUiItem> = when (sortColumn) {
            SortColumn.PRICE_CHANGE -> compareBy<HoldingUiItem> { it.dailyChangePercent }
                .thenBy { it.nativeCurrentPrice }
            SortColumn.VALUE_WEIGHT -> compareBy<HoldingUiItem> { it.displayMarketValue }
            SortColumn.PNL_RETURN -> compareBy<HoldingUiItem> { it.displayTotalPnL }
                .thenBy { it.totalReturnPercent }
        }

        val sortedItems = if (sortDirection == SortDirection.DESC) {
            weightedItems.sortedWith(comparator.reversed())
        } else {
            weightedItems.sortedWith(comparator)
        }

        val donutSlices = buildDonutSlices(weightedItems, donutMode)

        val latestQuoteTime = (mappedAll.mapNotNull { it.quoteFetchedAt } + listOfNotNull(fxFetchedAt))
            .maxOrNull()

        val summary = PortfolioSummary(
            totalMarketValue = tabMarketValue,
            totalCost = tabTotalCost,
            todayPnL = tabTodayPnL,
            todayPnLPercent = tabTodayPnLPct,
            totalPnL = tabTotalPnL,
            totalPnLPercent = tabTotalPnLPct,
            totalAllMarketsAssets = totalAllAssets,
            usdTwdRate = usdTwdRate,
            fxLastUpdatedAt = fxFetchedAt,
            fxIsManual = fxIsManual,
            latestQuoteTime = latestQuoteTime
        )

        return Triple(summary, sortedItems, donutSlices)
    }

    private fun buildDonutSlices(
        items: List<HoldingUiItem>,
        mode: DonutMode
    ): List<DonutSlice> {
        if (items.isEmpty()) return emptyList()

        val metricFor: (HoldingUiItem) -> Double = { item ->
            when (mode) {
                DonutMode.COST -> item.displayTotalCost
                DonutMode.MARKET_VALUE -> item.displayMarketValue
            }
        }

        val total = items.sumOf(metricFor)
        if (total <= 0.0) return emptyList()

        val ranked = items.sortedByDescending(metricFor)
        val top5 = ranked.take(5)
        val rest = ranked.drop(5)

        val slices = mutableListOf<DonutSlice>()
        top5.forEachIndexed { index, item ->
            val value = metricFor(item)
            slices += DonutSlice(
                label = item.entity.name,
                subLabel = item.entity.symbol,
                amount = value,
                percentage = (value / total) * 100.0,
                colorIndex = index,
                isOther = false
            )
        }

        if (rest.isNotEmpty()) {
            val otherAmount = rest.sumOf(metricFor)
            slices += DonutSlice(
                label = "其他",
                subLabel = "${rest.size} 檔持股",
                amount = otherAmount,
                percentage = (otherAmount / total) * 100.0,
                colorIndex = 5,
                isOther = true
            )
        }

        return slices
    }
}
