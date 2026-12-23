package com.expenseless.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate
import java.util.UUID

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val type: String, // "CREDIT", "DEBIT", "MEAL_VOUCHER", "WALLET"
    val billingCutoffDay: Int = 25,
    val settlementMode: String = "IMMEDIATE", // "IMMEDIATE", "DEFERRED_MONTHLY", "RINGFENCED"
    val debitDayOfMonth: Int = 2,
    val linkedAccountId: String? = null,
    val rewardProgramName: String? = null,
    val pointsPerEuro: Double = 0.0,
    val pointValueEur: Double = 0.0,
    val annualFeeEur: Double = 0.0,
    val annualFeeRenewalMonth: Int? = null,
    val fxFeePercent: Double = 0.0,
    val fxWeekendFeePercent: Double = 0.0
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconName: String,
    val colorHex: String
)

@Entity(tableName = "installment_plans")
data class InstallmentPlanEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val totalAmount: Double,
    val installmentAmount: Double,
    val totalInstallments: Int,
    val paidInstallments: Int = 1,
    val cardId: String?,
    val categoryId: String?,
    val startDateEpochDay: Long,
    val status: String = "ACTIVE", // "ACTIVE", "COMPLETED"
    val comments: String = "",
    val tripTag: String? = null,
    val autoScheduleFuture: Boolean = true
) {
    val startLocalDate: LocalDate
        get() = LocalDate.ofEpochDay(startDateEpochDay)
}

@Entity(
    tableName = "installment_slices",
    indices = [
        Index(value = ["planId"]),
        Index(value = ["transactionId"])
    ]
)
data class InstallmentSliceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val installmentIndex: Int,
    val amount: Double,
    val dueDateEpochDay: Long,
    val paidDateEpochDay: Long? = null,
    val status: String = "UNPAID", // "PAID" or "UNPAID"
    val transactionId: String? = null
) {
    val dueLocalDate: LocalDate
        get() = LocalDate.ofEpochDay(dueDateEpochDay)

    val paidLocalDate: LocalDate?
        get() = paidDateEpochDay?.let { LocalDate.ofEpochDay(it) }
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["cardId"]),
        Index(value = ["categoryId"]),
        Index(value = ["place"]),
        Index(value = ["importBatchId"]),
        Index(value = ["externalFitId"]),
        Index(value = ["dateEpochDay", "cardId"], name = "index_transactions_date_card"),
        Index(value = ["isNdf", "ndfStatus"], name = "index_transactions_ndf_status"),
        Index(value = ["categoryId", "dateEpochDay"], name = "index_transactions_category_date"),
        Index(value = ["dateEpochDay", "isReconciled"], name = "index_transactions_date_reconciled")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateEpochDay: Long,
    val place: String,
    val comments: String = "",
    val amount: Double, // Positive = Expense, Negative = Reimbursement / Credit (e.g. -75.00€ NDF)
    val cardId: String?,
    val categoryId: String?,
    val isNdf: Boolean = false,
    val isInstallment: Boolean = false,
    val installmentIndex: Int? = null,
    val installmentTotal: Int? = null,
    val splitGroupId: String? = null,
    val tripTag: String? = null,
    val installmentPlanId: String? = null,
    val transactionStatus: String = "CONFIRMED", // "CONFIRMED" or "SCHEDULED"
    val ndfStatus: String = "NONE", // "NONE", "OPEN", "SUBMITTED", "SETTLED", "REFUND"
    val ndfBatchId: String? = null,
    val subscriptionId: String? = null,
    val loanId: String? = null,
    val propertyId: String? = null,
    val vatAmount: Double? = null,
    val vatRatePercent: Double? = null,
    val originalAmount: Double? = null,
    val originalCurrency: String? = null,
    val fxRateToBase: Double? = null,
    val fxFeeEur: Double = 0.0,
    val fxRateSource: String? = null,
    val importBatchId: String? = null,
    val externalFitId: String? = null,
    val reconciliationId: String? = null,
    val isReconciled: Boolean = false
) {
    val localDate: LocalDate
        get() = LocalDate.ofEpochDay(dateEpochDay)
}

@Entity(
    tableName = "receipt_attachments",
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["splitGroupId"])
    ]
)
data class ReceiptAttachmentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val transactionId: String? = null,
    val splitGroupId: String? = null,
    val localFilePath: String,
    val thumbnailPath: String? = null,
    val mimeType: String = "image/jpeg",
    val fileSizeBytes: Long = 0L,
    val ocrSource: String = "MLKIT", // "MLKIT", "GEMINI_VISION", "MANUAL"
    val ocrRawText: String = "",
    val extractedMerchant: String? = null,
    val extractedTotal: Double? = null,
    val extractedVatTotal: Double? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val returnDeadlineEpochDay: Long? = null,
    val warrantyExpiryEpochDay: Long? = null,
    val warrantyProviderNote: String = "",
    val serialNumberNote: String = ""
)

