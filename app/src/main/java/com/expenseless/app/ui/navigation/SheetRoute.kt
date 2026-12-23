package com.expenseless.app.ui.navigation

/**
 * Typed sheet routing contract introduced in v5.0.0 to replace scattered
 * boolean flags in `MainActivity.kt`.
 *
 * Pure Kotlin (zero `android.*` imports) so back-stack transitions are JVM-testable.
 */
sealed interface SheetRoute {
    data class AddTransaction(
        val editingTransactionId: String? = null,
        val autoStartVoice: Boolean = false
    ) : SheetRoute

    data object ScanReceipt : SheetRoute
    data object Settings : SheetRoute
    data object InstallmentHub : SheetRoute
    data object SubscriptionHub : SheetRoute
    data object LoanHub : SheetRoute
    data object NdfHub : SheetRoute
    data object TripHub : SheetRoute
    data object EnvelopeManager : SheetRoute
    data object WhatIfSimulator : SheetRoute
    data object ImpulseLocker : SheetRoute
    data object Mileage : SheetRoute
    data object FxRateTool : SheetRoute
    data object SplitLedger : SheetRoute
    data object SplitQrScanner : SheetRoute
    data object MerchantRules : SheetRoute
    data object ActivityFilter : SheetRoute
    data object StatementImport : SheetRoute
    data class ReconcileAccount(val accountId: String) : SheetRoute
    data object BillCalendar : SheetRoute
    data object SavingsGoals : SheetRoute
    data object OverviewCustomizer : SheetRoute
    data object AnnualReport : SheetRoute
    data object CycleWrapped : SheetRoute
    data object DailySummary : SheetRoute
    data object GeminiAdvisor : SheetRoute
    data object InvestmentAdvisor : SheetRoute
    data object AddStock : SheetRoute
    data object ManageIncome : SheetRoute
    data object IncomeHub : SheetRoute
    data object PaydayRoutine : SheetRoute
    data object ReceiptVault : SheetRoute
    data object DividendCalendar : SheetRoute
    data object DebtPayoffSimulator : SheetRoute
    data object WifiCompanion : SheetRoute
    data object NfcQuickLog : SheetRoute
    data class E2eePairing(val groupId: String, val groupName: String) : SheetRoute
}

/**
 * Immutable back-stack helper for nested modal sheets (e.g., `AddTransaction` -> `ScanReceipt`).
 */
data class SheetStack(
    val entries: List<SheetRoute> = emptyList()
) {
    val current: SheetRoute? get() = entries.lastOrNull()
    val isEmpty: Boolean get() = entries.isEmpty()

    fun push(route: SheetRoute): SheetStack {
        if (entries.lastOrNull() == route) return this
        return SheetStack(entries + route)
    }

    fun replaceTop(route: SheetRoute): SheetStack {
        if (entries.isEmpty()) return SheetStack(listOf(route))
        return SheetStack(entries.dropLast(1) + route)
    }

    fun pop(): SheetStack {
        if (entries.isEmpty()) return this
        return SheetStack(entries.dropLast(1))
    }

    fun clear(): SheetStack = SheetStack(emptyList())

    fun contains(predicate: (SheetRoute) -> Boolean): Boolean = entries.any(predicate)
}
