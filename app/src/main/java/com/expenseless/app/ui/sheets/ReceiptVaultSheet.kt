package com.expenseless.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.ReceiptAttachmentEntity
import com.expenseless.app.domain.ReceiptVaultCalculator
import com.expenseless.app.domain.VaultExpiryStatus
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptVaultSheet(
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { AppDatabase.getInstance(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.Default
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }

    var receipts by remember { mutableStateOf<List<ReceiptAttachmentEntity>>(emptyList()) }
    var activeFilter by remember { mutableStateOf("ALL") }
    var editingReceipt by remember { mutableStateOf<ReceiptAttachmentEntity?>(null) }

    LaunchedEffect(Unit) {
        receipts = db.receiptDao().getAllOnce()
    }

    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val summary = remember(receipts, todayEpoch) {
        ReceiptVaultCalculator.summarize(receipts, todayEpoch)
    }

    val filtered = remember(summary, activeFilter) {
        when (activeFilter) {
            "EXPIRING" -> summary.items.filter { it.isExpiringSoon }
            "RETURNS" -> summary.items.filter { it.returnStatus != VaultExpiryStatus.NONE }
            "WARRANTIES" -> summary.items.filter { it.warrantyStatus != VaultExpiryStatus.NONE }
            else -> summary.items
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = if (isNothing) 20.dp else 28.dp, topEnd = if (isNothing) 20.dp else 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = accent)
                    Column {
                        Text(
                            text = if (isNothing) "RECEIPT VAULT" else "Receipt Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${summary.activeReturnsCount} returns • ${summary.activeWarrantiesCount} warranties • ${summary.expiringSoonCount} expiring soon",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ALL" to "All (${summary.items.size})",
                    "EXPIRING" to "Expiring (${summary.expiringSoonCount})",
                    "RETURNS" to "Returns (${summary.activeReturnsCount})",
                    "WARRANTIES" to "Warranties (${summary.activeWarrantiesCount})"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { activeFilter = key },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        text = if (receipts.isEmpty()) {
                            "No receipts saved yet. Capture a receipt from the + button → Camera / Invoice to track return windows and warranties."
                        } else {
                            "No receipts match this filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filtered.forEach { item ->
                        val r = item.receipt
                        Card(
                            shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (item.isExpiringSoon) WarmAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingReceipt = r }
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
                                    Text(
                                        text = r.extractedMerchant?.takeIf { it.isNotBlank() } ?: "Saved Receipt",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    r.extractedTotal?.let {
                                        Text(
                                            text = formatMaskedAmount(it, currencySymbol),
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    r.returnDeadlineEpochDay?.let { epoch ->
                                        VaultStatusBadge(
                                            label = "Return by ${LocalDate.ofEpochDay(epoch).format(dateFmt)}",
                                            status = item.returnStatus
                                        )
                                    }
                                    r.warrantyExpiryEpochDay?.let { epoch ->
                                        VaultStatusBadge(
                                            label = "Warranty ${LocalDate.ofEpochDay(epoch).format(dateFmt)}",
                                            status = item.warrantyStatus
                                        )
                                    }
                                    if (r.returnDeadlineEpochDay == null && r.warrantyExpiryEpochDay == null) {
                                        Text(
                                            text = "Tap to add return / warranty dates",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (r.warrantyProviderNote.isNotBlank() || r.serialNumberNote.isNotBlank()) {
                                    Text(
                                        text = listOfNotNull(
                                            r.warrantyProviderNote.takeIf { it.isNotBlank() },
                                            r.serialNumberNote.takeIf { it.isNotBlank() }?.let { "S/N: $it" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    editingReceipt?.let { current ->
        var returnEpoch by remember(current.id) { mutableStateOf(current.returnDeadlineEpochDay) }
        var warrantyEpoch by remember(current.id) { mutableStateOf(current.warrantyExpiryEpochDay) }
        var providerNote by remember(current.id) { mutableStateOf(current.warrantyProviderNote) }
        var serialNote by remember(current.id) { mutableStateOf(current.serialNumberNote) }

        AlertDialog(
            onDismissRequest = { editingReceipt = null },
            title = { Text(current.extractedMerchant?.ifBlank { "Receipt Details" } ?: "Receipt Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Return Deadline", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = returnEpoch == todayEpoch + 14,
                            onClick = { returnEpoch = todayEpoch + 14 },
                            label = { Text("+14d") }
                        )
                        FilterChip(
                            selected = returnEpoch == todayEpoch + 30,
                            onClick = { returnEpoch = todayEpoch + 30 },
                            label = { Text("+30d") }
                        )
                        FilterChip(
                            selected = returnEpoch == null,
                            onClick = { returnEpoch = null },
                            label = { Text("Clear") }
                        )
                    }
                    returnEpoch?.let {
                        Text(
                            "Set: ${LocalDate.ofEpochDay(it).format(dateFmt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmEmerald
                        )
                    }

                    Text("Warranty Expiry", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = warrantyEpoch == todayEpoch + 365,
                            onClick = { warrantyEpoch = todayEpoch + 365 },
                            label = { Text("+1y") }
                        )
                        FilterChip(
                            selected = warrantyEpoch == todayEpoch + 730,
                            onClick = { warrantyEpoch = todayEpoch + 730 },
                            label = { Text("+2y EU") }
                        )
                        FilterChip(
                            selected = warrantyEpoch == todayEpoch + 1095,
                            onClick = { warrantyEpoch = todayEpoch + 1095 },
                            label = { Text("+3y") }
                        )
                        FilterChip(
                            selected = warrantyEpoch == null,
                            onClick = { warrantyEpoch = null },
                            label = { Text("Clear") }
                        )
                    }
                    warrantyEpoch?.let {
                        Text(
                            "Set: ${LocalDate.ofEpochDay(it).format(dateFmt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmEmerald
                        )
                    }

                    OutlinedTextField(
                        value = providerNote,
                        onValueChange = { providerNote = it },
                        label = { Text("Warranty Provider (e.g., AppleCare)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = serialNote,
                        onValueChange = { serialNote = it },
                        label = { Text("Serial / Order Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val updated = current.copy(
                                returnDeadlineEpochDay = returnEpoch,
                                warrantyExpiryEpochDay = warrantyEpoch,
                                warrantyProviderNote = providerNote.trim(),
                                serialNumberNote = serialNote.trim()
                            )
                            db.receiptDao().update(updated)
                            receipts = db.receiptDao().getAllOnce()
                            editingReceipt = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingReceipt = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VaultStatusBadge(label: String, status: VaultExpiryStatus) {
    val color = when (status) {
        VaultExpiryStatus.EXPIRING_SOON -> WarmAmber
        VaultExpiryStatus.EXPIRED -> WarmCoral
        VaultExpiryStatus.ACTIVE -> WarmEmerald
        VaultExpiryStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
