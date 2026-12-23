package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.SavingsGoalContributionEntity
import com.expenseless.app.data.SavingsGoalEntity
import com.expenseless.app.domain.SavingsGoalCalculator
import com.expenseless.app.ui.components.formatMaskedAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var goals by remember { mutableStateOf<List<SavingsGoalEntity>>(emptyList()) }
    var showCreateForm by remember { mutableStateOf(false) }
    var goalName by remember { mutableStateOf("") }
    var targetAmountText by remember { mutableStateOf("") }
    var monthlyText by remember { mutableStateOf("") }
    var selectedSyncSpaceId by remember { mutableStateOf<String?>(null) }
    var availableSpaces by remember { mutableStateOf<List<com.expenseless.app.data.E2eeSyncSpaceEntity>>(emptyList()) }
    LaunchedEffect(Unit) {
        availableSpaces = withContext(Dispatchers.IO) { db.e2eeSyncDao().getAllSpacesOnce() }
    }
    var fundTargetGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var fundAmountText by remember { mutableStateOf("") }

    suspend fun reload() {
        goals = withContext(Dispatchers.IO) { db.savingsGoalDao().getAllGoalsOnce() }
    }

    LaunchedEffect(Unit) { reload() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                    Icon(Icons.Default.Savings, contentDescription = null)
                    Text(
                        text = "Savings Goals",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row {
                    IconButton(onClick = { showCreateForm = !showCreateForm }) {
                        Icon(Icons.Default.Add, contentDescription = "New goal")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            if (showCreateForm || goals.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = goalName,
                            onValueChange = { goalName = it },
                            label = { Text("Goal name (e.g. Emergency Fund)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = targetAmountText,
                                onValueChange = { targetAmountText = it },
                                label = { Text("Target €") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = monthlyText,
                                onValueChange = { monthlyText = it },
                                label = { Text("Monthly €") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (availableSpaces.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                androidx.compose.material3.FilterChip(
                                    selected = selectedSyncSpaceId == null,
                                    onClick = { selectedSyncSpaceId = null },
                                    label = { Text("Personal", style = MaterialTheme.typography.labelSmall) }
                                )
                                availableSpaces.forEach { sp ->
                                    androidx.compose.material3.FilterChip(
                                        selected = selectedSyncSpaceId == sp.groupId,
                                        onClick = { selectedSyncSpaceId = sp.groupId },
                                        label = { Text(sp.groupId.take(10), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val target = targetAmountText.replace(",", ".").toDoubleOrNull() ?: return@Button
                                if (goalName.isBlank() || target <= 0.0) return@Button
                                val monthly = monthlyText.replace(",", ".").toDoubleOrNull()
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        db.savingsGoalDao().upsertGoal(
                                            SavingsGoalEntity(
                                                id = "goal_${UUID.randomUUID()}",
                                                name = goalName.trim(),
                                                targetAmount = target,
                                                monthlyContributionTarget = monthly,
                                                syncSpaceId = selectedSyncSpaceId,
                                                updatedAtEpochMs = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    goalName = ""
                                    targetAmountText = ""
                                    monthlyText = ""
                                    showCreateForm = false
                                    reload()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create Goal")
                        }
                    }
                }
            }

            if (goals.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(goals, key = { it.id }) { goal ->
                        val progress = SavingsGoalCalculator.computeProgress(goal)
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
                                    Text(goal.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${formatMaskedAmount(goal.currentAmount)} / ${formatMaskedAmount(goal.targetAmount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress.progressFraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when (val eta = progress.projectedMonthsToGoal) {
                                            0 -> "Goal reached!"
                                            null -> "${formatMaskedAmount(progress.remainingAmount)} left"
                                            else -> "~$eta mo left"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(onClick = {
                                            fundTargetGoal = goal
                                            fundAmountText = goal.monthlyContributionTarget?.toString().orEmpty()
                                        }) {
                                            Text("+ Add Funds")
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    if (!goal.syncSpaceId.isNullOrBlank()) {
                                                        db.savingsGoalDao().upsertGoal(
                                                            goal.copy(
                                                                isDeleted = true,
                                                                updatedAtEpochMs = System.currentTimeMillis()
                                                            )
                                                        )
                                                    } else {
                                                        db.savingsGoalDao().deleteGoal(goal)
                                                    }
                                                }
                                                reload()
                                            }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete goal")
                                        }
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

    fundTargetGoal?.let { target ->
        AlertDialog(
            onDismissRequest = { fundTargetGoal = null },
            title = { Text("Add Funds to ${target.name}") },
            text = {
                OutlinedTextField(
                    value = fundAmountText,
                    onValueChange = { fundAmountText = it },
                    label = { Text("Amount €") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val amt = fundAmountText.replace(",", ".").toDoubleOrNull() ?: return@Button
                    if (amt <= 0.0) return@Button
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            db.savingsGoalDao().upsertContribution(
                                SavingsGoalContributionEntity(
                                    id = "gc_${UUID.randomUUID()}",
                                    goalId = target.id,
                                    amount = amt,
                                    dateEpochDay = LocalDate.now().toEpochDay()
                                )
                            )
                            db.savingsGoalDao().addContributionAmount(target.id, amt)
                        }
                        fundTargetGoal = null
                        reload()
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { fundTargetGoal = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
