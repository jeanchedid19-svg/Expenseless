package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate
import java.util.Locale

sealed interface LedgerTool {
    data class SumByMerchant(
        val query: String,
        val startEpochDay: Long? = null,
        val endEpochDay: Long? = null
    ) : LedgerTool

    data class CompareCategory(
        val categoryQuery: String,
        val currentStart: Long,
        val currentEnd: Long,
        val priorStart: Long,
        val priorEnd: Long
    ) : LedgerTool

    data class TopMerchants(
        val startEpochDay: Long,
        val endEpochDay: Long,
        val limit: Int = 5
    ) : LedgerTool

    data class LargestTransactions(
        val startEpochDay: Long,
        val endEpochDay: Long,
        val limit: Int = 5
    ) : LedgerTool

    data class SpendingVelocity(
        val cycleStart: Long,
        val cycleEnd: Long,
        val monthlyBudget: Double,
        val todayEpochDay: Long
    ) : LedgerTool
}

data class MerchantSumResult(
    val query: String,
    val count: Int,
    val total: Double,
    val average: Double,
    val min: Double,
    val max: Double,
    val samples: List<TransactionEntity>
)

data class CategoryComparisonResult(
    val categoryName: String,
    val currentTotal: Double,
    val priorTotal: Double,
    val deltaAmount: Double,
    val deltaPercent: Double
)

data class MerchantRankItem(
    val merchant: String,
    val count: Int,
    val total: Double
)

data class VelocityResult(
    val spentToDate: Double,
    val daysElapsed: Int,
    val daysRemaining: Int,
    val burnPerDay: Double,
    val projectedCycleEnd: Double,
    val safeDailyAllowance: Double
)

data class LedgerToolResult(
    val toolName: String,
    val summaryText: String,
    val markdownTable: String
)

/**
 * Pure Kotlin read-only ledger query & grounding engine for "Ask My Ledger" tools.
 * Zero `android.*` imports — eliminates arithmetic hallucination before optional Gemini calls.
 */
object LedgerQueryEngine {

    fun sumByMerchant(
        transactions: List<TransactionEntity>,
        query: String,
        startEpochDay: Long? = null,
        endEpochDay: Long? = null
    ): MerchantSumResult {
        val needle = query.trim().lowercase(Locale.ROOT)
        val matched = transactions.filter { tx ->
            if (tx.amount <= 0.0 || tx.isNdf) return@filter false
            if (startEpochDay != null && tx.dateEpochDay < startEpochDay) return@filter false
            if (endEpochDay != null && tx.dateEpochDay > endEpochDay) return@filter false
            needle.isNotEmpty() && (
                tx.place.lowercase(Locale.ROOT).contains(needle) ||
                    tx.comments.lowercase(Locale.ROOT).contains(needle)
                )
        }
        val total = matched.sumOf { it.amount }
        val avg = if (matched.isNotEmpty()) total / matched.size else 0.0
        val min = matched.minOfOrNull { it.amount } ?: 0.0
        val max = matched.maxOfOrNull { it.amount } ?: 0.0
        return MerchantSumResult(
            query = query.trim(),
            count = matched.size,
            total = total,
            average = avg,
            min = min,
            max = max,
            samples = matched.sortedByDescending { it.dateEpochDay }.take(5)
        )
    }

    fun compareCategory(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        categoryQuery: String,
        currentStart: Long,
        currentEnd: Long,
        priorStart: Long,
        priorEnd: Long
    ): CategoryComparisonResult {
        val needle = categoryQuery.trim().lowercase(Locale.ROOT)
        val cat = categories.firstOrNull {
            it.id.equals(categoryQuery, ignoreCase = true) ||
                it.name.lowercase(Locale.ROOT).contains(needle)
        }
        val matchingCatIds = if (cat != null) setOf(cat.id) else {
            categories.filter { it.name.lowercase(Locale.ROOT).contains(needle) }.map { it.id }.toSet()
        }
        val currentTotal = transactions
            .filter {
                !it.isNdf && it.amount > 0.0 &&
                    it.dateEpochDay in currentStart..currentEnd &&
                    (matchingCatIds.isEmpty() || it.categoryId in matchingCatIds)
            }
            .sumOf { it.amount }
        val priorTotal = transactions
            .filter {
                !it.isNdf && it.amount > 0.0 &&
                    it.dateEpochDay in priorStart..priorEnd &&
                    (matchingCatIds.isEmpty() || it.categoryId in matchingCatIds)
            }
            .sumOf { it.amount }
        val delta = currentTotal - priorTotal
        val deltaPct = if (priorTotal > 0.0) (delta / priorTotal) * 100.0 else if (currentTotal > 0.0) 100.0 else 0.0
        return CategoryComparisonResult(
            categoryName = cat?.name ?: categoryQuery.ifBlank { "All" },
            currentTotal = currentTotal,
            priorTotal = priorTotal,
            deltaAmount = delta,
            deltaPercent = deltaPct
        )
    }

