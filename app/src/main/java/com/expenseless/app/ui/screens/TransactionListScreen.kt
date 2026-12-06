package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.ui.components.LocalPrivacyBlurEnabled
import com.expenseless.app.ui.components.PrivacyEyeToggleButton
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalIsDarkTheme
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmTeal
import com.expenseless.app.ui.theme.cardBrandColor
import com.expenseless.app.ui.theme.categoryAccentColor
import com.expenseless.app.ui.theme.categoryIconVector
import com.expenseless.app.ui.theme.categorySquircleBackground
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionListScreen(
    cycleLabel: String,
    transactions: List<TransactionWithDetails>,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    searchQuery: String,
    selectedCardFilterId: String?,
    selectedCategoryFilterId: String?,
    selectedTripFilterTag: String? = null,
    onSearchQueryChange: (String) -> Unit,
    onToggleCardFilter: (String?) -> Unit,
    onToggleCategoryFilter: (String?) -> Unit,
    onToggleTripFilter: (String?) -> Unit = {},
    onConfirmScheduledTransaction: (TransactionEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit = {},
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onImportCsvClick: () -> Unit,
    onExportCsvClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePrivacyBlur: () -> Unit = {}
) {
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
    val groupedByDate = remember(transactions) { transactions.groupBy { it.transaction.localDate } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isNothing) "TRANSACTIONS" else "Transactions",
                    style = MaterialTheme.typography.titleLarge
                )
                val subtitleText = if (selectedTripFilterTag != null) {
                    if (isNothing) {
                        "TRIP $selectedTripFilterTag // ${transactions.size} ITEMS"
                    } else {
                        "Trip $selectedTripFilterTag • ${transactions.size} items"
                    }
                } else {
                    if (isNothing) "$cycleLabel // ${transactions.size} ITEMS" else "$cycleLabel • ${transactions.size} items"
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onImportCsvClick,
                    shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("CSV", fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default)
                }
                IconButton(onClick = onExportCsvClick) {
                    Icon(Icons.Default.FileDownload, contentDescription = "Export CSV")
                }
                PrivacyEyeToggleButton(
                    isPrivacyEnabled = LocalPrivacyBlurEnabled.current,
                    onToggle = onTogglePrivacyBlur
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search merchant, notes, card, category...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (selectedTripFilterTag != null) {
            val tripAccent = if (isNothing) NothingRed else WarmAmber
            Surface(
                shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                color = tripAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, tripAccent.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNothing) {
                            "FILTERED BY TRIP: ${selectedTripFilterTag.uppercase(Locale.ROOT)}"
                        } else {
                            "Filtered by trip: $selectedTripFilterTag (all cycles)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tripAccent
                    )
                    Surface(
                        shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                        color = tripAccent,
                        modifier = Modifier.clickable { onToggleTripFilter(null) }
                    ) {
                        Text(
                            text = if (isNothing) "CLEAR" else "Clear ✕",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (selectedCategoryFilterId != null) {
            val activeCatName = categories.find { it.id == selectedCategoryFilterId }?.name
                ?: if (selectedCategoryFilterId == "uncategorized") "Other" else selectedCategoryFilterId
            Surface(
                shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNothing) {
                            "FILTERED CATEGORY: ${activeCatName.uppercase(Locale.ROOT)}"
                        } else {
                            "Filtered by category: $activeCatName"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onToggleCategoryFilter(selectedCategoryFilterId) }
                    ) {
                        Text(
                            text = if (isNothing) "CLEAR" else "Clear ✕",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            cards.forEachIndexed { idx, card ->
                val isSelected = selectedCardFilterId == card.id
                val brandCol = cardBrandColor(card.name, idx, isNothing, isDark)
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleCardFilter(card.id) },
                    label = {
                        Text(
                            text = if (isNothing) card.name.uppercase(Locale.ROOT) else card.name,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isNothing) MaterialTheme.colorScheme.onSurface else brandCol,
                        selectedLabelColor = if (isNothing) MaterialTheme.colorScheme.surface else Color.White
                    )
                )
            }

            categories.filter { it.name.equals("NDF", ignoreCase = true) }.forEach { ndfCat ->
                val isSelected = selectedCategoryFilterId == ndfCat.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleCategoryFilter(ndfCat.id) },
                    label = {
                        Text(
                            text = if (isNothing) "NDF" else "Work (NDF)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isNothing) NothingRed else WarmTeal,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isNothing) {
                        "NO TRANSACTIONS FOUND.\nTAP + CREATE OR IMPORT CSV."
                    } else {
                        "No expenses yet for this period.\nTap Add Expense or import a CSV."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedByDate.forEach { (date, dayItems) ->
                    item(key = "header_${date.toEpochDay()}") {
                        val dayTotal = dayItems.sumOf { it.transaction.amount }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isNothing) date.format(dateFormatter).uppercase(Locale.ROOT) else date.format(dateFormatter),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatMaskedAmount(dayTotal),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    items(dayItems, key = { it.transaction.id }) { item ->
                        TransactionRowCard(
                            item = item,
                            onConfirmScheduled = { onConfirmScheduledTransaction(item.transaction) },
                            onEdit = { onEditTransaction(item.transaction) },
                            onTripTagClick = { tag -> onToggleTripFilter(tag) },
                            onDelete = { onDeleteTransaction(item.transaction) }
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding().height(164.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionRowCard(
    item: TransactionWithDetails,
    onConfirmScheduled: () -> Unit = {},
    onEdit: () -> Unit = {},
    onTripTagClick: (String) -> Unit = {},
    onDelete: () -> Unit
) {
    val t = item.transaction
    val isNegative = t.amount < 0
    val isScheduled = t.transactionStatus == "SCHEDULED"
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current
    val catColor = categoryAccentColor(
        categoryNameOrId = item.category?.name ?: item.category?.id,
        isNothingTheme = isNothing,
        isDark = isDark
    )
    val cardColor = cardBrandColor(
        cardNameOrId = item.card?.name ?: item.card?.id,
        isNothingTheme = isNothing,
        isDark = isDark
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() },
        shape = RoundedCornerShape(if (isNothing) 12.dp else 20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isScheduled && isNothing -> NothingRed.copy(alpha = 0.6f)
                isScheduled -> WarmAmber.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isNothing) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (item.card?.name?.take(2) ?: "TX").uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(categorySquircleBackground(catColor, isNothingTheme = false, isDark = isDark)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIconVector(item.category?.name, item.category?.iconName),
                            contentDescription = item.category?.name ?: "Expense",
                            tint = catColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = t.place,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (t.comments.isNotBlank()) {
                        Text(
                            text = t.comments,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TransactionPillBadge(
                            text = item.card?.name ?: "Card",
                            accentColor = cardColor,
                            isNothing = isNothing,
                            isSolidBrandFill = true
                        )
                        item.category?.let { cat ->
                            TransactionPillBadge(
                                text = cat.name,
                                accentColor = catColor,
                                isNothing = isNothing
                            )
                        }
                        if (isNegative) {
                            TransactionPillBadge(
                                text = if (isNothing) "REFUNDED" else "Refunded",
                                accentColor = WarmEmerald,
                                isNothing = isNothing
                            )
                        }
                        if (t.isInstallment && t.installmentIndex != null && t.installmentTotal != null) {
                            TransactionPillBadge(
                                text = if (isNothing) "${t.installmentIndex}/${t.installmentTotal} BNPL" else "${t.installmentIndex}/${t.installmentTotal} Paid",
                                accentColor = WarmAmber,
                                isNothing = isNothing
                            )
                        }
                        if (t.subscriptionId != null) {
                            TransactionPillBadge(
                                text = if (isNothing) "SUB" else "Recurring",
                                accentColor = Color(0xFF8B5CF6),
                                isNothing = isNothing
                            )
                        }
                        if (t.loanId != null) {
                            TransactionPillBadge(
                                text = if (isNothing) "LOAN" else "Loan",
                                accentColor = Color(0xFF6366F1),
                                isNothing = isNothing
                            )
                        }
                        t.tripTag?.takeIf { it.isNotBlank() }?.let { tripTag ->
                            TransactionPillBadge(
                                text = tripTag,
                                accentColor = if (isNothing) NothingRed else WarmAmber,
                                isNothing = isNothing,
                                modifier = Modifier.clickable { onTripTagClick(tripTag) }
                            )
                        }
                        if (isScheduled) {
                            val upcomingColor = if (isNothing) NothingRed else WarmAmber
                            Surface(
                                shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                                color = upcomingColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, upcomingColor.copy(alpha = 0.6f)),
                                modifier = Modifier.clickable { onConfirmScheduled() }
                            ) {
                                Text(
                                    text = if (isNothing) "UPCOMING • TAP CONFIRM" else "Upcoming • Confirm",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = upcomingColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (t.isNdf && t.amount > 0.0 && t.ndfStatus != "NONE") {
                            TransactionPillBadge(
                                text = if (isNothing) "NDF:${t.ndfStatus}" else "Work • ${t.ndfStatus.lowercase(Locale.ROOT)}",
                                accentColor = WarmTeal,
                                isNothing = isNothing
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (LocalPrivacyBlurEnabled.current) {
                        formatMaskedAmount(t.amount)
                    } else if (isNegative && !isNothing) {
                        "+${formatEuro(abs(t.amount))}"
                    } else {
                        formatEuro(t.amount)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isNegative && isNothing -> NothingRed
                        isNegative -> WarmEmerald
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionPillBadge(
    text: String,
    accentColor: Color,
    isNothing: Boolean,
    isSolidBrandFill: Boolean = false,
    modifier: Modifier = Modifier
) {
    val useSolid = isSolidBrandFill && !isNothing
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
        color = when {
            isNothing -> MaterialTheme.colorScheme.surfaceVariant
            useSolid -> accentColor
            else -> accentColor.copy(alpha = 0.14f)
        },
        border = if (useSolid) {
            null
        } else {
            BorderStroke(
                width = 1.dp,
                color = if (isNothing) MaterialTheme.colorScheme.outline else accentColor.copy(alpha = 0.28f)
            )
        }
    ) {
        Text(
            text = if (isNothing) text.uppercase(Locale.ROOT) else text,
            modifier = Modifier.padding(horizontal = if (isNothing) 6.dp else 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (useSolid) FontWeight.Bold else if (isNothing) FontWeight.Medium else FontWeight.SemiBold,
            color = when {
                isNothing -> MaterialTheme.colorScheme.onSurfaceVariant
                useSolid -> Color.White
                else -> accentColor
            }
        )
    }
}
