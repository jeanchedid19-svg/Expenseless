package com.expenseless.app.data

import com.expenseless.app.domain.AccountResolutionHelper
import com.expenseless.app.domain.InstallmentPlanManager
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Reader
import java.io.StringWriter
import java.io.Writer
import java.nio.charset.StandardCharsets
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlin.math.abs

data class AppBackupSnapshot(
    val schemaVersion: Int = AppBackupManager.CURRENT_SCHEMA_VERSION,
    val appVersion: String = "5.4.0",
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val cycleSetting: CycleSettingEntity? = null,
    val cards: List<CardEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val installmentPlans: List<InstallmentPlanEntity> = emptyList(),
    val installmentSlices: List<InstallmentSliceEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val incomeSources: List<IncomeSourceEntity> = emptyList(),
    val trackedStocks: List<TrackedStockEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val accountTransfers: List<AccountTransferEntity> = emptyList(),
    val incomeEntries: List<IncomeEntryEntity> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val taxMilestones: List<TaxMilestoneEntity> = emptyList(),
    val rentalProperties: List<RentalPropertyEntity> = emptyList(),
    val merchantRules: List<MerchantRuleEntity> = emptyList(),
    val savedSearchFilters: List<SavedSearchFilterEntity> = emptyList(),
    val receiptAttachments: List<ReceiptAttachmentEntity> = emptyList(),
    val pendingBankDetections: List<PendingBankDetectionEntity> = emptyList(),
    val categoryEnvelopes: List<CategoryEnvelopeEntity> = emptyList(),
    val envelopeCycleSnapshots: List<EnvelopeCycleSnapshotEntity> = emptyList(),
    val impulseItems: List<ImpulseItemEntity> = emptyList(),
    val mileageEntries: List<MileageEntryEntity> = emptyList(),
    val fxRatesCache: List<FxRateCacheEntity> = emptyList(),
    val splitGroups: List<SplitGroupEntity> = emptyList(),
    val splitParticipants: List<SplitParticipantEntity> = emptyList(),
    val splitLedgerEntries: List<SplitLedgerEntryEntity> = emptyList(),
    val statementImportBatches: List<StatementImportBatchEntity> = emptyList(),
    val accountReconciliations: List<AccountReconciliationEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsGoalContributions: List<SavingsGoalContributionEntity> = emptyList(),
    val e2eeSyncSpaces: List<E2eeSyncSpaceEntity> = emptyList(),
    val salaryProfiles: List<SalaryProfileEntity> = emptyList(),
    val dividendEntries: List<DividendEntryEntity> = emptyList(),
    val payloadSha256: String? = null
)

object AppBackupManager {

    const val CURRENT_SCHEMA_VERSION = 21
    const val MAX_BACKUP_BYTES = 100L * 1024L * 1024L
    const val MAX_JSON_DEPTH = 32

    fun exportJson(snapshot: AppBackupSnapshot): String {
        val sw = StringWriter(4096)
        exportJsonToWriter(snapshot, sw)
        return sw.toString()
    }

    fun exportJsonToOutputStream(snapshot: AppBackupSnapshot, outputStream: OutputStream) {
        val writer = BufferedWriter(OutputStreamWriter(outputStream, StandardCharsets.UTF_8))
        exportJsonToWriter(snapshot, writer)
        writer.flush()
    }

    fun exportJsonToWriter(snapshot: AppBackupSnapshot, writer: Writer) {
        val out = if (writer is BufferedWriter) writer else BufferedWriter(writer)
        val checksum = computePayloadSha256(snapshot)
        out.write("{\n")
        out.write("  \"schemaVersion\": ${snapshot.schemaVersion},\n")
        out.write("  \"appVersion\": ${jsonString(snapshot.appVersion)},\n")
        out.write("  \"exportedAtEpochMs\": ${snapshot.exportedAtEpochMs},\n")
        out.write("  \"payloadSha256\": ${jsonString(checksum)},\n")
        writePayloadSections(snapshot, out)
        out.write("\n}")
        out.flush()
    }

    fun importJsonFromReader(reader: Reader): AppBackupSnapshot {
        val sb = StringBuilder(4096)
        val buf = CharArray(8192)
        var totalChars = 0L
        while (true) {
            val read = reader.read(buf)
            if (read == -1) break
            totalChars += read
            if (totalChars > MAX_BACKUP_BYTES) {
                throw IllegalArgumentException("Backup file exceeds maximum safe size of 100 MB")
            }
            sb.append(buf, 0, read)
        }
        return importJson(sb.toString())
    }

