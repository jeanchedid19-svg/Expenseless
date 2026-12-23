package com.expenseless.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.expenseless.app.domain.ReceiptLineSplitCalculator
import com.expenseless.app.domain.ReceiptLineSplitSummary
import com.expenseless.app.domain.ReceiptSplitBucket
import com.expenseless.app.domain.ReceiptSplitLine
import java.util.Locale
import java.util.UUID

/**
 * Interactive itemized receipt line-splitter assigning lines across
 * **Personal**, **NDF (Business)**, and **Shared Split** buckets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptLineSplitSheet(
    receiptTotal: Double,
    initialLines: List<ReceiptSplitLine>,
    currencySymbol: String = "€",
    onApplySplit: (ReceiptLineSplitSummary, List<ReceiptSplitLine>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var lines by remember {
        mutableStateOf(
            if (initialLines.isNotEmpty()) initialLines
            else listOf(
                ReceiptSplitLine(
                    id = UUID.randomUUID().toString(),
                    label = "Main item",
                    amount = receiptTotal,
                    bucket = ReceiptSplitBucket.PERSONAL
                )
            )
        )
    }
    var newLabel by remember { mutableStateOf("") }
    var newAmount by remember { mutableStateOf("") }

    val summary = remember(lines, receiptTotal) {
        ReceiptLineSplitCalculator.computeSummary(lines, receiptTotal)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Split Receipt Line Items",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Personal", style = MaterialTheme.typography.labelSmall)
                        Text(String.format(Locale.US, "%.2f %s", summary.personalTotal, currencySymbol), fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("NDF", style = MaterialTheme.typography.labelSmall)
                        Text(String.format(Locale.US, "%.2f %s", summary.ndfTotal, currencySymbol), fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("Shared", style = MaterialTheme.typography.labelSmall)
                        Text(String.format(Locale.US, "%.2f %s", summary.sharedTotal, currencySymbol), fontWeight = FontWeight.Bold)
                    }
                }
            }

            lines.forEach { line ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${line.label} • ${String.format(Locale.US, "%.2f %s", line.amount, currencySymbol)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { lines = lines.filterNot { it.id == line.id } }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove line")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                ReceiptSplitBucket.PERSONAL to "Personal",
                                ReceiptSplitBucket.NDF to "NDF",
                                ReceiptSplitBucket.SHARED_SPLIT to "Shared"
                            ).forEach { (bucket, label) ->
                                FilterChip(
                                    selected = line.bucket == bucket,
                                    onClick = {
                                        lines = lines.map {
                                            if (it.id == line.id) it.copy(bucket = bucket) else it
                                        }
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    label = { Text("Item") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = newAmount,
                    onValueChange = { newAmount = it },
                    label = { Text("Amt") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                IconButton(
                    onClick = {
                        val amt = newAmount.replace(",", ".").toDoubleOrNull() ?: 0.0
                        if (newLabel.isNotBlank() && amt > 0.0) {
                            lines = lines + ReceiptSplitLine(
                                id = UUID.randomUUID().toString(),
                                label = newLabel.trim(),
                                amount = amt,
                                bucket = ReceiptSplitBucket.PERSONAL
                            )
                            newLabel = ""
                            newAmount = ""
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add item")
                }
            }

            if (summary.unassignedRemainder > 0.01) {
                Text(
                    text = "Unassigned remainder: ${String.format(Locale.US, "%.2f %s", summary.unassignedRemainder, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    onApplySplit(summary, lines)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Apply Split Summary", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
