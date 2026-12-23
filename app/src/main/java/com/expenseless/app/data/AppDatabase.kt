package com.expenseless.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CardEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        CycleSettingEntity::class,
        InstallmentPlanEntity::class,
        InstallmentSliceEntity::class,
        SubscriptionEntity::class,
        LoanEntity::class,
        IncomeSourceEntity::class,
        TrackedStockEntity::class,
        AccountEntity::class,
        AccountTransferEntity::class,
        IncomeEntryEntity::class,
        NetWorthSnapshotEntity::class,
        TaxMilestoneEntity::class,
        RentalPropertyEntity::class,
        ReceiptAttachmentEntity::class,
        PendingBankDetectionEntity::class,
        CategoryEnvelopeEntity::class,
        EnvelopeCycleSnapshotEntity::class,
        ImpulseItemEntity::class,
        MileageEntryEntity::class,
        FxRateCacheEntity::class,
        SplitGroupEntity::class,
        SplitParticipantEntity::class,
        SplitLedgerEntryEntity::class,
        MerchantRuleEntity::class,
        SavedSearchFilterEntity::class,
        StatementImportBatchEntity::class,
        AccountReconciliationEntity::class,
        SavingsGoalEntity::class,
        SavingsGoalContributionEntity::class,
        E2eeSyncSpaceEntity::class,
        SalaryProfileEntity::class,
        DividendEntryEntity::class
    ],
    version = AppDatabase.DB_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun pendingDetectionDao(): PendingDetectionDao
    abstract fun envelopeDao(): EnvelopeDao
    abstract fun impulseDao(): ImpulseDao
    abstract fun mileageDao(): MileageDao
    abstract fun fxRateDao(): FxRateDao
    abstract fun splitLedgerDao(): SplitLedgerDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun savedFilterDao(): SavedFilterDao
    abstract fun statementImportDao(): StatementImportDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun e2eeSyncDao(): E2eeSyncDao
    abstract fun salaryProfileDao(): SalaryProfileDao
    abstract fun dividendDao(): DividendDao

    companion object {
        const val DB_VERSION = 22
        const val TABLE_COUNT = 35

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = DatabaseMigrations.MIGRATION_1_2
        val MIGRATION_2_3 = DatabaseMigrations.MIGRATION_2_3
        val MIGRATION_3_4 = DatabaseMigrations.MIGRATION_3_4
        val MIGRATION_4_5 = DatabaseMigrations.MIGRATION_4_5
        val MIGRATION_5_6 = DatabaseMigrations.MIGRATION_5_6
        val MIGRATION_6_7 = DatabaseMigrations.MIGRATION_6_7
        val MIGRATION_7_8 = DatabaseMigrations.MIGRATION_7_8
        val MIGRATION_8_9 = DatabaseMigrations.MIGRATION_8_9
        val MIGRATION_9_10 = DatabaseMigrations.MIGRATION_9_10
        val MIGRATION_10_11 = DatabaseMigrations.MIGRATION_10_11
        val MIGRATION_11_12 = DatabaseMigrations.MIGRATION_11_12
        val MIGRATION_12_13 = DatabaseMigrations.MIGRATION_12_13
        val MIGRATION_13_14 = DatabaseMigrations.MIGRATION_13_14
        val MIGRATION_14_15 = DatabaseMigrations.MIGRATION_14_15
        val MIGRATION_15_16 = DatabaseMigrations.MIGRATION_15_16
        val MIGRATION_16_17 = DatabaseMigrations.MIGRATION_16_17
        val MIGRATION_17_18 = DatabaseMigrations.MIGRATION_17_18
        val MIGRATION_18_19 = DatabaseMigrations.MIGRATION_18_19
        val MIGRATION_19_20 = DatabaseMigrations.MIGRATION_19_20
        val MIGRATION_20_21 = DatabaseMigrations.MIGRATION_20_21
        val MIGRATION_21_22 = DatabaseMigrations.MIGRATION_21_22

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expenseless.db"
                )
                    .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.expenseDao()?.let { dao ->
                                    if (dao.getAccountCount() == 0) {
                                        dao.insertAccounts(SeedData.defaultAccounts)
                                    }
                                    if (dao.getCardCount() == 0) {
                                        dao.insertCards(SeedData.defaultCards)
                                    }
                                    if (dao.getCategoryCount() == 0) {
                                        dao.insertCategories(SeedData.defaultCategories)
                                    }
                                    if (dao.getCycleSettingOnce() == null) {
                                        dao.upsertCycleSetting(SeedData.defaultCycleSetting)
                                    }
                                }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