    private fun computePayloadSha256(snapshot: AppBackupSnapshot): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val sink = object : OutputStream() {
            override fun write(b: Int) {}
            override fun write(b: ByteArray, off: Int, len: Int) {}
        }
        val dos = DigestOutputStream(sink, digest)
        val bw = BufferedWriter(OutputStreamWriter(dos, StandardCharsets.UTF_8))
        writePayloadSections(snapshot, bw)
        bw.flush()
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writePayloadSections(snapshot: AppBackupSnapshot, sb: Appendable) {
        sb.append("  \"cycle_settings\": ")
        if (snapshot.cycleSetting == null) {
            sb.append("null,\n")
        } else {
            val cs = snapshot.cycleSetting
            sb.append("{\n")
            sb.append("    \"id\": ").append(cs.id.toString()).append(",\n")
            sb.append("    \"startDay\": ").append(cs.startDay.toString()).append(",\n")
            sb.append("    \"monthlyBudget\": ").append(jsonNumber(cs.monthlyBudget)).append("\n")
            sb.append("  },\n")
        }

        appendObjectArray(sb, "cards", snapshot.cards) { c ->
            listOf(
                "id" to jsonString(c.id),
                "name" to jsonString(c.name),
                "colorHex" to jsonString(c.colorHex),
                "type" to jsonString(c.type),
                "billingCutoffDay" to c.billingCutoffDay.toString(),
                "settlementMode" to jsonString(c.settlementMode),
                "debitDayOfMonth" to c.debitDayOfMonth.toString(),
                "linkedAccountId" to jsonNullableString(c.linkedAccountId),
                "rewardProgramName" to jsonNullableString(c.rewardProgramName),
                "pointsPerEuro" to jsonNumber(c.pointsPerEuro),
                "pointValueEur" to jsonNumber(c.pointValueEur),
                "annualFeeEur" to jsonNumber(c.annualFeeEur),
                "annualFeeRenewalMonth" to jsonNullableInt(c.annualFeeRenewalMonth)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "categories", snapshot.categories) { cat ->
            listOf(
                "id" to jsonString(cat.id),
                "name" to jsonString(cat.name),
                "iconName" to jsonString(cat.iconName),
                "colorHex" to jsonString(cat.colorHex)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "installment_plans", snapshot.installmentPlans) { p ->
            listOf(
                "id" to jsonString(p.id),
                "title" to jsonString(p.title),
                "totalAmount" to jsonNumber(p.totalAmount),
                "installmentAmount" to jsonNumber(p.installmentAmount),
                "totalInstallments" to p.totalInstallments.toString(),
                "paidInstallments" to p.paidInstallments.toString(),
                "cardId" to jsonNullableString(p.cardId),
                "categoryId" to jsonNullableString(p.categoryId),
                "startDateEpochDay" to p.startDateEpochDay.toString(),
                "status" to jsonString(p.status),
                "comments" to jsonString(p.comments),
                "tripTag" to jsonNullableString(p.tripTag),
                "autoScheduleFuture" to p.autoScheduleFuture.toString()
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "installment_slices", snapshot.installmentSlices) { sl ->
            listOf(
                "id" to jsonString(sl.id),
                "planId" to jsonString(sl.planId),
                "installmentIndex" to sl.installmentIndex.toString(),
                "amount" to jsonNumber(sl.amount),
                "dueDateEpochDay" to sl.dueDateEpochDay.toString(),
                "paidDateEpochDay" to jsonNullableLong(sl.paidDateEpochDay),
                "status" to jsonString(sl.status),
                "transactionId" to jsonNullableString(sl.transactionId)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "subscriptions", snapshot.subscriptions) { s ->
            listOf(
                "id" to jsonString(s.id),
                "title" to jsonString(s.title),
                "amount" to jsonNumber(s.amount),
                "billingDayOfMonth" to s.billingDayOfMonth.toString(),
                "startDateEpochDay" to s.startDateEpochDay.toString(),
                "endDateEpochDay" to jsonNullableLong(s.endDateEpochDay),
                "cardId" to jsonString(s.cardId),
                "categoryId" to jsonString(s.categoryId),
                "status" to jsonString(s.status),
                "billingPeriod" to jsonString(s.billingPeriod),
                "previousAmount" to jsonNullableDouble(s.previousAmount),
                "renewalReminderDays" to s.renewalReminderDays.toString()
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "loans", snapshot.loans) { l ->
            listOf(
                "id" to jsonString(l.id),
                "title" to jsonString(l.title),
                "startDateEpochDay" to l.startDateEpochDay.toString(),
                "durationMonths" to l.durationMonths.toString(),
                "paymentDayOfMonth" to l.paymentDayOfMonth.toString(),
                "monthlyInstallment" to jsonNumber(l.monthlyInstallment),
                "cardId" to jsonString(l.cardId),
                "categoryId" to jsonString(l.categoryId),
                "status" to jsonString(l.status),
                "annualInterestRatePercent" to jsonNumber(l.annualInterestRatePercent),
                "remainingPrincipalOverride" to jsonNullableDouble(l.remainingPrincipalOverride),
                "minimumPaymentOverride" to jsonNullableDouble(l.minimumPaymentOverride)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "transactions", snapshot.transactions) { tx ->
            listOf(
                "id" to jsonString(tx.id),
                "dateEpochDay" to tx.dateEpochDay.toString(),
                "place" to jsonString(tx.place),
                "comments" to jsonString(tx.comments),
                "amount" to jsonNumber(tx.amount),
                "cardId" to jsonNullableString(tx.cardId),
                "categoryId" to jsonNullableString(tx.categoryId),
                "isNdf" to tx.isNdf.toString(),
                "isInstallment" to tx.isInstallment.toString(),
                "installmentIndex" to jsonNullableInt(tx.installmentIndex),
                "installmentTotal" to jsonNullableInt(tx.installmentTotal),
                "splitGroupId" to jsonNullableString(tx.splitGroupId),
                "tripTag" to jsonNullableString(tx.tripTag),
                "installmentPlanId" to jsonNullableString(tx.installmentPlanId),
                "transactionStatus" to jsonString(tx.transactionStatus),
                "ndfStatus" to jsonString(tx.ndfStatus),
                "ndfBatchId" to jsonNullableString(tx.ndfBatchId),
                "subscriptionId" to jsonNullableString(tx.subscriptionId),
                "loanId" to jsonNullableString(tx.loanId),
                "propertyId" to jsonNullableString(tx.propertyId)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "income_sources", snapshot.incomeSources) { inc ->
            listOf(
                "id" to jsonString(inc.id),
                "title" to jsonString(inc.title),
                "monthlyAmount" to jsonNumber(inc.monthlyAmount),
                "payDayOfMonth" to inc.payDayOfMonth.toString(),
                "isActive" to inc.isActive.toString(),
                "targetAccountId" to jsonNullableString(inc.targetAccountId),
                "targetCardId" to jsonNullableString(inc.targetCardId),
                "incomeKind" to jsonString(inc.incomeKind)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "tracked_stocks", snapshot.trackedStocks) { stock ->
            listOf(
                "symbol" to jsonString(stock.symbol),
                "displayName" to jsonString(stock.displayName),
                "exchange" to jsonString(stock.exchange),
                "currency" to jsonString(stock.currency),
                "assetType" to jsonString(stock.assetType),
                "lastPrice" to jsonNumber(stock.lastPrice),
                "previousClose" to jsonNumber(stock.previousClose),
                "changeAmount" to jsonNumber(stock.changeAmount),
                "changePercent" to jsonNumber(stock.changePercent),
                "dayHigh" to jsonNumber(stock.dayHigh),
                "dayLow" to jsonNumber(stock.dayLow),
                "sparklineCsv" to jsonString(stock.sparklineCsv),
                "lastUpdatedEpochMs" to stock.lastUpdatedEpochMs.toString(),
                "addedAtEpochMs" to stock.addedAtEpochMs.toString(),
                "sharesOwned" to jsonNumber(stock.sharesOwned),
                "averageBuyPrice" to jsonNumber(stock.averageBuyPrice),
                "holdingAccountId" to jsonNullableString(stock.holdingAccountId),
                "targetAllocationPercent" to jsonNullableDouble(stock.targetAllocationPercent)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "accounts", snapshot.accounts) { acc ->
            listOf(
                "id" to jsonString(acc.id),
                "name" to jsonString(acc.name),
                "type" to jsonString(acc.type),
                "colorHex" to jsonString(acc.colorHex),
                "balance" to jsonNumber(acc.balance),
                "minimumBuffer" to jsonNumber(acc.minimumBuffer),
                "targetBalance" to jsonNullableDouble(acc.targetBalance),
                "apyPercent" to jsonNullableDouble(acc.apyPercent),
                "lastReconciledEpochMs" to acc.lastReconciledEpochMs.toString(),
                "isArchived" to acc.isArchived.toString(),
                "regulatedCapAmount" to jsonNullableDouble(acc.regulatedCapAmount),
                "ytdInterestSeed" to jsonNumber(acc.ytdInterestSeed),
                "openedDateEpochDay" to jsonNullableLong(acc.openedDateEpochDay),
                "assetClass" to jsonString(acc.assetClass),
                "currency" to jsonString(acc.currency),
                "linkedLoanId" to jsonNullableString(acc.linkedLoanId),
                "valuationDateEpochDay" to jsonNullableLong(acc.valuationDateEpochDay),
                "notes" to jsonString(acc.notes)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "account_transfers", snapshot.accountTransfers) { tr ->
            listOf(
                "id" to jsonString(tr.id),
                "dateEpochDay" to tr.dateEpochDay.toString(),
                "fromAccountId" to jsonString(tr.fromAccountId),
                "toAccountId" to jsonString(tr.toAccountId),
                "amount" to jsonNumber(tr.amount),
                "note" to jsonString(tr.note),
                "kind" to jsonString(tr.kind)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "income_entries", snapshot.incomeEntries) { entry ->
            listOf(
                "id" to jsonString(entry.id),
                "sourceId" to jsonNullableString(entry.sourceId),
                "title" to jsonString(entry.title),
                "targetAccountId" to jsonNullableString(entry.targetAccountId),
                "targetCardId" to jsonNullableString(entry.targetCardId),
                "expectedDateEpochDay" to entry.expectedDateEpochDay.toString(),
                "expectedAmount" to jsonNumber(entry.expectedAmount),
                "actualAmount" to jsonNullableDouble(entry.actualAmount),
                "receivedDateEpochDay" to jsonNullableLong(entry.receivedDateEpochDay),
                "status" to jsonString(entry.status),
                "notes" to jsonString(entry.notes)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "net_worth_snapshots", snapshot.netWorthSnapshots) { snap ->
            listOf(
                "id" to jsonString(snap.id),
                "snapshotDateEpochDay" to snap.snapshotDateEpochDay.toString(),
                "cycleLabel" to jsonString(snap.cycleLabel),
                "cashAndSavings" to jsonNumber(snap.cashAndSavings),
                "portfolioValue" to jsonNumber(snap.portfolioValue),
                "unlinkedInvestments" to jsonNumber(snap.unlinkedInvestments),
                "voucherTotal" to jsonNumber(snap.voucherTotal),
                "totalLiabilities" to jsonNumber(snap.totalLiabilities),
                "netWorth" to jsonNumber(snap.netWorth),
                "isAutoCaptured" to snap.isAutoCaptured.toString()
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "tax_milestones", snapshot.taxMilestones) { ms ->
            listOf(
                "id" to jsonString(ms.id),
                "title" to jsonString(ms.title),
                "dueDateEpochDay" to ms.dueDateEpochDay.toString(),
                "category" to jsonString(ms.category),
                "estimatedAmount" to jsonNullableDouble(ms.estimatedAmount),
                "accountId" to jsonNullableString(ms.accountId),
                "isRecurringAnnual" to ms.isRecurringAnnual.toString(),
                "isCompleted" to ms.isCompleted.toString(),
                "notes" to jsonString(ms.notes)
            )
        }
        sb.append(",\n")

        appendObjectArray(sb, "rental_properties", snapshot.rentalProperties) { prop ->
            listOf(
                "id" to jsonString(prop.id),
                "name" to jsonString(prop.name),
                "addressNote" to jsonString(prop.addressNote),
                "purchasePrice" to jsonNumber(prop.purchasePrice),
                "linkedIncomeSourceId" to jsonNullableString(prop.linkedIncomeSourceId),
                "linkedLoanId" to jsonNullableString(prop.linkedLoanId),
                "monthlyCondoFees" to jsonNumber(prop.monthlyCondoFees),
                "annualPropertyTax" to jsonNumber(prop.annualPropertyTax),
                "annualInsurance" to jsonNumber(prop.annualInsurance),
                "isActive" to prop.isActive.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "merchant_rules", snapshot.merchantRules) { r ->
            listOf(
                "id" to jsonString(r.id),
                "name" to jsonString(r.name),
                "matchField" to jsonString(r.matchField),
                "matchMode" to jsonString(r.matchMode),
                "pattern" to jsonString(r.pattern),
                "targetCategoryId" to jsonNullableString(r.targetCategoryId),
                "targetCardId" to jsonNullableString(r.targetCardId),
                "targetTripTag" to jsonNullableString(r.targetTripTag),
                "setIsNdf" to (r.setIsNdf?.toString() ?: "null"),
                "priority" to r.priority.toString(),
                "isEnabled" to r.isEnabled.toString(),
                "matchCount" to r.matchCount.toString(),
                "createdAtEpochMs" to r.createdAtEpochMs.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "saved_search_filters", snapshot.savedSearchFilters) { f ->
            listOf(
                "id" to jsonString(f.id),
                "name" to jsonString(f.name),
                "queryText" to jsonString(f.queryText),
                "cardIdsCsv" to jsonString(f.cardIdsCsv),
                "categoryIdsCsv" to jsonString(f.categoryIdsCsv),
                "tripTag" to jsonNullableString(f.tripTag),
                "ndfFilter" to jsonString(f.ndfFilter),
                "minAmount" to jsonNullableDouble(f.minAmount),
                "maxAmount" to jsonNullableDouble(f.maxAmount),
                "startEpochDay" to (f.startEpochDay?.toString() ?: "null"),
                "endEpochDay" to (f.endEpochDay?.toString() ?: "null"),
                "sortOrder" to f.sortOrder.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "receipt_attachments", snapshot.receiptAttachments) { r ->
            listOf(
                "id" to jsonString(r.id),
                "transactionId" to jsonNullableString(r.transactionId),
                "splitGroupId" to jsonNullableString(r.splitGroupId),
                "localFilePath" to jsonString(r.localFilePath),
                "thumbnailPath" to jsonNullableString(r.thumbnailPath),
                "mimeType" to jsonString(r.mimeType),
                "fileSizeBytes" to r.fileSizeBytes.toString(),
                "ocrSource" to jsonString(r.ocrSource),
                "ocrRawText" to jsonString(r.ocrRawText),
                "extractedMerchant" to jsonNullableString(r.extractedMerchant),
                "extractedTotal" to jsonNullableDouble(r.extractedTotal),
                "extractedVatTotal" to jsonNullableDouble(r.extractedVatTotal),
                "createdAtEpochMs" to r.createdAtEpochMs.toString(),
                "returnDeadlineEpochDay" to (r.returnDeadlineEpochDay?.toString() ?: "null"),
                "warrantyExpiryEpochDay" to (r.warrantyExpiryEpochDay?.toString() ?: "null"),
                "warrantyProviderNote" to jsonString(r.warrantyProviderNote),
                "serialNumberNote" to jsonString(r.serialNumberNote)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "pending_bank_detections", snapshot.pendingBankDetections) { p ->
            listOf(
                "id" to jsonString(p.id),
                "eventType" to jsonString(p.eventType),
                "sourcePackage" to jsonString(p.sourcePackage),
                "rawTitle" to jsonString(p.rawTitle),
                "rawText" to jsonString(p.rawText),
                "parsedAmount" to jsonNumber(p.parsedAmount),
                "parsedCurrency" to jsonString(p.parsedCurrency),
                "parsedMerchant" to jsonString(p.parsedMerchant),
                "matchedCardId" to jsonNullableString(p.matchedCardId),
                "matchedCategoryId" to jsonNullableString(p.matchedCategoryId),
                "matchedIncomeEntryId" to jsonNullableString(p.matchedIncomeEntryId),
                "detectedAtEpochMs" to p.detectedAtEpochMs.toString(),
                "status" to jsonString(p.status),
                "dedupKey" to jsonString(p.dedupKey)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "category_envelopes", snapshot.categoryEnvelopes) { e ->
            listOf(
                "id" to jsonString(e.id),
                "categoryId" to jsonString(e.categoryId),
                "monthlyCap" to jsonNumber(e.monthlyCap),
                "rolloverMode" to jsonString(e.rolloverMode),
                "rolloverCap" to jsonNullableDouble(e.rolloverCap),
                "sinkingTargetAmount" to jsonNullableDouble(e.sinkingTargetAmount),
                "sinkingTargetDateEpochDay" to (e.sinkingTargetDateEpochDay?.toString() ?: "null"),
                "sinkingLinkedAccountId" to jsonNullableString(e.sinkingLinkedAccountId),
                "currentBalanceCarryover" to jsonNumber(e.currentBalanceCarryover),
                "isActive" to e.isActive.toString(),
                "sortOrder" to e.sortOrder.toString(),
                "syncSpaceId" to jsonNullableString(e.syncSpaceId),
                "updatedAtEpochMs" to e.updatedAtEpochMs.toString(),
                "originDeviceId" to jsonString(e.originDeviceId),
                "isDeleted" to e.isDeleted.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "envelope_cycle_snapshots", snapshot.envelopeCycleSnapshots) { s ->
            listOf(
                "id" to jsonString(s.id),
                "envelopeId" to jsonString(s.envelopeId),
                "cycleStartEpochDay" to s.cycleStartEpochDay.toString(),
                "cycleEndEpochDay" to s.cycleEndEpochDay.toString(),
                "cycleLabel" to jsonString(s.cycleLabel),
                "openingCarryover" to jsonNumber(s.openingCarryover),
                "allocatedCap" to jsonNumber(s.allocatedCap),
                "spentAmount" to jsonNumber(s.spentAmount),
                "closingCarryover" to jsonNumber(s.closingCarryover),
                "settledAtEpochMs" to s.settledAtEpochMs.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "impulse_items", snapshot.impulseItems) { i ->
            listOf(
                "id" to jsonString(i.id),
                "title" to jsonString(i.title),
                "estimatedAmount" to jsonNumber(i.estimatedAmount),
                "categoryId" to jsonNullableString(i.categoryId),
                "preferredCardId" to jsonNullableString(i.preferredCardId),
                "merchantUrlOrNote" to jsonString(i.merchantUrlOrNote),
                "reasonNote" to jsonString(i.reasonNote),
                "coolingDays" to i.coolingDays.toString(),
                "addedAtEpochDay" to i.addedAtEpochDay.toString(),
                "unlockAtEpochDay" to i.unlockAtEpochDay.toString(),
                "status" to jsonString(i.status),
                "resolvedAtEpochDay" to (i.resolvedAtEpochDay?.toString() ?: "null"),
                "linkedTransactionId" to jsonNullableString(i.linkedTransactionId)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "mileage_entries", snapshot.mileageEntries) { m ->
            listOf(
                "id" to jsonString(m.id),
                "dateEpochDay" to m.dateEpochDay.toString(),
                "fiscalYear" to m.fiscalYear.toString(),
                "origin" to jsonString(m.origin),
                "destination" to jsonString(m.destination),
                "isRoundTrip" to m.isRoundTrip.toString(),
                "oneWayDistanceKm" to jsonNumber(m.oneWayDistanceKm),
                "totalDistanceKm" to jsonNumber(m.totalDistanceKm),
                "vehicleType" to jsonString(m.vehicleType),
                "fiscalHorsepowerCv" to m.fiscalHorsepowerCv.toString(),
                "isElectric" to m.isElectric.toString(),
                "ytdKmBeforeEntry" to jsonNumber(m.ytdKmBeforeEntry),
                "calculatedAmountEur" to jsonNumber(m.calculatedAmountEur),
                "purposeNote" to jsonString(m.purposeNote),
                "ndfBatchId" to jsonNullableString(m.ndfBatchId),
                "linkedTransactionId" to jsonNullableString(m.linkedTransactionId),
                "tripTag" to jsonNullableString(m.tripTag)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "fx_rates_cache", snapshot.fxRatesCache) { fx ->
            listOf(
                "pairKey" to jsonString(fx.pairKey),
                "rate" to jsonNumber(fx.rate),
                "rateDateIso" to jsonString(fx.rateDateIso),
                "fetchedAtEpochMs" to fx.fetchedAtEpochMs.toString(),
                "source" to jsonString(fx.source)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "split_groups", snapshot.splitGroups) { g ->
            listOf(
                "id" to jsonString(g.id),
                "name" to jsonString(g.name),
                "currency" to jsonString(g.currency),
                "linkedTripTag" to jsonNullableString(g.linkedTripTag),
                "defaultRatioMePercent" to jsonNumber(g.defaultRatioMePercent),
                "createdAtEpochMs" to g.createdAtEpochMs.toString(),
                "updatedAtEpochMs" to g.updatedAtEpochMs.toString(),
                "originDeviceId" to jsonString(g.originDeviceId),
                "isDeleted" to g.isDeleted.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "split_participants", snapshot.splitParticipants) { p ->
            listOf(
                "id" to jsonString(p.id),
                "groupId" to jsonString(p.groupId),
                "displayName" to jsonString(p.displayName),
                "isSelf" to p.isSelf.toString(),
                "defaultWeight" to jsonNumber(p.defaultWeight),
                "updatedAtEpochMs" to p.updatedAtEpochMs.toString(),
                "originDeviceId" to jsonString(p.originDeviceId),
                "isDeleted" to p.isDeleted.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "split_ledger_entries", snapshot.splitLedgerEntries) { e ->
            listOf(
                "id" to jsonString(e.id),
                "groupId" to jsonString(e.groupId),
                "paidByParticipantId" to jsonString(e.paidByParticipantId),
                "amount" to jsonNumber(e.amount),
                "dateEpochDay" to e.dateEpochDay.toString(),
                "title" to jsonString(e.title),
                "splitMode" to jsonString(e.splitMode),
                "sharesJson" to jsonString(e.sharesJson),
                "linkedTransactionId" to jsonNullableString(e.linkedTransactionId),
                "updatedAtEpochMs" to e.updatedAtEpochMs.toString(),
                "originDeviceId" to jsonString(e.originDeviceId),
                "isDeleted" to e.isDeleted.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "statement_import_batches", snapshot.statementImportBatches) { b ->
            listOf(
                "id" to jsonString(b.id),
                "accountId" to jsonNullableString(b.accountId),
                "cardId" to jsonNullableString(b.cardId),
                "sourceFormat" to jsonString(b.sourceFormat),
                "bankPreset" to jsonString(b.bankPreset),
                "fileName" to jsonString(b.fileName),
                "importedAtEpochMs" to b.importedAtEpochMs.toString(),
                "rowCount" to b.rowCount.toString(),
                "importedCount" to b.importedCount.toString(),
                "mergedCount" to b.mergedCount.toString(),
                "skippedCount" to b.skippedCount.toString(),
                "statementStartEpochDay" to (b.statementStartEpochDay?.toString() ?: "null"),
                "statementEndEpochDay" to (b.statementEndEpochDay?.toString() ?: "null"),
                "statementClosingBalance" to jsonNullableDouble(b.statementClosingBalance)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "account_reconciliations", snapshot.accountReconciliations) { r ->
            listOf(
                "id" to jsonString(r.id),
                "accountId" to jsonString(r.accountId),
                "statementDateEpochDay" to r.statementDateEpochDay.toString(),
                "statementClosingBalance" to jsonNumber(r.statementClosingBalance),
                "trackedBalanceAtClose" to jsonNumber(r.trackedBalanceAtClose),
                "differenceAmount" to jsonNumber(r.differenceAmount),
                "adjustmentTransactionId" to jsonNullableString(r.adjustmentTransactionId),
                "reconciledAtEpochMs" to r.reconciledAtEpochMs.toString(),
                "status" to jsonString(r.status)
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "savings_goals", snapshot.savingsGoals) { g ->
            listOf(
                "id" to jsonString(g.id),
                "name" to jsonString(g.name),
                "iconName" to jsonString(g.iconName),
                "colorHex" to jsonString(g.colorHex),
                "targetAmount" to jsonNumber(g.targetAmount),
                "currentAmount" to jsonNumber(g.currentAmount),
                "monthlyContributionTarget" to jsonNullableDouble(g.monthlyContributionTarget),
                "targetDateEpochDay" to (g.targetDateEpochDay?.toString() ?: "null"),
                "linkedAccountId" to jsonNullableString(g.linkedAccountId),
                "assumedAnnualYieldPercent" to jsonNumber(g.assumedAnnualYieldPercent),
                "isArchived" to g.isArchived.toString(),
                "sortOrder" to g.sortOrder.toString(),
                "createdAtEpochMs" to g.createdAtEpochMs.toString(),
                "syncSpaceId" to jsonNullableString(g.syncSpaceId),
                "updatedAtEpochMs" to g.updatedAtEpochMs.toString(),
                "originDeviceId" to jsonString(g.originDeviceId),
                "isDeleted" to g.isDeleted.toString()
            )
        }
        sb.append(",\n")
        appendObjectArray(sb, "savings_goal_contributions", snapshot.savingsGoalContributions) { c ->
            listOf(
                "id" to jsonString(c.id),
                "goalId" to jsonString(c.goalId),
                "amount" to jsonNumber(c.amount),
                "dateEpochDay" to c.dateEpochDay.toString(),
                "note" to jsonString(c.note),
                "linkedTransferId" to jsonNullableString(c.linkedTransferId)
            )
        }
        // Backup v17: E2EE sync space METADATA ONLY (never export Keystore-wrapped key material)
        sb.append(",\n")
        appendObjectArray(sb, "e2ee_sync_spaces", snapshot.e2eeSyncSpaces) { s ->
            listOf(
                "groupId" to jsonString(s.groupId),
                "driveFileId" to jsonNullableString(s.driveFileId),
                "lastEtag" to jsonNullableString(s.lastEtag),
                "wrappedKeyAlias" to jsonString(s.wrappedKeyAlias),
                "keyFingerprintHex" to jsonString(s.keyFingerprintHex),
                "syncStatus" to jsonString(s.syncStatus),
                "lastSyncedAtEpochMs" to (s.lastSyncedAtEpochMs?.toString() ?: "null"),
                "autoSyncEnabled" to s.autoSyncEnabled.toString(),
                "syncScopesCsv" to jsonString(s.syncScopesCsv),
                "envelopesLastSyncedAtEpochMs" to jsonNullableLong(s.envelopesLastSyncedAtEpochMs),
                "goalsLastSyncedAtEpochMs" to jsonNullableLong(s.goalsLastSyncedAtEpochMs)
            )
        }
        // Backup v18: Salary & French Income Tax profile (no raw uploaded documents)
        sb.append(",\n")
        appendObjectArray(sb, "salary_profiles", snapshot.salaryProfiles) { p ->
            listOf(
                "id" to p.id.toString(),
                "mode" to jsonString(p.mode),
                "simpleNetMonthly" to jsonNumber(p.simpleNetMonthly),
                "simplePayDayOfMonth" to p.simplePayDayOfMonth.toString(),
                "annualGrossSalary" to jsonNumber(p.annualGrossSalary),
                "employmentStatus" to jsonString(p.employmentStatus),
                "monthsPaidPerYear" to p.monthsPaidPerYear.toString(),
                "annualBonusGross" to jsonNumber(p.annualBonusGross),
                "customSocialRatePercent" to (p.customSocialRatePercent?.let { jsonNumber(it) } ?: "null"),
                "monthlyMutuelleEmployee" to jsonNumber(p.monthlyMutuelleEmployee),
                "monthlyTitresRestoEmployee" to jsonNumber(p.monthlyTitresRestoEmployee),
                "monthlyTransportReimbursed" to jsonNumber(p.monthlyTransportReimbursed),
                "pasRatePercent" to jsonNumber(p.pasRatePercent),
                "useAutomaticPasEstimate" to p.useAutomaticPasEstimate.toString(),
                "taxParts" to jsonNumber(p.taxParts),
                "isCoupleDeclaration" to p.isCoupleDeclaration.toString(),
                "useFraisReels" to p.useFraisReels.toString(),
                "manualFraisReelsAnnual" to jsonNumber(p.manualFraisReelsAnnual),
                "perAnnualContribution" to jsonNumber(p.perAnnualContribution),
                "dons66Annual" to jsonNumber(p.dons66Annual),
                "dons75Annual" to jsonNumber(p.dons75Annual),
                "emploiDomicileAnnual" to jsonNumber(p.emploiDomicileAnnual),
                "fraisGardeAnnual" to jsonNumber(p.fraisGardeAnnual),
                "pinelAnnualReduction" to jsonNumber(p.pinelAnnualReduction),
                "otherTaxReductionAnnual" to jsonNumber(p.otherTaxReductionAnnual),
                "otherTaxCreditAnnual" to jsonNumber(p.otherTaxCreditAnnual),
                "manualNetImposableMonthlyOverride" to (p.manualNetImposableMonthlyOverride?.let { jsonNumber(it) } ?: "null"),
                "importedPayslipCount" to p.importedPayslipCount.toString(),
                "importedTaxNoticeYear" to jsonNullableInt(p.importedTaxNoticeYear),
                "lastDocumentImportEpochMs" to (p.lastDocumentImportEpochMs?.toString() ?: "null"),
                "linkedIncomeSourceId" to jsonNullableString(p.linkedIncomeSourceId),
                "updatedAtEpochMs" to p.updatedAtEpochMs.toString()
            )
        }
        // Backup v20: Dividend & Passive Income Ledger
        sb.append(",\n")
        appendObjectArray(sb, "dividend_entries", snapshot.dividendEntries) { d ->
            listOf(
                "id" to jsonString(d.id),
                "symbol" to jsonString(d.symbol),
                "accountId" to jsonNullableString(d.accountId),
                "wrapperType" to jsonString(d.wrapperType),
                "exDateEpochDay" to jsonNullableLong(d.exDateEpochDay),
                "payDateEpochDay" to d.payDateEpochDay.toString(),
                "grossAmount" to jsonNumber(d.grossAmount),
                "withholdingTaxAmount" to jsonNumber(d.withholdingTaxAmount),
                "netAmount" to jsonNumber(d.netAmount),
                "currency" to jsonString(d.currency),
                "fxRateToBase" to jsonNumber(d.fxRateToBase),
                "status" to jsonString(d.status),
                "reinvested" to d.reinvested.toString(),
                "notes" to jsonString(d.notes),
                "createdAtEpochMs" to d.createdAtEpochMs.toString()
            )
        }
    }

    fun importJson(jsonString: String): AppBackupSnapshot {
        val rawBytes = jsonString.toByteArray(StandardCharsets.UTF_8).size.toLong()
        if (rawBytes > MAX_BACKUP_BYTES) {
            throw IllegalArgumentException("Backup file exceeds maximum safe size of 100 MB")
        }
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty")
        }
        val root = JsonParser(trimmed).parseRootObject()
        val hasKnownSection = listOf(
            "cards",
            "categories",
            "transactions",
            "installment_plans",
            "installment_slices",
            "subscriptions",
            "loans",
            "cycle_settings",
            "income_sources",
            "tracked_stocks",
            "accounts",
            "account_transfers",
            "income_entries",
            "net_worth_snapshots",
            "tax_milestones",
            "rental_properties",
            "salary_profiles",
            "dividend_entries"
        ).any { root.containsKey(it) }
        if (!hasKnownSection) {
            throw IllegalArgumentException("File does not contain valid Expenseless backup data")
        }

        val schemaVersion = root.intOr("schemaVersion", CURRENT_SCHEMA_VERSION)
        if (schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Unsupported backup schema version: $schemaVersion (supported: 1..$CURRENT_SCHEMA_VERSION)"
            )
        }
        val appVersion = root.stringOr("appVersion", "1.4.0")
        val exportedAt = root.longOr("exportedAtEpochMs", System.currentTimeMillis())
        val expectedSha256 = root.stringOrNull("payloadSha256")?.takeIf { it.isNotBlank() }

        val accounts = root.arrayOfObjects("accounts").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AccountEntity(
                id = id,
                name = obj.stringOr("name", "Account"),
                type = obj.stringOr("type", "CHECKING"),
                colorHex = obj.stringOr("colorHex", "#1E293B"),
                balance = obj.doubleOr("balance", 0.0),
                minimumBuffer = obj.doubleOr("minimumBuffer", 0.0).coerceAtLeast(0.0),
                targetBalance = obj.doubleOrNull("targetBalance"),
                apyPercent = obj.doubleOrNull("apyPercent"),
                lastReconciledEpochMs = obj.longOr("lastReconciledEpochMs", exportedAt),
                isArchived = obj.booleanOr("isArchived", false),
                regulatedCapAmount = obj.doubleOrNull("regulatedCapAmount")?.coerceAtLeast(0.0),
                ytdInterestSeed = obj.doubleOr("ytdInterestSeed", 0.0).coerceAtLeast(0.0),
                openedDateEpochDay = obj.longOrNull("openedDateEpochDay"),
                assetClass = obj.stringOr("assetClass", "STANDARD").ifBlank { "STANDARD" },
                currency = obj.stringOr("currency", "EUR").ifBlank { "EUR" }.uppercase(),
                linkedLoanId = obj.stringOrNull("linkedLoanId"),
                valuationDateEpochDay = obj.longOrNull("valuationDateEpochDay"),
                notes = obj.stringOr("notes", "")
            )
        }.distinctBy { it.id }
        val defaultCheckingAccountId = AccountResolutionHelper.resolveDefaultCheckingAccountId(accounts)
        val defaultVoucherAccountId = AccountResolutionHelper.resolveDefaultVoucherAccountId(accounts)

        val cycleObj = root.objectOrNull("cycle_settings")
        val cycleSetting = cycleObj?.let { obj ->
            CycleSettingEntity(
                id = obj.intOr("id", 1),
                startDay = obj.intOr("startDay", 1).coerceIn(1, 28),
                monthlyBudget = obj.doubleOr("monthlyBudget", 2000.0).coerceAtLeast(0.0)
            )
        }

        val cards = root.arrayOfObjects("cards").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = obj.stringOr("name", "Card")
            val type = obj.stringOr("type", "DEBIT")
            val nameLower = name.lowercase()
            val inferredMode = when {
                id == "card_amex" || nameLower.contains("amex") || nameLower.contains("american express") -> "DEFERRED_MONTHLY"
                id == "card_edenred" || type == "MEAL_VOUCHER" || nameLower.contains("edenred") || nameLower.contains("swile") || nameLower.contains("ticket") -> "RINGFENCED"
                else -> "IMMEDIATE"
            }
            val inferredDebitDay = when (inferredMode) {
                "DEFERRED_MONTHLY" -> 2
                "RINGFENCED" -> 31
                else -> 2
            }
            val inferredLinkedAccount = when {
                inferredMode == "RINGFENCED" -> defaultVoucherAccountId
                id == "card_revolut" || nameLower.contains("revolut") -> null
                else -> defaultCheckingAccountId
            }
            CardEntity(
                id = id,
                name = name,
                colorHex = obj.stringOr("colorHex", "#64748B"),
                type = type,
                billingCutoffDay = obj.intOr("billingCutoffDay", 25).coerceIn(1, 31),
                settlementMode = obj.stringOrNull("settlementMode")?.takeIf { it.isNotBlank() } ?: inferredMode,
                debitDayOfMonth = obj.intOr("debitDayOfMonth", inferredDebitDay).coerceIn(1, 31),
                linkedAccountId = if (obj.containsKey("linkedAccountId")) {
                    obj.stringOrNull("linkedAccountId")
                } else {
                    inferredLinkedAccount
                },
                rewardProgramName = obj.stringOrNull("rewardProgramName"),
                pointsPerEuro = obj.doubleOr("pointsPerEuro", 0.0).coerceAtLeast(0.0),
                pointValueEur = obj.doubleOr("pointValueEur", 0.0).coerceAtLeast(0.0),
                annualFeeEur = obj.doubleOr("annualFeeEur", 0.0).coerceAtLeast(0.0),
                annualFeeRenewalMonth = obj.intOrNull("annualFeeRenewalMonth")?.coerceIn(1, 12)
            )
        }

        val categories = root.arrayOfObjects("categories").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            CategoryEntity(
                id = id,
                name = obj.stringOr("name", "Other"),
                iconName = obj.stringOr("iconName", "Category"),
                colorHex = obj.stringOr("colorHex", "#94A3B8")
            )
        }

        val plans = root.arrayOfObjects("installment_plans").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            InstallmentPlanEntity(
                id = id,
                title = obj.stringOr("title", "Installment Plan"),
                totalAmount = obj.doubleOr("totalAmount", 0.0),
                installmentAmount = obj.doubleOr("installmentAmount", 0.0),
                totalInstallments = obj.intOr("totalInstallments", 1).coerceAtLeast(1),
                paidInstallments = obj.intOr("paidInstallments", 0).coerceAtLeast(0),
                cardId = obj.stringOrNull("cardId"),
                categoryId = obj.stringOrNull("categoryId"),
                startDateEpochDay = obj.longOr("startDateEpochDay", 0L),
                status = obj.stringOr("status", "ACTIVE"),
                comments = obj.stringOr("comments", ""),
                tripTag = obj.stringOrNull("tripTag"),
                autoScheduleFuture = obj.booleanOr("autoScheduleFuture", true)
            )
        }

        val parsedSlices = root.arrayOfObjects("installment_slices").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val planId = obj.stringOrNull("planId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            InstallmentSliceEntity(
                id = id,
                planId = planId,
                installmentIndex = obj.intOr("installmentIndex", 1).coerceAtLeast(1),
                amount = obj.doubleOr("amount", 0.0).coerceAtLeast(0.0),
                dueDateEpochDay = obj.longOr("dueDateEpochDay", 0L),
                paidDateEpochDay = obj.longOrNull("paidDateEpochDay"),
                status = obj.stringOr("status", "UNPAID"),
                transactionId = obj.stringOrNull("transactionId")
            )
        }

        val subscriptions = root.arrayOfObjects("subscriptions").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SubscriptionEntity(
                id = id,
                title = obj.stringOr("title", "Subscription"),
                amount = obj.doubleOr("amount", 0.0),
                billingDayOfMonth = obj.intOr("billingDayOfMonth", 1).coerceIn(1, 31),
                startDateEpochDay = obj.longOr("startDateEpochDay", 0L),
                endDateEpochDay = obj.longOrNull("endDateEpochDay"),
                cardId = obj.stringOr("cardId", ""),
                categoryId = obj.stringOr("categoryId", ""),
                status = obj.stringOr("status", "ACTIVE"),
                billingPeriod = obj.stringOr("billingPeriod", "MONTHLY"),
                previousAmount = obj.doubleOrNull("previousAmount")?.coerceAtLeast(0.0),
                renewalReminderDays = obj.intOr("renewalReminderDays", 7).coerceIn(1, 60)
            )
        }

        val loans = root.arrayOfObjects("loans").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            LoanEntity(
                id = id,
                title = obj.stringOr("title", "Loan"),
                startDateEpochDay = obj.longOr("startDateEpochDay", 0L),
                durationMonths = obj.intOr("durationMonths", 12).coerceAtLeast(1),
                paymentDayOfMonth = obj.intOr("paymentDayOfMonth", 5).coerceIn(1, 31),
                monthlyInstallment = obj.doubleOr("monthlyInstallment", 0.0),
                cardId = obj.stringOr("cardId", ""),
                categoryId = obj.stringOr("categoryId", ""),
                status = obj.stringOr("status", "ACTIVE"),
                annualInterestRatePercent = obj.doubleOr("annualInterestRatePercent", 0.0).coerceAtLeast(0.0),
                remainingPrincipalOverride = obj.doubleOrNull("remainingPrincipalOverride")?.coerceAtLeast(0.0),
                minimumPaymentOverride = obj.doubleOrNull("minimumPaymentOverride")?.coerceAtLeast(0.0)
            )
        }.distinctBy { it.id }

        val transactions = root.arrayOfObjects("transactions").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            TransactionEntity(
                id = id,
                dateEpochDay = obj.longOr("dateEpochDay", 0L),
                place = obj.stringOr("place", ""),
                comments = obj.stringOr("comments", ""),
                amount = obj.doubleOr("amount", 0.0),
                cardId = obj.stringOrNull("cardId"),
                categoryId = obj.stringOrNull("categoryId"),
                isNdf = obj.booleanOr("isNdf", false),
                isInstallment = obj.booleanOr("isInstallment", false),
                installmentIndex = obj.intOrNull("installmentIndex"),
                installmentTotal = obj.intOrNull("installmentTotal"),
                splitGroupId = obj.stringOrNull("splitGroupId"),
                tripTag = obj.stringOrNull("tripTag"),
                installmentPlanId = obj.stringOrNull("installmentPlanId"),
                transactionStatus = obj.stringOr("transactionStatus", "CONFIRMED"),
                ndfStatus = obj.stringOr("ndfStatus", "NONE"),
                ndfBatchId = obj.stringOrNull("ndfBatchId"),
                subscriptionId = obj.stringOrNull("subscriptionId"),
                loanId = obj.stringOrNull("loanId"),
                propertyId = obj.stringOrNull("propertyId")
            )
        }

        val incomeSources = root.arrayOfObjects("income_sources").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val parsedTargetAccount = if (obj.containsKey("targetAccountId")) {
                obj.stringOrNull("targetAccountId")
            } else {
                defaultCheckingAccountId
            }
            IncomeSourceEntity(
                id = id,
                title = obj.stringOr("title", "Income"),
                monthlyAmount = obj.doubleOr("monthlyAmount", 0.0).coerceAtLeast(0.0),
                payDayOfMonth = obj.intOr("payDayOfMonth", 26).coerceIn(1, 31),
                isActive = obj.booleanOr("isActive", true),
                targetAccountId = parsedTargetAccount,
                targetCardId = obj.stringOrNull("targetCardId"),
                incomeKind = obj.stringOr("incomeKind", "FIXED")
            )
        }

        val trackedStocks = root.arrayOfObjects("tracked_stocks").mapNotNull { obj ->
            val symbol = obj.stringOrNull("symbol")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            TrackedStockEntity(
                symbol = symbol,
                displayName = obj.stringOr("displayName", symbol),
                exchange = obj.stringOr("exchange", ""),
                currency = obj.stringOr("currency", "USD"),
                assetType = obj.stringOr("assetType", "STOCK"),
                lastPrice = obj.doubleOr("lastPrice", 0.0),
                previousClose = obj.doubleOr("previousClose", 0.0),
                changeAmount = obj.doubleOr("changeAmount", 0.0),
                changePercent = obj.doubleOr("changePercent", 0.0),
                dayHigh = obj.doubleOr("dayHigh", 0.0),
                dayLow = obj.doubleOr("dayLow", 0.0),
                sparklineCsv = obj.stringOr("sparklineCsv", ""),
                lastUpdatedEpochMs = obj.longOr("lastUpdatedEpochMs", 0L),
                addedAtEpochMs = obj.longOr("addedAtEpochMs", System.currentTimeMillis()),
                sharesOwned = obj.doubleOr("sharesOwned", 0.0).coerceAtLeast(0.0),
                averageBuyPrice = obj.doubleOr("averageBuyPrice", 0.0).coerceAtLeast(0.0),
                holdingAccountId = obj.stringOrNull("holdingAccountId"),
                targetAllocationPercent = obj.doubleOrNull("targetAllocationPercent")?.coerceIn(0.0, 100.0)
            )
        }

        val accountTransfers = root.arrayOfObjects("account_transfers").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AccountTransferEntity(
                id = id,
                dateEpochDay = obj.longOr("dateEpochDay", 0L),
                fromAccountId = obj.stringOr("fromAccountId", ""),
                toAccountId = obj.stringOr("toAccountId", ""),
                amount = obj.doubleOr("amount", 0.0),
                note = obj.stringOr("note", ""),
                kind = obj.stringOr("kind", "TRANSFER")
            )
        }

        val incomeEntries = root.arrayOfObjects("income_entries").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            IncomeEntryEntity(
                id = id,
                sourceId = obj.stringOrNull("sourceId"),
                title = obj.stringOr("title", "Income"),
                targetAccountId = obj.stringOrNull("targetAccountId"),
                targetCardId = obj.stringOrNull("targetCardId"),
                expectedDateEpochDay = obj.longOr("expectedDateEpochDay", 0L),
                expectedAmount = obj.doubleOr("expectedAmount", 0.0),
                actualAmount = obj.doubleOrNull("actualAmount"),
                receivedDateEpochDay = obj.longOrNull("receivedDateEpochDay"),
                status = obj.stringOr("status", "EXPECTED"),
                notes = obj.stringOr("notes", "")
            )
        }

        val netWorthSnapshots = root.arrayOfObjects("net_worth_snapshots").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            NetWorthSnapshotEntity(
                id = id,
                snapshotDateEpochDay = obj.longOr("snapshotDateEpochDay", 0L),
                cycleLabel = obj.stringOr("cycleLabel", ""),
                cashAndSavings = obj.doubleOr("cashAndSavings", 0.0),
                portfolioValue = obj.doubleOr("portfolioValue", 0.0),
                unlinkedInvestments = obj.doubleOr("unlinkedInvestments", 0.0),
                voucherTotal = obj.doubleOr("voucherTotal", 0.0),
                totalLiabilities = obj.doubleOr("totalLiabilities", 0.0),
                netWorth = obj.doubleOr("netWorth", 0.0),
                isAutoCaptured = obj.booleanOr("isAutoCaptured", true)
            )
        }

        val taxMilestones = root.arrayOfObjects("tax_milestones").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            TaxMilestoneEntity(
                id = id,
                title = obj.stringOr("title", "Tax Milestone"),
                dueDateEpochDay = obj.longOr("dueDateEpochDay", 0L),
                category = obj.stringOr("category", "DECLARATION"),
                estimatedAmount = obj.doubleOrNull("estimatedAmount"),
                accountId = obj.stringOrNull("accountId"),
                isRecurringAnnual = obj.booleanOr("isRecurringAnnual", true),
                isCompleted = obj.booleanOr("isCompleted", false),
                notes = obj.stringOr("notes", "")
            )
        }

        val rentalProperties = root.arrayOfObjects("rental_properties").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            RentalPropertyEntity(
                id = id,
                name = obj.stringOr("name", "Rental Property"),
                addressNote = obj.stringOr("addressNote", ""),
                purchasePrice = obj.doubleOr("purchasePrice", 0.0).coerceAtLeast(0.0),
                linkedIncomeSourceId = obj.stringOrNull("linkedIncomeSourceId"),
                linkedLoanId = obj.stringOrNull("linkedLoanId"),
                monthlyCondoFees = obj.doubleOr("monthlyCondoFees", 0.0).coerceAtLeast(0.0),
                annualPropertyTax = obj.doubleOr("annualPropertyTax", 0.0).coerceAtLeast(0.0),
                annualInsurance = obj.doubleOr("annualInsurance", 0.0).coerceAtLeast(0.0),
                isActive = obj.booleanOr("isActive", true)
            )
        }

        val resolvedSlices = if (parsedSlices.isNotEmpty()) {
            parsedSlices
        } else if (plans.isNotEmpty()) {
            InstallmentPlanManager.synthesizeSlicesForPlans(plans, transactions)
        } else {
            emptyList()
        }

        val merchantRules = root.arrayOfObjects("merchant_rules").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            MerchantRuleEntity(
                id = id,
                name = obj.stringOr("name", "Rule"),
                matchField = obj.stringOr("matchField", "MERCHANT"),
                matchMode = obj.stringOr("matchMode", "CONTAINS"),
                pattern = obj.stringOr("pattern", ""),
                targetCategoryId = obj.stringOrNull("targetCategoryId"),
                targetCardId = obj.stringOrNull("targetCardId"),
                targetTripTag = obj.stringOrNull("targetTripTag"),
                setIsNdf = obj["setIsNdf"] as? Boolean,
                priority = obj.intOr("priority", 100),
                isEnabled = obj.booleanOr("isEnabled", true),
                matchCount = obj.intOr("matchCount", 0),
                createdAtEpochMs = obj.longOr("createdAtEpochMs", exportedAt)
            )
        }
        val savedSearchFilters = root.arrayOfObjects("saved_search_filters").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SavedSearchFilterEntity(
                id = id,
                name = obj.stringOr("name", "Filter"),
                queryText = obj.stringOr("queryText", ""),
                cardIdsCsv = obj.stringOr("cardIdsCsv", ""),
                categoryIdsCsv = obj.stringOr("categoryIdsCsv", ""),
                tripTag = obj.stringOrNull("tripTag"),
                ndfFilter = obj.stringOr("ndfFilter", "ALL"),
                minAmount = obj.doubleOrNull("minAmount"),
                maxAmount = obj.doubleOrNull("maxAmount"),
                startEpochDay = obj.longOrNull("startEpochDay"),
                endEpochDay = obj.longOrNull("endEpochDay"),
                sortOrder = obj.intOr("sortOrder", 0)
            )
        }
        val receiptAttachments = root.arrayOfObjects("receipt_attachments").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val path = obj.stringOrNull("localFilePath") ?: return@mapNotNull null
            ReceiptAttachmentEntity(
                id = id,
                transactionId = obj.stringOrNull("transactionId"),
                splitGroupId = obj.stringOrNull("splitGroupId"),
                localFilePath = path,
                thumbnailPath = obj.stringOrNull("thumbnailPath"),
                mimeType = obj.stringOr("mimeType", "image/jpeg"),
                fileSizeBytes = obj.longOr("fileSizeBytes", 0L),
                ocrSource = obj.stringOr("ocrSource", "MLKIT"),
                ocrRawText = obj.stringOr("ocrRawText", ""),
                extractedMerchant = obj.stringOrNull("extractedMerchant"),
                extractedTotal = obj.doubleOrNull("extractedTotal"),
                extractedVatTotal = obj.doubleOrNull("extractedVatTotal"),
                createdAtEpochMs = obj.longOr("createdAtEpochMs", exportedAt),
                returnDeadlineEpochDay = obj.longOrNull("returnDeadlineEpochDay"),
                warrantyExpiryEpochDay = obj.longOrNull("warrantyExpiryEpochDay"),
                warrantyProviderNote = obj.stringOr("warrantyProviderNote", ""),
                serialNumberNote = obj.stringOr("serialNumberNote", "")
            )
        }
        val pendingBankDetections = root.arrayOfObjects("pending_bank_detections").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            PendingBankDetectionEntity(
                id = id,
                eventType = obj.stringOr("eventType", "DEBIT"),
                sourcePackage = obj.stringOr("sourcePackage", ""),
                rawTitle = obj.stringOr("rawTitle", ""),
                rawText = obj.stringOr("rawText", ""),
                parsedAmount = obj.doubleOr("parsedAmount", 0.0),
                parsedCurrency = obj.stringOr("parsedCurrency", "EUR"),
                parsedMerchant = obj.stringOr("parsedMerchant", ""),
                matchedCardId = obj.stringOrNull("matchedCardId"),
                matchedCategoryId = obj.stringOrNull("matchedCategoryId"),
                matchedIncomeEntryId = obj.stringOrNull("matchedIncomeEntryId"),
                detectedAtEpochMs = obj.longOr("detectedAtEpochMs", exportedAt),
                status = obj.stringOr("status", "PENDING"),
                dedupKey = obj.stringOr("dedupKey", id)
            )
        }
        val categoryEnvelopes = root.arrayOfObjects("category_envelopes").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val catId = obj.stringOrNull("categoryId") ?: return@mapNotNull null
            CategoryEnvelopeEntity(
                id = id,
                categoryId = catId,
                monthlyCap = obj.doubleOr("monthlyCap", 0.0),
                rolloverMode = obj.stringOr("rolloverMode", "RESET_MONTHLY"),
                rolloverCap = obj.doubleOrNull("rolloverCap"),
                sinkingTargetAmount = obj.doubleOrNull("sinkingTargetAmount"),
                sinkingTargetDateEpochDay = obj.longOrNull("sinkingTargetDateEpochDay"),
                sinkingLinkedAccountId = obj.stringOrNull("sinkingLinkedAccountId"),
                currentBalanceCarryover = obj.doubleOr("currentBalanceCarryover", 0.0),
                isActive = obj.booleanOr("isActive", true),
                sortOrder = obj.intOr("sortOrder", 0),
                syncSpaceId = obj.stringOrNull("syncSpaceId"),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", 0L),
                originDeviceId = obj.stringOr("originDeviceId", "local"),
                isDeleted = obj.booleanOr("isDeleted", false)
            )
        }
        val envelopeCycleSnapshots = root.arrayOfObjects("envelope_cycle_snapshots").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val envId = obj.stringOrNull("envelopeId") ?: return@mapNotNull null
            EnvelopeCycleSnapshotEntity(
                id = id,
                envelopeId = envId,
                cycleStartEpochDay = obj.longOr("cycleStartEpochDay", 0L),
                cycleEndEpochDay = obj.longOr("cycleEndEpochDay", 0L),
                cycleLabel = obj.stringOr("cycleLabel", ""),
                openingCarryover = obj.doubleOr("openingCarryover", 0.0),
                allocatedCap = obj.doubleOr("allocatedCap", 0.0),
                spentAmount = obj.doubleOr("spentAmount", 0.0),
                closingCarryover = obj.doubleOr("closingCarryover", 0.0),
                settledAtEpochMs = obj.longOr("settledAtEpochMs", exportedAt)
            )
        }
        val impulseItems = root.arrayOfObjects("impulse_items").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ImpulseItemEntity(
                id = id,
                title = obj.stringOr("title", ""),
                estimatedAmount = obj.doubleOr("estimatedAmount", 0.0),
                categoryId = obj.stringOrNull("categoryId"),
                preferredCardId = obj.stringOrNull("preferredCardId"),
                merchantUrlOrNote = obj.stringOr("merchantUrlOrNote", ""),
                reasonNote = obj.stringOr("reasonNote", ""),
                coolingDays = obj.intOr("coolingDays", 14),
                addedAtEpochDay = obj.longOr("addedAtEpochDay", 0L),
                unlockAtEpochDay = obj.longOr("unlockAtEpochDay", 0L),
                status = obj.stringOr("status", "COOLING"),
                resolvedAtEpochDay = obj.longOrNull("resolvedAtEpochDay"),
                linkedTransactionId = obj.stringOrNull("linkedTransactionId")
            )
        }
        val mileageEntries = root.arrayOfObjects("mileage_entries").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            MileageEntryEntity(
                id = id,
                dateEpochDay = obj.longOr("dateEpochDay", 0L),
                fiscalYear = obj.intOr("fiscalYear", 2026),
                origin = obj.stringOr("origin", ""),
                destination = obj.stringOr("destination", ""),
                isRoundTrip = obj.booleanOr("isRoundTrip", false),
                oneWayDistanceKm = obj.doubleOr("oneWayDistanceKm", 0.0),
                totalDistanceKm = obj.doubleOr("totalDistanceKm", 0.0),
                vehicleType = obj.stringOr("vehicleType", "CAR"),
                fiscalHorsepowerCv = obj.intOr("fiscalHorsepowerCv", 5),
                isElectric = obj.booleanOr("isElectric", false),
                ytdKmBeforeEntry = obj.doubleOr("ytdKmBeforeEntry", 0.0),
                calculatedAmountEur = obj.doubleOr("calculatedAmountEur", 0.0),
                purposeNote = obj.stringOr("purposeNote", ""),
                ndfBatchId = obj.stringOrNull("ndfBatchId"),
                linkedTransactionId = obj.stringOrNull("linkedTransactionId"),
                tripTag = obj.stringOrNull("tripTag")
            )
        }
        val fxRatesCache = root.arrayOfObjects("fx_rates_cache").mapNotNull { obj ->
            val key = obj.stringOrNull("pairKey")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            FxRateCacheEntity(
                pairKey = key,
                rate = obj.doubleOr("rate", 1.0),
                rateDateIso = obj.stringOr("rateDateIso", ""),
                fetchedAtEpochMs = obj.longOr("fetchedAtEpochMs", exportedAt),
                source = obj.stringOr("source", "FRANKFURTER_ECB")
            )
        }
        val splitGroups = root.arrayOfObjects("split_groups").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SplitGroupEntity(
                id = id,
                name = obj.stringOr("name", "Group"),
                currency = obj.stringOr("currency", "EUR"),
                linkedTripTag = obj.stringOrNull("linkedTripTag"),
                defaultRatioMePercent = obj.doubleOr("defaultRatioMePercent", 50.0),
                createdAtEpochMs = obj.longOr("createdAtEpochMs", exportedAt),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", exportedAt),
                originDeviceId = obj.stringOr("originDeviceId", "local"),
                isDeleted = obj.booleanOr("isDeleted", false)
            )
        }
        val splitParticipants = root.arrayOfObjects("split_participants").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val groupId = obj.stringOrNull("groupId") ?: return@mapNotNull null
            SplitParticipantEntity(
                id = id,
                groupId = groupId,
                displayName = obj.stringOr("displayName", ""),
                isSelf = obj.booleanOr("isSelf", false),
                defaultWeight = obj.doubleOr("defaultWeight", 1.0),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", exportedAt),
                originDeviceId = obj.stringOr("originDeviceId", "local"),
                isDeleted = obj.booleanOr("isDeleted", false)
            )
        }
        val splitLedgerEntries = root.arrayOfObjects("split_ledger_entries").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val groupId = obj.stringOrNull("groupId") ?: return@mapNotNull null
            SplitLedgerEntryEntity(
                id = id,
                groupId = groupId,
                paidByParticipantId = obj.stringOr("paidByParticipantId", ""),
                amount = obj.doubleOr("amount", 0.0),
                dateEpochDay = obj.longOr("dateEpochDay", 0L),
                title = obj.stringOr("title", ""),
                splitMode = obj.stringOr("splitMode", "EQUAL"),
                sharesJson = obj.stringOr("sharesJson", "{}"),
                linkedTransactionId = obj.stringOrNull("linkedTransactionId"),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", exportedAt),
                originDeviceId = obj.stringOr("originDeviceId", "local"),
                isDeleted = obj.booleanOr("isDeleted", false)
            )
        }
        val statementImportBatches = root.arrayOfObjects("statement_import_batches").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            StatementImportBatchEntity(
                id = id,
                accountId = obj.stringOrNull("accountId"),
                cardId = obj.stringOrNull("cardId"),
                sourceFormat = obj.stringOr("sourceFormat", "OFX"),
                bankPreset = obj.stringOr("bankPreset", "AUTO"),
                fileName = obj.stringOr("fileName", ""),
                importedAtEpochMs = obj.longOr("importedAtEpochMs", exportedAt),
                rowCount = obj.intOr("rowCount", 0),
                importedCount = obj.intOr("importedCount", 0),
                mergedCount = obj.intOr("mergedCount", 0),
                skippedCount = obj.intOr("skippedCount", 0),
                statementStartEpochDay = obj.longOrNull("statementStartEpochDay"),
                statementEndEpochDay = obj.longOrNull("statementEndEpochDay"),
                statementClosingBalance = obj.doubleOrNull("statementClosingBalance")
            )
        }
        val accountReconciliations = root.arrayOfObjects("account_reconciliations").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val accountId = obj.stringOrNull("accountId") ?: return@mapNotNull null
            AccountReconciliationEntity(
                id = id,
                accountId = accountId,
                statementDateEpochDay = obj.longOr("statementDateEpochDay", 0L),
                statementClosingBalance = obj.doubleOr("statementClosingBalance", 0.0),
                trackedBalanceAtClose = obj.doubleOr("trackedBalanceAtClose", 0.0),
                differenceAmount = obj.doubleOr("differenceAmount", 0.0),
                adjustmentTransactionId = obj.stringOrNull("adjustmentTransactionId"),
                reconciledAtEpochMs = obj.longOr("reconciledAtEpochMs", exportedAt),
                status = obj.stringOr("status", "BALANCED")
            )
        }
        val savingsGoals = root.arrayOfObjects("savings_goals").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SavingsGoalEntity(
                id = id,
                name = obj.stringOr("name", "Goal"),
                iconName = obj.stringOr("iconName", "savings"),
                colorHex = obj.stringOr("colorHex", "#10B981"),
                targetAmount = obj.doubleOr("targetAmount", 0.0),
                currentAmount = obj.doubleOr("currentAmount", 0.0),
                monthlyContributionTarget = obj.doubleOrNull("monthlyContributionTarget"),
                targetDateEpochDay = obj.longOrNull("targetDateEpochDay"),
                linkedAccountId = obj.stringOrNull("linkedAccountId"),
                assumedAnnualYieldPercent = obj.doubleOr("assumedAnnualYieldPercent", 0.0),
                isArchived = obj.booleanOr("isArchived", false),
                sortOrder = obj.intOr("sortOrder", 0),
                createdAtEpochMs = obj.longOr("createdAtEpochMs", exportedAt),
                syncSpaceId = obj.stringOrNull("syncSpaceId"),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", 0L),
                originDeviceId = obj.stringOr("originDeviceId", "local"),
                isDeleted = obj.booleanOr("isDeleted", false)
            )
        }
        val savingsGoalContributions = root.arrayOfObjects("savings_goal_contributions").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val goalId = obj.stringOrNull("goalId") ?: return@mapNotNull null
            SavingsGoalContributionEntity(
                id = id,
                goalId = goalId,
                amount = obj.doubleOr("amount", 0.0),
                dateEpochDay = obj.longOr("dateEpochDay", 0L),
                note = obj.stringOr("note", ""),
                linkedTransferId = obj.stringOrNull("linkedTransferId")
            )
        }
        val e2eeSyncSpaces = root.arrayOfObjects("e2ee_sync_spaces").mapNotNull { obj ->
            val groupId = obj.stringOrNull("groupId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val alias = obj.stringOrNull("wrappedKeyAlias")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val fingerprint = obj.stringOr("keyFingerprintHex", "")
            E2eeSyncSpaceEntity(
                groupId = groupId,
                driveFileId = obj.stringOrNull("driveFileId"),
                lastEtag = obj.stringOrNull("lastEtag"),
                wrappedKeyAlias = alias,
                keyFingerprintHex = fingerprint,
                syncStatus = obj.stringOr("syncStatus", "LOCAL_ONLY"),
                lastSyncedAtEpochMs = obj.longOrNull("lastSyncedAtEpochMs"),
                autoSyncEnabled = obj.booleanOr("autoSyncEnabled", false),
                syncScopesCsv = obj.stringOr("syncScopesCsv", "SPLITS").ifBlank { "SPLITS" },
                envelopesLastSyncedAtEpochMs = obj.longOrNull("envelopesLastSyncedAtEpochMs"),
                goalsLastSyncedAtEpochMs = obj.longOrNull("goalsLastSyncedAtEpochMs")
            )
        }

        val salaryProfiles = root.arrayOfObjects("salary_profiles").map { obj ->
            SalaryProfileEntity(
                id = obj.intOr("id", 1),
                mode = obj.stringOr("mode", SalaryProfileEntity.MODE_SIMPLE_NET),
                simpleNetMonthly = obj.doubleOr("simpleNetMonthly", 0.0),
                simplePayDayOfMonth = obj.intOr("simplePayDayOfMonth", 28),
                annualGrossSalary = obj.doubleOr("annualGrossSalary", 0.0),
                employmentStatus = obj.stringOr("employmentStatus", SalaryProfileEntity.STATUS_CADRE),
                monthsPaidPerYear = obj.intOr("monthsPaidPerYear", 12),
                annualBonusGross = obj.doubleOr("annualBonusGross", 0.0),
                customSocialRatePercent = obj.doubleOrNull("customSocialRatePercent"),
                monthlyMutuelleEmployee = obj.doubleOr("monthlyMutuelleEmployee", 0.0),
                monthlyTitresRestoEmployee = obj.doubleOr("monthlyTitresRestoEmployee", 0.0),
                monthlyTransportReimbursed = obj.doubleOr("monthlyTransportReimbursed", 0.0),
                pasRatePercent = obj.doubleOr("pasRatePercent", 0.0),
                useAutomaticPasEstimate = obj.booleanOr("useAutomaticPasEstimate", true),
                taxParts = obj.doubleOr("taxParts", 1.0),
                isCoupleDeclaration = obj.booleanOr("isCoupleDeclaration", false),
                useFraisReels = obj.booleanOr("useFraisReels", false),
                manualFraisReelsAnnual = obj.doubleOr("manualFraisReelsAnnual", 0.0),
                perAnnualContribution = obj.doubleOr("perAnnualContribution", 0.0),
                dons66Annual = obj.doubleOr("dons66Annual", 0.0),
                dons75Annual = obj.doubleOr("dons75Annual", 0.0),
                emploiDomicileAnnual = obj.doubleOr("emploiDomicileAnnual", 0.0),
                fraisGardeAnnual = obj.doubleOr("fraisGardeAnnual", 0.0),
                pinelAnnualReduction = obj.doubleOr("pinelAnnualReduction", 0.0),
                otherTaxReductionAnnual = obj.doubleOr("otherTaxReductionAnnual", 0.0),
                otherTaxCreditAnnual = obj.doubleOr("otherTaxCreditAnnual", 0.0),
                manualNetImposableMonthlyOverride = obj.doubleOrNull("manualNetImposableMonthlyOverride"),
                importedPayslipCount = obj.intOr("importedPayslipCount", 0),
                importedTaxNoticeYear = obj.intOrNull("importedTaxNoticeYear"),
                lastDocumentImportEpochMs = obj.longOrNull("lastDocumentImportEpochMs"),
                linkedIncomeSourceId = obj.stringOrNull("linkedIncomeSourceId"),
                updatedAtEpochMs = obj.longOr("updatedAtEpochMs", System.currentTimeMillis())
            )
        }.distinctBy { it.id }

        val dividendEntries = root.arrayOfObjects("dividend_entries").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val symbol = obj.stringOrNull("symbol")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val gross = obj.doubleOr("grossAmount", 0.0).coerceAtLeast(0.0)
            val tax = obj.doubleOr("withholdingTaxAmount", 0.0).coerceAtLeast(0.0)
            val net = obj.doubleOr("netAmount", (gross - tax).coerceAtLeast(0.0)).coerceAtLeast(0.0)
            DividendEntryEntity(
                id = id,
                symbol = symbol,
                accountId = obj.stringOrNull("accountId"),
                wrapperType = obj.stringOr("wrapperType", "CTO").ifBlank { "CTO" }.uppercase(),
                exDateEpochDay = obj.longOrNull("exDateEpochDay"),
                payDateEpochDay = obj.longOr("payDateEpochDay", 0L),
                grossAmount = gross,
                withholdingTaxAmount = tax,
                netAmount = net,
                currency = obj.stringOr("currency", "EUR").ifBlank { "EUR" }.uppercase(),
                fxRateToBase = obj.doubleOr("fxRateToBase", 1.0).takeIf { it > 0.0 && it.isFinite() } ?: 1.0,
                status = obj.stringOr("status", "RECEIVED").ifBlank { "RECEIVED" }.uppercase(),
                reinvested = obj.booleanOr("reinvested", false),
                notes = obj.stringOr("notes", ""),
                createdAtEpochMs = obj.longOr("createdAtEpochMs", exportedAt)
            )
        }.distinctBy { it.id }

        val snapshot = AppBackupSnapshot(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            exportedAtEpochMs = exportedAt,
            cycleSetting = cycleSetting,
            cards = cards.distinctBy { it.id },
            categories = categories.distinctBy { it.id },
            installmentPlans = plans.distinctBy { it.id },
            installmentSlices = resolvedSlices.distinctBy { it.id },
            subscriptions = subscriptions.distinctBy { it.id },
            loans = loans,
            transactions = transactions.distinctBy { it.id },
            incomeSources = incomeSources.distinctBy { it.id },
            trackedStocks = trackedStocks.distinctBy { it.symbol },
            accounts = accounts,
            accountTransfers = accountTransfers.distinctBy { it.id },
            incomeEntries = incomeEntries.distinctBy { it.id },
            netWorthSnapshots = netWorthSnapshots.distinctBy { it.id },
            taxMilestones = taxMilestones.distinctBy { it.id },
            rentalProperties = rentalProperties.distinctBy { it.id },
            merchantRules = merchantRules.distinctBy { it.id },
            savedSearchFilters = savedSearchFilters.distinctBy { it.id },
            receiptAttachments = receiptAttachments.distinctBy { it.id },
            pendingBankDetections = pendingBankDetections.distinctBy { it.id },
            categoryEnvelopes = categoryEnvelopes.distinctBy { it.id },
            envelopeCycleSnapshots = envelopeCycleSnapshots.distinctBy { it.id },
            impulseItems = impulseItems.distinctBy { it.id },
            mileageEntries = mileageEntries.distinctBy { it.id },
            fxRatesCache = fxRatesCache.distinctBy { it.pairKey },
            splitGroups = splitGroups.distinctBy { it.id },
            splitParticipants = splitParticipants.distinctBy { it.id },
            splitLedgerEntries = splitLedgerEntries.distinctBy { it.id },
            statementImportBatches = statementImportBatches.distinctBy { it.id },
            accountReconciliations = accountReconciliations.distinctBy { it.id },
            savingsGoals = savingsGoals.distinctBy { it.id },
            savingsGoalContributions = savingsGoalContributions.distinctBy { it.id },
            e2eeSyncSpaces = e2eeSyncSpaces.distinctBy { it.groupId },
            salaryProfiles = salaryProfiles,
            dividendEntries = dividendEntries,
            payloadSha256 = expectedSha256
        )

        if (expectedSha256 != null) {
            // Verify checksum against parsed payload before legacy slice synthesis so
            // snapshots exported with empty installmentSlices validate losslessly.
            val rawForChecksum = if (parsedSlices.isEmpty() && resolvedSlices.isNotEmpty()) {
                snapshot.copy(installmentSlices = parsedSlices)
            } else {
                snapshot
            }
            val actualSha256 = computePayloadSha256(rawForChecksum)
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                throw IllegalArgumentException(
                    "Backup checksum verification failed (file may be corrupted or tampered)."
                )
            }
        }
        return snapshot
    }

    private fun <T> appendObjectArray(
        sb: Appendable,
        key: String,
        items: List<T>,
        fieldsProvider: (T) -> List<Pair<String, String>>
    ) {
        sb.append("  \"").append(key).append("\": [")
        if (items.isEmpty()) {
            sb.append("]")
            return
        }
        sb.append("\n")
        items.forEachIndexed { index, item ->
            sb.append("    {\n")
            val fields = fieldsProvider(item)
            fields.forEachIndexed { fIdx, (fKey, fVal) ->
                sb.append("      \"").append(fKey).append("\": ").append(fVal)
                if (fIdx < fields.lastIndex) sb.append(",")
                sb.append("\n")
            }
            sb.append("    }")
            if (index < items.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]")
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 4)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun jsonNullableString(value: String?): String =
        if (value == null) "null" else jsonString(value)

    private fun jsonNullableInt(value: Int?): String =
        value?.toString() ?: "null"

    private fun jsonNullableLong(value: Long?): String =
        value?.toString() ?: "null"

    private fun jsonNullableDouble(value: Double?): String =
        if (value == null || !value.isFinite()) "null" else jsonNumber(value)

    private fun jsonNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        if (abs(value) == 0.0) return "0.0"
        return java.math.BigDecimal.valueOf(value).stripTrailingZeros().let { bd ->
            val plain = bd.toPlainString()
            if ('.' in plain) plain else "$plain.0"
        }
    }

    private class JsonParser(private val src: String) {
        private var pos = 0
        private var depth = 0

        fun parseRootObject(): Map<String, Any?> {
            skipWhitespace()
            val obj = parseObject()
            skipWhitespace()
            if (pos != src.length) {
                throw IllegalArgumentException("Unexpected trailing JSON content at index $pos")
            }
            return obj
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected JSON character '$ch' at index $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            depth++
            if (depth > MAX_JSON_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum safe depth ($MAX_JSON_DEPTH)")
            }
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                depth--
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> {
                        pos++
                        depth--
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            depth++
            if (depth > MAX_JSON_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum safe depth ($MAX_JSON_DEPTH)")
            }
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                depth--
                return list
            }
            while (true) {
                val value = parseValue()
                list.add(value)
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> {
                        pos++
                        depth--
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape at index $pos")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw IllegalArgumentException("Invalid unicode escape at index $pos")
                                }
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc' at index ${pos - 1}")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                if (pos >= src.length || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid decimal number at index $pos")
                }
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid exponent in number at index $pos")
                }
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid double '$token'")
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid integer '$token'")
            }
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean literal at index $pos")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null literal at index $pos")
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos++
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.objectOrNull(key: String): Map<String, Any?>? =
        this[key] as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.arrayOfObjects(key: String): List<Map<String, Any?>> {
        val list = this[key] as? List<*> ?: return emptyList()
        return list.mapNotNull { it as? Map<String, Any?> }
    }

    private fun Map<String, Any?>.stringOrNull(key: String): String? =
        when (val v = this[key]) {
            null -> null
            is String -> v
            else -> v.toString()
        }

    private fun Map<String, Any?>.stringOr(key: String, default: String): String =
        stringOrNull(key) ?: default

    private fun Map<String, Any?>.intOrNull(key: String): Int? =
        when (val v = this[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull()
            else -> null
        }

    private fun Map<String, Any?>.intOr(key: String, default: Int): Int =
        intOrNull(key) ?: default

    private fun Map<String, Any?>.longOrNull(key: String): Long? =
        when (val v = this[key]) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull()
            else -> null
        }

    private fun Map<String, Any?>.longOr(key: String, default: Long): Long =
        longOrNull(key) ?: default

    private fun Map<String, Any?>.doubleOrNull(key: String): Double? =
        when (val v = this[key]) {
            is Number -> v.toDouble().takeIf { it.isFinite() }
            is String -> v.toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }

    private fun Map<String, Any?>.doubleOr(key: String, default: Double): Double =
        doubleOrNull(key) ?: default

    private fun Map<String, Any?>.booleanOr(key: String, default: Boolean): Boolean =
        when (val v = this[key]) {
            is Boolean -> v
            is String -> v.toBooleanStrictOrNull() ?: default
            else -> default
        }
}
