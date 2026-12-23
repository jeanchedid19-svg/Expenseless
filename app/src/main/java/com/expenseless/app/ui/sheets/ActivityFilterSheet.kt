package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.expenseless.app.domain.ActivityFilterEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityFilterSheet(
    currentCriteria: ActivityFilterEngine.FilterCriteria,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    onApply: (ActivityFilterEngine.FilterCriteria) -> Unit,
    onSavePreset: (name: String, ActivityFilterEngine.FilterCriteria) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minAmountText by remember { mutableStateOf(currentCriteria.minAmount?.toString().orEmpty()) }
    var maxAmountText by remember { mutableStateOf(currentCriteria.maxAmount?.toString().orEmpty()) }
    var selectedCardIds by remember { mutableStateOf(currentCriteria.cardIds) }
    var selectedCategoryIds by remember { mutableStateOf(currentCriteria.categoryIds) }
    var tripTagText by remember { mutableStateOf(currentCriteria.tripTag.orEmpty()) }
    var ndfFilter by remember { mutableStateOf(currentCriteria.ndfFilter) }
    var onlyUnreconciled by remember { mutableStateOf(currentCriteria.onlyUnreconciled) }
    var presetName by remember { mutableStateOf("") }

    fun buildCriteria(): ActivityFilterEngine.FilterCriteria {
        return currentCriteria.copy(
            cardIds = selectedCardIds,
            categoryIds = selectedCategoryIds,
            tripTag = tripTagText.trim().takeIf { it.isNotBlank() },
            ndfFilter = ndfFilter,
            minAmount = minAmountText.replace(",", ".").toDoubleOrNull(),
            maxAmount = maxAmountText.replace(",", ".").toDoubleOrNull(),
            onlyUnreconciled = onlyUnreconciled
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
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
                    Icon(Icons.Default.Tune, contentDescription = null)
                    Text(
                        text = "Advanced Filters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minAmountText,
                    onValueChange = { minAmountText = it },
                    label = { Text("Min amount") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxAmountText,
                    onValueChange = { maxAmountText = it },
                    label = { Text("Max amount") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("NDF Status", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "NDF_ONLY" to "NDF Only", "NON_NDF" to "Non-NDF").forEach { (key, label) ->
                    FilterChip(
                        selected = ndfFilter == key,
                        onClick = { ndfFilter = key },
                        label = { Text(label) }
                    )
                }
            }
            FilterChip(
                selected = onlyUnreconciled,
                onClick = { onlyUnreconciled = !onlyUnreconciled },
                label = { Text("Unreconciled only") }
            )

            if (cards.isNotEmpty()) {
                Text("Cards", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cards, key = { it.id }) { card ->
                        FilterChip(
                            selected = card.id in selectedCardIds,
                            onClick = {
                                selectedCardIds = if (card.id in selectedCardIds) {
                                    selectedCardIds - card.id
                                } else {
                                    selectedCardIds + card.id
                                }
                            },
                            label = { Text(card.name) }
                        )
                    }
                }
            }

            if (categories.isNotEmpty()) {
                Text("Categories", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = cat.id in selectedCategoryIds,
                            onClick = {
                                selectedCategoryIds = if (cat.id in selectedCategoryIds) {
                                    selectedCategoryIds - cat.id
                                } else {
                                    selectedCategoryIds + cat.id
                                }
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = tripTagText,
                onValueChange = { tripTagText = it },
                label = { Text("Trip tag (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Save as preset name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (presetName.isNotBlank()) {
                            onSavePreset(presetName.trim(), buildCriteria())
                            presetName = ""
                        }
                    },
                    enabled = presetName.isNotBlank()
                ) {
                    Text("Save")
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onClear()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear All")
                }
                Button(
                    onClick = {
                        onApply(buildCriteria())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply")
                }
            }
        }
    }
}
