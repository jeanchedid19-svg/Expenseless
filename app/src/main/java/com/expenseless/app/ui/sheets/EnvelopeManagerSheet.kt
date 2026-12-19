package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.EnvelopeHealth
import com.expenseless.app.domain.EnvelopeStatus
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnvelopeManagerSheet(
    statuses: List<EnvelopeStatus>,
    categoryNames: Map<String, String>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Category Envelopes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (statuses.isEmpty()) {
                Text(
                    text = "No envelopes configured yet. Set a monthly cap per category to track rollover & sinking funds.",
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
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = String.format(Locale.US, "%.0f / %.0f €", status.spentInCycle, status.effectiveCap),
                                    style = MaterialTheme.typography.bodySmall
                                )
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
