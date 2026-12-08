package com.expenseless.app.data

import java.time.LocalDate

data class StarterTemplatePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val accounts: List<AccountEntity>,
    val cards: List<CardEntity>,
    val categories: List<CategoryEntity>,
    val cycleSetting: CycleSettingEntity
)

object SeedData {

    val defaultAccounts = listOf(
        AccountEntity(
            id = "acc_main_checking",
            name = "Main Checking",
            type = "CHECKING",
            colorHex = "#1E293B",
            balance = 0.0,
            minimumBuffer = 0.0,
            targetBalance = null,
            apyPercent = null
        )
    )

    val defaultCards = listOf(
        CardEntity(
            id = "card_main_debit",
            name = "Debit Card",
            colorHex = "#1E293B",
            type = "DEBIT",
            billingCutoffDay = 31,
            settlementMode = "IMMEDIATE",
            debitDayOfMonth = 1,
            linkedAccountId = "acc_main_checking"
        )
    )

    val defaultCategories = listOf(
        CategoryEntity(
            id = "cat_groceries",
            name = "Groceries",
            iconName = "ShoppingCart",
            colorHex = "#10B981"
        ),
        CategoryEntity(
            id = "cat_dining",
            name = "Dining & Delivery",
            iconName = "Restaurant",
            colorHex = "#FF6B6B"
        ),
        CategoryEntity(
            id = "cat_transport",
            name = "Transport",
            iconName = "DirectionsCar",
            colorHex = "#0EA5E9"
        ),
        CategoryEntity(
            id = "cat_shopping",
            name = "Shopping",
            iconName = "ShoppingBag",
            colorHex = "#EC4899"
        ),
        CategoryEntity(
            id = "cat_housing",
            name = "Housing & Bills",
            iconName = "Home",
            colorHex = "#6366F1"
        ),
        CategoryEntity(
            id = "cat_subscriptions",
            name = "Subscriptions",
            iconName = "Subscriptions",
            colorHex = "#A855F7"
        ),
        CategoryEntity(
            id = "cat_ndf",
            name = "Work & Reimbursable",
            iconName = "Work",
            colorHex = "#14B8A6"
        ),
        CategoryEntity(
            id = "cat_trip",
            name = "Travel",
            iconName = "Flight",
            colorHex = "#F59E0B"
        )
    )

    val defaultCycleSetting = CycleSettingEntity(
        id = 1,
        startDay = 1,
        monthlyBudget = 2000.0
    )

    /**
     * Explicit opt-in French bank & meal-voucher pack available from the Setup Wizard.
     * Never applied automatically on fresh installs unless the user selects it.
     */
    fun frenchEcosystemPreset(): StarterTemplatePreset {
        val checking = AccountEntity(
            id = "acc_sg",
            name = "SG Checking",
            type = "CHECKING",
            colorHex = "#1E293B",
            balance = 0.0,
            minimumBuffer = 300.0,
            targetBalance = null,
            apyPercent = null
        )
        val livretA = AccountEntity(
            id = "acc_livret_a",
            name = "Livret A",
            type = "SAVINGS",
            colorHex = "#10B981",
            balance = 0.0,
            minimumBuffer = 0.0,
            targetBalance = 22950.0,
            apyPercent = 2.4,
            regulatedCapAmount = 22950.0
        )
        val edenred = AccountEntity(
            id = "acc_edenred",
            name = "Edenred",
            type = "VOUCHER",
            colorHex = "#FF5A5F",
            balance = 0.0,
            minimumBuffer = 0.0,
            targetBalance = null,
            apyPercent = null
        )
        val presetCards = listOf(
            CardEntity(
                id = "card_amex",
                name = "AMEX",
                colorHex = "#006FCF",
                type = "CREDIT",
                billingCutoffDay = 25,
                settlementMode = "DEFERRED_MONTHLY",
                debitDayOfMonth = 2,
                linkedAccountId = checking.id
            ),
            CardEntity(
                id = "card_sg",
                name = "SG",
                colorHex = "#1E293B",
                type = "DEBIT",
                billingCutoffDay = 25,
                settlementMode = "IMMEDIATE",
                debitDayOfMonth = 2,
                linkedAccountId = checking.id
            ),
            CardEntity(
                id = "card_edenred",
                name = "Edenred",
                colorHex = "#FF5A5F",
                type = "MEAL_VOUCHER",
                billingCutoffDay = 31,
                settlementMode = "RINGFENCED",
                debitDayOfMonth = 31,
                linkedAccountId = edenred.id
            ),
            CardEntity(
                id = "card_revolut",
                name = "Revolut",
                colorHex = "#3B82F6",
                type = "DEBIT",
                billingCutoffDay = 31,
                settlementMode = "IMMEDIATE",
                debitDayOfMonth = 2,
                linkedAccountId = null
            )
        )
        return StarterTemplatePreset(
            id = "french_pack",
            title = "French Bank & Voucher Pack",
            subtitle = "SG Checking, Livret A (22,950 € cap / 2.4%), Edenred, AMEX, Revolut, cycle day 26",
            accounts = listOf(checking, livretA, edenred),
            cards = presetCards,
            categories = defaultCategories,
            cycleSetting = CycleSettingEntity(id = 1, startDay = 26, monthlyBudget = 2200.0)
        )
    }

