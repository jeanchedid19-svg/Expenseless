package com.expenseless.app.ui.sheets

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.expenseless.app.data.AnnualTaxPdfExporter
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.domain.AnnualTaxPackBuilder
import com.expenseless.app.domain.YearInReviewContextBuilder
import com.expenseless.app.domain.YearOverYearCalculator
import com.expenseless.app.ui.components.formatMaskedAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnualReportSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val currentYear = remember { LocalDate.now().year }
    var selectedTab by remember { mutableIntStateOf(0) }
    var currentSummary by remember { mutableStateOf<AnnualTaxPackBuilder.AnnualSummary?>(null) }
    var previousSummary by remember { mutableStateOf<AnnualTaxPackBuilder.AnnualSummary?>(null) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val txs = db.expenseDao().getAllTransactionEntitiesOnce()
            val incomes = db.expenseDao().getAllIncomeEntriesOnce()
            val mileage = db.mileageDao().getAllOnce()
            val cats = db.expenseDao().getAllCategoriesOnce().associate { it.id to it.name }
            currentSummary = AnnualTaxPackBuilder.build(currentYear, txs, incomes, mileage, cats)
            previousSummary = AnnualTaxPackBuilder.build(currentYear - 1, txs, incomes, mileage, cats)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Text(
                        text = "Annual Tax Pack ($currentYear)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tax Pack") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("YoY Compare") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("AI Review") })
            }

            val cur = currentSummary
            val prev = previousSummary
            if (cur != null && selectedTab == 0) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Income: ${formatMaskedAmount(cur.totalIncome)}", fontWeight = FontWeight.SemiBold)
                        Text("Spend: ${formatMaskedAmount(cur.totalSpend)}", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Net Savings: ${formatMaskedAmount(cur.netSavings)} (${String.format(Locale.US, "%.1f", cur.savingsRatePercent)}%)",
                            fontWeight = FontWeight.Bold
                        )
                        Text("NDF: ${formatMaskedAmount(cur.ndfTotal)} (${cur.ndfCount} items)", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Mileage: ${String.format(Locale.US, "%.1f", cur.mileageKm)} km / ${formatMaskedAmount(cur.mileageAmountEur)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { AnnualTaxPdfExporter.export(context, cur) }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share Annual Tax Pack PDF"))
                            exportStatus = "Exported ${file.name}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Text("  Export & Share PDF")
                }

                exportStatus?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            } else if (cur != null && prev != null && selectedTab == 1) {
                val yoy = YearOverYearCalculator.compare(cur, prev)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${yoy.currentYear} vs ${yoy.previousYear}", fontWeight = FontWeight.Bold)
                        com.expenseless.app.ui.components.YearOverYearChart(
                            currentYearLabel = yoy.currentYear.toString(),
                            previousYearLabel = yoy.previousYear.toString(),
                            currentValues = listOf(cur.totalIncome, cur.totalSpend, cur.netSavings),
                            previousValues = listOf(prev.totalIncome, prev.totalSpend, prev.netSavings),
                            labels = listOf("Income", "Spend", "Savings")
                        )
                        Text("Spend Δ: ${formatMaskedAmount(yoy.spendDelta)}")
                        Text("Income Δ: ${formatMaskedAmount(yoy.incomeDelta)}")
                        Text("Savings Δ: ${formatMaskedAmount(yoy.savingsDelta)}")
                        yoy.spendChangePercent?.let {
                            Text(String.format(Locale.US, "Spend change: %+.1f%%", it), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else if (cur != null && selectedTab == 2) {
                val brief = remember(cur, prev) {
                    YearInReviewContextBuilder.buildAnonymizedMarkdown(cur, prev)
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Privacy-safe anonymized brief (no IBANs or receipt images):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text = brief, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Year-in-Review Brief", brief))
                        exportStatus = "Copied anonymized brief to clipboard"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy Brief for Gemini")
                }
            }
        }
    }
}
