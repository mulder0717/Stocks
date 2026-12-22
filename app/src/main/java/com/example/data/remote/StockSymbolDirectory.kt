package com.example.data.remote

import com.example.domain.MarketType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class StockSearchCandidate(
    val symbol: String,
    val name: String,
    val market: MarketType,
    val secondaryName: String = "",
    val exchange: String = ""
) {
    val key: String get() = "${market.code}:${symbol.uppercase()}"
}

/**
 * Lightweight bilingual TW/US stock symbol directory with background TWSE/TPEx sync.
 * Ensures pure Traditional Chinese queries (e.g. 鴻海, 晶焱, 特斯拉, 輝達) always resolve cleanly.
 */
class StockSymbolDirectory {

    private val entriesMap = ConcurrentHashMap<String, StockSearchCandidate>()
    private val aliasMap = ConcurrentHashMap<String, List<String>>()
    private val syncedFlag = AtomicBoolean(false)

    init {
        seedBuiltInCatalog()
    }

    val isOfficialSynced: Boolean
        get() = syncedFlag.get()

    fun markOfficialSynced() {
        syncedFlag.set(true)
    }

    fun mergeTaiwanEntries(entries: List<StockSearchCandidate>) {
        for (entry in entries) {
            val cleanSymbol = entry.symbol.trim().uppercase()
            val cleanName = entry.name.trim()
            if (cleanSymbol.isBlank() || cleanName.isBlank()) continue
            val key = "${MarketType.TW.code}:$cleanSymbol"
            // Preserve richer curated built-in aliases/secondary names if already present
            val existing = entriesMap[key]
            if (existing == null) {
                entriesMap[key] = entry.copy(symbol = cleanSymbol, name = cleanName)
            } else if (existing.exchange.isBlank() && entry.exchange.isNotBlank()) {
                entriesMap[key] = existing.copy(exchange = entry.exchange)
            }
        }
    }

    fun lookupPreferredName(symbol: String, market: MarketType): String? {
        val normalized = MarketDataRepository.normalizeSymbol(symbol, market.code)
        return entriesMap["${market.code}:$normalized"]?.name
    }

    fun searchLocal(rawQuery: String, limit: Int = 10): List<StockSearchCandidate> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()
        val qLower = query.lowercase()
        val qNormalizedTw = MarketDataRepository.normalizeSymbol(query, "TW").lowercase()

        val scored = mutableListOf<Pair<Int, StockSearchCandidate>>()
        for (candidate in entriesMap.values) {
            val symLower = candidate.symbol.lowercase()
            val nameLower = candidate.name.lowercase()
            val secLower = candidate.secondaryName.lowercase()
            val aliases = aliasMap[candidate.key].orEmpty()

            val score = when {
                symLower == qLower || symLower == qNormalizedTw -> 100
                nameLower == qLower -> 96
                aliases.any { it == qLower } -> 94
                symLower.startsWith(qLower) -> 88
                nameLower.startsWith(qLower) -> 84
                secLower.startsWith(qLower) || aliases.any { it.startsWith(qLower) } -> 78
                nameLower.contains(qLower) -> 70
                secLower.contains(qLower) || aliases.any { it.contains(qLower) } -> 64
                symLower.contains(qLower) -> 60
                else -> 0
            }

            if (score > 0) {
                scored += score to candidate
            }
        }