    fun topMerchants(
        transactions: List<TransactionEntity>,
        startEpochDay: Long,
        endEpochDay: Long,
        limit: Int = 5
    ): List<MerchantRankItem> {
        return transactions
            .filter { !it.isNdf && it.amount > 0.0 && it.dateEpochDay in startEpochDay..endEpochDay && it.place.isNotBlank() }
            .groupBy { it.place.trim() }
            .map { (merchant, list) ->
                MerchantRankItem(
                    merchant = merchant,
                    count = list.size,
                    total = list.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.total }
            .take(limit.coerceAtLeast(1))
    }

    fun largestTransactions(
        transactions: List<TransactionEntity>,
        startEpochDay: Long,
        endEpochDay: Long,
        limit: Int = 5
    ): List<TransactionEntity> {
        return transactions
            .filter { !it.isNdf && it.amount > 0.0 && it.dateEpochDay in startEpochDay..endEpochDay }
            .sortedByDescending { it.amount }
            .take(limit.coerceAtLeast(1))
    }

    fun spendingVelocity(
        transactions: List<TransactionEntity>,
        cycleStart: Long,
        cycleEnd: Long,
        monthlyBudget: Double,
        todayEpochDay: Long
    ): VelocityResult {
        val spent = transactions
            .filter { !it.isNdf && it.amount > 0.0 && it.dateEpochDay in cycleStart..cycleEnd }
            .sumOf { it.amount }
        val totalDays = (cycleEnd - cycleStart + 1).coerceAtLeast(1).toInt()
        val elapsed = (todayEpochDay - cycleStart + 1).coerceIn(1, totalDays.toLong()).toInt()
        val remaining = (cycleEnd - todayEpochDay).coerceAtLeast(0L).toInt()
        val burnPerDay = spent / elapsed
        val projected = burnPerDay * totalDays
        val safeDaily = if (remaining > 0) ((monthlyBudget - spent) / remaining).coerceAtLeast(0.0) else 0.0
        return VelocityResult(
            spentToDate = spent,
            daysElapsed = elapsed,
            daysRemaining = remaining,
            burnPerDay = burnPerDay,
            projectedCycleEnd = projected,
            safeDailyAllowance = safeDaily
        )
    }

    fun executeTool(
        tool: LedgerTool,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        currencySymbol: String = "€"
    ): LedgerToolResult {
        return when (tool) {
            is LedgerTool.SumByMerchant -> {
                val res = sumByMerchant(transactions, tool.query, tool.startEpochDay, tool.endEpochDay)
                val summary = if (res.count == 0) {
                    "No non-NDF expenses matched '${res.query}'."
                } else {
                    "${res.query}: ${fmt(res.total, currencySymbol)} across ${res.count} expense(s) (avg ${fmt(res.average, currencySymbol)}, max ${fmt(res.max, currencySymbol)})."
                }
                val rows = res.samples.joinToString("\n") {
                    "- ${LocalDate.ofEpochDay(it.dateEpochDay)} · ${it.place}: ${fmt(it.amount, currencySymbol)}"
                }
                LedgerToolResult("SumByMerchant", summary, rows)
            }
            is LedgerTool.CompareCategory -> {
                val res = compareCategory(transactions, categories, tool.categoryQuery, tool.currentStart, tool.currentEnd, tool.priorStart, tool.priorEnd)
                val sign = if (res.deltaAmount >= 0.0) "+" else ""
                val summary = "${res.categoryName}: ${fmt(res.currentTotal, currencySymbol)} vs ${fmt(res.priorTotal, currencySymbol)} prior (${sign}${fmt(res.deltaAmount, currencySymbol)}, ${sign}${String.format(Locale.US, "%.0f", res.deltaPercent)}%)."
                LedgerToolResult("CompareCategory", summary, summary)
            }
            is LedgerTool.TopMerchants -> {
                val items = topMerchants(transactions, tool.startEpochDay, tool.endEpochDay, tool.limit)
                val summary = if (items.isEmpty()) "No expenses in selected window." else "Top merchant: ${items.first().merchant} (${fmt(items.first().total, currencySymbol)})."
                val rows = items.mapIndexed { i, it -> "${i + 1}. ${it.merchant} — ${fmt(it.total, currencySymbol)} (${it.count}x)" }.joinToString("\n")
                LedgerToolResult("TopMerchants", summary, rows)
            }
            is LedgerTool.LargestTransactions -> {
                val items = largestTransactions(transactions, tool.startEpochDay, tool.endEpochDay, tool.limit)
                val summary = if (items.isEmpty()) "No expenses in selected window." else "Largest spend: ${items.first().place} (${fmt(items.first().amount, currencySymbol)})."
                val rows = items.mapIndexed { i, it -> "${i + 1}. ${LocalDate.ofEpochDay(it.dateEpochDay)} · ${it.place} — ${fmt(it.amount, currencySymbol)}" }.joinToString("\n")
                LedgerToolResult("LargestTransactions", summary, rows)
            }
            is LedgerTool.SpendingVelocity -> {
                val v = spendingVelocity(transactions, tool.cycleStart, tool.cycleEnd, tool.monthlyBudget, tool.todayEpochDay)
                val summary = "Burn ${fmt(v.burnPerDay, currencySymbol)}/day → projected ${fmt(v.projectedCycleEnd, currencySymbol)} cycle end (safe ${fmt(v.safeDailyAllowance, currencySymbol)}/day left, ${v.daysRemaining}d left)."
                LedgerToolResult("SpendingVelocity", summary, summary)
            }
        }
    }

    fun answerOfflineQuestion(
        question: String,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        cycleStart: Long,
        cycleEnd: Long,
        monthlyBudget: Double,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        currencySymbol: String = "€"
    ): LedgerToolResult {
        val q = question.trim().lowercase(Locale.ROOT)
        return when {
            q.contains("top") || q.contains("most") || q.contains("merchant") || q.contains("plus cher") ->
                executeTool(LedgerTool.TopMerchants(cycleStart, cycleEnd, 5), transactions, categories, currencySymbol)
            q.contains("largest") || q.contains("biggest") || q.contains("grosses") ->
                executeTool(LedgerTool.LargestTransactions(cycleStart, cycleEnd, 5), transactions, categories, currencySymbol)
            q.contains("velocity") || q.contains("pace") || q.contains("burn") || q.contains("rythme") ->
                executeTool(LedgerTool.SpendingVelocity(cycleStart, cycleEnd, monthlyBudget, todayEpochDay), transactions, categories, currencySymbol)
            q.contains("compare") || q.contains("vs") -> {
                val len = (cycleEnd - cycleStart + 1).coerceAtLeast(1L)
                val catName = categories.firstOrNull { q.contains(it.name.lowercase(Locale.ROOT)) }?.name.orEmpty()
                executeTool(
                    LedgerTool.CompareCategory(catName, cycleStart, cycleEnd, cycleStart - len, cycleStart - 1),
                    transactions,
                    categories,
                    currencySymbol
                )
            }
            else -> {
                val token = q.split(" ").filter { it.length >= 3 && it !in setOf("how", "much", "did", "spend", "spent", "combien", "sur", "the", "this", "cycle") }.lastOrNull().orEmpty()
                if (token.isNotEmpty()) {
                    executeTool(LedgerTool.SumByMerchant(token, cycleStart - 90, cycleEnd), transactions, categories, currencySymbol)
                } else {
                    executeTool(LedgerTool.SpendingVelocity(cycleStart, cycleEnd, monthlyBudget, todayEpochDay), transactions, categories, currencySymbol)
                }
            }
        }
    }

    private fun fmt(value: Double, symbol: String): String =
        String.format(Locale.US, "%.2f %s", value, symbol)
}
