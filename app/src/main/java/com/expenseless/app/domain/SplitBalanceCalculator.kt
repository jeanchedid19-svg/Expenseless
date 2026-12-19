package com.expenseless.app.domain

import com.expenseless.app.data.SplitLedgerEntryEntity
import com.expenseless.app.data.SplitParticipantEntity
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

data class SettlementSuggestion(
    val fromParticipantId: String,
    val toParticipantId: String,
    val amount: Double
)

/**
 * Pure Kotlin split balance & minimal-transfer debt simplification calculator.
 */
object SplitBalanceCalculator {

    fun computeNetBalances(
        participants: List<SplitParticipantEntity>,
        entries: List<SplitLedgerEntryEntity>
    ): Map<String, Double> {
        val activeParticipants = participants.filter { !it.isDeleted }
        if (activeParticipants.isEmpty()) return emptyMap()
        val balances = activeParticipants.associate { it.id to 0.0 }.toMutableMap()

        for (entry in entries.filter { !it.isDeleted && it.amount > 0.0 }) {
            balances[entry.paidByParticipantId] = (balances[entry.paidByParticipantId] ?: 0.0) + entry.amount
            val share = entry.amount / activeParticipants.size.toDouble()
            for (p in activeParticipants) {
                balances[p.id] = (balances[p.id] ?: 0.0) - share
            }
        }
        return balances.mapValues { round2(it.value) }
    }

    fun simplifyDebts(netBalances: Map<String, Double>): List<SettlementSuggestion> {
        val debtors = netBalances.filter { it.value < -0.01 }
            .map { it.key to abs(it.value) }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = netBalances.filter { it.value > 0.01 }
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .toMutableList()

        val suggestions = mutableListOf<SettlementSuggestion>()
        var i = 0
        var j = 0
        while (i < debtors.size && j < creditors.size) {
            val (debtorId, owed) = debtors[i]
            val (creditorId, credit) = creditors[j]
            val transfer = round2(min(owed, credit))
            if (transfer > 0.01) {
                suggestions += SettlementSuggestion(debtorId, creditorId, transfer)
            }
            val newOwed = round2(owed - transfer)
            val newCredit = round2(credit - transfer)
            if (newOwed <= 0.01) i++ else debtors[i] = debtorId to newOwed
            if (newCredit <= 0.01) j++ else creditors[j] = creditorId to newCredit
        }
        return suggestions
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
