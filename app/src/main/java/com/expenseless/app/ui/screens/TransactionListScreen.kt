package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.SavedSearchFilterEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.domain.ActivityFilterEngine
import com.expenseless.app.ui.sheets.ActivityFilterSheet
import com.expenseless.app.ui.sheets.StatementImportSheet
import kotlinx.coroutines.launch
import java.util.UUID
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
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showStatementImportSheet by remember { mutableStateOf(false) }
    var advancedCriteria by remember { mutableStateOf(ActivityFilterEngine.FilterCriteria()) }
    var savedPresets by remember { mutableStateOf<List<SavedSearchFilterEntity>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastDeletedBatch by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var showBulkTripDialog by remember { mutableStateOf(false) }
    var bulkTripInput by remember { mutableStateOf("") }
    val isSelectionMode = selectedIds.isNotEmpty()

    LaunchedEffect(Unit) {
        savedPresets = db.savedFilterDao().getAll()
    }

    val cardNamesById = remember(cards) { cards.associate { it.id to it.name } }
    val categoryNamesById = remember(categories) { categories.associate { it.id to it.name } }
    var sqlPagedResults by remember { mutableStateOf<List<TransactionWithDetails>>(emptyList()) }
    var sqlPagedTotalCount by remember { mutableStateOf(0) }
    var sqlPageIndex by remember { mutableStateOf(0) }
    val isSqlSearchActive = searchQuery.trim().length >= 2

    LaunchedEffect(searchQuery, advancedCriteria.onlyUnreconciled) {
        val q = searchQuery.trim()
        sqlPagedResults = emptyList()
        sqlPagedTotalCount = 0
        sqlPageIndex = 0
        if (q.length < 2) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(180L)
        val count = db.expenseDao().countMatchingTransactions(
            query = q,
            onlyUnreconciled = advancedCriteria.onlyUnreconciled
        )
        val firstPage = db.expenseDao().searchTransactionsPaged(
            query = q,
            onlyUnreconciled = advancedCriteria.onlyUnreconciled,
            limit = com.expenseless.app.domain.ActivityPageHelper.DEFAULT_PAGE_SIZE,
            offset = 0
        )
        sqlPagedTotalCount = count
        sqlPagedResults = firstPage
    }

    val baseList = if (isSqlSearchActive && sqlPagedResults.isNotEmpty()) sqlPagedResults else transactions
    val displayTransactions = remember(baseList, advancedCriteria, cardNamesById, categoryNamesById) {
        if (!advancedCriteria.isActive) {
            baseList
        } else {
            baseList.filter { details ->
                ActivityFilterEngine.matches(
                    tx = details.transaction,
                    criteria = advancedCriteria,
                    cardName = cardNamesById[details.transaction.cardId].orEmpty(),
                    categoryName = categoryNamesById[details.transaction.categoryId].orEmpty()
                )
            }
        }
    }
    val groupedByDate = remember(displayTransactions) { displayTransactions.groupBy { it.transaction.localDate } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        if (isSelectionMode) {
            val selectedSum = displayTransactions
                .filter { it.transaction.id in selectedIds }
                .sumOf { it.transaction.amount }
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedIds.size} selected · ${formatMaskedAmount(selectedSum)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            androidx.compose.material3.TextButton(onClick = {
                                selectedIds = displayTransactions.map { it.transaction.id }.toSet()
                            }) { Text("All") }
                            androidx.compose.material3.TextButton(onClick = { selectedIds = emptySet() }) { Text("Clear") }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.material3.FilterChip(selected = false, onClick = { showBulkCategoryDialog = true }, label = { Text("Category") })
                        androidx.compose.material3.FilterChip(selected = false, onClick = { showBulkTripDialog = true }, label = { Text("Trip") })
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = {
                                val ids = selectedIds.toList()
                                scope.launch {
                                    db.expenseDao().bulkUpdateNdfStatus(ids, true, "OPEN")
                                    selectedIds = emptySet()
                                }
                            },
                            label = { Text("NDF") }
                        )
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = {
                                val toDelete = displayTransactions
                                    .filter { it.transaction.id in selectedIds }
                                    .map { it.transaction }
                                scope.launch {
                                    lastDeletedBatch = toDelete
                                    db.expenseDao().deleteTransactionsByIds(toDelete.map { it.id })
                                    selectedIds = emptySet()
                                }
                            },
                            label = { Text("Delete") }
                        )
                    }
                }
            }
        }
        if (lastDeletedBatch.isNotEmpty()) {
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Deleted ${lastDeletedBatch.size} item(s)", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.material3.TextButton(onClick = {
                        val restore = lastDeletedBatch
                        lastDeletedBatch = emptyList()
                        scope.launch { db.expenseDao().insertTransactions(restore) }
                    }) { Text("UNDO") }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isNothing) "ACTIVITY" else "Activity",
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
                IconButton(onClick = { showStatementImportSheet = true }) {
                    Icon(
                        Icons.Default.FileUpload,
                        contentDescription = "Import bank statement (OFX/QIF)"
                    )
                }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = "Advanced filters",
                            tint = if (advancedCriteria.isActive) {
                                if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (savedPresets.isNotEmpty()) {
                items(savedPresets, key = { "preset_${it.id}" }) { preset ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val loaded = ActivityFilterEngine.fromSavedPreset(preset)
                            advancedCriteria = loaded
                            if (loaded.queryText.isNotBlank()) {
                                onSearchQueryChange(loaded.queryText)
                            }
                        },
                        label = {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    )
                }
            }
            if (advancedCriteria.isActive) {
                item(key = "active_advanced_filter_chip") {
                    FilterChip(
                        selected = true,
                        onClick = { advancedCriteria = ActivityFilterEngine.FilterCriteria() },
                        label = {
                            Text(
                                text = "Filters (${advancedCriteria.activeBadgeCount}) ✕",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            }
            if (selectedTripFilterTag != null) {
                item(key = "active_trip_chip") {
                    val tripAccent = if (isNothing) NothingRed else WarmAmber
                    FilterChip(
                        selected = true,
                        onClick = { onToggleTripFilter(null) },
                        label = {
                            Text(
                                text = "$selectedTripFilterTag ✕",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tripAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (selectedCategoryFilterId != null) {
                item(key = "active_category_chip") {
                    val activeCatName = categories.find { it.id == selectedCategoryFilterId }?.name
                        ?: if (selectedCategoryFilterId == "uncategorized") "Other" else selectedCategoryFilterId
                    FilterChip(
                        selected = true,
                        onClick = { onToggleCategoryFilter(selectedCategoryFilterId) },
                        label = {
                            Text(
                                text = "$activeCatName ✕",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            items(cards.size, key = { idx -> "card_filter_${cards[idx].id}" }) { idx ->
                val card = cards[idx]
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
                item(key = "ndf_filter_${ndfCat.id}") {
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
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (displayTransactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                val hasActiveQuery = searchQuery.isNotBlank() || advancedCriteria.isActive
                Text(
                    text = if (hasActiveQuery) {
                        if (isNothing) {
                            "NO MATCHING TRANSACTIONS FOUND."
                        } else {
                            "No matching transactions found."
                        }
                    } else if (isNothing) {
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
                        val isRowSelected = item.transaction.id in selectedIds
                        TransactionRowCard(
                            item = item,
                            isSelected = isRowSelected,
                            onLongClick = {
                                selectedIds = if (isRowSelected) selectedIds - item.transaction.id else selectedIds + item.transaction.id
                            },
                            onConfirmScheduled = { onConfirmScheduledTransaction(item.transaction) },
                            onEdit = {
                                if (isSelectionMode) {
                                    selectedIds = if (isRowSelected) selectedIds - item.transaction.id else selectedIds + item.transaction.id
                                } else {
                                    onEditTransaction(item.transaction)
                                }
                            },
                            onTripTagClick = { tag -> onToggleTripFilter(tag) },
                            onDelete = { onDeleteTransaction(item.transaction) }
                        )
                    }
                }

                if (isSqlSearchActive && com.expenseless.app.domain.ActivityPageHelper.hasMore(sqlPagedResults.size, sqlPagedTotalCount)) {
                    item(key = "load_more_sql_page") {
                        OutlinedButton(
                            onClick = {
                                val nextPage = sqlPageIndex + 1
                                val q = searchQuery.trim()
                                scope.launch {
                                    val offset = com.expenseless.app.domain.ActivityPageHelper.computeOffset(nextPage)
                                    val more = db.expenseDao().searchTransactionsPaged(
                                        query = q,
                                        onlyUnreconciled = advancedCriteria.onlyUnreconciled,
                                        limit = com.expenseless.app.domain.ActivityPageHelper.DEFAULT_PAGE_SIZE,
                                        offset = offset
                                    )
                                    sqlPagedResults = com.expenseless.app.domain.ActivityPageHelper.mergePage(
                                        existing = sqlPagedResults,
                                        nextPage = more,
                                        idSelector = { it.transaction.id }
                                    )
                                    sqlPageIndex = nextPage
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text("Load more (${sqlPagedResults.size} / $sqlPagedTotalCount)")
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding().height(104.dp))
                }
            }
        }
    }

    if (showFilterSheet) {
        ActivityFilterSheet(
            currentCriteria = advancedCriteria,
            cards = cards,
            categories = categories,
            onApply = { updated -> advancedCriteria = updated },
            onSavePreset = { name, criteria ->
                scope.launch {
                    val entity = ActivityFilterEngine.toSavedPreset(
                        id = "preset_${UUID.randomUUID()}",
                        name = name,
                        criteria = criteria
                    )
                    db.savedFilterDao().upsert(entity)
                    savedPresets = db.savedFilterDao().getAll()
                }
            },
            onClear = { advancedCriteria = ActivityFilterEngine.FilterCriteria() },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showStatementImportSheet) {
        StatementImportSheet(
            cards = cards,
            onImportComplete = { },
            onDismiss = { showStatementImportSheet = false }
        )
    }

    if (showBulkCategoryDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBulkCategoryDialog = false },
            title = { Text("Assign Category (${selectedIds.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val ids = selectedIds.toList()
                                showBulkCategoryDialog = false
                                scope.launch {
                                    db.expenseDao().bulkUpdateCategory(ids, cat.id)
                                    selectedIds = emptySet()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(cat.name) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showBulkCategoryDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBulkTripDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBulkTripDialog = false },
            title = { Text("Assign Trip Tag (${selectedIds.size})") },
            text = {
                OutlinedTextField(
                    value = bulkTripInput,
                    onValueChange = { bulkTripInput = it },
                    label = { Text("#Trip tag (leave blank to clear)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val ids = selectedIds.toList()
                    val tag = bulkTripInput.trim().takeIf { it.isNotBlank() }
                    showBulkTripDialog = false
                    bulkTripInput = ""
                    scope.launch {
                        db.expenseDao().bulkUpdateTripTag(ids, tag)
                        selectedIds = emptySet()
                    }
                }) { Text("Apply") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showBulkTripDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionRowCard(
    item: TransactionWithDetails,
    isSelected: Boolean = false,
    onLongClick: () -> Unit = {},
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
            .combinedClickable(
                onClick = onEdit,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(if (isNothing) 12.dp else 20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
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
                        if (t.isReconciled) {
                            Text(
                                text = "✓",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmEmerald
                            )
                        }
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