    fun demoCards(): List<CardEntity> = listOf(
        CardEntity(
            id = "card_main_debit",
            name = "Debit Card",
            colorHex = "#1E293B",
            type = "DEBIT",
            billingCutoffDay = 31,
            settlementMode = "IMMEDIATE",
            debitDayOfMonth = 1,
            linkedAccountId = "acc_main_checking"
        ),
        CardEntity(
            id = "card_rewards_credit",
            name = "Credit Card",
            colorHex = "#006FCF",
            type = "CREDIT",
            billingCutoffDay = 25,
            settlementMode = "DEFERRED_MONTHLY",
            debitDayOfMonth = 2,
            linkedAccountId = "acc_main_checking"
        )
    )

    fun defaultInstallmentPlans(): List<InstallmentPlanEntity> {
        return listOf(
            InstallmentPlanEntity(
                id = "plan_smartwatch",
                title = "Smartwatch",
                totalAmount = 400.00,
                installmentAmount = 100.00,
                totalInstallments = 4,
                paidInstallments = 2,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                startDateEpochDay = LocalDate.of(2026, 9, 27).toEpochDay(),
                status = "ACTIVE"
            ),
            InstallmentPlanEntity(
                id = "plan_washing",
                title = "Washing Machine",
                totalAmount = 480.00,
                installmentAmount = 120.00,
                totalInstallments = 4,
                paidInstallments = 1,
                cardId = "card_rewards_credit",
                categoryId = "cat_housing",
                startDateEpochDay = LocalDate.of(2026, 10, 26).toEpochDay(),
                status = "ACTIVE"
            ),
            InstallmentPlanEntity(
                id = "plan_monitor",
                title = "PC Monitor",
                totalAmount = 260.00,
                installmentAmount = 65.00,
                totalInstallments = 4,
                paidInstallments = 3,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                startDateEpochDay = LocalDate.of(2026, 9, 9).toEpochDay(),
                status = "ACTIVE"
            )
        )
    }

    fun defaultInstallmentSlices(): List<InstallmentSliceEntity> {
        return com.expenseless.app.domain.InstallmentPlanManager.synthesizeSlicesForPlans(
            plans = defaultInstallmentPlans(),
            transactions = sampleTransactions()
        )
    }

    fun defaultSubscriptions(): List<SubscriptionEntity> {
        return listOf(
            SubscriptionEntity(
                id = "sub_fitness",
                title = "Fitness Club",
                amount = 30.00,
                billingDayOfMonth = 5,
                startDateEpochDay = LocalDate.of(2026, 9, 5).toEpochDay(),
                endDateEpochDay = null,
                cardId = "card_main_debit",
                categoryId = "cat_subscriptions",
                status = "ACTIVE"
            ),
            SubscriptionEntity(
                id = "sub_music",
                title = "Music Streaming",
                amount = 14.99,
                billingDayOfMonth = 18,
                startDateEpochDay = LocalDate.of(2026, 10, 18).toEpochDay(),
                endDateEpochDay = null,
                cardId = "card_rewards_credit",
                categoryId = "cat_subscriptions",
                status = "ACTIVE"
            )
        )
    }

    fun defaultLoans(): List<LoanEntity> {
        return listOf(
            LoanEntity(
                id = "loan_tech_01",
                title = "Laptop Financing",
                startDateEpochDay = LocalDate.of(2026, 9, 15).toEpochDay(),
                durationMonths = 12,
                paymentDayOfMonth = 15,
                monthlyInstallment = 150.00,
                cardId = "card_main_debit",
                categoryId = "cat_shopping",
                status = "ACTIVE"
            )
        )
    }

