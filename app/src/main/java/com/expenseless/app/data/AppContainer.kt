package com.expenseless.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Manual Dependency Injection container rooted in [com.expenseless.app.ExpenselessApplication].
 *
 * Part of the v5.0.0 modular strangler refactor: provides centralized, lazy access to
 * Room database, DAOs, preferences, and core engines without adding a DI framework.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(appContext)
    }

    val preferences: SharedPreferences by lazy {
        appContext.getSharedPreferences(PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Core & feature DAOs
    val expenseDao: ExpenseDao get() = database.expenseDao()
    val receiptDao: ReceiptDao get() = database.receiptDao()
    val pendingDetectionDao: PendingDetectionDao get() = database.pendingDetectionDao()
    val envelopeDao: EnvelopeDao get() = database.envelopeDao()
    val impulseDao: ImpulseDao get() = database.impulseDao()
    val mileageDao: MileageDao get() = database.mileageDao()
    val fxRateDao: FxRateDao get() = database.fxRateDao()
    val splitLedgerDao: SplitLedgerDao get() = database.splitLedgerDao()
    val merchantRuleDao: MerchantRuleDao get() = database.merchantRuleDao()
    val savedFilterDao: SavedFilterDao get() = database.savedFilterDao()
    val statementImportDao: StatementImportDao get() = database.statementImportDao()
    val savingsGoalDao: SavingsGoalDao get() = database.savingsGoalDao()
    val e2eeSyncDao: E2eeSyncDao get() = database.e2eeSyncDao()
    val salaryProfileDao: SalaryProfileDao get() = database.salaryProfileDao()
    val dividendDao: DividendDao get() = database.dividendDao()

    // Core coordinators & engines
    val balanceCoordinator: AccountBalanceCoordinator
        get() = AccountBalanceCoordinator

    val backupBundleManager: EncryptedBackupBundleManager
        get() = EncryptedBackupBundleManager
}
