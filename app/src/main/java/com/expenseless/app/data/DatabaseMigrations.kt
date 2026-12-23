package com.expenseless.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Centralized Room schema migrations (`v1` -> `v19`).
 * Extracted from `AppDatabase.kt` in v5.1.0 to keep database initialization lean and maintainable.
 */
object DatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `installment_plans` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `totalAmount` REAL NOT NULL,
                    `installmentAmount` REAL NOT NULL,
                    `totalInstallments` INTEGER NOT NULL,
                    `paidInstallments` INTEGER NOT NULL,
                    `cardId` TEXT,
                    `categoryId` TEXT,
                    `startDateEpochDay` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `installmentPlanId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `transactionStatus` TEXT NOT NULL DEFAULT 'CONFIRMED'")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `ndfStatus` TEXT NOT NULL DEFAULT 'NONE'")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `ndfBatchId` TEXT DEFAULT NULL")

            // Backfill NDF statuses for existing v1.0.0 user data
            db.execSQL("UPDATE `transactions` SET `ndfStatus` = 'OPEN' WHERE `isNdf` = 1 AND `amount` > 0")
            db.execSQL("UPDATE `transactions` SET `ndfStatus` = 'REFUND' WHERE `isNdf` = 1 AND `amount` < 0")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subscriptions` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `billingDayOfMonth` INTEGER NOT NULL,
                    `startDateEpochDay` INTEGER NOT NULL,
                    `endDateEpochDay` INTEGER,
                    `cardId` TEXT NOT NULL,
                    `categoryId` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `loans` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `startDateEpochDay` INTEGER NOT NULL,
                    `durationMonths` INTEGER NOT NULL,
                    `paymentDayOfMonth` INTEGER NOT NULL,
                    `monthlyInstallment` REAL NOT NULL,
                    `cardId` TEXT NOT NULL,
                    `categoryId` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `subscriptionId` TEXT")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `loanId` TEXT")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `income_sources` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `monthlyAmount` REAL NOT NULL,
                    `payDayOfMonth` INTEGER NOT NULL,
                    `isActive` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tracked_stocks` (
                    `symbol` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL,
                    `exchange` TEXT NOT NULL,
                    `currency` TEXT NOT NULL,
                    `assetType` TEXT NOT NULL,
                    `lastPrice` REAL NOT NULL,
                    `previousClose` REAL NOT NULL,
                    `changeAmount` REAL NOT NULL,
                    `changePercent` REAL NOT NULL,
                    `dayHigh` REAL NOT NULL,
                    `dayLow` REAL NOT NULL,
                    `sparklineCsv` TEXT NOT NULL,
                    `lastUpdatedEpochMs` INTEGER NOT NULL,
                    `addedAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`symbol`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `settlementMode` TEXT NOT NULL DEFAULT 'IMMEDIATE'")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `debitDayOfMonth` INTEGER NOT NULL DEFAULT 2")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `linkedAccountId` TEXT DEFAULT NULL")

            db.execSQL("ALTER TABLE `income_sources` ADD COLUMN `targetAccountId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `income_sources` ADD COLUMN `targetCardId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `income_sources` ADD COLUMN `incomeKind` TEXT NOT NULL DEFAULT 'FIXED'")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `accounts` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `colorHex` TEXT NOT NULL,
                    `balance` REAL NOT NULL,
                    `minimumBuffer` REAL NOT NULL,
                    `targetBalance` REAL,
                    `apyPercent` REAL,
                    `lastReconciledEpochMs` INTEGER NOT NULL,
                    `isArchived` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `account_transfers` (
                    `id` TEXT NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `fromAccountId` TEXT NOT NULL,
                    `toAccountId` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `note` TEXT NOT NULL,
                    `kind` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `income_entries` (
                    `id` TEXT NOT NULL,
                    `sourceId` TEXT,
                    `title` TEXT NOT NULL,
                    `targetAccountId` TEXT,
                    `targetCardId` TEXT,
                    `expectedDateEpochDay` INTEGER NOT NULL,
                    `expectedAmount` REAL NOT NULL,
                    `actualAmount` REAL,
                    `receivedDateEpochDay` INTEGER,
                    `status` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            val nowMs = System.currentTimeMillis()
            db.execSQL(
                "INSERT OR IGNORE INTO `accounts` (`id`, `name`, `type`, `colorHex`, `balance`, `minimumBuffer`, `targetBalance`, `apyPercent`, `lastReconciledEpochMs`, `isArchived`) " +
                    "VALUES ('acc_sg', 'SG Checking', 'CHECKING', '#1E293B', 0.0, 300.0, NULL, NULL, $nowMs, 0)"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO `accounts` (`id`, `name`, `type`, `colorHex`, `balance`, `minimumBuffer`, `targetBalance`, `apyPercent`, `lastReconciledEpochMs`, `isArchived`) " +
                    "VALUES ('acc_livret_a', 'Livret A', 'SAVINGS', '#10B981', 0.0, 0.0, 10000.0, 2.4, $nowMs, 0)"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO `accounts` (`id`, `name`, `type`, `colorHex`, `balance`, `minimumBuffer`, `targetBalance`, `apyPercent`, `lastReconciledEpochMs`, `isArchived`) " +
                    "VALUES ('acc_edenred', 'Edenred', 'VOUCHER', '#FF5A5F', 0.0, 0.0, NULL, NULL, $nowMs, 0)"
            )

            db.execSQL(
                "UPDATE `cards` SET `settlementMode` = 'DEFERRED_MONTHLY', `debitDayOfMonth` = 2, `linkedAccountId` = 'acc_sg' " +
                    "WHERE `id` = 'card_amex' OR LOWER(`name`) LIKE '%amex%' OR LOWER(`name`) LIKE '%american express%'"
            )
            db.execSQL(
                "UPDATE `cards` SET `settlementMode` = 'RINGFENCED', `debitDayOfMonth` = 31, `linkedAccountId` = 'acc_edenred' " +
                    "WHERE `id` = 'card_edenred' OR `type` = 'MEAL_VOUCHER' OR LOWER(`name`) LIKE '%edenred%' OR LOWER(`name`) LIKE '%swile%' OR LOWER(`name`) LIKE '%ticket%'"
            )
            db.execSQL(
                "UPDATE `cards` SET `settlementMode` = 'IMMEDIATE', `linkedAccountId` = 'acc_sg' WHERE `linkedAccountId` IS NULL"
            )
            db.execSQL(
                "UPDATE `income_sources` SET `targetAccountId` = 'acc_sg' WHERE `targetAccountId` IS NULL"
            )
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tracked_stocks` ADD COLUMN `sharesOwned` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `tracked_stocks` ADD COLUMN `averageBuyPrice` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `tracked_stocks` ADD COLUMN `holdingAccountId` TEXT DEFAULT NULL")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `installment_plans` ADD COLUMN `comments` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `installment_plans` ADD COLUMN `tripTag` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `installment_plans` ADD COLUMN `autoScheduleFuture` INTEGER NOT NULL DEFAULT 1")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `installment_slices` (
                    `id` TEXT NOT NULL,
                    `planId` TEXT NOT NULL,
                    `installmentIndex` INTEGER NOT NULL,
                    `amount` REAL NOT NULL,
                    `dueDateEpochDay` INTEGER NOT NULL,
                    `paidDateEpochDay` INTEGER,
                    `status` TEXT NOT NULL,
                    `transactionId` TEXT,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_installment_slices_planId` ON `installment_slices` (`planId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_installment_slices_transactionId` ON `installment_slices` (`transactionId`)")

            val plansCursor = db.query(
                "SELECT `id`, `totalAmount`, `installmentAmount`, `totalInstallments`, `paidInstallments`, `startDateEpochDay` FROM `installment_plans`"
            )
            plansCursor.use { pc ->
                while (pc.moveToNext()) {
                    val planId = pc.getString(0)
                    val totalAmount = pc.getDouble(1)
                    val perSliceAmount = pc.getDouble(2)
                    val totalInstallments = pc.getInt(3).coerceAtLeast(1)
                    val legacyPaidCount = pc.getInt(4).coerceIn(0, totalInstallments)
                    val startDateEpoch = pc.getLong(5)

                    data class LinkedTxRow(
                        val id: String,
                        val dateEpochDay: Long,
                        val amount: Double,
                        val installmentIndex: Int?,
                        val transactionStatus: String,
                        val tripTag: String?
                    )

                    val linkedTxs = mutableListOf<LinkedTxRow>()
                    db.query(
                        "SELECT `id`, `dateEpochDay`, `amount`, `installmentIndex`, `transactionStatus`, `tripTag` FROM `transactions` WHERE `installmentPlanId` = ? ORDER BY COALESCE(`installmentIndex`, 999999) ASC, `dateEpochDay` ASC",
                        arrayOf(planId)
                    ).use { tc ->
                        while (tc.moveToNext()) {
                            linkedTxs.add(
                                LinkedTxRow(
                                    id = tc.getString(0),
                                    dateEpochDay = tc.getLong(1),
                                    amount = tc.getDouble(2),
                                    installmentIndex = if (tc.isNull(3)) null else tc.getInt(3),
                                    transactionStatus = tc.getString(4) ?: "CONFIRMED",
                                    tripTag = if (tc.isNull(5)) null else tc.getString(5)
                                )
                            )
                        }
                    }

                    val inferredTripTag = linkedTxs.firstNotNullOfOrNull { it.tripTag?.takeIf { tag -> tag.isNotBlank() } }
                    val inferredAutoSchedule = if (linkedTxs.size >= totalInstallments || totalInstallments <= 1) 1 else 0

                    val remainingPool = linkedTxs.toMutableList()
                    var paidCount = 0

                    for (idx in 1..totalInstallments) {
                        val matchedTx = remainingPool.firstOrNull { it.installmentIndex == idx }
                            ?: remainingPool.firstOrNull()
                        if (matchedTx != null) {
                            remainingPool.remove(matchedTx)
                        }
                        val defaultDue = startDateEpoch + (idx - 1) * 30L
                        val defaultAmount = if (idx == totalInstallments && totalAmount > 0.0) {
                            kotlin.math.max(0.0, kotlin.math.round((totalAmount - perSliceAmount * (totalInstallments - 1)) * 100.0) / 100.0)
                        } else {
                            perSliceAmount
                        }

                        val isPaid = if (matchedTx != null) {
                            matchedTx.transactionStatus != "SCHEDULED"
                        } else {
                            linkedTxs.isEmpty() && idx <= legacyPaidCount
                        }
                        if (isPaid) paidCount++

                        val dueEpoch = matchedTx?.dateEpochDay ?: defaultDue
                        val paidEpoch = if (isPaid) (matchedTx?.dateEpochDay ?: dueEpoch) else null
                        val amount = matchedTx?.amount ?: defaultAmount
                        val sliceStatus = if (isPaid) "PAID" else "UNPAID"
                        val sliceId = "slice_${planId}_$idx"

                        db.execSQL(
                            "INSERT OR REPLACE INTO `installment_slices` (`id`, `planId`, `installmentIndex`, `amount`, `dueDateEpochDay`, `paidDateEpochDay`, `status`, `transactionId`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                            arrayOf<Any?>(
                                sliceId,
                                planId,
                                idx,
                                amount,
                                dueEpoch,
                                paidEpoch,
                                sliceStatus,
                                matchedTx?.id
                            )
                        )
                    }

                    val planStatus = if (paidCount >= totalInstallments) "COMPLETED" else "ACTIVE"
                    db.execSQL(
                        "UPDATE `installment_plans` SET `tripTag` = ?, `autoScheduleFuture` = ?, `paidInstallments` = ?, `status` = ? WHERE `id` = ?",
                        arrayOf<Any?>(inferredTripTag, inferredAutoSchedule, paidCount, planStatus, planId)
                    )
                }
            }
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tracked_stocks` ADD COLUMN `targetAllocationPercent` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `regulatedCapAmount` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `ytdInterestSeed` REAL NOT NULL DEFAULT 0.0")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `openedDateEpochDay` INTEGER DEFAULT NULL")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `net_worth_snapshots` (
                    `id` TEXT NOT NULL,
                    `snapshotDateEpochDay` INTEGER NOT NULL,
                    `cycleLabel` TEXT NOT NULL,
                    `cashAndSavings` REAL NOT NULL,
                    `portfolioValue` REAL NOT NULL,
                    `unlinkedInvestments` REAL NOT NULL,
                    `voucherTotal` REAL NOT NULL,
                    `totalLiabilities` REAL NOT NULL,
                    `netWorth` REAL NOT NULL,
                    `isAutoCaptured` INTEGER NOT NULL DEFAULT 1,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tax_milestones` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `dueDateEpochDay` INTEGER NOT NULL,
                    `category` TEXT NOT NULL,
                    `estimatedAmount` REAL,
                    `accountId` TEXT,
                    `isRecurringAnnual` INTEGER NOT NULL DEFAULT 1,
                    `isCompleted` INTEGER NOT NULL DEFAULT 0,
                    `notes` TEXT NOT NULL DEFAULT '',
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `propertyId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `rewardProgramName` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `pointsPerEuro` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `pointValueEur` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `annualFeeEur` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `annualFeeRenewalMonth` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `billingPeriod` TEXT NOT NULL DEFAULT 'MONTHLY'")
            db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `previousAmount` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `renewalReminderDays` INTEGER NOT NULL DEFAULT 7")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `rental_properties` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `addressNote` TEXT NOT NULL DEFAULT '',
                    `purchasePrice` REAL NOT NULL DEFAULT 0.0,
                    `linkedIncomeSourceId` TEXT,
                    `linkedLoanId` TEXT,
                    `monthlyCondoFees` REAL NOT NULL DEFAULT 0.0,
                    `annualPropertyTax` REAL NOT NULL DEFAULT 0.0,
                    `annualInsurance` REAL NOT NULL DEFAULT 0.0,
                    `isActive` INTEGER NOT NULL DEFAULT 1,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `vatAmount` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `vatRatePercent` REAL DEFAULT NULL")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `receipt_attachments` (
                    `id` TEXT NOT NULL,
                    `transactionId` TEXT,
                    `splitGroupId` TEXT,
                    `localFilePath` TEXT NOT NULL,
                    `thumbnailPath` TEXT,
                    `mimeType` TEXT NOT NULL DEFAULT 'image/jpeg',
                    `fileSizeBytes` INTEGER NOT NULL DEFAULT 0,
                    `ocrSource` TEXT NOT NULL DEFAULT 'MLKIT',
                    `ocrRawText` TEXT NOT NULL DEFAULT '',
                    `extractedMerchant` TEXT,
                    `extractedTotal` REAL,
                    `extractedVatTotal` REAL,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_receipt_attachments_transactionId` ON `receipt_attachments` (`transactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_receipt_attachments_splitGroupId` ON `receipt_attachments` (`splitGroupId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `pending_bank_detections` (
                    `id` TEXT NOT NULL,
                    `eventType` TEXT NOT NULL,
                    `sourcePackage` TEXT NOT NULL,
                    `rawTitle` TEXT NOT NULL,
                    `rawText` TEXT NOT NULL,
                    `parsedAmount` REAL NOT NULL,
                    `parsedCurrency` TEXT NOT NULL DEFAULT 'EUR',
                    `parsedMerchant` TEXT NOT NULL,
                    `matchedCardId` TEXT,
                    `matchedCategoryId` TEXT,
                    `matchedIncomeEntryId` TEXT,
                    `detectedAtEpochMs` INTEGER NOT NULL,
                    `status` TEXT NOT NULL DEFAULT 'PENDING',
                    `dedupKey` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_bank_detections_status` ON `pending_bank_detections` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_bank_detections_dedupKey` ON `pending_bank_detections` (`dedupKey`)")
        }
    }

    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `category_envelopes` (
                    `id` TEXT NOT NULL,
                    `categoryId` TEXT NOT NULL,
                    `monthlyCap` REAL NOT NULL,
                    `rolloverMode` TEXT NOT NULL DEFAULT 'RESET_MONTHLY',
                    `rolloverCap` REAL,
                    `sinkingTargetAmount` REAL,
                    `sinkingTargetDateEpochDay` INTEGER,
                    `sinkingLinkedAccountId` TEXT,
                    `currentBalanceCarryover` REAL NOT NULL DEFAULT 0.0,
                    `isActive` INTEGER NOT NULL DEFAULT 1,
                    `sortOrder` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_envelopes_categoryId` ON `category_envelopes` (`categoryId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `envelope_cycle_snapshots` (
                    `id` TEXT NOT NULL,
                    `envelopeId` TEXT NOT NULL,
                    `cycleStartEpochDay` INTEGER NOT NULL,
                    `cycleEndEpochDay` INTEGER NOT NULL,
                    `cycleLabel` TEXT NOT NULL,
                    `openingCarryover` REAL NOT NULL,
                    `allocatedCap` REAL NOT NULL,
                    `spentAmount` REAL NOT NULL,
                    `closingCarryover` REAL NOT NULL,
                    `settledAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_envelope_cycle_snapshots_envelopeId_cycleStartEpochDay` ON `envelope_cycle_snapshots` (`envelopeId`, `cycleStartEpochDay`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `impulse_items` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `estimatedAmount` REAL NOT NULL,
                    `categoryId` TEXT,
                    `preferredCardId` TEXT,
                    `merchantUrlOrNote` TEXT NOT NULL DEFAULT '',
                    `reasonNote` TEXT NOT NULL DEFAULT '',
                    `coolingDays` INTEGER NOT NULL DEFAULT 14,
                    `addedAtEpochDay` INTEGER NOT NULL,
                    `unlockAtEpochDay` INTEGER NOT NULL,
                    `status` TEXT NOT NULL DEFAULT 'COOLING',
                    `resolvedAtEpochDay` INTEGER,
                    `linkedTransactionId` TEXT,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_impulse_items_status` ON `impulse_items` (`status`)")
        }
    }

    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `originalAmount` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `originalCurrency` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `fxRateToBase` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `fxFeeEur` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `fxRateSource` TEXT DEFAULT NULL")

            db.execSQL("ALTER TABLE `cards` ADD COLUMN `fxFeePercent` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `cards` ADD COLUMN `fxWeekendFeePercent` REAL NOT NULL DEFAULT 0.0")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mileage_entries` (
                    `id` TEXT NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `fiscalYear` INTEGER NOT NULL,
                    `origin` TEXT NOT NULL,
                    `destination` TEXT NOT NULL,
                    `isRoundTrip` INTEGER NOT NULL DEFAULT 0,
                    `oneWayDistanceKm` REAL NOT NULL,
                    `totalDistanceKm` REAL NOT NULL,
                    `vehicleType` TEXT NOT NULL DEFAULT 'CAR',
                    `fiscalHorsepowerCv` INTEGER NOT NULL DEFAULT 5,
                    `isElectric` INTEGER NOT NULL DEFAULT 0,
                    `ytdKmBeforeEntry` REAL NOT NULL DEFAULT 0.0,
                    `calculatedAmountEur` REAL NOT NULL DEFAULT 0.0,
                    `purposeNote` TEXT NOT NULL DEFAULT '',
                    `ndfBatchId` TEXT,
                    `linkedTransactionId` TEXT,
                    `tripTag` TEXT,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_mileage_entries_fiscalYear` ON `mileage_entries` (`fiscalYear`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_mileage_entries_ndfBatchId` ON `mileage_entries` (`ndfBatchId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `fx_rates_cache` (
                    `pairKey` TEXT NOT NULL,
                    `rate` REAL NOT NULL,
                    `rateDateIso` TEXT NOT NULL,
                    `fetchedAtEpochMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL DEFAULT 'FRANKFURTER_ECB',
                    PRIMARY KEY(`pairKey`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `split_groups` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `currency` TEXT NOT NULL DEFAULT 'EUR',
                    `linkedTripTag` TEXT,
                    `defaultRatioMePercent` REAL NOT NULL DEFAULT 50.0,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    `updatedAtEpochMs` INTEGER NOT NULL,
                    `originDeviceId` TEXT NOT NULL,
                    `isDeleted` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `split_participants` (
                    `id` TEXT NOT NULL,
                    `groupId` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL,
                    `isSelf` INTEGER NOT NULL DEFAULT 0,
                    `defaultWeight` REAL NOT NULL DEFAULT 1.0,
                    `updatedAtEpochMs` INTEGER NOT NULL,
                    `originDeviceId` TEXT NOT NULL,
                    `isDeleted` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_participants_groupId` ON `split_participants` (`groupId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `split_ledger_entries` (
                    `id` TEXT NOT NULL,
                    `groupId` TEXT NOT NULL,
                    `paidByParticipantId` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `splitMode` TEXT NOT NULL DEFAULT 'EQUAL',
                    `sharesJson` TEXT NOT NULL DEFAULT '{}',
                    `linkedTransactionId` TEXT,
                    `updatedAtEpochMs` INTEGER NOT NULL,
                    `originDeviceId` TEXT NOT NULL,
                    `isDeleted` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_ledger_entries_groupId` ON `split_ledger_entries` (`groupId`)")
        }
    }

    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `merchant_rules` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `matchField` TEXT NOT NULL DEFAULT 'MERCHANT',
                    `matchMode` TEXT NOT NULL DEFAULT 'CONTAINS',
                    `pattern` TEXT NOT NULL,
                    `targetCategoryId` TEXT,
                    `targetCardId` TEXT,
                    `targetTripTag` TEXT,
                    `setIsNdf` INTEGER,
                    `priority` INTEGER NOT NULL DEFAULT 100,
                    `isEnabled` INTEGER NOT NULL DEFAULT 1,
                    `matchCount` INTEGER NOT NULL DEFAULT 0,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_merchant_rules_priority` ON `merchant_rules` (`priority`, `isEnabled`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `saved_search_filters` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `queryText` TEXT NOT NULL DEFAULT '',
                    `cardIdsCsv` TEXT NOT NULL DEFAULT '',
                    `categoryIdsCsv` TEXT NOT NULL DEFAULT '',
                    `tripTag` TEXT,
                    `ndfFilter` TEXT NOT NULL DEFAULT 'ALL',
                    `minAmount` REAL,
                    `maxAmount` REAL,
                    `startEpochDay` INTEGER,
                    `endEpochDay` INTEGER,
                    `sortOrder` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `importBatchId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `externalFitId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `reconciliationId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isReconciled` INTEGER NOT NULL DEFAULT 0")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_importBatchId` ON `transactions` (`importBatchId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_externalFitId` ON `transactions` (`externalFitId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `statement_import_batches` (
                    `id` TEXT NOT NULL,
                    `accountId` TEXT,
                    `cardId` TEXT,
                    `sourceFormat` TEXT NOT NULL,
                    `bankPreset` TEXT NOT NULL,
                    `fileName` TEXT NOT NULL,
                    `importedAtEpochMs` INTEGER NOT NULL,
                    `rowCount` INTEGER NOT NULL,
                    `importedCount` INTEGER NOT NULL,
                    `mergedCount` INTEGER NOT NULL,
                    `skippedCount` INTEGER NOT NULL,
                    `statementStartEpochDay` INTEGER,
                    `statementEndEpochDay` INTEGER,
                    `statementClosingBalance` REAL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `account_reconciliations` (
                    `id` TEXT NOT NULL,
                    `accountId` TEXT NOT NULL,
                    `statementDateEpochDay` INTEGER NOT NULL,
                    `statementClosingBalance` REAL NOT NULL,
                    `trackedBalanceAtClose` REAL NOT NULL,
                    `differenceAmount` REAL NOT NULL,
                    `adjustmentTransactionId` TEXT,
                    `reconciledAtEpochMs` INTEGER NOT NULL,
                    `status` TEXT NOT NULL DEFAULT 'BALANCED',
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_reconciliations_accountId` ON `account_reconciliations` (`accountId`)")
        }
    }

    val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `savings_goals` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `iconName` TEXT NOT NULL DEFAULT 'savings',
                    `colorHex` TEXT NOT NULL DEFAULT '#10B981',
                    `targetAmount` REAL NOT NULL,
                    `currentAmount` REAL NOT NULL DEFAULT 0.0,
                    `monthlyContributionTarget` REAL,
                    `targetDateEpochDay` INTEGER,
                    `linkedAccountId` TEXT,
                    `assumedAnnualYieldPercent` REAL NOT NULL DEFAULT 0.0,
                    `isArchived` INTEGER NOT NULL DEFAULT 0,
                    `sortOrder` INTEGER NOT NULL DEFAULT 0,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `savings_goal_contributions` (
                    `id` TEXT NOT NULL,
                    `goalId` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `note` TEXT NOT NULL DEFAULT '',
                    `linkedTransferId` TEXT,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_contributions_goalId` ON `savings_goal_contributions` (`goalId`)")
        }
    }

    val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `e2ee_sync_spaces` (
                    `groupId` TEXT NOT NULL,
                    `driveFileId` TEXT,
                    `lastEtag` TEXT,
                    `wrappedKeyAlias` TEXT NOT NULL,
                    `keyFingerprintHex` TEXT NOT NULL,
                    `syncStatus` TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                    `lastSyncedAtEpochMs` INTEGER,
                    `autoSyncEnabled` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`groupId`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `salary_profiles` (
                    `id` INTEGER NOT NULL,
                    `mode` TEXT NOT NULL,
                    `simpleNetMonthly` REAL NOT NULL,
                    `simplePayDayOfMonth` INTEGER NOT NULL,
                    `annualGrossSalary` REAL NOT NULL,
                    `employmentStatus` TEXT NOT NULL,
                    `monthsPaidPerYear` INTEGER NOT NULL,
                    `annualBonusGross` REAL NOT NULL,
                    `customSocialRatePercent` REAL,
                    `monthlyMutuelleEmployee` REAL NOT NULL,
                    `monthlyTitresRestoEmployee` REAL NOT NULL,
                    `monthlyTransportReimbursed` REAL NOT NULL,
                    `pasRatePercent` REAL NOT NULL,
                    `useAutomaticPasEstimate` INTEGER NOT NULL,
                    `taxParts` REAL NOT NULL,
                    `isCoupleDeclaration` INTEGER NOT NULL,
                    `useFraisReels` INTEGER NOT NULL,
                    `manualFraisReelsAnnual` REAL NOT NULL,
                    `perAnnualContribution` REAL NOT NULL,
                    `dons66Annual` REAL NOT NULL,
                    `dons75Annual` REAL NOT NULL,
                    `emploiDomicileAnnual` REAL NOT NULL,
                    `fraisGardeAnnual` REAL NOT NULL,
                    `pinelAnnualReduction` REAL NOT NULL,
                    `otherTaxReductionAnnual` REAL NOT NULL,
                    `otherTaxCreditAnnual` REAL NOT NULL,
                    `manualNetImposableMonthlyOverride` REAL,
                    `importedPayslipCount` INTEGER NOT NULL,
                    `importedTaxNoticeYear` INTEGER,
                    `lastDocumentImportEpochMs` INTEGER,
                    `linkedIncomeSourceId` TEXT,
                    `updatedAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date_card` ON `transactions` (`dateEpochDay`, `cardId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_ndf_status` ON `transactions` (`isNdf`, `ndfStatus`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_category_date` ON `transactions` (`categoryId`, `dateEpochDay`)")
        }
    }

    val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `receipt_attachments` ADD COLUMN `returnDeadlineEpochDay` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `receipt_attachments` ADD COLUMN `warrantyExpiryEpochDay` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `receipt_attachments` ADD COLUMN `warrantyProviderNote` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `receipt_attachments` ADD COLUMN `serialNumberNote` TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `dividend_entries` (
                    `id` TEXT NOT NULL,
                    `symbol` TEXT NOT NULL,
                    `accountId` TEXT,
                    `wrapperType` TEXT NOT NULL DEFAULT 'CTO',
                    `exDateEpochDay` INTEGER,
                    `payDateEpochDay` INTEGER NOT NULL,
                    `grossAmount` REAL NOT NULL,
                    `withholdingTaxAmount` REAL NOT NULL DEFAULT 0.0,
                    `netAmount` REAL NOT NULL,
                    `currency` TEXT NOT NULL DEFAULT 'EUR',
                    `fxRateToBase` REAL NOT NULL DEFAULT 1.0,
                    `status` TEXT NOT NULL DEFAULT 'RECEIVED',
                    `reinvested` INTEGER NOT NULL DEFAULT 0,
                    `notes` TEXT NOT NULL DEFAULT '',
                    `createdAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_dividend_entries_payDate` ON `dividend_entries` (`payDateEpochDay`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_dividend_entries_symbol` ON `dividend_entries` (`symbol`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_dividend_entries_accountId` ON `dividend_entries` (`accountId`)")

            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `assetClass` TEXT NOT NULL DEFAULT 'STANDARD'")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'EUR'")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `linkedLoanId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `valuationDateEpochDay` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")

            db.execSQL("ALTER TABLE `loans` ADD COLUMN `annualInterestRatePercent` REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE `loans` ADD COLUMN `remainingPrincipalOverride` REAL DEFAULT NULL")
            db.execSQL("ALTER TABLE `loans` ADD COLUMN `minimumPaymentOverride` REAL DEFAULT NULL")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date_reconciled` ON `transactions` (`dateEpochDay`, `isReconciled`)")
        }
    }

    val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `e2ee_sync_spaces` ADD COLUMN `syncScopesCsv` TEXT NOT NULL DEFAULT 'SPLITS'")
            db.execSQL("ALTER TABLE `e2ee_sync_spaces` ADD COLUMN `envelopesLastSyncedAtEpochMs` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `e2ee_sync_spaces` ADD COLUMN `goalsLastSyncedAtEpochMs` INTEGER DEFAULT NULL")

            db.execSQL("ALTER TABLE `category_envelopes` ADD COLUMN `syncSpaceId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `category_envelopes` ADD COLUMN `updatedAtEpochMs` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `category_envelopes` ADD COLUMN `originDeviceId` TEXT NOT NULL DEFAULT 'local'")
            db.execSQL("ALTER TABLE `category_envelopes` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")

            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `syncSpaceId` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `updatedAtEpochMs` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `originDeviceId` TEXT NOT NULL DEFAULT 'local'")
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
        MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
        MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
        MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
        MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
        MIGRATION_21_22
    )
}
