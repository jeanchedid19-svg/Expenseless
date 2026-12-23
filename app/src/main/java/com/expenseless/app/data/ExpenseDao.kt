package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Transaction
    @Query(
        """
        SELECT * FROM transactions 
        WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY dateEpochDay DESC, id DESC
        """
    )
    fun observeTransactionsInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions 
        WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY dateEpochDay DESC, id DESC
        """
    )
    suspend fun getTransactionsInRangeOnce(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<TransactionWithDetails>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionWithDetails>>

    @Query("SELECT * FROM cards ORDER BY name ASC")
    fun observeCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards")
    suspend fun getAllCardsOnce(): List<CardEntity>

    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM cycle_settings WHERE id = 1")
    fun observeCycleSettings(): Flow<CycleSettingEntity?>

    @Query("SELECT * FROM cycle_settings WHERE id = 1")
    suspend fun getCycleSettingOnce(): CycleSettingEntity?

    @Query(
        """
        SELECT place, categoryId, cardId, COUNT(*) as usageCount
        FROM transactions
        WHERE place != ''
        GROUP BY place
        ORDER BY usageCount DESC, dateEpochDay DESC
        LIMIT 50
        """
    )
    fun observeMerchantSuggestions(): Flow<List<MerchantSuggestion>>

    @Query(
        """
        SELECT place, categoryId, cardId, COUNT(*) as usageCount
        FROM transactions
        WHERE place != ''
        GROUP BY place
        ORDER BY usageCount DESC, dateEpochDay DESC
        LIMIT 100
        """
    )
    suspend fun getMerchantSuggestionsOnce(): List<MerchantSuggestion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionByIdOnce(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getAllTransactionEntitiesOnce(): List<TransactionEntity>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE (
            :query = ''
            OR place LIKE '%' || :query || '%' COLLATE NOCASE
            OR comments LIKE '%' || :query || '%' COLLATE NOCASE
            OR COALESCE(tripTag, '') LIKE '%' || :query || '%' COLLATE NOCASE
        )
        AND (:onlyUnreconciled = 0 OR isReconciled = 0)
        AND (:startEpochDay IS NULL OR dateEpochDay >= :startEpochDay)
        AND (:endEpochDay IS NULL OR dateEpochDay <= :endEpochDay)
        ORDER BY dateEpochDay DESC, id DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchTransactionsPaged(
        query: String,
        onlyUnreconciled: Boolean = false,
        startEpochDay: Long? = null,
        endEpochDay: Long? = null,
        limit: Int = 50,
        offset: Int = 0
    ): List<TransactionWithDetails>

    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE (
            :query = ''
            OR place LIKE '%' || :query || '%' COLLATE NOCASE
            OR comments LIKE '%' || :query || '%' COLLATE NOCASE
            OR COALESCE(tripTag, '') LIKE '%' || :query || '%' COLLATE NOCASE
        )
        AND (:onlyUnreconciled = 0 OR isReconciled = 0)
        AND (:startEpochDay IS NULL OR dateEpochDay >= :startEpochDay)
        AND (:endEpochDay IS NULL OR dateEpochDay <= :endEpochDay)
        """
    )
    suspend fun countMatchingTransactions(
        query: String,
        onlyUnreconciled: Boolean = false,
        startEpochDay: Long? = null,
        endEpochDay: Long? = null
    ): Int

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteTransactionsByIds(ids: List<String>)

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id IN (:ids)")
    suspend fun bulkUpdateCategory(ids: List<String>, categoryId: String?)

    @Query("UPDATE transactions SET tripTag = :tripTag WHERE id IN (:ids)")
    suspend fun bulkUpdateTripTag(ids: List<String>, tripTag: String?)

    @Query("UPDATE transactions SET isNdf = :isNdf, ndfStatus = :ndfStatus WHERE id IN (:ids)")
    suspend fun bulkUpdateNdfStatus(ids: List<String>, isNdf: Boolean, ndfStatus: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<CardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: CardEntity)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getCardByIdOnce(id: String): CardEntity?

    @Delete
    suspend fun deleteCard(card: CardEntity)

    @Query("DELETE FROM cards")
    suspend fun deleteAllCards()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCycleSetting(setting: CycleSettingEntity)

    @Query("SELECT COUNT(*) FROM cards")
    suspend fun getCardCount(): Int

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun getTransactionCount(): Int

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    // Phase 3: Installment Plans & NDF Ledger queries

    @Query("SELECT * FROM installment_plans ORDER BY startDateEpochDay DESC")
    fun observeInstallmentPlans(): Flow<List<InstallmentPlanEntity>>

    @Query("SELECT * FROM installment_plans ORDER BY startDateEpochDay DESC")
    suspend fun getAllInstallmentPlansOnce(): List<InstallmentPlanEntity>

    @Query("SELECT * FROM installment_plans WHERE id = :id")
    suspend fun getInstallmentPlanByIdOnce(id: String): InstallmentPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallmentPlan(plan: InstallmentPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallmentPlans(plans: List<InstallmentPlanEntity>)

    @Update
    suspend fun updateInstallmentPlan(plan: InstallmentPlanEntity)

    @Delete
    suspend fun deleteInstallmentPlan(plan: InstallmentPlanEntity)

    @Query("DELETE FROM installment_plans")
    suspend fun deleteAllInstallmentPlans()

    @Query("DELETE FROM transactions WHERE installmentPlanId = :planId")
    suspend fun deleteTransactionsByPlanId(planId: String)

    @Query("SELECT * FROM transactions WHERE installmentPlanId = :planId ORDER BY installmentIndex ASC")
    suspend fun getTransactionsByPlanIdOnce(planId: String): List<TransactionEntity>

    // v2.7.0: Authoritative Installment Slices

    @Query("SELECT * FROM installment_slices ORDER BY dueDateEpochDay ASC, installmentIndex ASC")
    fun observeAllInstallmentSlices(): Flow<List<InstallmentSliceEntity>>

    @Query("SELECT * FROM installment_slices ORDER BY planId ASC, installmentIndex ASC")
    suspend fun getAllInstallmentSlicesOnce(): List<InstallmentSliceEntity>

    @Query("SELECT * FROM installment_slices WHERE planId = :planId ORDER BY installmentIndex ASC")
    suspend fun getSlicesByPlanIdOnce(planId: String): List<InstallmentSliceEntity>

    @Query("SELECT * FROM installment_slices WHERE id = :id")
    suspend fun getSliceByIdOnce(id: String): InstallmentSliceEntity?

    @Query("SELECT * FROM installment_slices WHERE transactionId = :transactionId")
    suspend fun getSliceByTransactionIdOnce(transactionId: String): InstallmentSliceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallmentSlice(slice: InstallmentSliceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallmentSlices(slices: List<InstallmentSliceEntity>)

    @Update
    suspend fun updateInstallmentSlice(slice: InstallmentSliceEntity)

    @Delete
    suspend fun deleteInstallmentSlice(slice: InstallmentSliceEntity)

    @Query("DELETE FROM installment_slices WHERE planId = :planId")
    suspend fun deleteSlicesByPlanId(planId: String)

    @Query("DELETE FROM installment_slices")
    suspend fun deleteAllInstallmentSlices()

    @Transaction
    @Query("SELECT * FROM transactions WHERE isInstallment = 1 ORDER BY dateEpochDay ASC, installmentIndex ASC")
    fun observeAllInstallmentTransactions(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions 
        WHERE isNdf = 1 OR categoryId = 'cat_ndf' OR amount < 0 
        ORDER BY dateEpochDay DESC, id DESC
        """
    )
    fun observeAllNdfTransactions(): Flow<List<TransactionWithDetails>>

    @Query("UPDATE transactions SET transactionStatus = :status WHERE id = :id")
    suspend fun updateTransactionStatus(id: String, status: String)

    @Query("UPDATE transactions SET ndfStatus = :status, ndfBatchId = :batchId WHERE id IN (:ids)")
    suspend fun updateNdfStatusForIds(ids: List<String>, status: String, batchId: String?)

    // v1.2.0: Subscriptions & Loans

    @Query("SELECT * FROM subscriptions ORDER BY status ASC, billingDayOfMonth ASC, title ASC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllSubscriptionsOnce(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(subscription: SubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptions(subscriptions: List<SubscriptionEntity>)

    @Update
    suspend fun updateSubscription(subscription: SubscriptionEntity)

    @Delete
    suspend fun deleteSubscription(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAllSubscriptions()

    @Query("SELECT * FROM transactions WHERE subscriptionId = :subscriptionId ORDER BY dateEpochDay ASC")
    suspend fun getTransactionsBySubscriptionIdOnce(subscriptionId: String): List<TransactionEntity>

    @Query(
        """
        DELETE FROM transactions
        WHERE subscriptionId = :subscriptionId
        AND transactionStatus = 'SCHEDULED'
        AND dateEpochDay > :afterEpochDay
        """
    )
    suspend fun deleteScheduledSubscriptionTransactionsAfter(subscriptionId: String, afterEpochDay: Long)

    @Query("DELETE FROM transactions WHERE subscriptionId = :subscriptionId AND transactionStatus = 'SCHEDULED'")
    suspend fun deleteScheduledTransactionsBySubscriptionId(subscriptionId: String)

    @Query("DELETE FROM transactions WHERE subscriptionId = :subscriptionId")
    suspend fun deleteAllTransactionsBySubscriptionId(subscriptionId: String)

    @Query("SELECT * FROM transactions WHERE subscriptionId IS NOT NULL ORDER BY dateEpochDay ASC")
    fun observeAllSubscriptionTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM loans ORDER BY status ASC, startDateEpochDay DESC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans")
    suspend fun getAllLoansOnce(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanByIdOnce(id: String): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoans(loans: List<LoanEntity>)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Delete
    suspend fun deleteLoan(loan: LoanEntity)

    @Query("DELETE FROM loans")
    suspend fun deleteAllLoans()

    @Query("SELECT * FROM transactions WHERE loanId = :loanId ORDER BY dateEpochDay ASC")
    suspend fun getTransactionsByLoanIdOnce(loanId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE loanId = :loanId")
    suspend fun deleteTransactionsByLoanId(loanId: String)

    @Query("SELECT * FROM transactions WHERE loanId IS NOT NULL ORDER BY dateEpochDay ASC")
    fun observeAllLoanTransactions(): Flow<List<TransactionEntity>>

    // v2.3.0: Income Sources & Tracked Stocks

    @Query("SELECT * FROM income_sources ORDER BY isActive DESC, monthlyAmount DESC, title ASC")
    fun observeIncomeSources(): Flow<List<IncomeSourceEntity>>

    @Query("SELECT * FROM income_sources")
    suspend fun getAllIncomeSourcesOnce(): List<IncomeSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomeSource(source: IncomeSourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomeSources(sources: List<IncomeSourceEntity>)

    @Update
    suspend fun updateIncomeSource(source: IncomeSourceEntity)

    @Delete
    suspend fun deleteIncomeSource(source: IncomeSourceEntity)

    @Query("DELETE FROM income_sources")
    suspend fun deleteAllIncomeSources()

    @Query("SELECT * FROM tracked_stocks ORDER BY addedAtEpochMs ASC, symbol ASC")
    fun observeTrackedStocks(): Flow<List<TrackedStockEntity>>

    @Query("SELECT * FROM tracked_stocks ORDER BY addedAtEpochMs ASC, symbol ASC")
    suspend fun getAllTrackedStocksOnce(): List<TrackedStockEntity>

    @Query("SELECT * FROM tracked_stocks WHERE symbol = :symbol")
    suspend fun getTrackedStockBySymbolOnce(symbol: String): TrackedStockEntity?

    @Query("UPDATE tracked_stocks SET sharesOwned = :sharesOwned, averageBuyPrice = :averageBuyPrice, holdingAccountId = :holdingAccountId WHERE symbol = :symbol")
    suspend fun updateTrackedStockHolding(
        symbol: String,
        sharesOwned: Double,
        averageBuyPrice: Double,
        holdingAccountId: String?
    )

    @Query("UPDATE tracked_stocks SET targetAllocationPercent = :targetAllocationPercent WHERE symbol = :symbol")
    suspend fun updateTrackedStockTargetAllocation(
        symbol: String,
        targetAllocationPercent: Double?
    )

    @Transaction
    suspend fun executeDcaContributionTx(
        fromAccountId: String,
        toAccountId: String,
        transfer: AccountTransferEntity,
        symbol: String,
        newSharesOwned: Double,
        newAverageBuyPrice: Double,
        holdingAccountId: String?
    ) {
        insertAccountTransfer(transfer)
        adjustAccountBalance(fromAccountId, -transfer.amount)
        if (toAccountId.isNotBlank()) {
            adjustAccountBalance(toAccountId, +transfer.amount)
        }
        updateTrackedStockHolding(
            symbol = symbol,
            sharesOwned = newSharesOwned,
            averageBuyPrice = newAverageBuyPrice,
            holdingAccountId = holdingAccountId
        )
    }

    @Query("UPDATE tracked_stocks SET holdingAccountId = NULL WHERE holdingAccountId = :accountId")
    suspend fun unlinkTrackedStocksFromAccount(accountId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackedStock(stock: TrackedStockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackedStocks(stocks: List<TrackedStockEntity>)

    @Delete
    suspend fun deleteTrackedStock(stock: TrackedStockEntity)

    @Query("DELETE FROM tracked_stocks WHERE symbol = :symbol")
    suspend fun deleteTrackedStockBySymbol(symbol: String)

    @Query("DELETE FROM tracked_stocks")
    suspend fun deleteAllTrackedStocks()

    // v2.4.0: Accounts, Internal Transfers & Expected/Received Income Entries

    @Query(
        """
        SELECT * FROM accounts
        WHERE isArchived = 0
        ORDER BY CASE type
            WHEN 'CHECKING' THEN 0
            WHEN 'SAVINGS' THEN 1
            WHEN 'VOUCHER' THEN 2
            ELSE 3
        END, name ASC
        """
    )
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccountByIdOnce(id: String): AccountEntity?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun getAccountCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<AccountEntity>)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    @Query("UPDATE cards SET linkedAccountId = NULL WHERE linkedAccountId = :accountId")
    suspend fun unlinkCardsFromAccount(accountId: String)

    @Query("UPDATE income_sources SET targetAccountId = NULL WHERE targetAccountId = :accountId")
    suspend fun unlinkIncomeSourcesFromAccount(accountId: String)

    @Query("UPDATE income_entries SET targetAccountId = NULL WHERE targetAccountId = :accountId")
    suspend fun unlinkIncomeEntriesFromAccount(accountId: String)

    @Transaction
    suspend fun deleteAccountSafely(account: AccountEntity) {
        unlinkCardsFromAccount(account.id)
        unlinkIncomeSourcesFromAccount(account.id)
        unlinkIncomeEntriesFromAccount(account.id)
        unlinkTrackedStocksFromAccount(account.id)
        deleteAccount(account)
    }

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    @Query("UPDATE accounts SET balance = balance + :delta WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: String, delta: Double)

    @Query("UPDATE accounts SET balance = :newBalance, lastReconciledEpochMs = :reconciledEpochMs WHERE id = :accountId")
    suspend fun reconcileAccountBalance(accountId: String, newBalance: Double, reconciledEpochMs: Long)

    @Query("SELECT * FROM account_transfers ORDER BY dateEpochDay DESC, id DESC")
    fun observeAccountTransfers(): Flow<List<AccountTransferEntity>>

    @Query("SELECT * FROM account_transfers ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getAllAccountTransfersOnce(): List<AccountTransferEntity>

    @Query("SELECT * FROM account_transfers WHERE id = :id")
    suspend fun getAccountTransferByIdOnce(id: String): AccountTransferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountTransfer(transfer: AccountTransferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountTransfers(transfers: List<AccountTransferEntity>)

    @Delete
    suspend fun deleteAccountTransfer(transfer: AccountTransferEntity)

    @Query("DELETE FROM account_transfers")
    suspend fun deleteAllAccountTransfers()

    @Query("SELECT * FROM income_entries ORDER BY expectedDateEpochDay ASC, id ASC")
    fun observeIncomeEntries(): Flow<List<IncomeEntryEntity>>

    @Query("SELECT * FROM income_entries ORDER BY expectedDateEpochDay ASC, id ASC")
    suspend fun getAllIncomeEntriesOnce(): List<IncomeEntryEntity>

    @Query("SELECT * FROM income_entries WHERE id = :id")
    suspend fun getIncomeEntryByIdOnce(id: String): IncomeEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomeEntry(entry: IncomeEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomeEntries(entries: List<IncomeEntryEntity>)

    @Update
    suspend fun updateIncomeEntry(entry: IncomeEntryEntity)

    @Delete
    suspend fun deleteIncomeEntry(entry: IncomeEntryEntity)

    @Query("DELETE FROM income_entries WHERE sourceId = :sourceId AND status = 'EXPECTED'")
    suspend fun deleteExpectedEntriesBySourceId(sourceId: String)

    @Query("DELETE FROM income_entries")
    suspend fun deleteAllIncomeEntries()

    // v2.10.0 Wealth Phase 3: Net Worth History & French Tax Radar

    @Query("SELECT * FROM net_worth_snapshots ORDER BY snapshotDateEpochDay ASC, id ASC")
    fun observeNetWorthSnapshots(): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY snapshotDateEpochDay ASC, id ASC")
    suspend fun getAllNetWorthSnapshotsOnce(): List<NetWorthSnapshotEntity>

    @Query("SELECT * FROM net_worth_snapshots WHERE snapshotDateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY snapshotDateEpochDay ASC")
    suspend fun getNetWorthSnapshotsInRangeOnce(startEpochDay: Long, endEpochDay: Long): List<NetWorthSnapshotEntity>

    @Query("SELECT * FROM net_worth_snapshots WHERE cycleLabel = :cycleLabel AND isAutoCaptured = 1 LIMIT 1")
    suspend fun getAutoNetWorthSnapshotByCycleOnce(cycleLabel: String): NetWorthSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetWorthSnapshot(snapshot: NetWorthSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetWorthSnapshots(snapshots: List<NetWorthSnapshotEntity>)

    @Delete
    suspend fun deleteNetWorthSnapshot(snapshot: NetWorthSnapshotEntity)

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun deleteAllNetWorthSnapshots()

    @Query("SELECT * FROM tax_milestones ORDER BY isCompleted ASC, dueDateEpochDay ASC, id ASC")
    fun observeTaxMilestones(): Flow<List<TaxMilestoneEntity>>

    @Query("SELECT * FROM tax_milestones ORDER BY dueDateEpochDay ASC, id ASC")
    suspend fun getAllTaxMilestonesOnce(): List<TaxMilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaxMilestone(milestone: TaxMilestoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaxMilestones(milestones: List<TaxMilestoneEntity>)

    @Delete
    suspend fun deleteTaxMilestone(milestone: TaxMilestoneEntity)

    @Query("DELETE FROM tax_milestones")
    suspend fun deleteAllTaxMilestones()

    // v2.11.0 Income & Cards Pro: Rental Properties

    @Query("SELECT * FROM rental_properties ORDER BY isActive DESC, name ASC")
    fun observeRentalProperties(): Flow<List<RentalPropertyEntity>>

    @Query("SELECT * FROM rental_properties ORDER BY isActive DESC, name ASC")
    suspend fun getAllRentalPropertiesOnce(): List<RentalPropertyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentalProperty(property: RentalPropertyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentalProperties(properties: List<RentalPropertyEntity>)

    @Delete
    suspend fun deleteRentalProperty(property: RentalPropertyEntity)

    @Query("UPDATE transactions SET propertyId = NULL WHERE propertyId = :propertyId")
    suspend fun unlinkTransactionsFromProperty(propertyId: String)

    @Query("DELETE FROM rental_properties")
    suspend fun deleteAllRentalProperties()

    @Transaction
    suspend fun restoreBackupSnapshot(
        cards: List<CardEntity>,
        categories: List<CategoryEntity>,
        cycleSetting: CycleSettingEntity?,
        plans: List<InstallmentPlanEntity>,
        subscriptions: List<SubscriptionEntity>,
        loans: List<LoanEntity>,
        transactions: List<TransactionEntity>,
        incomeSources: List<IncomeSourceEntity> = emptyList(),
        trackedStocks: List<TrackedStockEntity> = emptyList(),
        accounts: List<AccountEntity> = emptyList(),
        accountTransfers: List<AccountTransferEntity> = emptyList(),
        incomeEntries: List<IncomeEntryEntity> = emptyList(),
        installmentSlices: List<InstallmentSliceEntity> = emptyList(),
        netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
        taxMilestones: List<TaxMilestoneEntity> = emptyList(),
        rentalProperties: List<RentalPropertyEntity> = emptyList()
    ) {
        deleteAllTransactions()
        deleteAllInstallmentSlices()
        deleteAllInstallmentPlans()
        deleteAllSubscriptions()
        deleteAllLoans()
        deleteAllIncomeSources()
        deleteAllTrackedStocks()
        deleteAllAccountTransfers()
        deleteAllIncomeEntries()
        deleteAllNetWorthSnapshots()
        deleteAllTaxMilestones()
        deleteAllRentalProperties()
        deleteAllAccounts()
        deleteAllCards()
        deleteAllCategories()
        insertAccounts(accounts)
        insertCards(cards)
        insertCategories(categories)
        cycleSetting?.let { upsertCycleSetting(it) }
        if (plans.isNotEmpty()) insertInstallmentPlans(plans)
        if (installmentSlices.isNotEmpty()) insertInstallmentSlices(installmentSlices)
        if (subscriptions.isNotEmpty()) insertSubscriptions(subscriptions)
        if (loans.isNotEmpty()) insertLoans(loans)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
        if (incomeSources.isNotEmpty()) insertIncomeSources(incomeSources)
        if (trackedStocks.isNotEmpty()) insertTrackedStocks(trackedStocks)
        if (accountTransfers.isNotEmpty()) insertAccountTransfers(accountTransfers)
        if (incomeEntries.isNotEmpty()) insertIncomeEntries(incomeEntries)
        if (netWorthSnapshots.isNotEmpty()) insertNetWorthSnapshots(netWorthSnapshots)
        if (taxMilestones.isNotEmpty()) insertTaxMilestones(taxMilestones)
        if (rentalProperties.isNotEmpty()) insertRentalProperties(rentalProperties)
    }
}