    fun sampleAccounts(): List<AccountEntity> {
        return listOf(
            AccountEntity(
                id = "acc_main_checking",
                name = "Main Checking",
                type = "CHECKING",
                colorHex = "#1E293B",
                balance = 2500.0,
                minimumBuffer = 300.0
            ),
            AccountEntity(
                id = "acc_savings_vault",
                name = "Savings Vault",
                type = "SAVINGS",
                colorHex = "#10B981",
                balance = 6000.0,
                minimumBuffer = 0.0,
                targetBalance = 10000.0,
                apyPercent = 2.5
            ),
            AccountEntity(
                id = "acc_invest_vault",
                name = "Index Portfolio",
                type = "INVESTMENT",
                colorHex = "#6366F1",
                balance = 3500.0,
                minimumBuffer = 0.0
            )
        )
    }

    fun sampleIncomeSources(): List<IncomeSourceEntity> {
        return listOf(
            IncomeSourceEntity(
                id = "inc_salary",
                title = "Employer Salary",
                monthlyAmount = 3000.0,
                payDayOfMonth = 1,
                isActive = true,
                targetAccountId = "acc_main_checking",
                targetCardId = null,
                incomeKind = "FIXED"
            ),
            IncomeSourceEntity(
                id = "inc_side",
                title = "Freelance Side Gig",
                monthlyAmount = 600.0,
                payDayOfMonth = 15,
                isActive = true,
                targetAccountId = "acc_main_checking",
                targetCardId = null,
                incomeKind = "VARIABLE_RECURRING"
            )
        )
    }

    fun sampleAccountTransfers(today: LocalDate = LocalDate.of(2026, 11, 14)): List<AccountTransferEntity> {
        return listOf(
            AccountTransferEntity(
                id = "sample_tr_1",
                dateEpochDay = today.withDayOfMonth(2).toEpochDay(),
                fromAccountId = "acc_main_checking",
                toAccountId = "acc_savings_vault",
                amount = 350.0,
                note = "Monthly emergency fund transfer",
                kind = "TRANSFER"
            ),
            AccountTransferEntity(
                id = "sample_tr_2",
                dateEpochDay = today.withDayOfMonth(3).toEpochDay(),
                fromAccountId = "acc_main_checking",
                toAccountId = "acc_invest_vault",
                amount = 250.0,
                note = "Monthly ETF DCA allocation",
                kind = "INVESTMENT_CONTRIBUTION"
            )
        )
    }

