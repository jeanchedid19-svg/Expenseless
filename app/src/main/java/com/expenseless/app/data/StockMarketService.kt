package com.expenseless.app.data

import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.StockQuoteSnapshot
import com.expenseless.app.domain.StockSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object StockMarketService {

    const val PREF_INVESTMENT_RISK_PROFILE = "pref_investment_risk_profile"
    const val PREF_INVESTMENT_SAFETY_BUFFER = "pref_investment_safety_buffer"
    const val PREF_INVESTMENT_ACCOUNT_TYPE = "pref_investment_account_type"
    const val PREF_FINNHUB_API_KEY = "pref_finnhub_api_key"

    const val DEFAULT_RISK_PROFILE = "BALANCED"
    const val DEFAULT_SAFETY_BUFFER = 300.0
    const val DEFAULT_ACCOUNT_TYPE = "Mixed"

    private const val BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"

    suspend fun searchSymbols(query: String): List<StockSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val encodedQuery = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())
        val urls = listOf(
            "https://query1.finance.yahoo.com/v1/finance/search?q=$encodedQuery&quotesCount=8&newsCount=0",
            "https://query2.finance.yahoo.com/v1/finance/search?q=$encodedQuery&quotesCount=8&newsCount=0"
        )

        for (endpoint in urls) {
            val rawJson = httpGetOrNull(endpoint) ?: continue
            val parsed = StockMarketParser.parseYahooSearchResponse(rawJson)
            if (parsed.isNotEmpty()) {
                return@withContext parsed
            }
        }
        emptyList()
    }

    suspend fun fetchQuote(
        stock: TrackedStockEntity,
        finnhubApiKey: String = ""
    ): StockQuoteSnapshot? = withContext(Dispatchers.IO) {
        val cleanSymbol = stock.symbol.trim().uppercase(Locale.ROOT)
        if (cleanSymbol.isEmpty()) return@withContext null

        val encodedSymbol = URLEncoder.encode(cleanSymbol, Charsets.UTF_8.name())
        val intradayUrls = listOf(
            "https://query1.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=15m&range=1d",
            "https://query2.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=15m&range=1d"
        )
        var bestSnapshot: StockQuoteSnapshot? = null
        for (endpoint in intradayUrls) {
            val raw = httpGetOrNull(endpoint) ?: continue
            val parsed = StockMarketParser.parseYahooChartResponse(raw, cleanSymbol)
            if (parsed != null) {
                bestSnapshot = parsed
                if (parsed.sparklinePoints.size >= 2) {
                    return@withContext parsed
                }
                break
            }
        }

        val multiDayUrls = listOf(
            "https://query1.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=1d&range=5d",
            "https://query2.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=1d&range=5d"
        )
        for (endpoint in multiDayUrls) {
            val raw = httpGetOrNull(endpoint) ?: continue
            val parsed = StockMarketParser.parseYahooChartResponse(raw, cleanSymbol)
            if (parsed != null) {
                return@withContext if (bestSnapshot != null) {
                    bestSnapshot.copy(sparklinePoints = parsed.sparklinePoints)
                } else {
                    parsed
                }
            }
        }

        if (bestSnapshot != null) {
            return@withContext bestSnapshot
        }

        val cleanFinnhub = finnhubApiKey.trim()
        if (cleanFinnhub.isNotEmpty()) {
            val encodedToken = URLEncoder.encode(cleanFinnhub, Charsets.UTF_8.name())
            val finnhubEndpoint = "https://finnhub.io/api/v1/quote?symbol=$encodedSymbol&token=$encodedToken"
            val rawFinnhub = httpGetOrNull(finnhubEndpoint)
            if (rawFinnhub != null) {
                return@withContext StockMarketParser.parseFinnhubQuoteResponse(rawFinnhub, stock)
            }
        }

        null
    }

    suspend fun refreshWatchlist(
        stocks: List<TrackedStockEntity>,
        finnhubApiKey: String = ""
    ): Pair<List<TrackedStockEntity>, Int> = withContext(Dispatchers.IO) {
        if (stocks.isEmpty()) return@withContext emptyList<TrackedStockEntity>() to 0
        var successCount = 0
        val refreshed = coroutineScope {
            stocks.map { stock ->
                async {
                    val snapshot = fetchQuote(stock, finnhubApiKey)
                    if (snapshot != null) {
                        true to StockMarketParser.applyQuoteSnapshot(stock, snapshot)
                    } else {
                        false to stock
                    }
                }
            }.awaitAll()
        }.map { (didSucceed, entity) ->
            if (didSucceed) successCount++
            entity
        }
        refreshed to successCount
    }

    private fun httpGetOrNull(endpoint: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return null
            }
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