@Entity(
    tableName = "pending_bank_detections",
    indices = [
        Index(value = ["status"]),
        Index(value = ["dedupKey"])
    ]
)
data class PendingBankDetectionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val eventType: String, // "DEBIT", "CREDIT_INCOME", "REFUND"
    val sourcePackage: String,
    val rawTitle: String,
    val rawText: String,
    val parsedAmount: Double,
    val parsedCurrency: String = "EUR",
    val parsedMerchant: String,
    val matchedCardId: String? = null,
    val matchedCategoryId: String? = null,
    val matchedIncomeEntryId: String? = null,
    val detectedAtEpochMs: Long = System.currentTimeMillis(),
    val status: String = "PENDING", // "PENDING", "CONFIRMED", "DISMISSED"
    val dedupKey: String
)

@Entity(
    tableName = "category_envelopes",
    indices = [
        Index(value = ["categoryId"], unique = true)
    ]
)
data class CategoryEnvelopeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val categoryId: String,
    val monthlyCap: Double,
    val rolloverMode: String = "RESET_MONTHLY", // "RESET_MONTHLY", "ROLLOVER_SURPLUS", "ROLLOVER_BOTH", "SINKING_FUND"
    val rolloverCap: Double? = null,
    val sinkingTargetAmount: Double? = null,
    val sinkingTargetDateEpochDay: Long? = null,
    val sinkingLinkedAccountId: String? = null,
    val currentBalanceCarryover: Double = 0.0,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val syncSpaceId: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val originDeviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "envelope_cycle_snapshots",
    indices = [
        Index(value = ["envelopeId", "cycleStartEpochDay"], unique = true)
    ]
)
data class EnvelopeCycleSnapshotEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val envelopeId: String,
    val cycleStartEpochDay: Long,
    val cycleEndEpochDay: Long,
    val cycleLabel: String,
    val openingCarryover: Double,
    val allocatedCap: Double,
    val spentAmount: Double,
    val closingCarryover: Double,
    val settledAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "impulse_items",
    indices = [
        Index(value = ["status"])
    ]
)
data class ImpulseItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val estimatedAmount: Double,
    val categoryId: String? = null,
    val preferredCardId: String? = null,
    val merchantUrlOrNote: String = "",
    val reasonNote: String = "",
    val coolingDays: Int = 14, // 7, 14, 30
    val addedAtEpochDay: Long,
    val unlockAtEpochDay: Long,
    val status: String = "COOLING", // "COOLING", "READY", "RESISTED", "PURCHASED", "EXPIRED"
    val resolvedAtEpochDay: Long? = null,
    val linkedTransactionId: String? = null
)

@Entity(
    tableName = "mileage_entries",
    indices = [
        Index(value = ["fiscalYear"]),
        Index(value = ["ndfBatchId"])
    ]
)
data class MileageEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateEpochDay: Long,
    val fiscalYear: Int,
    val origin: String,
    val destination: String,
    val isRoundTrip: Boolean = false,
    val oneWayDistanceKm: Double,
    val totalDistanceKm: Double,
    val vehicleType: String = "CAR", // "CAR", "MOTORCYCLE", "MOPED"
    val fiscalHorsepowerCv: Int = 5,
    val isElectric: Boolean = false,
    val ytdKmBeforeEntry: Double = 0.0,
    val calculatedAmountEur: Double = 0.0,
    val purposeNote: String = "",
    val ndfBatchId: String? = null,
    val linkedTransactionId: String? = null,
    val tripTag: String? = null
)

@Entity(tableName = "fx_rates_cache")
data class FxRateCacheEntity(
    @PrimaryKey val pairKey: String, // e.g. "USD_EUR"
    val rate: Double,
    val rateDateIso: String,
    val fetchedAtEpochMs: Long = System.currentTimeMillis(),
    val source: String = "FRANKFURTER_ECB"
)

@Entity(tableName = "split_groups")
data class SplitGroupEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val currency: String = "EUR",
    val linkedTripTag: String? = null,
    val defaultRatioMePercent: Double = 50.0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val originDeviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "split_participants",
    indices = [
        Index(value = ["groupId"])
    ]
)
data class SplitParticipantEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val displayName: String,
    val isSelf: Boolean = false,
    val defaultWeight: Double = 1.0,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val originDeviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "split_ledger_entries",
    indices = [
        Index(value = ["groupId"])
    ]
)
data class SplitLedgerEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val paidByParticipantId: String,
    val amount: Double,
    val dateEpochDay: Long,
    val title: String,
    val splitMode: String = "EQUAL", // "EQUAL", "EXACT", "PERCENTAGE", "SETTLEMENT"
    val sharesJson: String = "{}",
    val linkedTransactionId: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val originDeviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Double,
    val billingDayOfMonth: Int,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val cardId: String,
    val categoryId: String,
    val status: String = "ACTIVE", // "ACTIVE", "STOPPED"
    val billingPeriod: String = "MONTHLY", // "MONTHLY", "YEARLY"
    val previousAmount: Double? = null,
    val renewalReminderDays: Int = 7
)

