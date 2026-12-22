package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.MarketDataRepositoryImpl
import com.example.data.repository.PortfolioRepository

class StockPortfolioApp : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    val marketDataRepository: MarketDataRepository by lazy {
        MarketDataRepositoryImpl.createDefault()
    }

    val portfolioRepository: PortfolioRepository by lazy {
        PortfolioRepository(
            dao = database.portfolioDao(),
            marketDataRepository = marketDataRepository
        )
    }
}
