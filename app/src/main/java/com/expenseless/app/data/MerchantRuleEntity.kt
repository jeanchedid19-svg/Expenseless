package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["priority", "isEnabled"])]
)
data class MerchantRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val matchField: String = "MERCHANT", // 'MERCHANT', 'COMMENTS', 'ANY'
    val matchMode: String = "CONTAINS",  // 'CONTAINS', 'EXACT', 'REGEX'
    val pattern: String,
    val targetCategoryId: String? = null,
    val targetCardId: String? = null,
    val targetTripTag: String? = null,
    val setIsNdf: Boolean? = null,       // null = leave unchanged, true/false = override
    val priority: Int = 100,             // Lower runs first
    val isEnabled: Boolean = true,
    val matchCount: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
