package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.InstallmentPlanEntity
import com.expenseless.app.data.InstallmentSliceEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

data class InstallmentPlanCreationResult(
    val plan: InstallmentPlanEntity,
    val transactions: List<TransactionEntity>,
    val slices: List<InstallmentSliceEntity> = emptyList()
)

data class InstallmentSliceUiModel(
    val slice: InstallmentSliceEntity,
    val linkedTransaction: TransactionEntity? = null,
    val isOverdueOrDueToday: Boolean = false,
    val billingCycleLabel: String = ""
) {
    val isPaid: Boolean
        get() = slice.status == "PAID"

    val effectiveDisplayDate: LocalDate
        get() = if (isPaid) (slice.paidLocalDate ?: slice.dueLocalDate) else slice.dueLocalDate
}

data class InstallmentPlanUiModel(
    val plan: InstallmentPlanEntity,
    val cardName: String,
    val paidInstallmentsCount: Int,
    val totalInstallments: Int,
    val paidAmount: Double,
    val remainingAmount: Double,
    val progress: Float,
    val nextDebitDate: LocalDate?,
    val nextDebitAmount: Double,
    val nextDebitCycleLabel: String?,
    val nextScheduledTransactionId: String?,
    val card: CardEntity? = null,
    val categoryName: String = "Uncategorized",
    val slices: List<InstallmentSliceUiModel> = emptyList(),
    val nextUnpaidSlice: InstallmentSliceEntity? = null,
    val notes: String = plan.comments,
    val tripTag: String? = plan.tripTag
)

data class CycleInstallmentForecast(
    val cycleLabel: String,
    val confirmedAmount: Double,
    val scheduledAmount: Double
) {
    val totalAmount: Double
        get() = confirmedAmount + scheduledAmount
}

data class InstallmentHubSummary(
    val activePlans: List<InstallmentPlanUiModel> = emptyList(),
    val completedPlans: List<InstallmentPlanUiModel> = emptyList(),
    val totalOutstandingLiability: Double = 0.0,
    val dueToConfirmTransactions: List<TransactionWithDetails> = emptyList(),
    val cycleForecasts: List<CycleInstallmentForecast> = emptyList()
)

data class InstallmentMutationPlan(
    val updatedPlan: InstallmentPlanEntity,
    val slicesToUpsert: List<InstallmentSliceEntity> = emptyList(),
    val slicesToDelete: List<InstallmentSliceEntity> = emptyList(),
    val transactionsToUpsert: List<TransactionEntity> = emptyList(),
    val transactionsToDelete: List<TransactionEntity> = emptyList(),
    val balanceDeltaReversedTxs: List<TransactionEntity> = emptyList(),
    val balanceDeltaAppliedTxs: List<TransactionEntity> = emptyList()
)

object InstallmentPlanManager {

    private val shortCycleDateFormatter = DateTimeFormatter.ofPattern("dd/MM")

