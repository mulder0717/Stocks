package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "holdings",
    indices = [Index(value = ["market", "symbol"])]
)
data class HoldingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val name: String,
    val market: String, // "TW" or "US"
    val shares: Double,
    val avgCost: Double, // Native currency: TWD for TW, USD for US
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_quotes")
data class CachedQuoteEntity(
    @PrimaryKey val cacheKey: String, // e.g., "TW:2317", "US:TSLA", "FX:USDTWD"
    val currentPrice: Double,
    val previousClose: Double,
    val currency: String,
    val source: String,
    val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val displayCurrency: String = "TWD", // "TWD" or "USD"
    val manualUsdTwdRate: Double = 32.5,
    val useManualFxRate: Boolean = false,
    val autoRefreshEnabled: Boolean = true,
    val autoRefreshIntervalSec: Int = 60,
    val quoteProvider: String = "YAHOO", // "YAHOO", "FINNHUB", "TWELVE_DATA"
    val finnhubApiKey: String = "",
    val twelveDataApiKey: String = "",
    val hideAmounts: Boolean = false,
    val donutMode: String = "MARKET_VALUE" // "MARKET_VALUE" or "COST"
)
