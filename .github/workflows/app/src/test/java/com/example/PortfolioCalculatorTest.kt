package com.example

import com.example.data.local.AppSettingsEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.remote.MarketDataRepository
import com.example.data.repository.CsvPortfolioManager
import com.example.data.repository.PortfolioRepository
import com.example.domain.DonutMode
import com.example.domain.PortfolioCalculator
import com.example.domain.PortfolioTab
import com.example.domain.SortColumn
import com.example.domain.SortDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PortfolioCalculatorTest {

    @Test
    fun `calculator computes TWD and USD portfolio totals, PnL, and top-5 plus Other donut slices`() {
        val holdings = PortfolioRepository.defaultSampleHoldings()
        val quotes = mapOf(
            "TW:2317" to CachedQuoteEntity("TW:2317", 200.0, 195.0, "TWD", "Yahoo"),
            "TW:0050" to CachedQuoteEntity("TW:0050", 190.0, 188.0, "TWD", "Yahoo"),
            "TW:00713" to CachedQuoteEntity("TW:00713", 56.0, 55.0, "TWD", "Yahoo"),
            "TW:6411" to CachedQuoteEntity("TW:6411", 70.0, 68.0, "TWD", "Yahoo"),
            "US:TSLA" to CachedQuoteEntity("US:TSLA", 350.0, 340.0, "USD", "Yahoo"),
            "US:MRVL" to CachedQuoteEntity("US:MRVL", 180.0, 175.0, "USD", "Yahoo"),
            "US:GLW" to CachedQuoteEntity("US:GLW", 110.0, 108.0, "USD", "Yahoo"),
            MarketDataRepository.FX_CACHE_KEY to CachedQuoteEntity(
                MarketDataRepository.FX_CACHE_KEY, 32.0, 32.0, "TWD", "Yahoo"
            )
        )

        val settingsTwd = AppSettingsEntity(displayCurrency = "TWD", donutMode = DonutMode.MARKET_VALUE.code)
        val (summaryTwd, itemsTwd, slicesTwd) = PortfolioCalculator.compute(
            allHoldings = holdings,
            quotes = quotes,
            settings = settingsTwd,
            selectedTab = PortfolioTab.ALL,
            sortColumn = SortColumn.VALUE_WEIGHT,
            sortDirection = SortDirection.DESC
        )

        // TW Market Value: 200*10000 + 190*5000 + 56*8000 + 70*3000 = 2,000,000 + 950,000 + 448,000 + 210,000 = 3,608,000
        // US Market Value (USD): 350*100 + 180*50 + 110*40 = 35,000 + 9,000 + 4,400 = 48,400 -> *32 = 1,548,800
        // Total Market Value (TWD) = 5,156,800
        assertEquals(5_156_800.0, summaryTwd.totalMarketValue, 0.01)
        assertEquals(5_156_800.0, summaryTwd.totalAllMarketsAssets, 0.01)

        // Today PnL: TW (5*10000 + 2*5000 + 1*8000 + 2*3000 = 74,000) + US ((10*100 + 5*50 + 2*40)*32 = 1,330*32 = 42,560) = 116,560
        assertEquals(116_560.0, summaryTwd.todayPnL, 0.01)

        // 7 holdings -> Top 5 + 1 "其他" = 6 donut slices summing to 100%
        assertEquals(6, slicesTwd.size)
        assertTrue(slicesTwd.last().isOther)
        assertEquals("其他", slicesTwd.last().label)
        assertEquals(100.0, slicesTwd.sumOf { it.percentage }, 0.01)
        assertEquals(7, itemsTwd.size)

        // Switching to USD divides total market value by FX rate (32.0)
        val settingsUsd = settingsTwd.copy(displayCurrency = "USD")
        val (summaryUsd, _, _) = PortfolioCalculator.compute(
            allHoldings = holdings,
            quotes = quotes,
            settings = settingsUsd,
            selectedTab = PortfolioTab.ALL,
            sortColumn = SortColumn.VALUE_WEIGHT,
            sortDirection = SortDirection.DESC
        )
        assertEquals(5_156_800.0 / 32.0, summaryUsd.totalMarketValue, 0.01)
    }

    @Test
    fun `csv export and import preserves all 7 sample holdings accurately`() {
        val original = PortfolioRepository.defaultSampleHoldings()
        val csv = CsvPortfolioManager.exportToCsv(original)
        val imported = CsvPortfolioManager.parseCsv(csv)

        assertEquals(0, imported.skippedRows)
        assertEquals(original.size, imported.holdings.size)
        assertEquals("2317", imported.holdings[0].symbol)
        assertEquals("鴻海", imported.holdings[0].name)
        assertEquals(338.96, imported.holdings[4].avgCost, 0.0001)
    }

    @Test
    fun `stock directory supports bidirectional TW and US lookup plus official catalog merge`() {
        val dir = com.example.data.remote.StockSymbolDirectory()

        assertEquals("2317", dir.searchLocal("鴻海").first().symbol)
        assertEquals("6411", dir.searchLocal("晶焱").first().symbol)
        assertEquals("TSLA", dir.searchLocal("特斯拉").first().symbol)
        assertEquals("AAPL", dir.searchLocal("Apple").first().symbol)
        assertEquals("NVDA", dir.searchLocal("輝達").first().symbol)
        assertEquals("0050", dir.searchLocal("0050").first().symbol)

        dir.mergeTaiwanEntries(
            listOf(
                com.example.data.remote.StockSearchCandidate(
                    symbol = "3661",
                    name = "世芯-KY",
                    market = com.example.domain.MarketType.TW,
                    exchange = "TWSE"
                )
            )
        )
        assertEquals("3661", dir.searchLocal("世芯").first().symbol)
    }
}