    private fun roundCents(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    fun formatSliceComment(cleanComments: String, index: Int, total: Int): String {
        val prefix = "Pay ${total}x ($index/$total)"
        return if (cleanComments.isBlank()) prefix else "$prefix • $cleanComments"
    }

    fun sliceId(planId: String, installmentIndex: Int): String =
        "slice_${planId}_$installmentIndex"

    fun createPlanAndTransactions(
        title: String,
        comments: String,
        enteredAmount: Double,
        isEnteredAmountTotal: Boolean,
        installmentCount: Int,
        startDate: LocalDate,
        cardId: String?,
        categoryId: String?,
        autoScheduleFuture: Boolean,
        referenceDate: LocalDate = LocalDate.now(),
        tripTag: String? = null
    ): InstallmentPlanCreationResult {
        val safeCount = installmentCount.coerceIn(2, 24)
        val cleanTitle = title.trim().ifEmpty { "Installment Plan" }
        val cleanComments = comments.trim()
        val normalizedTripTag = TripClusterCalculator.normalizeTripTag(tripTag)
        val baseTotal = if (isEnteredAmountTotal) {
            roundCents(abs(enteredAmount))
        } else {
            roundCents(abs(enteredAmount) * safeCount)
        }
        val perInstallment = if (isEnteredAmountTotal) {
            roundCents(baseTotal / safeCount)
        } else {
            roundCents(abs(enteredAmount))
        }

        val planId = UUID.randomUUID().toString()
        val generatedTransactions = mutableListOf<TransactionEntity>()
        val generatedSlices = mutableListOf<InstallmentSliceEntity>()

        for (index in 0 until safeCount) {
            val dueDate = startDate.plusDays(index * 30L)
            val installmentNumber = index + 1
            val amountForThisSlice = if (isEnteredAmountTotal && installmentNumber == safeCount) {
                roundCents((baseTotal - perInstallment * (safeCount - 1)).coerceAtLeast(0.0))
            } else {
                perInstallment
            }

            val shouldCreateTx = autoScheduleFuture || installmentNumber == 1
            val isInitiallyPaid = shouldCreateTx && !dueDate.isAfter(referenceDate)
            val txId = if (shouldCreateTx) UUID.randomUUID().toString() else null

            if (txId != null) {
                generatedTransactions += TransactionEntity(
                    id = txId,
                    dateEpochDay = dueDate.toEpochDay(),
                    place = cleanTitle,
                    comments = formatSliceComment(cleanComments, installmentNumber, safeCount),
                    amount = amountForThisSlice,
                    cardId = cardId,
                    categoryId = categoryId,
                    isNdf = false,
                    isInstallment = true,
                    installmentIndex = installmentNumber,
                    installmentTotal = safeCount,
                    tripTag = normalizedTripTag,
                    installmentPlanId = planId,
                    transactionStatus = if (isInitiallyPaid) "CONFIRMED" else "SCHEDULED",
                    ndfStatus = "NONE"
                )
            }

            generatedSlices += InstallmentSliceEntity(
                id = sliceId(planId, installmentNumber),
                planId = planId,
                installmentIndex = installmentNumber,
                amount = amountForThisSlice,
                dueDateEpochDay = dueDate.toEpochDay(),
                paidDateEpochDay = if (isInitiallyPaid) dueDate.toEpochDay() else null,
                status = if (isInitiallyPaid) "PAID" else "UNPAID",
                transactionId = txId
            )
        }

        val confirmedCount = generatedSlices.count { it.status == "PAID" }
        val plan = InstallmentPlanEntity(
            id = planId,
            title = cleanTitle,
            totalAmount = baseTotal,
            installmentAmount = perInstallment,
            totalInstallments = safeCount,
            paidInstallments = confirmedCount,
            cardId = cardId,
            categoryId = categoryId,
            startDateEpochDay = startDate.toEpochDay(),
            status = if (confirmedCount >= safeCount) "COMPLETED" else "ACTIVE",
            comments = cleanComments,
            tripTag = normalizedTripTag,
            autoScheduleFuture = autoScheduleFuture
        )

        return InstallmentPlanCreationResult(
            plan = plan,
            transactions = generatedTransactions,
            slices = generatedSlices
        )
    }

    fun synthesizeSlicesForPlan(
        plan: InstallmentPlanEntity,
        planTransactions: List<TransactionEntity>
    ): List<InstallmentSliceEntity> {
        val totalCount = plan.totalInstallments.coerceAtLeast(1)
        val remainingPool = planTransactions
            .sortedWith(
                compareBy<TransactionEntity> { it.installmentIndex ?: Int.MAX_VALUE }
                    .thenBy { it.dateEpochDay }
            )
            .toMutableList()

        return (1..totalCount).map { idx ->
            val matchedTx = remainingPool.firstOrNull { it.installmentIndex == idx }
                ?: remainingPool.firstOrNull()
            if (matchedTx != null) {
                remainingPool.remove(matchedTx)
            }
            val defaultDueEpoch = plan.startLocalDate.plusDays((idx - 1) * 30L).toEpochDay()
            val defaultAmount = if (idx == totalCount && plan.totalAmount > 0.0) {
                roundCents((plan.totalAmount - plan.installmentAmount * (totalCount - 1)).coerceAtLeast(0.0))
            } else {
                plan.installmentAmount
            }

            val isPaid = if (matchedTx != null) {
                matchedTx.transactionStatus != "SCHEDULED"
            } else {
                planTransactions.isEmpty() && idx <= plan.paidInstallments.coerceIn(0, totalCount)
            }
            val dueEpoch = matchedTx?.dateEpochDay ?: defaultDueEpoch
            val paidEpoch = if (isPaid) (matchedTx?.dateEpochDay ?: dueEpoch) else null

            InstallmentSliceEntity(
                id = sliceId(plan.id, idx),
                planId = plan.id,
                installmentIndex = idx,
                amount = matchedTx?.amount ?: defaultAmount,
                dueDateEpochDay = dueEpoch,
                paidDateEpochDay = paidEpoch,
                status = if (isPaid) "PAID" else "UNPAID",
                transactionId = matchedTx?.id
            )
        }
    }

    fun synthesizeSlicesForPlans(
        plans: List<InstallmentPlanEntity>,
        transactions: List<TransactionEntity>
    ): List<InstallmentSliceEntity> {
        val txByPlan = transactions.groupBy { it.installmentPlanId }
        return plans.flatMap { plan ->
            synthesizeSlicesForPlan(plan, txByPlan[plan.id].orEmpty())
        }
    }

    fun computeHubSummary(
        plans: List<InstallmentPlanEntity>,
        installmentTransactions: List<TransactionWithDetails>,
        cards: List<CardEntity>,
        cycleStartDay: Int,
        referenceDate: LocalDate = LocalDate.now(),
        slices: List<InstallmentSliceEntity> = emptyList(),
        categories: List<CategoryEntity> = emptyList()
    ): InstallmentHubSummary {
        val cardMap = cards.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val txByPlanId = installmentTransactions.groupBy { it.transaction.installmentPlanId }
        val txById = installmentTransactions.associateBy { it.transaction.id }
        val slicesByPlanId = slices.groupBy { it.planId }

        val allSliceModels = mutableListOf<InstallmentSliceUiModel>()

        val uiModels = plans.map { plan ->
            val linkedTxDetails = txByPlanId[plan.id].orEmpty()
                .sortedWith(
                    compareBy<TransactionWithDetails> { it.transaction.installmentIndex ?: Int.MAX_VALUE }
                        .thenBy { it.transaction.dateEpochDay }
                )

            val rawSlices = slicesByPlanId[plan.id]
                ?.takeIf { it.isNotEmpty() }
                ?.sortedWith(
                    compareBy<InstallmentSliceEntity> { it.installmentIndex }
                        .thenBy { it.dueDateEpochDay }
                )
                ?: synthesizeSlicesForPlan(plan, linkedTxDetails.map { it.transaction })

            val sliceUiModels = rawSlices.map { slice ->
                val linkedTx = slice.transactionId?.let { txById[it]?.transaction }
                    ?: linkedTxDetails.firstOrNull { it.transaction.installmentIndex == slice.installmentIndex }?.transaction
                val effectiveDate = if (slice.status == "PAID") {
                    slice.paidLocalDate ?: slice.dueLocalDate
                } else {
                    slice.dueLocalDate
                }
                val cycle = BillingCycleCalculator.calculateCycle(
                    referenceDate = effectiveDate,
                    startDay = cycleStartDay,
                    cycleOffset = 0
                )
                InstallmentSliceUiModel(
                    slice = slice,
                    linkedTransaction = linkedTx,
                    isOverdueOrDueToday = slice.status != "PAID" && !slice.dueLocalDate.isAfter(referenceDate),
                    billingCycleLabel = "${cycle.startDate.format(shortCycleDateFormatter)}–${cycle.endDate.format(shortCycleDateFormatter)}"
                )
            }
            allSliceModels.addAll(sliceUiModels)

            val paidCount = sliceUiModels.count { it.isPaid }
            val totalSlices = sliceUiModels.size.coerceAtLeast(plan.totalInstallments)
            val paidAmount = roundCents(sliceUiModels.filter { it.isPaid }.sumOf { it.slice.amount })
            val remainingAmount = roundCents(sliceUiModels.filter { !it.isPaid }.sumOf { it.slice.amount })
            val progress = if (totalSlices > 0) {
                (paidCount.toFloat() / totalSlices.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            val nextUnpaidModel = sliceUiModels
                .filter { !it.isPaid }
                .minWithOrNull(
                    compareBy<InstallmentSliceUiModel> { it.slice.dueDateEpochDay }
                        .thenBy { it.slice.installmentIndex }
                )
            val nextDebitDate = nextUnpaidModel?.slice?.dueLocalDate
            val card = plan.cardId?.let { cardMap[it] }
            val categoryName = plan.categoryId?.let { categoryMap[it]?.name } ?: "Uncategorized"
            val inferredTripTag = plan.tripTag?.takeIf { it.isNotBlank() }
                ?: linkedTxDetails.firstNotNullOfOrNull { it.transaction.tripTag?.takeIf { tag -> tag.isNotBlank() } }

            InstallmentPlanUiModel(
                plan = plan,
                cardName = card?.name ?: "CARD",
                paidInstallmentsCount = paidCount,
                totalInstallments = totalSlices,
                paidAmount = paidAmount,
                remainingAmount = remainingAmount,
                progress = progress,
                nextDebitDate = nextDebitDate,
                nextDebitAmount = nextUnpaidModel?.slice?.amount ?: plan.installmentAmount,
                nextDebitCycleLabel = nextUnpaidModel?.billingCycleLabel,
                nextScheduledTransactionId = nextUnpaidModel?.slice?.transactionId
                    ?: nextUnpaidModel?.linkedTransaction?.id,
                card = card,
                categoryName = categoryName,
                slices = sliceUiModels,
                nextUnpaidSlice = nextUnpaidModel?.slice,
                notes = plan.comments,
                tripTag = inferredTripTag
            )
        }

        val activePlans = uiModels.filter { model ->
            model.plan.status != "COMPLETED" &&
                (model.nextUnpaidSlice != null || model.paidInstallmentsCount < model.totalInstallments)
        }
        val completedPlans = uiModels.filter { model ->
            model !in activePlans
        }

        val totalOutstanding = roundCents(activePlans.sumOf { it.remainingAmount })

        val refEpoch = referenceDate.toEpochDay()
        val dueToConfirm = installmentTransactions
            .filter {
                it.transaction.transactionStatus == "SCHEDULED" &&
                    it.transaction.dateEpochDay <= refEpoch
            }
            .sortedBy { it.transaction.dateEpochDay }

        val linkedTxIdsInForecast = installmentTransactions.map { it.transaction.id }.toSet()
        val unlinkedUnpaidSlices = allSliceModels
            .map { it.slice }
            .filter { slice ->
                slice.status != "PAID" &&
                    (slice.transactionId == null || slice.transactionId !in linkedTxIdsInForecast)
            }

        val forecasts = (0..2).map { offset ->
            val window = BillingCycleCalculator.calculateCycle(
                referenceDate = referenceDate,
                startDay = cycleStartDay,
                cycleOffset = offset
            )
            val inWindow = installmentTransactions.filter {
                val epoch = it.transaction.dateEpochDay
                epoch in window.startEpochDay..window.endEpochDay
            }
            val confirmedAmt = roundCents(
                inWindow.filter { it.transaction.transactionStatus != "SCHEDULED" }
                    .sumOf { it.transaction.amount }
            )
            val scheduledTxAmt = inWindow
                .filter { it.transaction.transactionStatus == "SCHEDULED" }
                .sumOf { it.transaction.amount }
            val unlinkedSliceAmt = unlinkedUnpaidSlices
                .filter { it.dueDateEpochDay in window.startEpochDay..window.endEpochDay }
                .sumOf { it.amount }
            CycleInstallmentForecast(
                cycleLabel = window.label,
                confirmedAmount = confirmedAmt,
                scheduledAmount = roundCents(scheduledTxAmt + unlinkedSliceAmt)
            )
        }

        return InstallmentHubSummary(
            activePlans = activePlans,
            completedPlans = completedPlans,
            totalOutstandingLiability = totalOutstanding,
            dueToConfirmTransactions = dueToConfirm,
            cycleForecasts = forecasts
        )
    }

    fun planPaySliceNow(
        plan: InstallmentPlanEntity,
        allPlanSlices: List<InstallmentSliceEntity>,
        targetSlice: InstallmentSliceEntity,
        existingTx: TransactionEntity?,
        paidDate: LocalDate = LocalDate.now()
    ): InstallmentMutationPlan {
        return planUpdateSlice(
            plan = plan,
            allPlanSlices = allPlanSlices,
            targetSlice = targetSlice,
            existingTx = existingTx,
            newDueDate = targetSlice.dueLocalDate,
            newPaidDate = paidDate,
            newStatus = "PAID",
            newAmount = targetSlice.amount
        )
    }

    fun planUpdateSlice(
        plan: InstallmentPlanEntity,
        allPlanSlices: List<InstallmentSliceEntity>,
        targetSlice: InstallmentSliceEntity,
        existingTx: TransactionEntity?,
        newDueDate: LocalDate,
        newPaidDate: LocalDate?,
        newStatus: String,
        newAmount: Double
    ): InstallmentMutationPlan {
        val cleanAmount = roundCents(abs(newAmount))
        val targetIsPaid = newStatus.equals("PAID", ignoreCase = true)
        val normalizedStatus = if (targetIsPaid) "PAID" else "UNPAID"
        val effectivePaidDate = if (targetIsPaid) (newPaidDate ?: LocalDate.now()) else null
        val txDateEpoch = if (targetIsPaid) {
            effectivePaidDate!!.toEpochDay()
        } else {
            newDueDate.toEpochDay()
        }

        val transactionsToUpsert = mutableListOf<TransactionEntity>()
        val transactionsToDelete = mutableListOf<TransactionEntity>()
        val reversedTxs = mutableListOf<TransactionEntity>()
        val appliedTxs = mutableListOf<TransactionEntity>()

        if (existingTx != null && existingTx.transactionStatus != "SCHEDULED") {
            reversedTxs += existingTx
        }

        val resultingTxId: String?
        if (targetIsPaid) {
            val txId = existingTx?.id ?: UUID.randomUUID().toString()
            val newTx = (existingTx ?: TransactionEntity(
                id = txId,
                dateEpochDay = txDateEpoch,
                place = plan.title,
                comments = formatSliceComment(plan.comments, targetSlice.installmentIndex, plan.totalInstallments),
                amount = cleanAmount,
                cardId = plan.cardId,
                categoryId = plan.categoryId,
                isNdf = false,
                isInstallment = true,
                installmentIndex = targetSlice.installmentIndex,
                installmentTotal = plan.totalInstallments,
                tripTag = plan.tripTag,
                installmentPlanId = plan.id,
                transactionStatus = "CONFIRMED",
                ndfStatus = "NONE"
            )).copy(
                dateEpochDay = txDateEpoch,
                place = plan.title,
                amount = cleanAmount,
                cardId = plan.cardId,
                categoryId = plan.categoryId,
                isInstallment = true,
                installmentIndex = targetSlice.installmentIndex,
                installmentTotal = plan.totalInstallments,
                tripTag = plan.tripTag,
                installmentPlanId = plan.id,
                transactionStatus = "CONFIRMED"
            )
            transactionsToUpsert += newTx
            appliedTxs += newTx
            resultingTxId = txId
        } else {
            val keepScheduledTx = plan.autoScheduleFuture || targetSlice.installmentIndex == 1
            if (keepScheduledTx) {
                val txId = existingTx?.id ?: UUID.randomUUID().toString()
                val scheduledTx = (existingTx ?: TransactionEntity(
                    id = txId,
                    dateEpochDay = newDueDate.toEpochDay(),
                    place = plan.title,
                    comments = formatSliceComment(plan.comments, targetSlice.installmentIndex, plan.totalInstallments),
                    amount = cleanAmount,
                    cardId = plan.cardId,
                    categoryId = plan.categoryId,
                    isNdf = false,
                    isInstallment = true,
                    installmentIndex = targetSlice.installmentIndex,
                    installmentTotal = plan.totalInstallments,
                    tripTag = plan.tripTag,
                    installmentPlanId = plan.id,
                    transactionStatus = "SCHEDULED",
                    ndfStatus = "NONE"
                )).copy(
                    dateEpochDay = newDueDate.toEpochDay(),
                    place = plan.title,
                    amount = cleanAmount,
                    cardId = plan.cardId,
                    categoryId = plan.categoryId,
                    isInstallment = true,
                    installmentIndex = targetSlice.installmentIndex,
                    installmentTotal = plan.totalInstallments,
                    tripTag = plan.tripTag,
                    installmentPlanId = plan.id,
                    transactionStatus = "SCHEDULED"
                )
                transactionsToUpsert += scheduledTx
                resultingTxId = txId
            } else {
                if (existingTx != null) {
                    transactionsToDelete += existingTx
                }
                resultingTxId = null
            }
        }

        val updatedSlice = targetSlice.copy(
            amount = cleanAmount,
            dueDateEpochDay = newDueDate.toEpochDay(),
            paidDateEpochDay = effectivePaidDate?.toEpochDay(),
            status = normalizedStatus,
            transactionId = resultingTxId
        )

        val updatedSlicesList = allPlanSlices.map { slice ->
            if (slice.id == updatedSlice.id) updatedSlice else slice
        }
        val paidCount = updatedSlicesList.count { it.status == "PAID" }
        val newTotal = roundCents(updatedSlicesList.sumOf { it.amount })
        val avgPerSlice = if (updatedSlicesList.isNotEmpty()) {
            roundCents(newTotal / updatedSlicesList.size)
        } else {
            plan.installmentAmount
        }
        val updatedPlan = plan.copy(
            totalAmount = newTotal,
            installmentAmount = avgPerSlice,
            paidInstallments = paidCount,
            status = if (paidCount >= updatedSlicesList.size && updatedSlicesList.isNotEmpty()) "COMPLETED" else "ACTIVE"
        )

        return InstallmentMutationPlan(
            updatedPlan = updatedPlan,
            slicesToUpsert = listOf(updatedSlice),
            transactionsToUpsert = transactionsToUpsert,
            transactionsToDelete = transactionsToDelete,
            balanceDeltaReversedTxs = reversedTxs,
            balanceDeltaAppliedTxs = appliedTxs
        )
    }

    fun planEditPlan(
        plan: InstallmentPlanEntity,
        existingSlices: List<InstallmentSliceEntity>,
        existingTransactions: List<TransactionEntity>,
        newTitle: String,
        newComments: String,
        newEnteredAmount: Double,
        isEnteredAmountTotal: Boolean,
        newInstallmentCount: Int,
        newStartDate: LocalDate,
        newCardId: String?,
        newCategoryId: String?,
        newTripTag: String?,
        newAutoScheduleFuture: Boolean,
        referenceDate: LocalDate = LocalDate.now()
    ): InstallmentMutationPlan {
        val safeCount = newInstallmentCount.coerceIn(2, 24)
        val cleanTitle = newTitle.trim().ifEmpty { plan.title }
        val cleanComments = newComments.trim()
        val normalizedTripTag = TripClusterCalculator.normalizeTripTag(newTripTag)
        val txById = existingTransactions.associateBy { it.id }

        val orderedExisting = existingSlices.sortedWith(
            compareBy<InstallmentSliceEntity> { it.installmentIndex }
                .thenBy { it.dueDateEpochDay }
        )

        val keptExisting = orderedExisting.take(safeCount)
        val removedSlices = orderedExisting.drop(safeCount)

        val slicesToDelete = removedSlices
        val transactionsToDelete = mutableListOf<TransactionEntity>()
        val reversedTxs = mutableListOf<TransactionEntity>()
        val appliedTxs = mutableListOf<TransactionEntity>()
        val transactionsToUpsert = mutableListOf<TransactionEntity>()

        removedSlices.forEach { removed ->
            val linked = removed.transactionId?.let { txById[it] }
            if (linked != null) {
                transactionsToDelete += linked
                if (linked.transactionStatus != "SCHEDULED") {
                    reversedTxs += linked
                }
            }
        }

        // Handle any orphan transactions linked to this plan not matched to a surviving slice
        val keptTxIds = keptExisting.mapNotNull { it.transactionId }.toSet()
        val removedTxIds = removedSlices.mapNotNull { it.transactionId }.toSet()
        existingTransactions.forEach { tx ->
            if (tx.id !in keptTxIds && tx.id !in removedTxIds) {
                transactionsToDelete += tx
                if (tx.transactionStatus != "SCHEDULED") {
                    reversedTxs += tx
                }
            }
        }

        val startDateChanged = newStartDate.toEpochDay() != plan.startDateEpochDay
        val workingSlices = (1..safeCount).map { idx ->
            val existingSlice = keptExisting.getOrNull(idx - 1)
            if (existingSlice != null) {
                val updatedDue = if (startDateChanged && existingSlice.status != "PAID") {
                    newStartDate.plusDays((idx - 1) * 30L).toEpochDay()
                } else {
                    existingSlice.dueDateEpochDay
                }
                existingSlice.copy(
                    installmentIndex = idx,
                    dueDateEpochDay = updatedDue
                )
            } else {
                InstallmentSliceEntity(
                    id = sliceId(plan.id, idx),
                    planId = plan.id,
                    installmentIndex = idx,
                    amount = 0.0,
                    dueDateEpochDay = newStartDate.plusDays((idx - 1) * 30L).toEpochDay(),
                    paidDateEpochDay = null,
                    status = "UNPAID",
                    transactionId = null
                )
            }
        }

        // Compute target per-slice amounts
        val baseTotal = if (isEnteredAmountTotal) {
            roundCents(abs(newEnteredAmount))
        } else {
            roundCents(abs(newEnteredAmount) * safeCount)
        }
        val evenPerSlice = if (isEnteredAmountTotal) {
            roundCents(baseTotal / safeCount)
        } else {
            roundCents(abs(newEnteredAmount))
        }

        val paidSlices = workingSlices.filter { it.status == "PAID" }
        val unpaidSlices = workingSlices.filter { it.status != "PAID" }
        val paidSum = roundCents(paidSlices.sumOf { it.amount })

        val pricedSlices = if (isEnteredAmountTotal) {
            if (paidSlices.isNotEmpty() && unpaidSlices.isNotEmpty() && paidSum < baseTotal) {
                val remainingTarget = roundCents((baseTotal - paidSum).coerceAtLeast(0.0))
                val perUnpaid = roundCents(remainingTarget / unpaidSlices.size)
                var assignedUnpaid = 0
                workingSlices.map { slice ->
                    if (slice.status == "PAID") {
                        slice
                    } else {
                        assignedUnpaid++
                        val amt = if (assignedUnpaid == unpaidSlices.size) {
                            roundCents((remainingTarget - perUnpaid * (unpaidSlices.size - 1)).coerceAtLeast(0.0))
                        } else {
                            perUnpaid
                        }
                        slice.copy(amount = amt)
                    }
                }
            } else {
                workingSlices.mapIndexed { i, slice ->
                    val amt = if (i == safeCount - 1) {
                        roundCents((baseTotal - evenPerSlice * (safeCount - 1)).coerceAtLeast(0.0))
                    } else {
                        evenPerSlice
                    }
                    slice.copy(amount = amt)
                }
            }
        } else {
            val updatePaidToo = unpaidSlices.isEmpty()
            workingSlices.map { slice ->
                if (slice.status == "PAID" && !updatePaidToo) {
                    slice
                } else {
                    slice.copy(amount = evenPerSlice)
                }
            }
        }

        val finalSlices = pricedSlices.map { slice ->
            val oldTx = slice.transactionId?.let { txById[it] }
            val commentText = formatSliceComment(cleanComments, slice.installmentIndex, safeCount)
            if (slice.status == "PAID") {
                val paidEpoch = slice.paidDateEpochDay ?: referenceDate.toEpochDay()
                if (oldTx != null && oldTx.transactionStatus != "SCHEDULED") {
                    reversedTxs += oldTx
                }
                val txId = oldTx?.id ?: UUID.randomUUID().toString()
                val updatedTx = (oldTx ?: TransactionEntity(
                    id = txId,
                    dateEpochDay = paidEpoch,
                    place = cleanTitle,
                    comments = commentText,
                    amount = slice.amount,
                    cardId = newCardId,
                    categoryId = newCategoryId,
                    isNdf = false,
                    isInstallment = true,
                    installmentIndex = slice.installmentIndex,
                    installmentTotal = safeCount,
                    tripTag = normalizedTripTag,
                    installmentPlanId = plan.id,
                    transactionStatus = "CONFIRMED",
                    ndfStatus = "NONE"
                )).copy(
                    dateEpochDay = paidEpoch,
                    place = cleanTitle,
                    comments = commentText,
                    amount = slice.amount,
                    cardId = newCardId,
                    categoryId = newCategoryId,
                    tripTag = normalizedTripTag,
                    installmentIndex = slice.installmentIndex,
                    installmentTotal = safeCount,
                    installmentPlanId = plan.id,
                    transactionStatus = "CONFIRMED"
                )
                transactionsToUpsert += updatedTx
                appliedTxs += updatedTx
                slice.copy(paidDateEpochDay = paidEpoch, transactionId = txId)
            } else {
                val keepTx = newAutoScheduleFuture || slice.installmentIndex == 1
                if (keepTx) {
                    if (oldTx != null && oldTx.transactionStatus != "SCHEDULED") {
                        reversedTxs += oldTx
                    }
                    val txId = oldTx?.id ?: UUID.randomUUID().toString()
                    val scheduledTx = (oldTx ?: TransactionEntity(
                        id = txId,
                        dateEpochDay = slice.dueDateEpochDay,
                        place = cleanTitle,
                        comments = commentText,
                        amount = slice.amount,
                        cardId = newCardId,
                        categoryId = newCategoryId,
                        isNdf = false,
                        isInstallment = true,
                        installmentIndex = slice.installmentIndex,
                        installmentTotal = safeCount,
                        tripTag = normalizedTripTag,
                        installmentPlanId = plan.id,
                        transactionStatus = "SCHEDULED",
                        ndfStatus = "NONE"
                    )).copy(
                        dateEpochDay = slice.dueDateEpochDay,
                        place = cleanTitle,
                        comments = commentText,
                        amount = slice.amount,
                        cardId = newCardId,
                        categoryId = newCategoryId,
                        tripTag = normalizedTripTag,
                        installmentIndex = slice.installmentIndex,
                        installmentTotal = safeCount,
                        installmentPlanId = plan.id,
                        transactionStatus = "SCHEDULED"
                    )
                    transactionsToUpsert += scheduledTx
                    slice.copy(transactionId = txId)
                } else {
                    if (oldTx != null) {
                        transactionsToDelete += oldTx
                        if (oldTx.transactionStatus != "SCHEDULED") {
                            reversedTxs += oldTx
                        }
                    }
                    slice.copy(transactionId = null)
                }
            }
        }

        val finalTotal = roundCents(finalSlices.sumOf { it.amount })
        val finalPerSlice = roundCents(finalTotal / safeCount)
        val paidCount = finalSlices.count { it.status == "PAID" }
        val updatedPlan = plan.copy(
            title = cleanTitle,
            totalAmount = finalTotal,
            installmentAmount = finalPerSlice,
            totalInstallments = safeCount,
            paidInstallments = paidCount,
            cardId = newCardId,
            categoryId = newCategoryId,
            startDateEpochDay = newStartDate.toEpochDay(),
            status = if (paidCount >= safeCount) "COMPLETED" else "ACTIVE",
            comments = cleanComments,
            tripTag = normalizedTripTag,
            autoScheduleFuture = newAutoScheduleFuture
        )

        return InstallmentMutationPlan(
            updatedPlan = updatedPlan,
            slicesToUpsert = finalSlices,
            slicesToDelete = slicesToDelete,
            transactionsToUpsert = transactionsToUpsert,
            transactionsToDelete = transactionsToDelete,
            balanceDeltaReversedTxs = reversedTxs,
            balanceDeltaAppliedTxs = appliedTxs
        )
    }

    fun planDeletePlan(
        plan: InstallmentPlanEntity,
        existingSlices: List<InstallmentSliceEntity>,
        existingTransactions: List<TransactionEntity>
    ): InstallmentMutationPlan {
        val confirmedTxs = existingTransactions.filter { it.transactionStatus != "SCHEDULED" }
        return InstallmentMutationPlan(
            updatedPlan = plan,
            slicesToDelete = existingSlices,
            transactionsToDelete = existingTransactions,
            balanceDeltaReversedTxs = confirmedTxs
        )
    }
}
