package com.expenseless.app.ui.sheets

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.StatementImportBatchEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.MerchantRuleEngine
import com.expenseless.app.domain.statement.BankPreset
import com.expenseless.app.domain.statement.MatchAction
import com.expenseless.app.domain.statement.OfxStatementParser
import com.expenseless.app.domain.statement.ParsedStatement
import com.expenseless.app.domain.statement.QifStatementParser
import com.expenseless.app.domain.statement.StatementDuplicateMatcher
import com.expenseless.app.domain.statement.StatementFormat
import com.expenseless.app.domain.statement.StatementMatchCandidate
import com.expenseless.app.ui.components.formatMaskedAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementImportSheet(
    cards: List<CardEntity>,
    onImportComplete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPreset by remember { mutableStateOf(BankPreset.AUTO) }
    var selectedCardId by remember { mutableStateOf(cards.firstOrNull()?.id) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var parsedStatement by remember { mutableStateOf<ParsedStatement?>(null) }
    var candidates by remember { mutableStateOf<List<StatementMatchCandidate>>(emptyList()) }
    val actionOverrides = remember { mutableStateMapOf<Int, MatchAction>() }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val resolvedName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                } ?: uri.lastPathSegment ?: "statement"

                val lower = resolvedName.lowercase()
                val statement = if (lower.endsWith(".pdf")) {
                    com.expenseless.app.data.BankPdfStatementParser.parsePdfUri(context, uri)
                } else {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    when {
                        lower.endsWith(".ofx") || lower.endsWith(".qfx") || text.contains("<OFX>", ignoreCase = true) ->
                            OfxStatementParser.parse(text)
                        lower.endsWith(".qif") || text.startsWith("!Type:", ignoreCase = true) ->
                            QifStatementParser.parse(text)
                        lower.endsWith(".csv") || text.contains(";") || text.contains(",") ->
                            com.expenseless.app.domain.statement.StatementColumnMapper.parseCsv(text, selectedPreset)
                        else -> OfxStatementParser.parse(text)
                    }
                }
                val existing = db.expenseDao().getAllTransactionEntitiesOnce()
                val matched = StatementDuplicateMatcher.matchRows(statement.rows, existing)
                Triple(resolvedName, statement, matched)
            }
            fileName = loaded.first
            parsedStatement = loaded.second
            candidates = loaded.third
            actionOverrides.clear()
            loaded.third.forEachIndexed { idx, c -> actionOverrides[idx] = c.suggestedAction }
            statusMessage = when {
                loaded.second.rows.isEmpty() ->
                    "No transactions found in ${loaded.first}. Supported: OFX, QFX, QIF, CSV, PDF."
                loaded.second.format == com.expenseless.app.domain.statement.StatementFormat.PDF ->
                    "PDF OCR draft — review amounts and merchants carefully before importing."
                else -> null
            }
        }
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
                    text = "Import Bank Statement",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BankPreset.entries) { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { selectedPreset = preset },
                        label = { Text(preset.label) }
                    )
                }
            }

            if (cards.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cards, key = { it.id }) { card ->
                        FilterChip(
                            selected = selectedCardId == card.id,
                            onClick = { selectedCardId = card.id },
                            label = { Text(card.name) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(fileName ?: "Pick .OFX / .QFX / .QIF / .CSV / .PDF file")
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (candidates.isNotEmpty()) {
                val newCount = candidates.indices.count { (actionOverrides[it] ?: candidates[it].suggestedAction) == MatchAction.IMPORT_NEW }
                val mergeCount = candidates.indices.count { (actionOverrides[it] ?: candidates[it].suggestedAction) == MatchAction.MERGE_EXISTING }
                val skipCount = candidates.indices.count { (actionOverrides[it] ?: candidates[it].suggestedAction) == MatchAction.SKIP }

                Text(
                    text = "$newCount New · $mergeCount Merge · $skipCount Skip",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(candidates) { idx, candidate ->
                        val action = actionOverrides[idx] ?: candidate.suggestedAction
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = candidate.row.merchant,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatMaskedAmount(candidate.row.amount),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${LocalDate.ofEpochDay(candidate.row.dateEpochDay)} · ${candidate.confidence.name.replace('_', ' ')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        MatchAction.IMPORT_NEW to "New",
                                        MatchAction.MERGE_EXISTING to "Merge",
                                        MatchAction.SKIP to "Skip"
                                    ).forEach { (act, label) ->
                                        FilterChip(
                                            selected = action == act,
                                            enabled = act != MatchAction.MERGE_EXISTING || candidate.existingTransaction != null,
                                            onClick = { actionOverrides[idx] = act },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    enabled = !isImporting && (newCount > 0 || mergeCount > 0),
                    onClick = {
                        val stmt = parsedStatement ?: return@Button
                        isImporting = true
                        scope.launch {
                            val summary = withContext(Dispatchers.IO) {
                                val batchId = "batch_${UUID.randomUUID()}"
                                val enabledRules = db.merchantRuleDao().getEnabled()
                                var imported = 0
                                var merged = 0
                                var skipped = 0

                                candidates.forEachIndexed { idx, candidate ->
                                    when (actionOverrides[idx] ?: candidate.suggestedAction) {
                                        MatchAction.IMPORT_NEW -> {
                                            val matchedRule = MerchantRuleEngine.findFirstMatch(
                                                enabledRules,
                                                candidate.row.merchant,
                                                candidate.row.memo
                                            )
                                            val baseTx = TransactionEntity(
                                                dateEpochDay = candidate.row.dateEpochDay,
                                                place = candidate.row.merchant,
                                                comments = candidate.row.memo,
                                                amount = candidate.row.amount,
                                                cardId = matchedRule?.targetCardId ?: selectedCardId,
                                                categoryId = matchedRule?.targetCategoryId,
                                                tripTag = matchedRule?.targetTripTag,
                                                isNdf = matchedRule?.setIsNdf ?: false,
                                                ndfStatus = if (matchedRule?.setIsNdf == true) "OPEN" else "NONE",
                                                importBatchId = batchId,
                                                externalFitId = candidate.row.externalFitId,
                                                isReconciled = true
                                            )
                                            db.expenseDao().insertTransaction(baseTx)
                                            imported++
                                        }
                                        MatchAction.MERGE_EXISTING -> {
                                            val existing = candidate.existingTransaction
                                            if (existing != null) {
                                                db.expenseDao().updateTransaction(
                                                    existing.copy(
                                                        externalFitId = existing.externalFitId ?: candidate.row.externalFitId,
                                                        isReconciled = true
                                                    )
                                                )
                                                merged++
                                            }
                                        }
                                        MatchAction.SKIP -> skipped++
                                    }
                                }

                                db.statementImportDao().upsertBatch(
                                    StatementImportBatchEntity(
                                        id = batchId,
                                        cardId = selectedCardId,
                                        sourceFormat = stmt.format.name,
                                        bankPreset = selectedPreset.name,
                                        fileName = fileName ?: "statement",
                                        rowCount = candidates.size,
                                        importedCount = imported,
                                        mergedCount = merged,
                                        skippedCount = skipped,
                                        statementStartEpochDay = stmt.startEpochDay,
                                        statementEndEpochDay = stmt.endEpochDay,
                                        statementClosingBalance = stmt.closingBalance
                                    )
                                )
                                "Imported $imported, merged $merged, skipped $skipped from ${fileName ?: "statement"}"
                            }
                            isImporting = false
                            onImportComplete(summary)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isImporting) "Importing..." else "Import ${newCount + mergeCount} Item(s)")
                }
            }
        }
    }
}
