package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.MerchantRuleEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.MerchantRuleEngine
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun MerchantRulesSheetHost(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val db = remember(context) { com.expenseless.app.data.AppDatabase.getInstance(context) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var rules by remember { mutableStateOf<List<MerchantRuleEntity>>(emptyList()) }
    var categories by remember { mutableStateOf<List<CategoryEntity>>(emptyList()) }
    var cards by remember { mutableStateOf<List<CardEntity>>(emptyList()) }
    var transactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            rules = db.merchantRuleDao().getAll()
            categories = db.expenseDao().getAllCategoriesOnce()
            cards = db.expenseDao().getAllCardsOnce()
            transactions = db.expenseDao().getAllTransactionEntitiesOnce()
        }
    }

    MerchantRulesSheet(
        rules = rules,
        categories = categories,
        cards = cards,
        transactions = transactions,
        onUpsertRule = { rule ->
            scope.launch {
                db.merchantRuleDao().upsert(rule)
                rules = db.merchantRuleDao().getAll()
            }
        },
        onDeleteRule = { rule ->
            scope.launch {
                db.merchantRuleDao().delete(rule)
                rules = db.merchantRuleDao().getAll()
            }
        },
        onBulkApplyRule = { rule ->
            scope.launch {
                val updated = transactions.mapNotNull { tx ->
                    if (MerchantRuleEngine.matches(rule, tx.place, tx.comments)) {
                        tx.copy(
                            categoryId = rule.targetCategoryId ?: tx.categoryId,
                            cardId = rule.targetCardId ?: tx.cardId,
                            tripTag = rule.targetTripTag ?: tx.tripTag,
                            isNdf = rule.setIsNdf ?: tx.isNdf,
                            ndfStatus = if (rule.setIsNdf == true && tx.ndfStatus == "NONE") "OPEN" else tx.ndfStatus
                        )
                    } else null
                }
                if (updated.isNotEmpty()) {
                    db.expenseDao().insertTransactions(updated)
                    db.merchantRuleDao().incrementMatchCount(rule.id, updated.size)
                    transactions = db.expenseDao().getAllTransactionEntitiesOnce()
                    rules = db.merchantRuleDao().getAll()
                }
            }
        },
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantRulesSheet(
    rules: List<MerchantRuleEntity>,
    categories: List<CategoryEntity>,
    cards: List<CardEntity>,
    transactions: List<TransactionEntity>,
    onUpsertRule: (MerchantRuleEntity) -> Unit,
    onDeleteRule: (MerchantRuleEntity) -> Unit,
    onBulkApplyRule: (MerchantRuleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showBuilder by remember { mutableStateOf(false) }
    var ruleToApply by remember { mutableStateOf<MerchantRuleEntity?>(null) }

    var name by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("") }
    var matchMode by remember { mutableStateOf("CONTAINS") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedCardId by remember { mutableStateOf<String?>(null) }
    var tripTag by remember { mutableStateOf("") }
    var setIsNdf by remember { mutableStateOf<Boolean?>(null) }
    var patternError by remember { mutableStateOf<String?>(null) }

    val draftRule = remember(name, pattern, matchMode, selectedCategoryId, selectedCardId, tripTag, setIsNdf) {
        MerchantRuleEntity(
            id = "draft",
            name = name.ifBlank { pattern },
            matchMode = matchMode,
            pattern = pattern,
            targetCategoryId = selectedCategoryId,
            targetCardId = selectedCardId,
            targetTripTag = tripTag.takeIf { it.isNotBlank() },
            setIsNdf = setIsNdf
        )
    }
    val draftMatchCount = remember(draftRule, transactions) {
        if (pattern.isBlank() || MerchantRuleEngine.validatePattern(pattern, matchMode) != null) 0
        else MerchantRuleEngine.previewRuleApplication(draftRule, transactions).matchedCount
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                    Text(
                        text = "Merchant Rules",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row {
                    IconButton(onClick = { showBuilder = !showBuilder }) {
                        Icon(Icons.Default.Add, contentDescription = "Add rule")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            Text(
                text = "Auto-tag matching merchants by category, card, #Trip, or NDF status.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (showBuilder || rules.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pattern,
                            onValueChange = {
                                pattern = it
                                patternError = null
                            },
                            label = { Text("If merchant contains...") },
                            singleLine = true,
                            isError = patternError != null,
                            supportingText = {
                                when {
                                    patternError != null -> Text(patternError!!)
                                    pattern.isNotBlank() -> Text("Matches $draftMatchCount existing transactions")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("CONTAINS", "EXACT", "REGEX")) { mode ->
                                FilterChip(
                                    selected = matchMode == mode,
                                    onClick = { matchMode = mode },
                                    label = { Text(mode.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }

                        if (categories.isNotEmpty()) {
                            Text("Target Category", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(categories, key = { it.id }) { cat ->
                                    FilterChip(
                                        selected = selectedCategoryId == cat.id,
                                        onClick = {
                                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                        },
                                        label = { Text(cat.name) }
                                    )
                                }
                            }
                        }

                        if (cards.isNotEmpty()) {
                            Text("Target Card", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cards, key = { it.id }) { card ->
                                    FilterChip(
                                        selected = selectedCardId == card.id,
                                        onClick = {
                                            selectedCardId = if (selectedCardId == card.id) null else card.id
                                        },
                                        label = { Text(card.name) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = tripTag,
                            onValueChange = { tripTag = it },
                            label = { Text("Optional #Trip tag") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = setIsNdf == true,
                                onClick = { setIsNdf = if (setIsNdf == true) null else true },
                                label = { Text("Mark NDF") }
                            )
                            Button(
                                onClick = {
                                    val error = MerchantRuleEngine.validatePattern(pattern, matchMode)
                                    if (error != null) {
                                        patternError = error
                                    } else {
                                        onUpsertRule(
                                            MerchantRuleEntity(
                                                id = "rule_${UUID.randomUUID()}",
                                                name = name.ifBlank { pattern.trim() },
                                                matchMode = matchMode,
                                                pattern = pattern.trim(),
                                                targetCategoryId = selectedCategoryId,
                                                targetCardId = selectedCardId,
                                                targetTripTag = tripTag.trim().takeIf { it.isNotBlank() },
                                                setIsNdf = setIsNdf,
                                                priority = (rules.maxOfOrNull { it.priority } ?: 90) + 10
                                            )
                                        )
                                        name = ""
                                        pattern = ""
                                        tripTag = ""
                                        selectedCategoryId = null
                                        selectedCardId = null
                                        setIsNdf = null
                                        showBuilder = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Rule")
                            }
                        }
                    }
                }
            }

            if (rules.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rules, key = { it.id }) { rule ->
                        val catName = categories.firstOrNull { it.id == rule.targetCategoryId }?.name
                        val cardName = cards.firstOrNull { it.id == rule.targetCardId }?.name
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.pattern,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val summary = listOfNotNull(
                                            rule.matchMode,
                                            catName?.let { "→ $it" },
                                            cardName?.let { "Card: $it" },
                                            rule.targetTripTag?.let { "#$it" },
                                            if (rule.setIsNdf == true) "NDF" else null
                                        ).joinToString(" · ")
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { onUpsertRule(rule.copy(isEnabled = it)) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(onClick = { ruleToApply = rule }) {
                                        Text("Bulk Apply")
                                    }
                                    IconButton(onClick = { onDeleteRule(rule) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete rule")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    ruleToApply?.let { targetRule ->
        val preview = remember(targetRule, transactions) {
            MerchantRuleEngine.previewRuleApplication(targetRule, transactions)
        }
        AlertDialog(
            onDismissRequest = { ruleToApply = null },
            title = { Text("Bulk Apply Rule") },
            text = {
                Text("Update ${preview.matchedCount} past transaction(s) matching \"${targetRule.pattern}\"?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkApplyRule(targetRule)
                        ruleToApply = null
                    },
                    enabled = preview.matchedCount > 0
                ) {
                    Text("Apply (${preview.matchedCount})")
                }
            },
            dismissButton = {
                TextButton(onClick = { ruleToApply = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
