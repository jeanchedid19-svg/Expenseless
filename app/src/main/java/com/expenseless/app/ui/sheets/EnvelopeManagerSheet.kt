package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.domain.EnvelopeHealth
import com.expenseless.app.domain.EnvelopeStatus
import java.util.Locale
import java.util.UUID

private val ROLLOVER_MODES = listOf(
    "RESET_MONTHLY" to "Reset",
    "ROLLOVER_SURPLUS" to "Surplus",
    "ROLLOVER_BOTH" to "Both",
    "SINKING_FUND" to "Sinking"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EnvelopeManagerSheet(
    statuses: List<EnvelopeStatus>,
    categoryNames: Map<String, String>,
    onUpsertEnvelope: (CategoryEnvelopeEntity) -> Unit = {},
    onDeleteEnvelope: (CategoryEnvelopeEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showForm by remember { mutableStateOf(false) }
    var editingEnvelope by remember { mutableStateOf<CategoryEnvelopeEntity?>(null) }

    var selectedCategoryId by remember { mutableStateOf(categoryNames.keys.firstOrNull().orEmpty()) }
    var selectedSyncSpaceId by remember { mutableStateOf<String?>(null) }
    val envContext = androidx.compose.ui.platform.LocalContext.current
    var availableSpaces by remember { mutableStateOf<List<com.expenseless.app.data.E2eeSyncSpaceEntity>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        availableSpaces = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.expenseless.app.data.AppDatabase.getInstance(envContext).e2eeSyncDao().getAllSpacesOnce()
        }
    }
    var monthlyCapText by remember { mutableStateOf("") }
    var rolloverMode by remember { mutableStateOf("RESET_MONTHLY") }
    var rolloverCapText by remember { mutableStateOf("") }
    var sinkingTargetText by remember { mutableStateOf("") }

    fun openCreateForm() {
        editingEnvelope = null
        selectedSyncSpaceId = null
        val usedIds = statuses.map { it.envelope.categoryId }.toSet()
        selectedCategoryId = categoryNames.keys.firstOrNull { it !in usedIds }
            ?: categoryNames.keys.firstOrNull().orEmpty()
        monthlyCapText = ""
        rolloverMode = "RESET_MONTHLY"
        rolloverCapText = ""
        sinkingTargetText = ""
        showForm = true
    }

    fun openEditForm(envelope: CategoryEnvelopeEntity) {
        editingEnvelope = envelope
        selectedCategoryId = envelope.categoryId
        monthlyCapText = String.format(Locale.US, "%.2f", envelope.monthlyCap)
        rolloverMode = envelope.rolloverMode
        rolloverCapText = envelope.rolloverCap?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        sinkingTargetText = envelope.sinkingTargetAmount?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        showForm = true
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category Envelopes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (!showForm && categoryNames.isNotEmpty()) {
                    OutlinedButton(onClick = { openCreateForm() }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("New")
                    }
                }
            }

            if (showForm) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (editingEnvelope == null) "New Envelope" else "Edit Envelope",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text("Category", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categoryNames.forEach { (catId, catName) ->
                                FilterChip(
                                    selected = selectedCategoryId == catId,
                                    onClick = { selectedCategoryId = catId },
                                    label = { Text(catName) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = monthlyCapText,
                            onValueChange = { monthlyCapText = it },
                            label = { Text("Monthly cap (€)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Rollover Mode", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ROLLOVER_MODES.forEach { (mode, label) ->
                                FilterChip(
                                    selected = rolloverMode == mode,
                                    onClick = { rolloverMode = mode },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (rolloverMode == "ROLLOVER_SURPLUS" || rolloverMode == "ROLLOVER_BOTH") {
                            OutlinedTextField(
                                value = rolloverCapText,
                                onValueChange = { rolloverCapText = it },
                                label = { Text("Optional rollover cap (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (rolloverMode == "SINKING_FUND") {
                            OutlinedTextField(
                                value = sinkingTargetText,
                                onValueChange = { sinkingTargetText = it },
                                label = { Text("Sinking fund target (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (availableSpaces.isNotEmpty()) {
                            Text("Share with Household Space", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = selectedSyncSpaceId == null,
                                    onClick = { selectedSyncSpaceId = null },
                                    label = { Text("Personal only", style = MaterialTheme.typography.labelSmall) }
                                )
                                availableSpaces.forEach { sp ->
                                    FilterChip(
                                        selected = selectedSyncSpaceId == sp.groupId,
                                        onClick = { selectedSyncSpaceId = sp.groupId },
                                        label = { Text(sp.groupId.take(12), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showForm = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val cap = monthlyCapText.replace(",", ".").toDoubleOrNull() ?: return@Button
                                    if (cap <= 0.0 || selectedCategoryId.isBlank()) return@Button
                                    val rCap = rolloverCapText.replace(",", ".").toDoubleOrNull()
                                    val sTarget = sinkingTargetText.replace(",", ".").toDoubleOrNull()
                                    val entity = (editingEnvelope ?: CategoryEnvelopeEntity(
                                        id = UUID.randomUUID().toString(),
                                        categoryId = selectedCategoryId,
                                        monthlyCap = cap
                                    )).copy(
                                        categoryId = selectedCategoryId,
                                        monthlyCap = cap,
                                        rolloverMode = rolloverMode,
                                        rolloverCap = rCap,
                                        sinkingTargetAmount = sTarget,
                                        syncSpaceId = selectedSyncSpaceId,
                                        updatedAtEpochMs = System.currentTimeMillis()
                                    )
                                    onUpsertEnvelope(entity)
                                    showForm = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            if (statuses.isEmpty() && !showForm) {
                Text(
                    text = "No envelopes configured yet. Tap \"New\" to set a monthly cap per category and track rollover & sinking funds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                statuses.forEach { status ->
                    val name = categoryNames[status.envelope.categoryId] ?: "Category"
                    val progress = (status.utilizationPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    val barColor = when (status.health) {
                        EnvelopeHealth.OVER -> MaterialTheme.colorScheme.error
                        EnvelopeHealth.CAUTION -> MaterialTheme.colorScheme.tertiary
                        EnvelopeHealth.SAFE -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = String.format(Locale.US, "%.0f / %.0f €", status.spentInCycle, status.effectiveCap),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { openEditForm(status.envelope) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit envelope")
                                }
                                IconButton(onClick = { onDeleteEnvelope(status.envelope) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete envelope",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = barColor,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Mode: ${status.envelope.rolloverMode} • Remaining: ${String.format(Locale.US, "%.2f €", status.remaining)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
