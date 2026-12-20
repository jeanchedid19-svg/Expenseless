package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_search_filters")
data class SavedSearchFilterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val queryText: String = "",
    val cardIdsCsv: String = "",
    val categoryIdsCsv: String = "",
    val tripTag: String? = null,
    val ndfFilter: String = "ALL", // 'ALL', 'NDF_ONLY', 'NON_NDF'
    val minAmount: Double? = null,
    val maxAmount: Double? = null,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val sortOrder: Int = 0
)
