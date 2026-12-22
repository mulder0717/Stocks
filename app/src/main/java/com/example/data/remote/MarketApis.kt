package com.example.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol", encoded = true) symbol: String,
        @Query("range") range: String = "1d",
        @Query("interval") interval: String = "15m"
    ): YahooChartResponse

    @GET("v1/finance/search")
    suspend fun searchSymbols(
        @Query("q") query: String,
        @Query("quotesCount") quotesCount: Int = 10,
        @Query("newsCount") newsCount: Int = 0
    ): YahooSearchResponse
}

data class YahooSearchResponse(
    @SerializedName("quotes") val quotes: List<YahooSearchQuote>? = null
)

data class YahooSearchQuote(
    @SerializedName("symbol") val symbol: String? = null,
    @SerializedName("shortname") val shortName: String? = null,
    @SerializedName("longname") val longName: String? = null,
    @SerializedName("exchange") val exchange: String? = null,
    @SerializedName("exchDisp") val exchangeDisplay: String? = null,
    @SerializedName("quoteType") val quoteType: String? = null
)

interface TwseOpenApi {
    @GET("v1/exchangeReport/STOCK_DAY_AVG_ALL")
    suspend fun getAllListedStocks(): List<TwseStockEntry>
}

data class TwseStockEntry(
    @SerializedName("Code") val code: String? = null,
    @SerializedName("Name") val name: String? = null
)

interface TpexOpenApi {
    @GET("openapi/v1/tpex_mainboard_quotes")
    suspend fun getAllOtcStocks(): List<TpexStockEntry>
}

data class TpexStockEntry(
    @SerializedName("SecuritiesCompanyCode") val code: String? = null,
    @SerializedName("CompanyName") val name: String? = null
)

data class YahooChartResponse(
    @SerializedName("chart") val chart: YahooChartBody? = null
)

data class YahooChartBody(
    @SerializedName("result") val result: List<YahooChartResult>? = null,
    @SerializedName("error") val error: YahooChartError? = null
)

data class YahooChartError(
    @SerializedName("code") val code: String? = null,
    @SerializedName("description") val description: String? = null
)

data class YahooChartResult(
    @SerializedName("meta") val meta: YahooChartMeta? = null,
    @SerializedName("indicators") val indicators: YahooIndicators? = null
)

data class YahooChartMeta(
    @SerializedName("symbol") val symbol: String? = null,
    @SerializedName("currency") val currency: String? = null,
    @SerializedName("regularMarketPrice") val regularMarketPrice: Double? = null,
    @SerializedName("previousClose") val previousClose: Double? = null,
    @SerializedName("chartPreviousClose") val chartPreviousClose: Double? = null,
    @SerializedName("regularMarketTime") val regularMarketTime: Long? = null
)

data class YahooIndicators(
    @SerializedName("quote") val quote: List<YahooQuoteIndicator>? = null
)

data class YahooQuoteIndicator(
    @SerializedName("close") val close: List<Double?>? = null
)

interface FinnhubApi {
    @GET("quote")
    suspend fun getQuote(
        @Query("symbol") symbol: String,
        @Query("token") apiKey: String
    ): FinnhubQuoteResponse
}

data class FinnhubQuoteResponse(
    @SerializedName("c") val currentPrice: Double? = null,
    @SerializedName("pc") val previousClose: Double? = null,
    @SerializedName("d") val change: Double? = null,
    @SerializedName("dp") val percentChange: Double? = null,
    @SerializedName("t") val timestamp: Long? = null
)

interface TwelveDataApi {
    @GET("quote")
    suspend fun getQuote(
        @Query("symbol") symbol: String,
        @Query("apikey") apiKey: String
    ): TwelveDataQuoteResponse

    @GET("exchange_rate")
    suspend fun getExchangeRate(
        @Query("symbol") symbol: String = "USD/TWD",
        @Query("apikey") apiKey: String
    ): TwelveDataFxResponse
}

data class TwelveDataQuoteResponse(
    @SerializedName("symbol") val symbol: String? = null,
    @SerializedName("close") val close: String? = null,
    @SerializedName("previous_close") val previousClose: String? = null,
    @SerializedName("currency") val currency: String? = null,
    @SerializedName("code") val errorCode: Int? = null,
    @SerializedName("message") val message: String? = null
)

data class TwelveDataFxResponse(
    @SerializedName("symbol") val symbol: String? = null,
    @SerializedName("rate") val rate: Double? = null,
    @SerializedName("code") val errorCode: Int? = null
)
