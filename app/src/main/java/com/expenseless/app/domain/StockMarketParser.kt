package com.expenseless.app.domain

import com.expenseless.app.data.TrackedStockEntity
import java.util.Locale
import kotlin.math.roundToInt

data class StockSearchResult(
    val symbol: String,
    val displayName: String,
    val exchange: String,
    val currency: String,
    val assetType: String
)

data class StockQuoteSnapshot(
    val symbol: String,
    val displayName: String,
    val exchange: String,
    val currency: String,
    val assetType: String,
    val lastPrice: Double,
    val previousClose: Double,
    val changeAmount: Double,
    val changePercent: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val sparklinePoints: List<Double>,
    val fetchedAtEpochMs: Long
)

object StockMarketParser {

    val popularPresets: List<StockSearchResult> = listOf(
        StockSearchResult("AAPL", "Apple Inc.", "NASDAQ", "USD", "STOCK"),
        StockSearchResult("NVDA", "NVIDIA Corporation", "NASDAQ", "USD", "STOCK"),
        StockSearchResult("MSFT", "Microsoft Corporation", "NASDAQ", "USD", "STOCK"),
        StockSearchResult("AMZN", "Amazon.com, Inc.", "NASDAQ", "USD", "STOCK"),
        StockSearchResult("CW8.PA", "Amundi MSCI World UCITS ETF", "Euronext Paris", "EUR", "ETF"),
        StockSearchResult("MC.PA", "LVMH Moet Hennessy", "Euronext Paris", "EUR", "STOCK"),
        StockSearchResult("AIR.PA", "Airbus SE", "Euronext Paris", "EUR", "STOCK"),
        StockSearchResult("SPY", "SPDR S&P 500 ETF Trust", "NYSE Arca", "USD", "ETF")
    )

    private val euroExchangeSuffixes = setOf("PA", "DE", "AS", "MI", "MC", "BR", "VI", "LS", "HE")

    fun inferCurrencyForSymbol(symbol: String): String {
        val clean = symbol.trim().uppercase(Locale.ROOT)
        val dotIndex = clean.lastIndexOf('.')
        if (dotIndex != -1 && dotIndex < clean.lastIndex) {
            val suffix = clean.substring(dotIndex + 1)
            return when {
                suffix in euroExchangeSuffixes -> "EUR"
                suffix == "L" -> "GBP"
                suffix == "SW" -> "CHF"
                suffix == "TO" || suffix == "V" -> "CAD"
                suffix == "T" -> "JPY"
                else -> "USD"
            }
        }
        return "USD"
    }

    fun formatPriceWithCurrency(price: Double, currency: String): String {
        val cleanCurr = currency.trim().uppercase(Locale.ROOT)
        val formattedNumber = String.format(Locale.US, "%.2f", price)
        return when (cleanCurr) {
            "EUR", "€" -> "$formattedNumber €"
            "USD", "$" -> "$$formattedNumber"
            "GBP", "£" -> "£$formattedNumber"
            "JPY", "¥" -> "¥${String.format(Locale.US, "%.0f", price)}"
            "" -> formattedNumber
            else -> "$formattedNumber $cleanCurr"
        }
    }

    fun encodeSparklineCsv(points: List<Double>): String {
        return downsamplePoints(points.filter { it.isFinite() && it > 0.0 }, 24)
            .joinToString(",") { String.format(Locale.US, "%.4f", it) }
    }

    fun parseSparklineCsv(csv: String): List<Double> {
        if (csv.isBlank()) return emptyList()
        return csv.split(',')
            .mapNotNull { it.trim().toDoubleOrNull() }
            .filter { it.isFinite() && it > 0.0 }
    }

