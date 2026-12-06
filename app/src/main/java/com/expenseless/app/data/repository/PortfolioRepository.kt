package com.expenseless.app.data.repository

import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.ExpenseDao
import com.expenseless.app.data.StockMarketService
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.domain.PortfolioAnalyticsCalculator
import com.expenseless.app.domain.StockMarketParser
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToLong

class PortfolioRepository(private val dao: ExpenseDao) {

    suspend fun searchStocks(query: String) =
        StockMarketService.searchSymbols(query = query)

    suspend fun addAndFetchTrackedStock(
        symbol: String,
        displayName: String = "",
        exchange: String = "",
        currency: String = "",
        assetType: String = "STOCK",
        finnhubApiKey: String
    ): Pair<TrackedStockEntity, Boolean> {
        val cleanSymbol = symbol.trim().uppercase(Locale.ROOT)
        val resolvedCurrency = currency.trim().uppercase(Locale.ROOT)
            .ifBlank { StockMarketParser.inferCurrencyForSymbol(cleanSymbol) }
        val resolvedName = displayName.trim().ifBlank { cleanSymbol }
        val existing = dao.getTrackedStockBySymbolOnce(cleanSymbol)
        val baseEntity = existing ?: TrackedStockEntity(
            symbol = cleanSymbol,
            displayName = resolvedName,
            exchange = exchange.trim(),
            currency = resolvedCurrency,
            assetType = assetType.trim().ifBlank { "STOCK" },
            addedAtEpochMs = System.currentTimeMillis()
        )
        dao.insertTrackedStock(baseEntity)
        val snapshot = StockMarketService.fetchQuote(baseEntity, finnhubApiKey)
        return if (snapshot != null) {
            val updated = StockMarketParser.applyQuoteSnapshot(baseEntity, snapshot)
            dao.insertTrackedStock(updated)
            updated to true
        } else {
            baseEntity to false
        }
    }

    suspend fun updateHolding(
        symbol: String,
        sharesOwned: Double,
        averageBuyPrice: Double,
        holdingAccountId: String?
    ) {
        dao.updateTrackedStockHolding(
            symbol = symbol,
            sharesOwned = sharesOwned.coerceAtLeast(0.0),
            averageBuyPrice = averageBuyPrice.coerceAtLeast(0.0),
            holdingAccountId = holdingAccountId?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun updateTargetAllocation(symbol: String, targetAllocationPercent: Double?) {
        val sanitized = targetAllocationPercent?.coerceIn(0.0, 100.0)
        dao.updateTrackedStockTargetAllocation(symbol, sanitized)
    }

    suspend fun removeTrackedStock(symbol: String) {
        dao.deleteTrackedStockBySymbol(symbol)
    }

    suspend fun refreshAll(finnhubApiKey: String): Pair<Int, Int> {
        val currentStocks = dao.getAllTrackedStocksOnce()
        if (currentStocks.isEmpty()) return 0 to 0
        val (updatedList, successCount) = StockMarketService.refreshWatchlist(
            stocks = currentStocks,
            finnhubApiKey = finnhubApiKey
        )
        if (successCount > 0) {
            dao.insertTrackedStocks(updatedList)
        }
        return successCount to currentStocks.size
    }

    /**
     * Atomically executes a 1-Tap DCA contribution:
     * 1) Deducts [amount] from [fromAccountId]
     * 2) Credits [toAccountId] and inserts an INVESTMENT_CONTRIBUTION [AccountTransferEntity]
     * 3) Updates [symbol]'s sharesOwned & weighted-average PRU in [TrackedStockEntity]
     */
    suspend fun executeDcaContribution(
        fromAccountId: String,
        toAccountId: String,
        symbol: String,
        amount: Double,
        executionPrice: Double,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ): Result<AccountTransferEntity> {
        val cleanAmount = ((amount * 100.0).roundToLong() / 100.0)
        if (cleanAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("DCA amount must be greater than zero"))
        }
        val stock = dao.getTrackedStockBySymbolOnce(symbol)
            ?: return Result.failure(IllegalArgumentException("Stock $symbol not found"))
        val effectivePrice = when {
            executionPrice > 0.0 -> executionPrice
            stock.lastPrice > 0.0 -> stock.lastPrice
            stock.averageBuyPrice > 0.0 -> stock.averageBuyPrice
            else -> return Result.failure(IllegalArgumentException("No valid share price for $symbol"))
        }
        val sharesAdded = cleanAmount / effectivePrice
        val (newShares, newPru) = PortfolioAnalyticsCalculator.computeWeightedPru(
            existingShares = stock.sharesOwned,
            existingAveragePrice = stock.averageBuyPrice,
            addedShares = sharesAdded,
            executionPrice = effectivePrice
        )
        val resolvedNote = note.trim().ifBlank {
            "DCA ${stock.symbol}: +${String.format(Locale.US, "%.4f", sharesAdded)} sh @ ${String.format(Locale.US, "%.2f", effectivePrice)}"
        }
        val transfer = AccountTransferEntity(
            dateEpochDay = date.toEpochDay(),
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = cleanAmount,
            note = resolvedNote,
            kind = "INVESTMENT_CONTRIBUTION"
        )
        val resolvedHoldingAccount = stock.holdingAccountId ?: toAccountId.takeIf { it.isNotBlank() }
        dao.executeDcaContributionTx(
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            transfer = transfer,
            symbol = stock.symbol,
            newSharesOwned = newShares,
            newAverageBuyPrice = newPru,
            holdingAccountId = resolvedHoldingAccount
        )
        return Result.success(transfer)
    }
}
