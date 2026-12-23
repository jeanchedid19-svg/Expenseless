package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.domain.NdfLedgerCalculator
import com.expenseless.app.domain.NdfLedgerSummary
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmTeal
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NdfReimbursementSheet(
    ledgerSummary: NdfLedgerSummary,
    onDismiss: () -> Unit,
    onAddNdfReceiptClick: () -> Unit,
    onExportNdfCsvClick: () -> Unit,
    onSettleReceipts: (receiptIds: List<String>, refundTransactionId: String?) -> Unit,
    onUpdateReceiptsStatus: (receiptIds: List<String>, status: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM")
    val isNothingTheme = LocalIsNothingTheme.current
    val accentColor = if (isNothingTheme) NothingRed else WarmTeal
    val emeraldOrAccent = if (isNothingTheme) NothingRed else WarmEmerald
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Open, 1=Refunds, 2=Settled
    var selectedReceiptIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeRefundId by remember { mutableStateOf<String?>(null) }

    val availableRefundsForMatching = remember(ledgerSummary.refundCredits) {
        ledgerSummary.refundCredits
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothingTheme) "NDF // REIMBURSEMENTS" else "Work Expenses & NDF",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNothingTheme) {
                            "EXPENSE LEDGER & RECONCILIATION"
                        } else {
                            "Track out-of-pocket receipts & employer refunds"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Summary Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(
                    containerColor = if (isNothingTheme) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    ledgerSummary.netBalanceSigned >= 0.0 && isNothingTheme -> "COMPANY OWES YOU (NET UNSETTLED)"
                                    ledgerSummary.netBalanceSigned >= 0.0 -> "Company Owes You"
                                    isNothingTheme -> "REIMBURSEMENT SURPLUS"
                                    else -> "Reimbursement Surplus"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatEuro(ledgerSummary.netBalanceSigned),
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            color = accentColor.copy(alpha = if (isNothingTheme) 0.18f else 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Work,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = accentColor
                                )
                                Text(
                                    text = if (isNothingTheme) {
                                        "${ledgerSummary.openReceipts.size} OPEN"
                                    } else {
                                        "${ledgerSummary.openReceipts.size} open"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NdfMetricInline(
                                label = "Out-of-Pocket",
                                value = formatEuro(ledgerSummary.totalOutOfPocket),
                                valueColor = MaterialTheme.colorScheme.onSurface
                            )
                            NdfMetricInline(
                                label = "Reimbursed",
                                value = formatEuro(ledgerSummary.totalReimbursed),
                                valueColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val ndfContext = androidx.compose.ui.platform.LocalContext.current
            val ndfScope = androidx.compose.runtime.rememberCoroutineScope()
            var ndfPdfStatus by remember { mutableStateOf<String?>(null) }

            // Quick Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportNdfCsvClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothingTheme) "CSV" else "Export CSV",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = {
                        ndfScope.launch {
                            try {
                                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    val db = com.expenseless.app.data.AppDatabase.getInstance(ndfContext)
                                    val txs = db.expenseDao().getAllTransactionEntitiesOnce().filter { it.isNdf || it.ndfStatus != "NONE" }
                                    val mileage = db.mileageDao().getAllOnce()
                                    com.expenseless.app.data.NdfPdfExporter.exportClaimPdf(
                                        context = ndfContext,
                                        batchId = "OPEN_${java.time.LocalDate.now()}",
                                        transactions = txs,
                                        mileageEntries = mileage
                                    )
                                }
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    ndfContext,
                                    "${ndfContext.packageName}.fileprovider",
                                    file
                                )
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                ndfContext.startActivity(android.content.Intent.createChooser(share, "Share NDF Claim PDF"))
                                ndfPdfStatus = "Exported ${file.name}"
                            } catch (e: Exception) {
                                ndfPdfStatus = "PDF failed: ${e.message}"
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isNothingTheme) "PDF" else "Export PDF",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = {
                        onDismiss()
                        onAddNdfReceiptClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothingTheme) "ADD" else "Add",
                        maxLines = 1,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 Ledger Filter Tabs
            val tabChipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else accentColor,
                selectedLabelColor = if (isNothingTheme) MaterialTheme.colorScheme.surface else Color.White
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Text(
                            text = if (isNothingTheme) {
                                "OPEN (${ledgerSummary.openReceipts.size})"
                            } else {
                                "Open (${ledgerSummary.openReceipts.size})"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = tabChipColors
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = {
                        Text(
                            text = if (isNothingTheme) {
                                "REFUNDS (${ledgerSummary.refundCredits.size})"
                            } else {
                                "Refunds (${ledgerSummary.refundCredits.size})"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = tabChipColors
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = {
                        Text(
                            text = if (isNothingTheme) {
                                "SETTLED (${ledgerSummary.settledReceipts.size})"
                            } else {
                                "Settled (${ledgerSummary.settledReceipts.size})"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = tabChipColors
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (availableRefundsForMatching.isNotEmpty() && ledgerSummary.openReceipts.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isNothingTheme) {
                                            "AUTO-MATCH WITH INCOMING REFUND"
                                        } else {
                                            "Auto-Match with Incoming Refund"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        availableRefundsForMatching.forEach { refund ->
                                            val isSelected = activeRefundId == refund.transaction.id
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    if (isSelected) {
                                                        activeRefundId = null
                                                    } else {
                                                        activeRefundId = refund.transaction.id
                                                        val suggested = NdfLedgerCalculator.suggestMatchingReceiptIds(
                                                            openReceipts = ledgerSummary.openReceipts,
                                                            refundAmountAbs = abs(refund.transaction.amount)
                                                        )
                                                        if (suggested.isNotEmpty()) {
                                                            selectedReceiptIds = suggested
                                                        }
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Default.AutoFixHigh,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = "${refund.transaction.place} ${formatEuro(refund.transaction.amount)}",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = accentColor,
                                                    selectedLabelColor = Color.White,
                                                    selectedLeadingIconColor = Color.White
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (ledgerSummary.openReceipts.isEmpty()) {
                            item {
                                EmptyLedgerBanner(
                                    title = if (isNothingTheme) "ALL BUSINESS RECEIPTS SETTLED" else "All receipts settled",
                                    message = "No open work expense receipts waiting for reimbursement.",
                                    accentColor = emeraldOrAccent,
                                    cardCorner = cardCorner
                                )
                            }
                        } else {
                            items(ledgerSummary.openReceipts, key = { it.transaction.id }) { item ->
                                val tx = item.transaction
                                val isChecked = selectedReceiptIds.contains(tx.id)
                                NdfReceiptRow(
                                    item = item,
                                    shortDateFormatter = shortDateFormatter,
                                    isNothingTheme = isNothingTheme,
                                    accentColor = accentColor,
                                    cardCorner = cardCorner,
                                    titleFont = titleFont,
                                    showCheckbox = true,
                                    checked = isChecked,
                                    onToggleCheck = {
                                        selectedReceiptIds = if (isChecked) {
                                            selectedReceiptIds - tx.id
                                        } else {
                                            selectedReceiptIds + tx.id
                                        }
                                    }
                                )
                            }

                            if (selectedReceiptIds.isNotEmpty()) {
                                item {
                                    val selectedTotal = ledgerSummary.openReceipts
                                        .filter { selectedReceiptIds.contains(it.transaction.id) }
                                        .sumOf { it.transaction.amount }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(cardCorner),
                                        colors = CardDefaults.cardColors(
                                            containerColor = accentColor.copy(alpha = 0.10f)
                                        ),
                                        border = BorderStroke(1.dp, accentColor)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isNothingTheme) {
                                                    "SELECTED: ${selectedReceiptIds.size} ITEM(S) • ${formatEuro(selectedTotal)}"
                                                } else {
                                                    "Selected: ${selectedReceiptIds.size} item(s) • ${formatEuro(selectedTotal)}"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onUpdateReceiptsStatus(selectedReceiptIds.toList(), "SUBMITTED")
                                                        selectedReceiptIds = emptySet()
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = if (isNothingTheme) "MARK SUBMITTED" else "Mark Submitted",
                                                        fontFamily = titleFont
                                                    )
                                                }
                                                Button(
                                                    onClick = {
                                                        onSettleReceipts(selectedReceiptIds.toList(), activeRefundId)
                                                        selectedReceiptIds = emptySet()
                                                        activeRefundId = null
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = accentColor,
                                                        contentColor = Color.White
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (isNothingTheme) "SETTLE" else "Settle",
                                                        fontFamily = titleFont,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (ledgerSummary.refundCredits.isEmpty()) {
                            item {
                                EmptyLedgerBanner(
                                    title = if (isNothingTheme) "NO REIMBURSEMENT CREDITS" else "No reimbursement credits yet",
                                    message = "Add a negative NDF transaction (income/refund) to log an incoming reimbursement.",
                                    accentColor = accentColor,
                                    cardCorner = cardCorner
                                )
                            }
                        } else {
                            items(ledgerSummary.refundCredits, key = { it.transaction.id }) { refund ->
                                val tx = refund.transaction
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(cardCorner),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isNothingTheme) tx.place.uppercase(Locale.ROOT) else tx.place,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${tx.localDate.format(shortDateFormatter)} • ${refund.card?.name ?: "Card"} • ${tx.ndfStatus}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatEuro(tx.amount),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontFamily = titleFont,
                                                fontWeight = FontWeight.Bold,
                                                color = emeraldOrAccent
                                            )
                                        }
                                        if (ledgerSummary.openReceipts.isNotEmpty() && tx.ndfStatus != "SETTLED") {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    activeRefundId = tx.id
                                                    selectedReceiptIds = NdfLedgerCalculator.suggestMatchingReceiptIds(
                                                        openReceipts = ledgerSummary.openReceipts,
                                                        refundAmountAbs = abs(tx.amount)
                                                    )
                                                    selectedTab = 0
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(
                                                    Icons.Default.AutoFixHigh,
                                                    contentDescription = null,
                                                    tint = accentColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isNothingTheme) "MATCH OPEN RECEIPTS" else "Match Open Receipts",
                                                    fontFamily = titleFont,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (ledgerSummary.settledReceipts.isEmpty()) {
                            item {
                                EmptyLedgerBanner(
                                    title = if (isNothingTheme) "NO SETTLED RECEIPTS" else "No settled receipts yet",
                                    message = "Settled NDF receipts will appear here after reconciliation.",
                                    accentColor = accentColor,
                                    cardCorner = cardCorner
                                )
                            }
                        } else {
                            items(ledgerSummary.settledReceipts, key = { it.transaction.id }) { item ->
                                NdfReceiptRow(
                                    item = item,
                                    shortDateFormatter = shortDateFormatter,
                                    isNothingTheme = isNothingTheme,
                                    accentColor = accentColor,
                                    cardCorner = cardCorner,
                                    titleFont = titleFont,
                                    showCheckbox = false,
                                    checked = false,
                                    onToggleCheck = {},
                                    onReopen = {
                                        onUpdateReceiptsStatus(listOf(item.transaction.id), "OPEN")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NdfReceiptRow(
    item: TransactionWithDetails,
    shortDateFormatter: DateTimeFormatter,
    isNothingTheme: Boolean,
    accentColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    showCheckbox: Boolean,
    checked: Boolean,
    onToggleCheck: () -> Unit,
    onReopen: (() -> Unit)? = null
) {
    val tx = item.transaction
    val statusColor = when (tx.ndfStatus) {
        "SETTLED" -> if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
        "SUBMITTED" -> if (isNothingTheme) NothingRed else WarmAmber
        else -> accentColor
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (showCheckbox) Modifier.clickable { onToggleCheck() } else Modifier),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (checked) 1.5.dp else 1.dp,
            color = if (checked) accentColor else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (showCheckbox) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleCheck() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = accentColor,
                            checkmarkColor = Color.White
                        )
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tx.place,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = tx.ndfStatus,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                    Text(
                        text = "${tx.localDate.format(shortDateFormatter)} • ${item.card?.name ?: "Card"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatEuro(tx.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                if (onReopen != null) {
                    OutlinedButton(
                        onClick = onReopen,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isNothingTheme) "REOPEN" else "Reopen",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = titleFont
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NdfMetricInline(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun EmptyLedgerBanner(
    title: String,
    message: String,
    accentColor: Color,
    cardCorner: Dp
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Work,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
