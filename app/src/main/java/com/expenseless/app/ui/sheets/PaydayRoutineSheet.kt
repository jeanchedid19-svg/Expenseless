package com.expenseless.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.data.SavingsGoalEntity
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowSurplusSummary
import com.expenseless.app.domain.PaydayRoutineCalculator
import com.expenseless.app.domain.PaydayStepKind
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaydayRoutineSheet(
    forecastSummary: CashFlowForecastSummary,
    surplusSummary: CashFlowSurplusSummary,
    accounts: List<AccountEntity>,
    currencySymbol: String,
    onJumpToTab: (Int) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.Default
    val cardCorner = if (isNothing) 10.dp else 16.dp

    var goals by remember { mutableStateOf<List<SavingsGoalEntity>>(emptyList()) }
    var envelopes by remember { mutableStateOf<List<CategoryEnvelopeEntity>>(emptyList()) }
    var completedSteps by remember { mutableStateOf<Set<PaydayStepKind>>(emptySet()) }

    LaunchedEffect(Unit) {
        goals = db.savingsGoalDao().getAllGoalsOnce().filter { !it.isArchived }
        envelopes = db.envelopeDao().getAllOnce()
    }

    val plan = remember(forecastSummary, goals, envelopes, accounts, surplusSummary) {
        PaydayRoutineCalculator.buildPlan(
            forecastSummary = forecastSummary,
            savingsGoals = goals,
            envelopes = envelopes,
            accounts = accounts,
            surplusSummary = surplusSummary,
            today = LocalDate.now()
        )
    }

    val progress = if (plan.steps.isEmpty()) 0f else {
        completedSteps.size.toFloat() / plan.steps.size.toFloat()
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
                .fillMaxHeight(0.85f)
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
                    Icon(Icons.Default.EventRepeat, contentDescription = null, tint = accent)
                    Column {
                        Text(
                            text = if (isNothing) "PAYDAY ROUTINE" else "Payday Routine Wizard",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "1-tap monthly reset checklist",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${completedSteps.size}/${plan.steps.size} completed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Est. ${formatMaskedAmount(plan.totalPlannedAllocationEur, currencySymbol)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (plan.steps.isEmpty()) {
                    Text(
                        text = "You're all set! Add savings goals, envelopes, deferred cards, or income sources to populate your monthly reset checklist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    plan.steps.forEach { step ->
                        val isDone = completedSteps.contains(step.kind)
                        val targetTab = when (step.kind) {
                            PaydayStepKind.SETTLE_DEFERRED_CARDS,
                            PaydayStepKind.LIVRET_QUINZAINE_CHECK -> 2
                            PaydayStepKind.FUND_SAVINGS_GOALS,
                            PaydayStepKind.DEPLOY_SURPLUS_DCA -> 3
                            PaydayStepKind.REVIEW_ENVELOPES -> 4
                        }
                        val openLabel = when (step.kind) {
                            PaydayStepKind.SETTLE_DEFERRED_CARDS,
                            PaydayStepKind.LIVRET_QUINZAINE_CHECK -> "Cash Flow"
                            PaydayStepKind.FUND_SAVINGS_GOALS,
                            PaydayStepKind.DEPLOY_SURPLUS_DCA -> "Invest"
                            PaydayStepKind.REVIEW_ENVELOPES -> "Hubs"
                        }
                        Card(
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDone) {
                                    WarmEmerald.copy(alpha = 0.10f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (step.isUrgent && !isDone) WarmAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        completedSteps = if (isDone) completedSteps - step.kind
                                        else completedSteps + step.kind
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (isDone) "Completed" else "Pending",
                                    tint = if (isDone) WarmEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (step.isUrgent && !isDone) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = WarmAmber.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "NOW",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = WarmAmber,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = step.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (step.amountEur != null) {
                                        Text(
                                            text = formatMaskedAmount(step.amountEur, currencySymbol),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onJumpToTab(targetTab)
                                        onDismiss()
                                    }
                                ) {
                                    Text(openLabel, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = if (plan.steps.isNotEmpty() && completedSteps.size == plan.steps.size) "All Done!" else "Close",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
