package com.expenseless.app.domain

import com.expenseless.app.data.ReceiptAttachmentEntity

enum class VaultExpiryStatus {
    NONE,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED
}

data class ReceiptVaultItem(
    val receipt: ReceiptAttachmentEntity,
    val returnStatus: VaultExpiryStatus,
    val returnDaysRemaining: Long?,
    val warrantyStatus: VaultExpiryStatus,
    val warrantyDaysRemaining: Long?
) {
    val isExpiringSoon: Boolean
        get() = returnStatus == VaultExpiryStatus.EXPIRING_SOON ||
            warrantyStatus == VaultExpiryStatus.EXPIRING_SOON
}

data class ReceiptVaultSummary(
    val items: List<ReceiptVaultItem> = emptyList(),
    val expiringSoonCount: Int = 0,
    val activeReturnsCount: Int = 0,
    val activeWarrantiesCount: Int = 0
)

/**
 * Pure Kotlin analyzer classifying receipt return windows (`<= 14d` warning)
 * and warranty expiries (`<= 30d` warning). Zero `android.*` imports.
 */
object ReceiptVaultCalculator {

    private const val RETURN_WARN_DAYS = 14L
    private const val WARRANTY_WARN_DAYS = 30L

    fun summarize(
        receipts: List<ReceiptAttachmentEntity>,
        todayEpochDay: Long
    ): ReceiptVaultSummary {
        val items = receipts.map { r ->
            val retDays = r.returnDeadlineEpochDay?.let { it - todayEpochDay }
            val retStatus = classify(retDays, RETURN_WARN_DAYS)
            val warDays = r.warrantyExpiryEpochDay?.let { it - todayEpochDay }
            val warStatus = classify(warDays, WARRANTY_WARN_DAYS)
            ReceiptVaultItem(
                receipt = r,
                returnStatus = retStatus,
                returnDaysRemaining = retDays,
                warrantyStatus = warStatus,
                warrantyDaysRemaining = warDays
            )
        }.sortedWith(
            compareBy<ReceiptVaultItem>(
                { if (it.isExpiringSoon) 0 else 1 },
                { it.returnDaysRemaining?.takeIf { d -> d >= 0 } ?: Long.MAX_VALUE },
                { it.warrantyDaysRemaining?.takeIf { d -> d >= 0 } ?: Long.MAX_VALUE }
            )
        )

        return ReceiptVaultSummary(
            items = items,
            expiringSoonCount = items.count { it.isExpiringSoon },
            activeReturnsCount = items.count {
                it.returnStatus == VaultExpiryStatus.ACTIVE || it.returnStatus == VaultExpiryStatus.EXPIRING_SOON
            },
            activeWarrantiesCount = items.count {
                it.warrantyStatus == VaultExpiryStatus.ACTIVE || it.warrantyStatus == VaultExpiryStatus.EXPIRING_SOON
            }
        )
    }

    private fun classify(daysRemaining: Long?, warnThreshold: Long): VaultExpiryStatus = when {
        daysRemaining == null -> VaultExpiryStatus.NONE
        daysRemaining < 0L -> VaultExpiryStatus.EXPIRED
        daysRemaining <= warnThreshold -> VaultExpiryStatus.EXPIRING_SOON
        else -> VaultExpiryStatus.ACTIVE
    }
}
