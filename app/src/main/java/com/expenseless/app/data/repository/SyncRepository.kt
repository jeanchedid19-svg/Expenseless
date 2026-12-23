package com.expenseless.app.data.repository

import com.expenseless.app.data.AppBackupManager
import com.expenseless.app.data.AppBackupSnapshot
import com.expenseless.app.data.DividendDao
import com.expenseless.app.data.ExpenseDao
import com.expenseless.app.data.GoogleDriveSyncManager
import com.expenseless.app.data.SalaryProfileDao
import com.expenseless.app.data.SeedData
import com.expenseless.app.domain.DriveSyncState
import com.expenseless.app.domain.FinancialSnapshotResult

class SyncRepository(
    private val dao: ExpenseDao,
    private val driveSyncManager: GoogleDriveSyncManager,
    private val salaryProfileDao: SalaryProfileDao? = null,
    private val dividendDao: DividendDao? = null
) {
    suspend fun exportFullBackupJson(appVersion: String = "5.3.0"): String {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = appVersion,
            exportedAtEpochMs = System.currentTimeMillis(),
            cycleSetting = dao.getCycleSettingOnce(),
            cards = dao.getAllCardsOnce(),
            categories = dao.getAllCategoriesOnce(),
            installmentPlans = dao.getAllInstallmentPlansOnce(),
            installmentSlices = dao.getAllInstallmentSlicesOnce(),
            subscriptions = dao.getAllSubscriptionsOnce(),
            loans = dao.getAllLoansOnce(),
            transactions = dao.getAllTransactionEntitiesOnce(),
            incomeSources = dao.getAllIncomeSourcesOnce(),
            trackedStocks = dao.getAllTrackedStocksOnce(),
            accounts = dao.getAllAccountsOnce(),
            accountTransfers = dao.getAllAccountTransfersOnce(),
            incomeEntries = dao.getAllIncomeEntriesOnce(),
            netWorthSnapshots = dao.getAllNetWorthSnapshotsOnce(),
            taxMilestones = dao.getAllTaxMilestonesOnce(),
            rentalProperties = dao.getAllRentalPropertiesOnce(),
            salaryProfiles = listOfNotNull(salaryProfileDao?.getProfileOnce()),
            dividendEntries = dividendDao?.getAllDividendsOnce().orEmpty()
        )
        return AppBackupManager.exportJson(snapshot)
    }

    suspend fun importFullBackupJson(jsonContent: String): AppBackupSnapshot {
        val snapshot = AppBackupManager.importJson(jsonContent)
        val cardsToRestore = snapshot.cards.ifEmpty { SeedData.defaultCards }
        val categoriesToRestore = snapshot.categories.ifEmpty { SeedData.defaultCategories }
        val accountsToRestore = snapshot.accounts.ifEmpty { SeedData.defaultAccounts }
        dao.restoreBackupSnapshot(
            cards = cardsToRestore,
            categories = categoriesToRestore,
            cycleSetting = snapshot.cycleSetting,
            plans = snapshot.installmentPlans,
            subscriptions = snapshot.subscriptions,
            loans = snapshot.loans,
            transactions = snapshot.transactions,
            incomeSources = snapshot.incomeSources,
            trackedStocks = snapshot.trackedStocks,
            accounts = accountsToRestore,
            accountTransfers = snapshot.accountTransfers,
            incomeEntries = snapshot.incomeEntries,
            installmentSlices = snapshot.installmentSlices,
            netWorthSnapshots = snapshot.netWorthSnapshots,
            taxMilestones = snapshot.taxMilestones,
            rentalProperties = snapshot.rentalProperties
        )
        snapshot.salaryProfiles.firstOrNull()?.let { profile ->
            salaryProfileDao?.upsertProfile(profile)
        }
        dividendDao?.let { dDao ->
            dDao.deleteAllDividends()
            if (snapshot.dividendEntries.isNotEmpty()) {
                dDao.insertDividends(snapshot.dividendEntries)
            }
        }
        return snapshot
    }

    fun loadDriveState(): DriveSyncState = driveSyncManager.loadState()

    fun setDriveAutoSyncEnabled(enabled: Boolean): DriveSyncState =
        driveSyncManager.setAutoSyncEnabled(enabled)

    fun getLastSyncedContentHash(): String? = driveSyncManager.getLastSyncedContentHash()

    suspend fun syncSnapshot(snapshot: FinancialSnapshotResult): Result<DriveSyncState> =
        driveSyncManager.syncSnapshot(snapshot)

    fun disconnectDrive(): DriveSyncState = driveSyncManager.disconnect()
}