        return scored
            .sortedWith(
                compareByDescending<Pair<Int, StockSearchCandidate>> { it.first }
                    .thenBy { it.second.symbol.length }
                    .thenBy { it.second.symbol }
            )
            .take(limit)
            .map { it.second }
    }

    private fun register(
        market: MarketType,
        symbol: String,
        name: String,
        secondaryName: String = "",
        exchange: String = "",
        aliases: List<String> = emptyList()
    ) {
        val cleanSymbol = symbol.uppercase()
        val candidate = StockSearchCandidate(
            symbol = cleanSymbol,
            name = name,
            market = market,
            secondaryName = secondaryName,
            exchange = exchange
        )
        entriesMap[candidate.key] = candidate
        if (aliases.isNotEmpty()) {
            aliasMap[candidate.key] = aliases.map { it.lowercase() }
        }
    }

    private fun seedBuiltInCatalog() {
        // --- Popular Taiwan Equities & ETFs ---
        register(MarketType.TW, "2317", "鴻海", "Hon Hai Precision", "TWSE", listOf("foxconn", "富士康"))
        register(MarketType.TW, "2330", "台積電", "TSMC", "TWSE", listOf("tsmc", "台積"))
        register(MarketType.TW, "2454", "聯發科", "MediaTek", "TWSE", listOf("mediatek"))
        register(MarketType.TW, "2308", "台達電", "Delta Electronics", "TWSE", listOf("delta"))
        register(MarketType.TW, "2382", "廣達", "Quanta Computer", "TWSE", listOf("quanta"))
        register(MarketType.TW, "2303", "聯電", "UMC", "TWSE", listOf("umc"))
        register(MarketType.TW, "2412", "中華電", "Chunghwa Telecom", "TWSE", listOf("cht"))
        register(MarketType.TW, "2881", "富邦金", "Fubon Financial", "TWSE", listOf("fubon"))
        register(MarketType.TW, "2882", "國泰金", "Cathay Financial", "TWSE", listOf("cathay"))
        register(MarketType.TW, "2891", "中信金", "CTBC Financial", "TWSE", listOf("ctbc"))
        register(MarketType.TW, "2884", "玉山金", "E.SUN Financial", "TWSE", listOf("esun"))
        register(MarketType.TW, "2886", "兆豐金", "Mega Financial", "TWSE", listOf("mega"))
        register(MarketType.TW, "2892", "第一金", "First Financial", "TWSE")
        register(MarketType.TW, "5880", "合庫金", "Taiwan Cooperative", "TWSE")
        register(MarketType.TW, "3711", "日月光投控", "ASE Technology", "TWSE", listOf("ase", "日月光"))
        register(MarketType.TW, "3231", "緯創", "Wistron", "TWSE", listOf("wistron"))
        register(MarketType.TW, "6669", "緯穎", "Wiwynn", "TWSE", listOf("wiwynn"))
        register(MarketType.TW, "2357", "華碩", "ASUS", "TWSE", listOf("asus"))
        register(MarketType.TW, "2379", "瑞昱", "Realtek", "TWSE", listOf("realtek"))
        register(MarketType.TW, "3034", "聯詠", "Novatek", "TWSE", listOf("novatek"))
        register(MarketType.TW, "3008", "大立光", "Largan Precision", "TWSE", listOf("largan"))
        register(MarketType.TW, "2345", "智邦", "Accton", "TWSE", listOf("accton"))
        register(MarketType.TW, "2376", "技嘉", "Gigabyte", "TWSE", listOf("gigabyte"))
        register(MarketType.TW, "2301", "光寶科", "Lite-On", "TWSE", listOf("liteon"))
        register(MarketType.TW, "2603", "長榮", "Evergreen Marine", "TWSE", listOf("evergreen"))
        register(MarketType.TW, "2609", "陽明", "Yang Ming", "TWSE")
        register(MarketType.TW, "2615", "萬海", "Wan Hai", "TWSE")
        register(MarketType.TW, "1216", "統一", "Uni-President", "TWSE")
        register(MarketType.TW, "2002", "中鋼", "China Steel", "TWSE")
        register(MarketType.TW, "6411", "晶焱", "Amazing Microelectronic", "TPEx", listOf("amazing"))
        register(MarketType.TW, "8069", "元太", "E Ink", "TPEx", listOf("eink"))
        register(MarketType.TW, "5274", "信驊", "ASPEED", "TPEx", listOf("aspeed"))
        register(MarketType.TW, "3529", "力旺", "eMemory", "TPEx", listOf("ememory"))
        register(MarketType.TW, "6488", "環球晶", "GlobalWafers", "TPEx", listOf("globalwafers"))
        register(MarketType.TW, "0050", "元大台灣50", "Yuanta Taiwan Top 50 ETF", "TWSE", listOf("台灣50"))
        register(MarketType.TW, "0056", "元大高股息", "Yuanta High Dividend ETF", "TWSE", listOf("高股息"))
        register(MarketType.TW, "006208", "富邦台50", "Fubon FTSE TWSE 50 ETF", "TWSE", listOf("台50"))
        register(MarketType.TW, "00713", "元大台灣高息低波", "Yuanta Taiwan High Div Low Vol", "TWSE", listOf("高息低波"))
        register(MarketType.TW, "00878", "國泰永續高股息", "Cathay ESG High Dividend ETF", "TWSE", listOf("永續高股息"))
        register(MarketType.TW, "00919", "群益台灣精選高息", "Capital TIP Customized High Div", "TWSE", listOf("精選高息"))
        register(MarketType.TW, "00929", "復華台灣科技優息", "Fuh Hwa Taiwan Tech Dividend", "TWSE", listOf("科技優息"))
        register(MarketType.TW, "00940", "元大台灣價值高息", "Yuanta Taiwan Value High Div", "TWSE")
        register(MarketType.TW, "00679B", "元大美債20年", "Yuanta US Treasury 20+ Yr ETF", "TPEx", listOf("美債"))
        register(MarketType.TW, "00757", "統一FANG+", "Uni-President NYSE FANG+ ETF", "TWSE", listOf("fang"))
        register(MarketType.TW, "00830", "國泰費城半導體", "Cathay PHLX Semiconductor ETF", "TWSE", listOf("費半"))

        // --- Popular US Equities & ETFs ---
        register(MarketType.US, "TSLA", "特斯拉", "Tesla, Inc.", "NASDAQ", listOf("tesla"))
        register(MarketType.US, "NVDA", "輝達", "NVIDIA Corporation", "NASDAQ", listOf("nvidia", "英偉達"))
        register(MarketType.US, "MRVL", "邁威爾科技", "Marvell Technology", "NASDAQ", listOf("marvell", "邁威爾"))
        register(MarketType.US, "GLW", "康寧", "Corning Incorporated", "NYSE", listOf("corning"))
        register(MarketType.US, "AAPL", "蘋果", "Apple Inc.", "NASDAQ", listOf("apple"))
        register(MarketType.US, "MSFT", "微軟", "Microsoft Corporation", "NASDAQ", listOf("microsoft"))
        register(MarketType.US, "GOOGL", "Google (Alphabet)", "Alphabet Inc. Class A", "NASDAQ", listOf("google", "alphabet", "谷歌"))
        register(MarketType.US, "GOOG", "Google Class C", "Alphabet Inc. Class C", "NASDAQ", listOf("google", "alphabet"))
        register(MarketType.US, "AMZN", "亞馬遜", "Amazon.com, Inc.", "NASDAQ", listOf("amazon"))
        register(MarketType.US, "META", "Meta (臉書)", "Meta Platforms, Inc.", "NASDAQ", listOf("meta", "facebook", "臉書"))
        register(MarketType.US, "AMD", "超微半導體", "Advanced Micro Devices", "NASDAQ", listOf("amd", "超微"))
        register(MarketType.US, "AVGO", "博通", "Broadcom Inc.", "NASDAQ", listOf("broadcom"))
        register(MarketType.US, "TSM", "台積電 ADR", "Taiwan Semiconductor ADR", "NYSE", listOf("tsmc", "台積電"))
        register(MarketType.US, "INTC", "英特爾", "Intel Corporation", "NASDAQ", listOf("intel"))
        register(MarketType.US, "QCOM", "高通", "QUALCOMM Incorporated", "NASDAQ", listOf("qualcomm"))
        register(MarketType.US, "MU", "美光科技", "Micron Technology", "NASDAQ", listOf("micron", "美光"))
        register(MarketType.US, "ARM", "安謀", "Arm Holdings plc", "NASDAQ", listOf("arm"))
        register(MarketType.US, "ASML", "艾司摩爾", "ASML Holding N.V.", "NASDAQ", listOf("asml"))
        register(MarketType.US, "SMCI", "美超微", "Super Micro Computer", "NASDAQ", listOf("supermicro"))
        register(MarketType.US, "PLTR", "Palantir", "Palantir Technologies", "NASDAQ", listOf("palantir"))
        register(MarketType.US, "NFLX", "網飛", "Netflix, Inc.", "NASDAQ", listOf("netflix"))
        register(MarketType.US, "COST", "好市多", "Costco Wholesale", "NASDAQ", listOf("costco"))
        register(MarketType.US, "BRK-B", "波克夏 B", "Berkshire Hathaway B", "NYSE", listOf("berkshire", "巴菲特", "波克夏"))
        register(MarketType.US, "JPM", "摩根大通", "JPMorgan Chase", "NYSE", listOf("jpmorgan"))
        register(MarketType.US, "V", "Visa", "Visa Inc.", "NYSE", listOf("visa"))
        register(MarketType.US, "LLY", "禮來", "Eli Lilly and Company", "NYSE", listOf("eli lilly"))
        register(MarketType.US, "ORCL", "甲骨文", "Oracle Corporation", "NYSE", listOf("oracle"))
        register(MarketType.US, "CRM", "賽富時", "Salesforce, Inc.", "NYSE", listOf("salesforce"))
        register(MarketType.US, "COIN", "Coinbase", "Coinbase Global", "NASDAQ", listOf("coinbase"))
        register(MarketType.US, "MSTR", "微策略", "Strategy / MicroStrategy", "NASDAQ", listOf("microstrategy"))
        register(MarketType.US, "VOO", "Vanguard 標普500", "Vanguard S&P 500 ETF", "NYSE Arca", listOf("sp500", "標普500"))
        register(MarketType.US, "SPY", "SPDR 標普500", "SPDR S&P 500 ETF Trust", "NYSE Arca", listOf("sp500", "標普500"))
        register(MarketType.US, "QQQ", "納斯達克100 ETF", "Invesco QQQ Trust", "NASDAQ", listOf("nasdaq", "那斯達克"))
        register(MarketType.US, "VT", "Vanguard 全世界股票", "Vanguard Total World Stock ETF", "NYSE Arca", listOf("全世界"))
        register(MarketType.US, "VTI", "Vanguard 全美股市", "Vanguard Total Stock Market", "NYSE Arca", listOf("全美"))
        register(MarketType.US, "SOXX", "iShares 費城半導體", "iShares Semiconductor ETF", "NASDAQ", listOf("半導體", "費半"))
        register(MarketType.US, "SCHD", "嘉信美國高股息", "Schwab US Dividend Equity ETF", "NYSE Arca", listOf("高股息"))
        register(MarketType.US, "TLT", "iShares 20年美債", "iShares 20+ Year Treasury Bond", "NASDAQ", listOf("美債"))
    }
}
