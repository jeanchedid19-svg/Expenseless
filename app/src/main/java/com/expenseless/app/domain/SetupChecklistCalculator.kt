package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeSourceEntity

enum class SetupChecklistItemKey {
    PAY_CYCLE_BUDGET,
    PRIMARY_CHECKING,
    LINKED_CARD,
    FIRST_INCOME,
    SAVINGS_OR_SECURITY
}

enum class SetupHubSection {
    NONE,
    APPEARANCE,
    CYCLE_BUDGET,
    ACCOUNTS,
    CARDS,
    CATEGORIES,
    INCOMES,
    AUTOMATION_SECURITY,
    AI_SYNC,
    DATA_HELP
}

data class OnboardingCardDraft(
    val name: String,
    val settlementMode: String = "IMMEDIATE",
    val type: String = when (settlementMode) {
        "DEFERRED_MONTHLY" -> "CREDIT"
        "RINGFENCED" -> "MEAL_VOUCHER"
        else -> "DEBIT"
    },
    val billingCutoffDay: Int = 25,
    val debitDayOfMonth: Int = 2,
    val colorHex: String = "#1E293B"
)

data class SetupChecklistItem(
    val key: SetupChecklistItemKey,
    val title: String,
    val subtitle: String,
    val isCompleted: Boolean,
    val ctaLabel: String
)

data class SetupChecklistSummary(
    val items: List<SetupChecklistItem> = emptyList(),
    val completedCount: Int = 0,
    val totalCount: Int = 5,
    val isAllCompleted: Boolean = false
)

/**
 * Computes first-time setup checklist completion state from live entities and setup preferences.
 */
object SetupChecklistCalculator {

    fun compute(
        accounts: List<AccountEntity>,
        cards: List<CardEntity>,
        incomeSources: List<IncomeSourceEntity>,
        transactionCount: Int,
        cycleReviewed: Boolean,
        cardsReviewed: Boolean,
        isAppLockEnabled: Boolean,
        isPrivacyBlurEnabled: Boolean
    ): SetupChecklistSummary {
        val activeAccounts = accounts.filter { !it.isArchived }
        val checkingAccount = activeAccounts.firstOrNull { it.type == "CHECKING" }
            ?: activeAccounts.firstOrNull()

        val hasCycleDone = cycleReviewed || transactionCount > 0
        val hasCheckingDone = checkingAccount != null && (
            checkingAccount.name.trim() != "Main Checking" ||
                checkingAccount.balance != 0.0 ||
                transactionCount > 0
            )
        val hasCardsDone = cardsReviewed ||
            cards.size > 1 ||
            cards.any { it.id != "card_main_debit" || it.name.trim() != "Debit Card" }
        val hasIncomeDone = incomeSources.any { it.isActive }
        val hasSavingsOrSecurityDone = activeAccounts.any { it.type == "SAVINGS" || it.type == "INVESTMENT" } ||
            isAppLockEnabled ||
            isPrivacyBlurEnabled

        val items = listOf(
            SetupChecklistItem(
                key = SetupChecklistItemKey.PAY_CYCLE_BUDGET,
                title = "Pay Cycle & Monthly Budget",
                subtitle = "Match your payday and spending target",
                isCompleted = hasCycleDone,
                ctaLabel = "Set Cycle"
            ),
            SetupChecklistItem(
                key = SetupChecklistItemKey.PRIMARY_CHECKING,
                title = "Name & Reconcile Checking",
                subtitle = if (checkingAccount != null) {
                    "Current: ${checkingAccount.name}"
                } else {
                    "Create your primary checking account"
                },
                isCompleted = hasCheckingDone,
                ctaLabel = "Rename"
            ),
            SetupChecklistItem(
                key = SetupChecklistItemKey.LINKED_CARD,
                title = "Add or Link Payment Cards",
                subtitle = "Debit, credit, or voucher cards",
                isCompleted = hasCardsDone,
                ctaLabel = "Cards"
            ),
            SetupChecklistItem(
                key = SetupChecklistItemKey.FIRST_INCOME,
                title = "Add Recurring Income",
                subtitle = "Powers Safe-to-Spend & surplus forecasts",
                isCompleted = hasIncomeDone,
                ctaLabel = "Add Pay"
            ),
            SetupChecklistItem(
                key = SetupChecklistItemKey.SAVINGS_OR_SECURITY,
                title = "Savings Vault or App Lock",
                subtitle = "Track yield vaults or enable biometric lock",
                isCompleted = hasSavingsOrSecurityDone,
                ctaLabel = "Configure"
            )
        )
        val completed = items.count { it.isCompleted }
        return SetupChecklistSummary(
            items = items,
            completedCount = completed,
            totalCount = items.size,
            isAllCompleted = completed == items.size
        )
    }
}
