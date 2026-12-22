package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PortfolioDao {

    @Query("SELECT * FROM holdings ORDER BY market ASC, symbol ASC")
    fun observeHoldings(): Flow<List<HoldingEntity>>

    @Query("SELECT * FROM holdings ORDER BY market ASC, symbol ASC")
    suspend fun getHoldingsOnce(): List<HoldingEntity>

    @Query("SELECT COUNT(*) FROM holdings")
    suspend fun getHoldingCount(): Int

    @Upsert
    suspend fun upsertHolding(holding: HoldingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHoldings(holdings: List<HoldingEntity>)

    @Query("DELETE FROM holdings WHERE id = :id")
    suspend fun deleteHoldingById(id: Long)

    @Query("DELETE FROM holdings")
    suspend fun clearAllHoldings()

    @Query("SELECT * FROM cached_quotes")
    fun observeCachedQuotes(): Flow<List<CachedQuoteEntity>>

    @Query("SELECT * FROM cached_quotes")
    suspend fun getCachedQuotesOnce(): List<CachedQuoteEntity>

    @Upsert
    suspend fun upsertQuote(quote: CachedQuoteEntity)

    @Upsert
    suspend fun upsertQuotes(quotes: List<CachedQuoteEntity>)

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: AppSettingsEntity)
}
