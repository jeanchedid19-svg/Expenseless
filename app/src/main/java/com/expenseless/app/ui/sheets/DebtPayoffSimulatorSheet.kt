package com.expenseless.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.DebtAccountInput
import com.expenseless.app.domain.DebtPayoffSimulator
import com.expenseless.app.domain.DebtPayoffStrategy
import com.expenseless.app.domain.DebtStrategyResult
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebtPayoffSimulatorSheet(
    debtInputs: List<DebtAccountInput>,
    freeSurplusMonthly: Double,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val currencySymbol = LocalCurrencySymbol.current
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 12.dp else 18.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    val avalancheColor = if (isNothing) NothingRed else WarmEmerald
    val snowballColor = if (isNothing) MaterialTheme.colorScheme.onSurface else WarmIndigo
    val baselineColor = WarmAmber

    var extraBudget by remember { mutableDoubleStateOf(100.0) }
    val comparison = remember(debtInputs, extraBudget) {
        DebtPayoffSimulator.compareStrategies(debtInputs, extraBudget)
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH) }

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
                        text = if (isNothing) "DEBT PAYOFF PLANNER" else "Debt Payoff Simulator",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Avalanche (highest APR) vs. Snowball (smallest balance)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
            ) {
                if (debtInputs.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "No active loans or BNPL installment plans to simulate. Add a loan in Loan Hub or an installment plan to compare payoff strategies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    // Extra payment slider + quick chips
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Extra Monthly Payment",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "+${formatMaskedAmount(extraBudget, currencySymbol)}/mo",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = avalancheColor
                                    )
                                }
                                Slider(
                                    value = extraBudget.toFloat().coerceIn(0f, 1500f),
                                    onValueChange = { extraBudget = (it / 25f).toInt() * 25.0 },
                                    valueRange = 0f..1500f
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(50.0, 100.0, 200.0, 500.0).forEach { chipAmt ->
                                        AssistChip(
                                            onClick = { extraBudget = chipAmt },
                                            label = { Text("+${chipAmt.toInt()} $currencySymbol", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    if (freeSurplusMonthly > 0.0) {
                                        AssistChip(
                                            onClick = { extraBudget = freeSurplusMonthly.coerceAtMost(2000.0) },
                                            label = { Text("Use Free Surplus", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Side-by-side Avalanche vs Snowball
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StrategyCard(
                                title = "Avalanche",
                                result = comparison.avalanche,
                                interestSaved = comparison.interestSavedAvalancheVsBaseline,
                                monthsSaved = comparison.monthsSavedAvalancheVsBaseline,
                                isRecommended = comparison.recommendedStrategy == DebtPayoffStrategy.AVALANCHE,
                                accent = avalancheColor,
                                currencySymbol = currencySymbol,
                                cardCorner = cardCorner,
                                dateFmt = dateFmt,
                                modifier = Modifier.weight(1f)
                            )
                            StrategyCard(
                                title = "Snowball",
                                result = comparison.snowball,
                                interestSaved = comparison.interestSavedSnowballVsBaseline,
                                monthsSaved = comparison.monthsSavedSnowballVsBaseline,
                                isRecommended = comparison.recommendedStrategy == DebtPayoffStrategy.SNOWBALL,
                                accent = snowballColor,
                                currencySymbol = currencySymbol,
                                cardCorner = cardCorner,
                                dateFmt = dateFmt,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3-line trajectory Canvas chart
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isNothing) "PAYOFF TRAJECTORY" else "Balance Trajectory",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CurveLegend(baselineColor, "Baseline")
                                    CurveLegend(snowballColor, "Snowball")
                                    CurveLegend(avalancheColor, "Avalanche")
                                }
                                val maxBalance = listOf(
                                    comparison.baseline.balanceCurve.maxOrNull() ?: 0.0,
                                    comparison.snowball.balanceCurve.maxOrNull() ?: 0.0,
                                    comparison.avalanche.balanceCurve.maxOrNull() ?: 0.0
                                ).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                                val maxSteps = listOf(
                                    comparison.baseline.balanceCurve.size,
                                    comparison.snowball.balanceCurve.size,
                                    comparison.avalanche.balanceCurve.size
                                ).maxOrNull()?.coerceAtLeast(2) ?: 2

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                ) {
                                    fun drawCurve(points: List<Double>, color: Color, strokeWidth: Float) {
                                        if (points.size < 2) return
                                        val path = Path()
                                        points.forEachIndexed { idx, value ->
                                            val x = (idx.toFloat() / (maxSteps - 1).coerceAtLeast(1)) * size.width
                                            val y = size.height - ((value / maxBalance).toFloat().coerceIn(0f, 1f) * (size.height - 8f)) - 4f
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(
                                            path = path,
                                            color = color,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                    drawLine(
                                        color = Color.Gray.copy(alpha = 0.25f),
                                        start = Offset(0f, size.height - 2f),
                                        end = Offset(size.width, size.height - 2f),
                                        strokeWidth = 2f
                                    )
                                    drawCurve(comparison.baseline.balanceCurve, baselineColor, 4f)
                                    drawCurve(comparison.snowball.balanceCurve, snowballColor, 5f)
                                    drawCurve(comparison.avalanche.balanceCurve, avalancheColor, 5.5f)
                                }
                            }
                        }
                    }

                    // Payoff Order Timeline
                    val displayStrategy = if (comparison.recommendedStrategy == DebtPayoffStrategy.SNOWBALL) {
                        comparison.snowball
                    } else {
                        comparison.avalanche
                    }
                    item {
                        Text(
                            text = if (isNothing) {
                                "PAYOFF ORDER (${displayStrategy.strategy.name})"
                            } else {
                                "Recommended Payoff Order (${displayStrategy.strategy.name.lowercase().replaceFirstChar { it.uppercase() }})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(displayStrategy.payoffOrder, key = { idx, ev -> "${ev.id}_$idx" }) { idx, event ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(avalancheColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = avalancheColor
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${event.kind} • Month ${event.paidOffMonth} (${event.paidOffDate.format(dateFmt)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "Int ${formatMaskedAmount(event.totalInterestPaid, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun StrategyCard(
    title: String,
    result: DebtStrategyResult,
    interestSaved: Double,
    monthsSaved: Int,
    isRecommended: Boolean,
    accent: Color,
    currencySymbol: String,
    cardCorner: androidx.compose.ui.unit.Dp,
    dateFmt: DateTimeFormatter,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (isRecommended) 1.5.dp else 1.dp, if (isRecommended) accent else MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (isRecommended) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.15f)
                    ) {
                        Text(
                            "BEST",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = result.debtFreeDate.format(dateFmt),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = "${result.monthsToPayoff} mo" + if (monthsSaved > 0) " (−$monthsSaved mo)" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Saved ${formatMaskedAmount(interestSaved, currencySymbol)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CurveLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp, 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
