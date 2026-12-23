package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.TaxMilestoneEntity
import com.expenseless.app.domain.FrenchTaxRadarSummary
import com.expenseless.app.domain.NetWorthSummary
import com.expenseless.app.domain.PeaExemptionStatus
import com.expenseless.app.domain.QuinzaineCapMeter
import com.expenseless.app.domain.WealthProjectionInput
import com.expenseless.app.domain.WealthProjector
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetWorthHistoryCard(
    snapshots: List<NetWorthSnapshotEntity>,
    currentNetWorth: Double,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: Dp,
    buttonCorner: Dp,
    titleFont: FontFamily,
    primaryAccent: Color,
    onSaveSnapshotNow: () -> Unit,
    onOpenCompoundProjector: () -> Unit
) {
    var selectedRange by remember { mutableStateOf("12M") }
    var inspectedIndex by remember(snapshots.size, selectedRange) { mutableStateOf<Int?>(null) }

    val filteredSnapshots = remember(snapshots, selectedRange) {
        val sorted = snapshots.sortedBy { it.snapshotDateEpochDay }
        val cutoffDays = when (selectedRange) {
            "6M" -> 183L
            "12M" -> 366L
            "24M" -> 731L
            else -> null
        }
        if (cutoffDays == null || sorted.isEmpty()) {
            sorted
        } else {
            val minEpoch = LocalDate.now().toEpochDay() - cutoffDays
            sorted.filter { it.snapshotDateEpochDay >= minEpoch }.ifEmpty { sorted.takeLast(2) }
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH) }
    val activePoint = inspectedIndex?.let { idx -> filteredSnapshots.getOrNull(idx) }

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
                        text = if (isNothing) "NET WORTH // HISTORY" else "Net Worth History",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filteredSnapshots.size} cycle snapshot(s) • Current ${formatMaskedAmount(currentNetWorth, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSaveSnapshotNow,
                    shape = RoundedCornerShape(buttonCorner),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Snapshot", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("6M", "12M", "24M", "ALL").forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (activePoint != null) {
                val dateStr = LocalDate.ofEpochDay(activePoint.snapshotDateEpochDay).format(dateFormatter)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = primaryAccent.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$dateStr (${activePoint.cycleLabel}): ${formatMaskedAmount(activePoint.netWorth, currencySymbol)} (Cash ${formatMaskedAmount(activePoint.cashAndSavings, currencySymbol)} • Debt ${formatMaskedAmount(activePoint.totalLiabilities, currencySymbol)})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (filteredSnapshots.size >= 2) {
                val lineColor = if (isNothing) primaryAccent else WarmEmerald
                val dotHighlightColor = MaterialTheme.colorScheme.onSurface
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .pointerInput(filteredSnapshots) {
                            detectTapGestures { offset ->
                                val step = size.width.toFloat() / (filteredSnapshots.size - 1).coerceAtLeast(1)
                                inspectedIndex = (offset.x / step).roundToInt().coerceIn(0, filteredSnapshots.lastIndex)
                            }
                        }
                        .pointerInput(filteredSnapshots) {
                            detectHorizontalDragGestures(
                                onDragEnd = {},
                                onHorizontalDrag = { change, _ ->
                                    val step = size.width.toFloat() / (filteredSnapshots.size - 1).coerceAtLeast(1)
                                    inspectedIndex = (change.position.x / step).roundToInt().coerceIn(0, filteredSnapshots.lastIndex)
                                }
                            )
                        }
                ) {
                    val values = filteredSnapshots.map { it.netWorth.toFloat() }
                    val minVal = values.minOrNull() ?: 0f
                    val maxVal = values.maxOrNull() ?: 1f
                    val span = (maxVal - minVal).coerceAtLeast(1f)
                    val w = size.width
                    val h = size.height
                    val padY = 10.dp.toPx()

                    val coords = values.mapIndexed { idx, v ->
                        val x = if (values.size == 1) w / 2f else (idx.toFloat() / (values.size - 1)) * w
                        val y = h - padY - ((v - minVal) / span) * (h - 2f * padY)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            lineTo(coords[i].x, coords[i].y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == inspectedIndex
                        drawCircle(
                            color = if (isSelected) dotHighlightColor else lineColor,
                            radius = if (isSelected) 5.dp.toPx() else 3.dp.toPx(),
                            center = pt
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap \"Snapshot\" or wait for cycle rollover (25th/26th) to build your historical Net Worth curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onOpenCompoundProjector,
                shape = RoundedCornerShape(buttonCorner),
                colors = ButtonDefaults.buttonColors(containerColor = primaryAccent, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNothing) "OPEN 5/10/20Y COMPOUND SIMULATOR" else "Open 5 / 10 / 20Y Compound Simulator",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompoundProjectorSheet(
    netWorthSummary: NetWorthSummary,
    accounts: List<AccountEntity>,
    defaultMonthlyContribution: Double,
    currencySymbol: String,
    isNothing: Boolean,
    onDismiss: () -> Unit
) {
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val savingsAccounts = remember(activeAccounts) { activeAccounts.filter { it.type == "SAVINGS" } }
    val initialSavings = savingsAccounts.sumOf { it.balance }.coerceAtLeast(0.0)
    val inferredCapTotal = remember(savingsAccounts) {
        savingsAccounts.sumOf { acc ->
            acc.regulatedCapAmount?.takeIf { it > 0.0 } ?: when {
                acc.name.lowercase(Locale.ROOT).contains("livret a") -> 22_950.0
                acc.name.lowercase(Locale.ROOT).contains("ldds") -> 12_000.0
                else -> 22_950.0
            }
        }.ifZero(22_950.0)
    }
    val avgSavingsApy = remember(savingsAccounts) {
        savingsAccounts.mapNotNull { it.apyPercent }.average().takeIf { !it.isNaN() && it > 0.0 } ?: 2.4
    }
    val initialEquityAndOther = netWorthSummary.netWorth - initialSavings

    var monthlyContribSlider by remember(defaultMonthlyContribution) {
        mutableFloatStateOf(defaultMonthlyContribution.coerceIn(0.0, 5000.0).toFloat())
    }
    var expectedCagrSlider by remember { mutableFloatStateOf(7.0f) }
    var horizonYears by remember { mutableIntStateOf(10) }
    var adjustForInflation by remember { mutableStateOf(false) }

    val projection = remember(
        initialSavings,
        inferredCapTotal,
        avgSavingsApy,
        initialEquityAndOther,
        monthlyContribSlider,
        expectedCagrSlider,
        adjustForInflation,
        horizonYears
    ) {
        WealthProjector.simulate(
            WealthProjectionInput(
                initialSavingsBalance = initialSavings,
                savingsLegalCapTotal = inferredCapTotal,
                savingsAnnualYieldPercent = avgSavingsApy,
                initialEquityAndCashBalance = initialEquityAndOther,
                monthlyContribution = monthlyContribSlider.toDouble(),
                expectedEquityCagrPercent = expectedCagrSlider.toDouble(),
                annualInflationPercent = if (adjustForInflation) 2.0 else 0.0,
                horizonYears = horizonYears
            )
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNothing) "COMPOUND WEALTH SIMULATOR" else "Compound Wealth Simulator",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20).forEach { yrs ->
                    FilterChip(
                        selected = horizonYears == yrs,
                        onClick = { horizonYears = yrs },
                        label = { Text("${yrs}Y") }
                    )
                }
            }

            Column {
                Text(
                    text = "Monthly Contribution: ${formatMaskedAmount(monthlyContribSlider.toDouble(), currencySymbol)} / mo",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = monthlyContribSlider,
                    onValueChange = { monthlyContribSlider = (it / 25f).roundToInt() * 25f },
                    valueRange = 0f..4000f
                )
            }

            Column {
                Text(
                    text = "Expected Equity CAGR: ${String.format(Locale.US, "%.1f%%", expectedCagrSlider)} (Savings APY ${String.format(Locale.US, "%.1f%%", avgSavingsApy)})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = expectedCagrSlider,
                    onValueChange = { expectedCagrSlider = (it * 2f).roundToInt() / 2f },
                    valueRange = 2f..14f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Adjust for 2.0% annual inflation (real value)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = adjustForInflation, onCheckedChange = { adjustForInflation = it })
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WarmEmerald.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val finalDisplayed = if (adjustForInflation) projection.finalRealNetWorth else projection.finalNominalNetWorth
                    Text(
                        text = "Projected in ${horizonYears} Years: ${formatMaskedAmount(finalDisplayed, currencySymbol)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = WarmEmerald
                    )
                    Text(
                        text = "Principal Contributed: ${formatMaskedAmount(projection.finalPrincipal, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Compounded Growth: +${formatMaskedAmount(projection.finalCompoundedGrowth, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmIndigo,
                        fontWeight = FontWeight.SemiBold
                    )
                    projection.overflowYear?.let { yr ->
                        Text(
                            text = if (yr == 0) {
                                "Regulated savings cap already full — 100% of new monthly contributions compound in equities"
                            } else {
                                "Savings cap fills in Year $yr — excess deposits spill into equities automatically"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (projection.points.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val vals = projection.points.map {
                        if (adjustForInflation) it.realNetWorth.toFloat() else it.nominalNetWorth.toFloat()
                    }
                    val principals = projection.points.map { it.totalPrincipal.toFloat() }
                    val minV = minOf(vals.minOrNull() ?: 0f, principals.minOrNull() ?: 0f)
                    val maxV = maxOf(vals.maxOrNull() ?: 1f, 1f)
                    val span = (maxV - minV).coerceAtLeast(1f)
                    val w = size.width
                    val h = size.height
                    val padY = 8.dp.toPx()

                    fun toOffset(idx: Int, v: Float): Offset {
                        val x = (idx.toFloat() / (vals.size - 1)) * w
                        val y = h - padY - ((v - minV) / span) * (h - 2f * padY)
                        return Offset(x, y)
                    }

                    val totalPath = Path().apply {
                        val p0 = toOffset(0, vals.first())
                        moveTo(p0.x, p0.y)
                        for (i in 1 until vals.size) {
                            val pt = toOffset(i, vals[i])
                            lineTo(pt.x, pt.y)
                        }
                    }
                    val principalPath = Path().apply {
                        val p0 = toOffset(0, principals.first())
                        moveTo(p0.x, p0.y)
                        for (i in 1 until principals.size) {
                            val pt = toOffset(i, principals[i])
                            lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(totalPath, color = WarmEmerald, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(principalPath, color = WarmIndigo, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close Simulator")
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun FrenchTaxRadarCard(
    radarSummary: FrenchTaxRadarSummary,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: Dp,
    titleFont: FontFamily,
    onAddTaxMilestone: (title: String, dueDate: LocalDate, category: String, estimatedAmount: Double?, isRecurringAnnual: Boolean) -> Unit,
    onToggleMilestoneCompleted: (TaxMilestoneEntity) -> Unit,
    onDeleteMilestone: (TaxMilestoneEntity) -> Unit,
    peaContributionMeters: List<QuinzaineCapMeter> = emptyList()
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH) }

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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isNothing) "FRENCH TAX RADAR" else "French Tax & Cap Radar",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Milestone", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            radarSummary.peaSummaries.forEach { pea ->
                val badgeColor = when (pea.status) {
                    PeaExemptionStatus.TAX_EXEMPT_IR -> WarmEmerald
                    PeaExemptionStatus.COUNTDOWN -> WarmIndigo
                    PeaExemptionStatus.DATE_MISSING -> WarmAmber
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(
                            text = "${pea.accountName} • ${formatMaskedAmount(pea.balance, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                        Text(
                            text = pea.statusSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            radarSummary.regulatedCaps.forEach { cap ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${cap.accountName} Cap",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${formatMaskedAmount(cap.balance, currencySymbol)} / ${formatMaskedAmount(cap.legalCap, currencySymbol)} (Room ${formatMaskedAmount(cap.headroom, currencySymbol)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cap.isNearOrAtCap) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { cap.fillFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (cap.isNearOrAtCap) WarmCoral else WarmEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            peaContributionMeters.forEach { meter ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${meter.accountName} Contributions (150k Cap)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${formatMaskedAmount(meter.currentAmount, currencySymbol)} / ${formatMaskedAmount(meter.legalCap, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmIndigo
                        )
                    }
                    LinearProgressIndicator(
                        progress = { meter.fillFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = WarmIndigo,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            radarSummary.upcomingMilestones.take(5).forEach { item ->
                val ms = item.milestone
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleMilestoneCompleted(ms) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ms.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (ms.isCompleted) WarmEmerald else if (item.isOverdue) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = ms.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val dueLabel = item.effectiveDueDate.format(dateFormatter)
                            val amtSuffix = ms.estimatedAmount?.let { " • ${formatMaskedAmount(it, currencySymbol)}" }.orEmpty()
                            Text(
                                text = "$dueLabel (${item.daysUntilDue}d)$amtSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isOverdue) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!ms.id.startsWith("tax_default_")) {
                        IconButton(onClick = { onDeleteMilestone(ms) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete milestone", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(LocalDate.now().plusMonths(1).toString()) }
        var amountText by remember { mutableStateOf("") }
        var isAnnual by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Fiscal Milestone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (e.g. Taxe foncière)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Due Date (YYYY-MM-DD)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Estimated Amount (opt.)") },
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Recurring annually", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = isAnnual, onCheckedChange = { isAnnual = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull() ?: LocalDate.now()
                        val parsedAmt = amountText.replace(",", ".").trim().toDoubleOrNull()
                        onAddTaxMilestone(title, parsedDate, "CUSTOM", parsedAmt, isAnnual)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun Double.ifZero(fallback: Double): Double = if (this <= 0.0) fallback else this