    fun sampleTransactions(): List<TransactionEntity> {
        return listOf(
            TransactionEntity(
                id = "sample_tx_1",
                dateEpochDay = LocalDate.of(2026, 11, 10).toEpochDay(),
                place = "Coffee Shop",
                comments = "Morning coffee & pastry",
                amount = 12.50,
                cardId = "card_main_debit",
                categoryId = "cat_dining"
            ),
            TransactionEntity(
                id = "sample_tx_2",
                dateEpochDay = LocalDate.of(2026, 11, 8).toEpochDay(),
                place = "Supermarket",
                comments = "Weekly groceries",
                amount = 65.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_groceries"
            ),
            TransactionEntity(
                id = "sample_tx_3",
                dateEpochDay = LocalDate.of(2026, 10, 27).toEpochDay(),
                place = "City Transit",
                comments = "Monthly commuter pass",
                amount = 85.00,
                cardId = "card_main_debit",
                categoryId = "cat_transport"
            ),
            // Installment Plan: Smartwatch (2/4 paid, 2 upcoming)
            TransactionEntity(
                id = "sample_watch_1",
                dateEpochDay = LocalDate.of(2026, 9, 27).toEpochDay(),
                place = "Smartwatch",
                comments = "Pay x4 (1/4)",
                amount = 100.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 1,
                installmentTotal = 4,
                installmentPlanId = "plan_smartwatch",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_watch_2",
                dateEpochDay = LocalDate.of(2026, 10, 27).toEpochDay(),
                place = "Smartwatch",
                comments = "Pay x4 (2/4)",
                amount = 100.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 2,
                installmentTotal = 4,
                installmentPlanId = "plan_smartwatch",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_watch_3",
                dateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                place = "Smartwatch",
                comments = "Pay x4 (3/4)",
                amount = 100.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 3,
                installmentTotal = 4,
                installmentPlanId = "plan_smartwatch",
                transactionStatus = "SCHEDULED"
            ),
            TransactionEntity(
                id = "sample_watch_4",
                dateEpochDay = LocalDate.of(2026, 12, 26).toEpochDay(),
                place = "Smartwatch",
                comments = "Pay x4 (4/4)",
                amount = 100.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 4,
                installmentTotal = 4,
                installmentPlanId = "plan_smartwatch",
                transactionStatus = "SCHEDULED"
            ),
            // Installment Plan: Washing Machine (1/4 paid, 3 upcoming, +30d intervals)
            TransactionEntity(
                id = "sample_wash_1",
                dateEpochDay = LocalDate.of(2026, 10, 26).toEpochDay(),
                place = "Washing Machine",
                comments = "Pay x4 (1/4)",
                amount = 120.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_housing",
                isInstallment = true,
                installmentIndex = 1,
                installmentTotal = 4,
                installmentPlanId = "plan_washing",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_wash_2",
                dateEpochDay = LocalDate.of(2026, 11, 25).toEpochDay(),
                place = "Washing Machine",
                comments = "Pay x4 (2/4)",
                amount = 120.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_housing",
                isInstallment = true,
                installmentIndex = 2,
                installmentTotal = 4,
                installmentPlanId = "plan_washing",
                transactionStatus = "SCHEDULED"
            ),
            TransactionEntity(
                id = "sample_wash_3",
                dateEpochDay = LocalDate.of(2026, 12, 25).toEpochDay(),
                place = "Washing Machine",
                comments = "Pay x4 (3/4)",
                amount = 120.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_housing",
                isInstallment = true,
                installmentIndex = 3,
                installmentTotal = 4,
                installmentPlanId = "plan_washing",
                transactionStatus = "SCHEDULED"
            ),
            TransactionEntity(
                id = "sample_wash_4",
                dateEpochDay = LocalDate.of(2027, 1, 24).toEpochDay(),
                place = "Washing Machine",
                comments = "Pay x4 (4/4)",
                amount = 120.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_housing",
                isInstallment = true,
                installmentIndex = 4,
                installmentTotal = 4,
                installmentPlanId = "plan_washing",
                transactionStatus = "SCHEDULED"
            ),
            // Installment Plan: PC Monitor (3/4 paid, 1 upcoming, +30d intervals)
            TransactionEntity(
                id = "sample_mon_1",
                dateEpochDay = LocalDate.of(2026, 9, 9).toEpochDay(),
                place = "PC Monitor",
                comments = "Pay x4 (1/4)",
                amount = 65.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 1,
                installmentTotal = 4,
                installmentPlanId = "plan_monitor",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_mon_2",
                dateEpochDay = LocalDate.of(2026, 10, 9).toEpochDay(),
                place = "PC Monitor",
                comments = "Pay x4 (2/4)",
                amount = 65.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 2,
                installmentTotal = 4,
                installmentPlanId = "plan_monitor",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_mon_3",
                dateEpochDay = LocalDate.of(2026, 11, 8).toEpochDay(),
                place = "PC Monitor",
                comments = "Pay x4 (3/4)",
                amount = 65.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 3,
                installmentTotal = 4,
                installmentPlanId = "plan_monitor",
                transactionStatus = "CONFIRMED"
            ),
            TransactionEntity(
                id = "sample_mon_4",
                dateEpochDay = LocalDate.of(2026, 12, 8).toEpochDay(),
                place = "PC Monitor",
                comments = "Pay x4 (4/4)",
                amount = 65.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_shopping",
                isInstallment = true,
                installmentIndex = 4,
                installmentTotal = 4,
                installmentPlanId = "plan_monitor",
                transactionStatus = "SCHEDULED"
            ),
            // Work Reimbursable Open Receipts + Reimbursements
            TransactionEntity(
                id = "sample_ndf_open_1",
                dateEpochDay = LocalDate.of(2026, 11, 4).toEpochDay(),
                place = "City Taxi",
                comments = "Client site transfer",
                amount = 35.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_ndf",
                isNdf = true,
                tripTag = "#ClientTrip",
                ndfStatus = "OPEN"
            ),
            TransactionEntity(
                id = "sample_ndf_open_2",
                dateEpochDay = LocalDate.of(2026, 11, 2).toEpochDay(),
                place = "Airport Shuttle",
                comments = "Airport shuttle transfer",
                amount = 20.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_ndf",
                isNdf = true,
                tripTag = "#ClientTrip",
                ndfStatus = "OPEN"
            ),
            TransactionEntity(
                id = "sample_ndf_open_3",
                dateEpochDay = LocalDate.of(2026, 10, 29).toEpochDay(),
                place = "Bistro Central",
                comments = "Client dinner",
                amount = 45.00,
                cardId = "card_main_debit",
                categoryId = "cat_ndf",
                isNdf = true,
                tripTag = "#WeekendTrip",
                ndfStatus = "OPEN"
            ),
            TransactionEntity(
                id = "sample_ndf_open_4",
                dateEpochDay = LocalDate.of(2026, 10, 31).toEpochDay(),
                place = "Highway Toll",
                comments = "Highway toll",
                amount = 15.00,
                cardId = "card_main_debit",
                categoryId = "cat_ndf",
                isNdf = true,
                tripTag = "#WeekendTrip",
                ndfStatus = "OPEN"
            ),
            TransactionEntity(
                id = "sample_ndf_settled_1",
                dateEpochDay = LocalDate.of(2026, 10, 28).toEpochDay(),
                place = "Rail & Client Lunch",
                comments = "Business travel batch #1",
                amount = 95.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_ndf",
                isNdf = true,
                ndfStatus = "SETTLED",
                ndfBatchId = "batch_ndf_1"
            ),
            TransactionEntity(
                id = "sample_ndf_settled_2",
                dateEpochDay = LocalDate.of(2026, 10, 26).toEpochDay(),
                place = "Client Dinner & Tolls",
                comments = "Business travel batch #2",
                amount = 75.00,
                cardId = "card_main_debit",
                categoryId = "cat_ndf",
                isNdf = true,
                ndfStatus = "SETTLED",
                ndfBatchId = "batch_ndf_2"
            ),
            TransactionEntity(
                id = "sample_ndf_refund_1",
                dateEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(),
                place = "Acme Corp",
                comments = "Expense report #2 reimbursement",
                amount = -95.00,
                cardId = "card_main_debit",
                categoryId = "cat_ndf",
                isNdf = true,
                ndfStatus = "SETTLED",
                ndfBatchId = "batch_ndf_1"
            ),
            TransactionEntity(
                id = "sample_ndf_refund_2",
                dateEpochDay = LocalDate.of(2026, 11, 2).toEpochDay(),
                place = "Acme Corp",
                comments = "Expense report #1 reimbursement",
                amount = -75.00,
                cardId = "card_main_debit",
                categoryId = "cat_ndf",
                isNdf = true,
                ndfStatus = "SETTLED",
                ndfBatchId = "batch_ndf_2"
            ),
            // Trip & Vacation Getaway sample items
            TransactionEntity(
                id = "sample_trip_weekend_1",
                dateEpochDay = LocalDate.of(2026, 10, 30).toEpochDay(),
                place = "Harbor Cafe",
                comments = "Seafood lunch",
                amount = 40.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_trip",
                isNdf = false,
                tripTag = "#WeekendTrip"
            ),
            TransactionEntity(
                id = "sample_trip_weekend_2",
                dateEpochDay = LocalDate.of(2026, 10, 30).toEpochDay(),
                place = "Pizzeria Centrale",
                comments = "Evening pizza & drinks",
                amount = 25.00,
                cardId = "card_main_debit",
                categoryId = "cat_dining",
                isNdf = false,
                tripTag = "#WeekendTrip"
            ),
            TransactionEntity(
                id = "sample_trip_client_1",
                dateEpochDay = LocalDate.of(2026, 11, 3).toEpochDay(),
                place = "Riverside Grill",
                comments = "Dinner near riverfront",
                amount = 45.00,
                cardId = "card_rewards_credit",
                categoryId = "cat_dining",
                isNdf = false,
                tripTag = "#ClientTrip"
            )
        ) + defaultSubscriptions().flatMap { sub ->
            com.expenseless.app.domain.SubscriptionAndLoanManager.generateSubscriptionTransactions(
                subscription = sub,
                today = LocalDate.of(2026, 11, 14),
                horizonMonths = 6
            )
        } + defaultLoans().flatMap { loan ->
            com.expenseless.app.domain.SubscriptionAndLoanManager.createLoanAndTransactions(
                loanId = loan.id,
                title = loan.title,
                startDate = LocalDate.ofEpochDay(loan.startDateEpochDay),
                durationMonths = loan.durationMonths,
                paymentDayOfMonth = loan.paymentDayOfMonth,
                monthlyInstallment = loan.monthlyInstallment,
                cardId = loan.cardId,
                categoryId = loan.categoryId,
                today = LocalDate.of(2026, 11, 14)
            ).transactions
        }
    }
}