@Entity(tableName = "rental_properties")
data class RentalPropertyEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val addressNote: String = "",
    val purchasePrice: Double = 0.0,
    val linkedIncomeSourceId: String? = null,
    val linkedLoanId: String? = null,
    val monthlyCondoFees: Double = 0.0,
    val annualPropertyTax: Double = 0.0,
    val annualInsurance: Double = 0.0,
    val isActive: Boolean = true
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startDateEpochDay: Long,
    val durationMonths: Int,
    val paymentDayOfMonth: Int,
    val monthlyInstallment: Double,
    val cardId: String,
    val categoryId: String,
    val status: String = "ACTIVE", // "ACTIVE", "COMPLETED"
    val annualInterestRatePercent: Double = 0.0,
    val remainingPrincipalOverride: Double? = null,
    val minimumPaymentOverride: Double? = null
)

@Entity(tableName = "cycle_settings")
data class CycleSettingEntity(
    @PrimaryKey val id: Int = 1,
    val startDay: Int = 26, // Default 26th to 25th pay cycle
    val monthlyBudget: Double = 2200.0
)

@Entity(tableName = "income_sources")
data class IncomeSourceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val monthlyAmount: Double,
    val payDayOfMonth: Int = 26,
    val isActive: Boolean = true,
    val targetAccountId: String? = null,
    val targetCardId: String? = null,
    val incomeKind: String = "FIXED" // "FIXED", "VARIABLE_RECURRING"
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: String = "CHECKING", // "CHECKING", "SAVINGS", "VOUCHER", "INVESTMENT"
    val colorHex: String = "#1E293B",
    val balance: Double = 0.0,
    val minimumBuffer: Double = 0.0,
    val targetBalance: Double? = null,
    val apyPercent: Double? = null,
    val lastReconciledEpochMs: Long = System.currentTimeMillis(),
    val isArchived: Boolean = false,
    val regulatedCapAmount: Double? = null,
    val ytdInterestSeed: Double = 0.0,
    val openedDateEpochDay: Long? = null,
    val assetClass: String = "STANDARD", // 'STANDARD', 'REAL_ESTATE', 'SCPI', 'PEE', 'PERCO', 'PER', 'CRYPTO', 'ASSURANCE_VIE', 'CTO', 'PEA', 'OTHER'
    val currency: String = "EUR",
    val linkedLoanId: String? = null,
    val valuationDateEpochDay: Long? = null,
    val notes: String = ""
)

@Entity(tableName = "account_transfers")
data class AccountTransferEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateEpochDay: Long,
    val fromAccountId: String,
    val toAccountId: String, // Target AccountEntity id, or "card_settlement:<cardId>" for CARD_SETTLEMENT
    val amount: Double,
    val note: String = "",
    val kind: String = "TRANSFER" // "TRANSFER", "CARD_SETTLEMENT", "INVESTMENT_CONTRIBUTION"
)

@Entity(tableName = "income_entries")
data class IncomeEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sourceId: String? = null,
    val title: String,
    val targetAccountId: String? = null,
    val targetCardId: String? = null,
    val expectedDateEpochDay: Long,
    val expectedAmount: Double,
    val actualAmount: Double? = null,
    val receivedDateEpochDay: Long? = null,
    val status: String = "EXPECTED", // "EXPECTED", "RECEIVED", "SKIPPED"
    val notes: String = ""
)

@Entity(tableName = "tracked_stocks")
data class TrackedStockEntity(
    @PrimaryKey val symbol: String,
    val displayName: String,
    val exchange: String = "",
    val currency: String = "USD",
    val assetType: String = "STOCK", // "STOCK", "ETF", "INDEX"
    val lastPrice: Double = 0.0,
    val previousClose: Double = 0.0,
    val changeAmount: Double = 0.0,
    val changePercent: Double = 0.0,
    val dayHigh: Double = 0.0,
    val dayLow: Double = 0.0,
    val sparklineCsv: String = "",
    val lastUpdatedEpochMs: Long = 0L,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
    val sharesOwned: Double = 0.0,
    val averageBuyPrice: Double = 0.0,
    val holdingAccountId: String? = null,
    val targetAllocationPercent: Double? = null
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "cardId",
        entityColumn = "id"
    )
    val card: CardEntity?,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?
)

data class MerchantSuggestion(
    val place: String,
    val categoryId: String?,
    val cardId: String?,
    val usageCount: Int
)

@Entity(tableName = "net_worth_snapshots")
data class NetWorthSnapshotEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val snapshotDateEpochDay: Long,
    val cycleLabel: String,
    val cashAndSavings: Double,
    val portfolioValue: Double,
    val unlinkedInvestments: Double,
    val voucherTotal: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val isAutoCaptured: Boolean = true
)

@Entity(tableName = "tax_milestones")
data class TaxMilestoneEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dueDateEpochDay: Long,
    val category: String = "DECLARATION", // "DECLARATION", "TAXE_FONCIERE", "SOLDE_IR", "CUSTOM"
    val estimatedAmount: Double? = null,
    val accountId: String? = null,
    val isRecurringAnnual: Boolean = true,
    val isCompleted: Boolean = false,
    val notes: String = ""
)