    fun parseYahooSearchResponse(rawJson: String): List<StockSearchResult> {
        val root = parseJsonObjectOrNull(rawJson) ?: return emptyList()
        val quotes = (root["quotes"] as? List<*>) ?: return emptyList()
        val results = mutableListOf<StockSearchResult>()
        val seen = mutableSetOf<String>()

        for (item in quotes) {
            val obj = item as? Map<*, *> ?: continue
            val symbol = (obj["symbol"] as? String)?.trim()?.uppercase(Locale.ROOT).orEmpty()
            if (symbol.isEmpty() || !seen.add(symbol)) continue

            val rawName = (obj["shortname"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: (obj["longname"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: symbol
            val exchange = (obj["exchDisp"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: (obj["exchange"] as? String)?.trim().orEmpty()
            val assetType = normalizeAssetType((obj["quoteType"] as? String).orEmpty())
            val currency = inferCurrencyForSymbol(symbol)

            results.add(
                StockSearchResult(
                    symbol = symbol,
                    displayName = rawName,
                    exchange = exchange,
                    currency = currency,
                    assetType = assetType
                )
            )
            if (results.size >= 8) break
        }
        return results
    }

    fun parseYahooChartResponse(
        rawJson: String,
        fallbackSymbol: String,
        fetchedAtEpochMs: Long = System.currentTimeMillis()
    ): StockQuoteSnapshot? {
        val root = parseJsonObjectOrNull(rawJson) ?: return null
        val chart = root["chart"] as? Map<*, *> ?: return null
        val resultList = chart["result"] as? List<*> ?: return null
        val firstResult = resultList.firstOrNull() as? Map<*, *> ?: return null
        val meta = firstResult["meta"] as? Map<*, *> ?: return null

        val symbol = (meta["symbol"] as? String)?.trim()?.uppercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: fallbackSymbol.trim().uppercase(Locale.ROOT)
        if (symbol.isEmpty()) return null

        val displayName = (meta["longName"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: (meta["shortName"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: symbol
        val exchange = (meta["fullExchangeName"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: (meta["exchangeName"] as? String)?.trim().orEmpty()
        val currency = (meta["currency"] as? String)?.trim()?.uppercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: inferCurrencyForSymbol(symbol)
        val assetType = normalizeAssetType((meta["instrumentType"] as? String).orEmpty())

        val indicators = firstResult["indicators"] as? Map<*, *>
        val quoteList = indicators?.get("quote") as? List<*>
        val firstQuote = quoteList?.firstOrNull() as? Map<*, *>

        val validCloses = extractFinitePositiveNumbers(firstQuote?.get("close") as? List<*>)
        val validHighs = extractFinitePositiveNumbers(firstQuote?.get("high") as? List<*>)
        val validLows = extractFinitePositiveNumbers(firstQuote?.get("low") as? List<*>)

        val lastPrice = positiveDoubleOrNull(meta["regularMarketPrice"])
            ?: validCloses.lastOrNull()
            ?: return null
        val previousClose = positiveDoubleOrNull(meta["chartPreviousClose"])
            ?: positiveDoubleOrNull(meta["previousClose"])
            ?: validCloses.firstOrNull()
            ?: lastPrice

        val changeAmount = lastPrice - previousClose
        val changePercent = if (previousClose > 0.0) (changeAmount / previousClose) * 100.0 else 0.0
        val dayHigh = positiveDoubleOrNull(meta["regularMarketDayHigh"])
            ?: validHighs.maxOrNull()
            ?: maxOf(lastPrice, previousClose)
        val dayLow = positiveDoubleOrNull(meta["regularMarketDayLow"])
            ?: validLows.minOrNull()
            ?: minOf(lastPrice, previousClose)

        val sparklinePoints = when {
            validCloses.size >= 2 -> downsamplePoints(validCloses, 24)
            previousClose > 0.0 -> listOf(previousClose, lastPrice)
            else -> listOf(lastPrice)
        }

        return StockQuoteSnapshot(
            symbol = symbol,
            displayName = displayName,
            exchange = exchange,
            currency = currency,
            assetType = assetType,
            lastPrice = lastPrice,
            previousClose = previousClose,
            changeAmount = changeAmount,
            changePercent = changePercent,
            dayHigh = dayHigh,
            dayLow = dayLow,
            sparklinePoints = sparklinePoints,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    }

    fun parseFinnhubQuoteResponse(
        rawJson: String,
        existing: TrackedStockEntity,
        fetchedAtEpochMs: Long = System.currentTimeMillis()
    ): StockQuoteSnapshot? {
        val root = parseJsonObjectOrNull(rawJson) ?: return null
        val currentPrice = positiveDoubleOrNull(root["c"]) ?: return null
        val previousClose = positiveDoubleOrNull(root["pc"]) ?: existing.previousClose.takeIf { it > 0.0 } ?: currentPrice
        val changeAmount = finiteDoubleOrNull(root["d"]) ?: (currentPrice - previousClose)
        val changePercent = finiteDoubleOrNull(root["dp"])
            ?: if (previousClose > 0.0) (changeAmount / previousClose) * 100.0 else 0.0
        val dayHigh = positiveDoubleOrNull(root["h"]) ?: maxOf(currentPrice, previousClose)
        val dayLow = positiveDoubleOrNull(root["l"]) ?: minOf(currentPrice, previousClose)

        val existingSparkline = parseSparklineCsv(existing.sparklineCsv)
        val sparklinePoints = when {
            existingSparkline.size >= 2 -> downsamplePoints(existingSparkline.dropLast(1) + currentPrice, 24)
            previousClose > 0.0 -> listOf(previousClose, currentPrice)
            else -> listOf(currentPrice)
        }

        return StockQuoteSnapshot(
            symbol = existing.symbol,
            displayName = existing.displayName,
            exchange = existing.exchange,
            currency = existing.currency.ifBlank { inferCurrencyForSymbol(existing.symbol) },
            assetType = existing.assetType,
            lastPrice = currentPrice,
            previousClose = previousClose,
            changeAmount = changeAmount,
            changePercent = changePercent,
            dayHigh = dayHigh,
            dayLow = dayLow,
            sparklinePoints = sparklinePoints,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    }

    fun applyQuoteSnapshot(existing: TrackedStockEntity, quote: StockQuoteSnapshot): TrackedStockEntity {
        val resolvedName = if (quote.displayName.isNotBlank() && quote.displayName != quote.symbol) {
            quote.displayName
        } else {
            existing.displayName.ifBlank { quote.symbol }
        }
        return existing.copy(
            symbol = quote.symbol.uppercase(Locale.ROOT),
            displayName = resolvedName,
            exchange = quote.exchange.ifBlank { existing.exchange },
            currency = quote.currency.ifBlank { existing.currency },
            assetType = quote.assetType.ifBlank { existing.assetType },
            lastPrice = quote.lastPrice,
            previousClose = quote.previousClose,
            changeAmount = quote.changeAmount,
            changePercent = quote.changePercent,
            dayHigh = quote.dayHigh,
            dayLow = quote.dayLow,
            sparklineCsv = encodeSparklineCsv(quote.sparklinePoints),
            lastUpdatedEpochMs = quote.fetchedAtEpochMs
        )
    }

    private fun normalizeAssetType(rawType: String): String {
        return when (rawType.trim().uppercase(Locale.ROOT)) {
            "ETF" -> "ETF"
            "INDEX" -> "INDEX"
            else -> "STOCK"
        }
    }

    private fun extractFinitePositiveNumbers(rawList: List<*>?): List<Double> {
        if (rawList == null) return emptyList()
        return rawList.mapNotNull { positiveDoubleOrNull(it) }
    }

    private fun finiteDoubleOrNull(value: Any?): Double? {
        val number = (value as? Number)?.toDouble() ?: return null
        return if (number.isFinite()) number else null
    }

    private fun positiveDoubleOrNull(value: Any?): Double? {
        val number = finiteDoubleOrNull(value) ?: return null
        return if (number > 0.0) number else null
    }

    private fun downsamplePoints(points: List<Double>, maxPoints: Int): List<Double> {
        if (points.size <= maxPoints || maxPoints < 2) return points
        val sampled = mutableListOf<Double>()
        val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = (i * step).roundToInt().coerceIn(0, points.lastIndex)
            sampled.add(points[idx])
        }
        return sampled
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseJsonObjectOrNull(rawJson: String): Map<String, Any?>? {
        if (rawJson.isBlank()) return null
        return try {
            MinimalJsonParser(rawJson).parseTopObject()
        } catch (_: Exception) {
            null
        }
    }

    private class MinimalJsonParser(private val text: String) {
        private var pos = 0

        fun parseTopObject(): Map<String, Any?>? {
            skipWhitespace()
            if (pos >= text.length || text[pos] != '{') return null
            return parseObject()
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) throw IllegalStateException("Unexpected EOF")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return map
            }
            while (pos < text.length) {
                skipWhitespace()
                if (pos >= text.length || text[pos] != '"') throw IllegalStateException("Expected key")
                val key = parseString()
                skipWhitespace()
                if (pos >= text.length || text[pos] != ':') throw IllegalStateException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') {
                    pos++
                } else if (pos < text.length && text[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalStateException("Expected ',' or '}'")
                }
            }
            throw IllegalStateException("Unclosed object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return list
            }
            while (pos < text.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') {
                    pos++
                } else if (pos < text.length && text[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalStateException("Expected ',' or ']'")
                }
            }
            throw IllegalStateException("Unclosed array")
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalStateException("Bad escape")
                        when (val esc = text[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) throw IllegalStateException("Bad unicode")
                                val code = text.substring(pos, pos + 4).toInt(16)
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalStateException("Unclosed string")
        }

        private fun parseBoolean(): Boolean {
            return if (text.startsWith("true", pos)) {
                pos += 4
                true
            } else if (text.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalStateException("Invalid boolean")
            }
        }

        private fun parseNull(): Any? {
            if (text.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalStateException("Invalid null")
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < text.length) {
                val c = text[pos]
                if (c.isDigit() || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) throw IllegalStateException("Expected number")
            return text.substring(start, pos).toDouble()
        }

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) {
                pos++
            }
        }
    }
}
