package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountReconciliationEntity
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.statement.AccountReconciliationCalculator
import com.expenseless.app.ui.components.formatMaskedAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountReconciliationSheet(
    account: AccountEntity,
    onReconciled: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var closingBalanceText by remember { mutableStateOf(account.balance.toString()) }
    var unreconciled by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var clearedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(account.id) {
        unreconciled = withContext(Dispatchers.IO) {
            db.expenseDao().getAllTransactionEntitiesOnce().filter { !it.isReconciled }
        }
    }

    val statementClosing = closingBalanceText.replace(",", ".").toDoubleOrNull() ?: account.balance
    val summary = remember(account.balance, statementClosing, unreconciled, clearedIds) {
        AccountReconciliationCalculator.calculate(
            trackedBalance = account.balance,
            statementClosingBalance = statementClosing,
            unreconciledTransactions = unreconciled,
            selectedClearedIds = clearedIds
        )
    }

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
                Text(
                    text = "Reconcile ${account.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = closingBalanceText,
                onValueChange = { closingBalanceText = it },
                label = { Text("Statement Closing Balance") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Tracked", style = MaterialTheme.typography.labelSmall)
                        Text(formatMaskedAmount(summary.trackedBalance), fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Difference", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = formatMaskedAmount(summary.remainingDiscrepancy),
                            fontWeight = FontWeight.Bold,
                            color = if (summary.isBalanced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Unreconciled (${unreconciled.size})",
                    style = MaterialTheme.typography.labelLarge
                )
                TextButton(onClick = { clearedIds = unreconciled.map { it.id }.toSet() }) {
                    Text("Mark All Cleared")
                }
            }

            if (unreconciled.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(unreconciled, key = { it.id }) { tx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = tx.id in clearedIds,
                                    onCheckedChange = { checked ->
                                        clearedIds = if (checked) clearedIds + tx.id else clearedIds - tx.id
                                    }
                                )
                                Column {
                                    Text(tx.place, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        LocalDate.ofEpochDay(tx.dateEpochDay).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(formatMaskedAmount(tx.amount), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val recId = "rec_${UUID.randomUUID()}"
                            var adjTxId: String? = null
                            if (!summary.isBalanced) {
                                adjTxId = "tx_adj_${UUID.randomUUID()}"
                                db.expenseDao().insertTransaction(
                                    TransactionEntity(
                                        id = adjTxId,
                                        dateEpochDay = LocalDate.now().toEpochDay(),
                                        place = "Reconciliation Adjustment",
                                        comments = "Statement balance adjustment for ${account.name}",
                                        amount = -summary.remainingDiscrepancy,
                                        cardId = null,
                                        categoryId = null,
                                        reconciliationId = recId,
                                        isReconciled = true
                                    )
                                )
                            }
                            if (clearedIds.isNotEmpty()) {
                                db.statementImportDao().markTransactionsReconciled(clearedIds.toList(), recId)
                            }
                            db.statementImportDao().upsertReconciliation(
                                AccountReconciliationEntity(
                                    id = recId,
                                    accountId = account.id,
                                    statementDateEpochDay = LocalDate.now().toEpochDay(),
                                    statementClosingBalance = statementClosing,
                                    trackedBalanceAtClose = account.balance,
                                    differenceAmount = summary.remainingDiscrepancy,
                                    adjustmentTransactionId = adjTxId,
                                    status = if (summary.isBalanced) "BALANCED" else "ADJUSTED"
                                )
                            )
                        }
                        onReconciled(
                            if (summary.isBalanced) "${account.name} reconciled (Balanced)"
                            else "${account.name} reconciled with adjustment"
                        )
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Text(
                    text = if (summary.isBalanced) "  Finish Balanced" else "  Adjust & Reconcile"
                )
            }
        }
    }
}
