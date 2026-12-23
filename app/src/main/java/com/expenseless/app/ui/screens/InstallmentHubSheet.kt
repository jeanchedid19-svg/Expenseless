package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.InstallmentPlanEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.InstallmentHubSummary
import com.expenseless.app.domain.InstallmentPlanUiModel
import com.expenseless.app.domain.InstallmentSliceUiModel
import com.expenseless.app.domain.TripClusterCalculator
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private sealed class InstallmentSheetMode {
    data object HubList : InstallmentSheetMode()
    data object CreatePlan : InstallmentSheetMode()
    data class PlanDetail(val planId: String) : InstallmentSheetMode()
    data class EditPlan(val planId: String) : InstallmentSheetMode()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InstallmentHubSheet(
    hubSummary: InstallmentHubSummary,
    cards: List<CardEntity> = emptyList(),
    categories: List<CategoryEntity> = emptyList(),
    existingTripTags: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onNewPlanClick: () -> Unit,
    onConfirmScheduled: (TransactionEntity) -> Unit,
    onDeletePlan: (InstallmentPlanEntity) -> Unit,
    onCreateInstallmentPlan: ((
        date: LocalDate,
        title: String,
        comments: String,
        enteredAmount: Double,
        isAmountTotal: Boolean,
        installmentCount: Int,
        autoScheduleFuture: Boolean,
        cardId: String?,
        categoryId: String?,
        tripTag: String?
    ) -> Unit)? = null,
    onPaySliceNow: (planId: String, sliceId: String, paidDate: LocalDate) -> Unit = { _, _, _ -> },
    onUpdateSlice: (
        planId: String,
        sliceId: String,
        dueDate: LocalDate,
        paidDate: LocalDate?,
        status: String,
        amount: Double
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateInstallmentPlan: ((
        planId: String,
        date: LocalDate,
        title: String,
        comments: String,
        enteredAmount: Double,
        isAmountTotal: Boolean,
        installmentCount: Int,
        autoScheduleFuture: Boolean,
        cardId: String?,
        categoryId: String?,
        tripTag: String?
    ) -> Unit)? = null,
    onOpenDebtPayoffSimulator: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM", Locale.ROOT) }
    val fullDateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT) }
    val isNothingTheme = LocalIsNothingTheme.current
    val currencySymbol = LocalCurrencySymbol.current
    val accentColor = if (isNothingTheme) NothingRed else WarmAmber
    val alertColor = if (isNothingTheme) NothingRed else WarmCoral
    val successColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif

    var sheetMode by remember { mutableStateOf<InstallmentSheetMode>(InstallmentSheetMode.HubList) }
    var editingSliceModel by remember { mutableStateOf<InstallmentSliceUiModel?>(null) }
    var deletingPlanConfirm by remember { mutableStateOf<InstallmentPlanEntity?>(null) }

    val allPlanModels = remember(hubSummary) {
        hubSummary.activePlans + hubSummary.completedPlans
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
            when (val mode = sheetMode) {
                is InstallmentSheetMode.CreatePlan -> {
                    InstallmentPlanFormPage(
                        isEditMode = false,
                        initialPlan = null,
                        cards = cards,
                        categories = categories,
                        existingTripTags = existingTripTags,
                        isNothingTheme = isNothingTheme,
                        currencySymbol = currencySymbol,
                        accentColor = accentColor,
                        cardCorner = cardCorner,
                        titleFont = titleFont,
                        fullDateFormatter = fullDateFormatter,
                        onBack = { sheetMode = InstallmentSheetMode.HubList },
                        onDismiss = onDismiss,
                        onSubmit = { startDate, title, comments, enteredAmount, isAmountTotal, count, autoSched, cardId, categoryId, tripTag ->
                            onCreateInstallmentPlan?.invoke(
                                startDate,
                                title,
                                comments,
                                enteredAmount,
                                isAmountTotal,
                                count,
                                autoSched,
                                cardId,
                                categoryId,
                                tripTag
                            )
                            sheetMode = InstallmentSheetMode.HubList
                        }
                    )
                }

                is InstallmentSheetMode.EditPlan -> {
                    val targetModel = allPlanModels.firstOrNull { it.plan.id == mode.planId }
                    if (targetModel == null) {
                        LaunchedEffect(mode.planId) {
                            sheetMode = InstallmentSheetMode.HubList
                        }
                    } else {
                        InstallmentPlanFormPage(
                            isEditMode = true,
                            initialPlan = targetModel.plan,
                            cards = cards,
                            categories = categories,
                            existingTripTags = existingTripTags,
                            isNothingTheme = isNothingTheme,
                            currencySymbol = currencySymbol,
                            accentColor = accentColor,
                            cardCorner = cardCorner,
                            titleFont = titleFont,
                            fullDateFormatter = fullDateFormatter,
                            onBack = { sheetMode = InstallmentSheetMode.PlanDetail(targetModel.plan.id) },
                            onDismiss = onDismiss,
                            onSubmit = { startDate, title, comments, enteredAmount, isAmountTotal, count, autoSched, cardId, categoryId, tripTag ->
                                onUpdateInstallmentPlan?.invoke(
                                    targetModel.plan.id,
                                    startDate,
                                    title,
                                    comments,
                                    enteredAmount,
                                    isAmountTotal,
                                    count,
                                    autoSched,
                                    cardId,
                                    categoryId,
                                    tripTag
                                )
                                sheetMode = InstallmentSheetMode.PlanDetail(targetModel.plan.id)
                            }
                        )
                    }
                }

                is InstallmentSheetMode.PlanDetail -> {
                    val detailModel = allPlanModels.firstOrNull { it.plan.id == mode.planId }
                    if (detailModel == null) {
                        LaunchedEffect(mode.planId) {
                            sheetMode = InstallmentSheetMode.HubList
                        }
                    } else {
                        InstallmentPlanDetailPage(
                            model = detailModel,
                            isNothingTheme = isNothingTheme,
                            accentColor = accentColor,
                            alertColor = alertColor,
                            successColor = successColor,
                            cardCorner = cardCorner,
                            titleFont = titleFont,
                            fullDateFormatter = fullDateFormatter,
                            canEditPlan = onUpdateInstallmentPlan != null,
                            onBack = { sheetMode = InstallmentSheetMode.HubList },
                            onDismiss = onDismiss,
                            onEditPlanClick = { sheetMode = InstallmentSheetMode.EditPlan(detailModel.plan.id) },
                            onDeletePlanClick = { deletingPlanConfirm = detailModel.plan },
                            onPaySliceNow = { sliceId ->
                                onPaySliceNow(detailModel.plan.id, sliceId, LocalDate.now())
                            },
                            onEditSliceClick = { sliceModel ->
                                editingSliceModel = sliceModel
                            }
                        )
                    }
                }

                is InstallmentSheetMode.HubList -> {
                    // Dedicated List Page
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothingTheme) "INSTALLMENTS // BNPL" else "Pay in X & Installments",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isNothingTheme) {
                                    "TAP ANY PLAN TO MANAGE SLICES"
                                } else {
                                    "Split purchases across 30-day slices • Tap a plan for details"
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isNothingTheme) "TOTAL OUTSTANDING LIABILITY" else "Total Outstanding",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatEuro(hubSummary.totalOutstandingLiability),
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
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = accentColor
                                    )
                                    val planLabel = if (hubSummary.activePlans.size == 1) {
                                        "1 plan"
                                    } else {
                                        "${hubSummary.activePlans.size} plans"
                                    }
                                    Text(
                                        text = if (isNothingTheme) planLabel.uppercase(Locale.ROOT) else planLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.AssistChip(
                            onClick = onOpenDebtPayoffSimulator,
                            label = { Text("Plan Debt Payoff ›", style = MaterialTheme.typography.labelSmall) }
                        )
                        Button(
                            onClick = {
                                if (onCreateInstallmentPlan != null) {
                                    sheetMode = InstallmentSheetMode.CreatePlan
                                } else {
                                    onDismiss()
                                    onNewPlanClick()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isNothingTheme) "NEW PLAN" else "New Plan",
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val isCompletelyEmpty = hubSummary.activePlans.isEmpty() &&
                        hubSummary.dueToConfirmTransactions.isEmpty() &&
                        hubSummary.completedPlans.isEmpty()

                    if (isCompletelyEmpty) {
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
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (isNothingTheme) "NO INSTALLMENT PLANS YET" else "No installment plans yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Create a split payment plan to schedule 30-day slices across upcoming billing cycles.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        if (onCreateInstallmentPlan != null) {
                                            sheetMode = InstallmentSheetMode.CreatePlan
                                        } else {
                                            onDismiss()
                                            onNewPlanClick()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isNothingTheme) "CREATE SPLIT PLAN" else "Create Split Plan",
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(28.dp))
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            if (hubSummary.dueToConfirmTransactions.isNotEmpty()) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(cardCorner),
                                        colors = CardDefaults.cardColors(
                                            containerColor = alertColor.copy(alpha = if (isNothingTheme) 0.14f else 0.10f)
                                        ),
                                        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.7f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isNothingTheme) {
                                                    "DUE FOR CONFIRMATION (${hubSummary.dueToConfirmTransactions.size})"
                                                } else {
                                                    "Due for Confirmation (${hubSummary.dueToConfirmTransactions.size})"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = alertColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            hubSummary.dueToConfirmTransactions.forEach { dueItem ->
                                                val tx = dueItem.transaction
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${tx.place} (${tx.installmentIndex ?: 1}/${tx.installmentTotal ?: 4})",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = "${tx.localDate.format(shortDateFormatter)} • ${formatEuro(tx.amount)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Button(
                                                        onClick = { onConfirmScheduled(tx) },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = alertColor,
                                                            contentColor = Color.White
                                                        ),
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = if (isNothingTheme) "CONFIRM" else "Confirm",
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

                            if (hubSummary.activePlans.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isNothingTheme) {
                                            "ACTIVE PLANS (${hubSummary.activePlans.size})"
                                        } else {
                                            "Active Plans (${hubSummary.activePlans.size})"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                items(hubSummary.activePlans, key = { it.plan.id }) { model ->
                                    ActivePlanCard(
                                        model = model,
                                        shortDateFormatter = shortDateFormatter,
                                        isNothingTheme = isNothingTheme,
                                        accentColor = accentColor,
                                        cardCorner = cardCorner,
                                        titleFont = titleFont,
                                        onOpenDetail = { sheetMode = InstallmentSheetMode.PlanDetail(model.plan.id) },
                                        onPayNextSliceNow = { sliceId ->
                                            onPaySliceNow(model.plan.id, sliceId, LocalDate.now())
                                        },
                                        onDeletePlan = { deletingPlanConfirm = model.plan }
                                    )
                                }
                            }

                            if (hubSummary.cycleForecasts.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isNothingTheme) "CYCLE FORECAST IMPACT" else "Cycle Forecast Impact",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(cardCorner),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            hubSummary.cycleForecasts.forEachIndexed { idx, forecast ->
                                                if (idx > 0) {
                                                    HorizontalDivider(
                                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (idx == 0) {
                                                                if (isNothingTheme) "${forecast.cycleLabel} (CURRENT)" else "${forecast.cycleLabel} (Current)"
                                                            } else {
                                                                forecast.cycleLabel
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "Paid: ${formatEuro(forecast.confirmedAmount)} • Scheduled: ${formatEuro(forecast.scheduledAmount)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Text(
                                                        text = formatEuro(forecast.totalAmount),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontFamily = titleFont,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (forecast.scheduledAmount > 0.0) {
                                                            accentColor
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (hubSummary.completedPlans.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isNothingTheme) {
                                            "COMPLETED PLANS (${hubSummary.completedPlans.size})"
                                        } else {
                                            "Completed Plans (${hubSummary.completedPlans.size})"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(hubSummary.completedPlans, key = { it.plan.id }) { completed ->
                                    val doneColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                sheetMode = InstallmentSheetMode.PlanDetail(completed.plan.id)
                                            },
                                        shape = RoundedCornerShape(cardCorner),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = if (isNothingTheme) {
                                                            completed.plan.title.uppercase(Locale.ROOT)
                                                        } else {
                                                            completed.plan.title
                                                        },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = doneColor.copy(alpha = 0.14f),
                                                        border = BorderStroke(1.dp, doneColor.copy(alpha = 0.45f))
                                                    ) {
                                                        Text(
                                                            text = if (isNothingTheme) "DONE" else "Done",
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = doneColor
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "${formatEuro(completed.plan.totalAmount)} • ${completed.paidInstallmentsCount}/${completed.totalInstallments} paid",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = { deletingPlanConfirm = completed.plan }) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete plan",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = "Open plan details",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSliceModel?.let { sliceUi ->
        val activePlanId = sliceUi.slice.planId
        val activePlanModel = allPlanModels.firstOrNull { it.plan.id == activePlanId }
        EditSliceDialog(
            sliceUi = sliceUi,
            totalInstallments = activePlanModel?.totalInstallments ?: 4,
            currencySymbol = currencySymbol,
            isNothingTheme = isNothingTheme,
            accentColor = accentColor,
            successColor = successColor,
            titleFont = titleFont,
            fullDateFormatter = fullDateFormatter,
            onDismiss = { editingSliceModel = null },
            onSave = { dueDate, paidDate, status, amount ->
                onUpdateSlice(
                    activePlanId,
                    sliceUi.slice.id,
                    dueDate,
                    paidDate,
                    status,
                    amount
                )
                editingSliceModel = null
            }
        )
    }

    deletingPlanConfirm?.let { planToDelete ->
        AlertDialog(
            onDismissRequest = { deletingPlanConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothingTheme) "DELETE SPLIT PLAN?" else "Delete Split Plan?",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Deletes \"${planToDelete.title}\", removes all linked slices & transactions, and reverses any confirmed account balance deductions.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlan(planToDelete)
                        deletingPlanConfirm = null
                        if (sheetMode is InstallmentSheetMode.PlanDetail) {
                            sheetMode = InstallmentSheetMode.HubList
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = alertColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isNothingTheme) "DELETE" else "Delete Plan",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlanConfirm = null }) {
                    Text(if (isNothingTheme) "CANCEL" else "Cancel", fontFamily = titleFont)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun InstallmentPlanFormPage(
    isEditMode: Boolean,
    initialPlan: InstallmentPlanEntity?,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    existingTripTags: List<String>,
    isNothingTheme: Boolean,
    currencySymbol: String,
    accentColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    fullDateFormatter: DateTimeFormatter,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        startDate: LocalDate,
        title: String,
        comments: String,
        enteredAmount: Double,
        isAmountTotal: Boolean,
        installmentCount: Int,
        autoScheduleFuture: Boolean,
        cardId: String?,
        categoryId: String?,
        tripTag: String?
    ) -> Unit
) {
    var titleText by remember(initialPlan?.id) { mutableStateOf(initialPlan?.title.orEmpty()) }
    var commentsText by remember(initialPlan?.id) { mutableStateOf(initialPlan?.comments.orEmpty()) }
    var amountText by remember(initialPlan?.id) {
        mutableStateOf(
            initialPlan?.let { String.format(Locale.US, "%.2f", it.totalAmount) }.orEmpty()
        )
    }
    var isAmountTotal by remember(initialPlan?.id) { mutableStateOf(true) }
    var installmentCount by remember(initialPlan?.id) {
        mutableIntStateOf((initialPlan?.totalInstallments ?: 4).coerceIn(2, 24))
    }
    var startDate by remember(initialPlan?.id) {
        mutableStateOf(initialPlan?.startLocalDate ?: LocalDate.now())
    }
    var autoScheduleFuture by remember(initialPlan?.id) {
        mutableStateOf(initialPlan?.autoScheduleFuture ?: true)
    }
    var selectedCardId by remember(initialPlan?.id, cards) {
        mutableStateOf(initialPlan?.cardId ?: cards.firstOrNull()?.id)
    }
    var selectedCategoryId by remember(initialPlan?.id, categories) {
        mutableStateOf(
            initialPlan?.categoryId ?: categories.firstOrNull {
                it.name.contains("shop", ignoreCase = true) ||
                    it.name.contains("paypal", ignoreCase = true)
            }?.id ?: categories.firstOrNull()?.id
        )
    }
    var tripTagInput by remember(initialPlan?.id) {
        mutableStateOf(initialPlan?.tripTag.orEmpty())
    }
    var showStartDatePicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    isEditMode && isNothingTheme -> "EDIT INSTALLMENT PLAN"
                    isEditMode -> "Edit Split Plan"
                    isNothingTheme -> "NEW INSTALLMENT PLAN"
                    else -> "New Split Payment"
                },
                style = MaterialTheme.typography.titleLarge,
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isEditMode) {
                    "Updates schedule, linked transactions & card balance attribution"
                } else if (isNothingTheme) {
                    "30-DAY AUTO-SCHEDULED SLICES"
                } else {
                    "Pay in X across 30-day scheduled intervals"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

    val parsedAmount = amountText
        .replace(",", ".")
        .replace("€", "")
        .replace(currencySymbol, "")
        .trim()
        .toDoubleOrNull()
        ?.let { abs(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = titleText,
            onValueChange = { titleText = it },
            label = { Text("Purchase / Merchant") },
            placeholder = { Text("e.g. Smartwatch, Washing Machine") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        Text(
            text = if (isNothingTheme) "AMOUNT MODE" else "Amount Entry Mode",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val chipColors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else accentColor,
            selectedLabelColor = if (isNothingTheme) MaterialTheme.colorScheme.surface else Color.White
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = isAmountTotal,
                onClick = { isAmountTotal = true },
                label = { Text(if (isNothingTheme) "TOTAL AMOUNT" else "Total Amount") },
                colors = chipColors
            )
            FilterChip(
                selected = !isAmountTotal,
                onClick = { isAmountTotal = false },
                label = { Text(if (isNothingTheme) "PER INSTALLMENT" else "Per Installment") },
                colors = chipColors
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = {
                    Text(if (isAmountTotal) "Total ($currencySymbol)" else "Per slice ($currencySymbol)")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedButton(
                onClick = { showStartDatePicker = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = startDate.format(fullDateFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = titleFont
                )
            }
        }

        Text(
            text = if (isNothingTheme) "NUMBER OF INSTALLMENTS" else "Installment Count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(2, 3, 4, 6, 10, 12).forEach { count ->
                FilterChip(
                    selected = installmentCount == count,
                    onClick = { installmentCount = count },
                    label = {
                        Text(
                            text = "${count}x",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = chipColors
                )
            }
        }

        if (parsedAmount != null && parsedAmount > 0.0) {
            val baseTotal = if (isAmountTotal) {
                (parsedAmount * 100.0).roundToLong() / 100.0
            } else {
                (parsedAmount * installmentCount * 100.0).roundToLong() / 100.0
            }
            val perSlice = if (isAmountTotal) {
                ((baseTotal / installmentCount) * 100.0).roundToLong() / 100.0
            } else {
                (parsedAmount * 100.0).roundToLong() / 100.0
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(
                    containerColor = accentColor.copy(alpha = if (isNothingTheme) 0.14f else 0.10f)
                ),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isNothingTheme) {
                            "${installmentCount}X 30-DAY SCHEDULE • ${formatEuro(baseTotal)} TOTAL"
                        } else {
                            "${installmentCount}x 30-Day Schedule • ${formatEuro(baseTotal)} total"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )

                    if (isEditMode) {
                        Text(
                            text = "Paid slices stay Paid and preserve their actual Payment Dates; unpaid slices adjust to your updated schedule.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        (0 until installmentCount).forEach { idx ->
                            val sliceDate = startDate.plusDays(idx * 30L)
                            val sliceAmount = if (isAmountTotal && idx + 1 == installmentCount) {
                                ((baseTotal - perSlice * (installmentCount - 1)).coerceAtLeast(0.0) * 100.0).roundToLong() / 100.0
                            } else {
                                perSlice
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val offsetTag = if (idx == 0) "Start" else "+${idx * 30}d"
                                Text(
                                    text = "Slice ${idx + 1}/$installmentCount • ${sliceDate.format(fullDateFormatter)} ($offsetTag)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatEuro(sliceAmount),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothingTheme) "AUTO-SCHEDULE FUTURE SLICES" else "Auto-schedule future slices",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Creates scheduled transactions in the ledger every 30 days ahead",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoScheduleFuture,
                    onCheckedChange = { autoScheduleFuture = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    )
                )
            }
        }

        val resolvedCardId = selectedCardId?.takeIf { id -> cards.any { it.id == id } }
            ?: cards.firstOrNull()?.id
        val resolvedCategoryId = selectedCategoryId?.takeIf { id -> categories.any { it.id == id } }
            ?: categories.firstOrNull()?.id

        if (cards.isNotEmpty()) {
            Text(
                text = if (isNothingTheme) "PAYMENT CARD" else "Payment Card",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cards.forEach { card ->
                    FilterChip(
                        selected = resolvedCardId == card.id,
                        onClick = { selectedCardId = card.id },
                        label = { Text(card.name, style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors
                    )
                }
            }
        }

        if (categories.isNotEmpty()) {
            Text(
                text = if (isNothingTheme) "CATEGORY" else "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = resolvedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors
                    )
                }
            }
        }

        OutlinedTextField(
            value = tripTagInput,
            onValueChange = { tripTagInput = it },
            label = { Text(if (isNothingTheme) "TRIP TAG (OPTIONAL)" else "Trip Tag (optional)") },
            placeholder = { Text("#WeekendTrip, #Tokyo") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Flight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        if (existingTripTags.isNotEmpty()) {
            val normalizedPreview = TripClusterCalculator.normalizeTripTag(tripTagInput)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                existingTripTags.forEach { tag ->
                    val selected = normalizedPreview?.equals(tag, ignoreCase = true) == true
                    FilterChip(
                        selected = selected,
                        onClick = { tripTagInput = if (selected) "" else tag },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors
                    )
                }
            }
        }

        OutlinedTextField(
            value = commentsText,
            onValueChange = { commentsText = it },
            label = { Text(if (isNothingTheme) "NOTES (OPTIONAL)" else "Notes (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = if (isNothingTheme) "CANCEL" else "Cancel",
                fontFamily = titleFont,
                fontWeight = FontWeight.SemiBold
            )
        }

        val isValid = titleText.isNotBlank() && parsedAmount != null && parsedAmount > 0.0
        Button(
            onClick = {
                if (parsedAmount != null && parsedAmount > 0.0) {
                    val resolvedCardId = selectedCardId?.takeIf { id -> cards.any { it.id == id } }
                        ?: cards.firstOrNull()?.id
                    val resolvedCategoryId = selectedCategoryId?.takeIf { id -> categories.any { it.id == id } }
                        ?: categories.firstOrNull()?.id
                    onSubmit(
                        startDate,
                        titleText.trim(),
                        commentsText.trim(),
                        parsedAmount,
                        isAmountTotal,
                        installmentCount,
                        autoScheduleFuture,
                        resolvedCardId,
                        resolvedCategoryId,
                        TripClusterCalculator.normalizeTripTag(tripTagInput)
                    )
                }
            },
            enabled = isValid,
            modifier = Modifier.weight(1.4f),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = when {
                    isEditMode && isNothingTheme -> "SAVE CHANGES"
                    isEditMode -> "Save Changes"
                    isNothingTheme -> "CREATE PLAN"
                    else -> "Create Plan"
                },
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            startDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showStartDatePicker = false
                    }
                ) {
                    Text("OK", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("CANCEL")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    selectedDayContainerColor = accentColor,
                    todayDateBorderColor = accentColor
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallmentPlanDetailPage(
    model: InstallmentPlanUiModel,
    isNothingTheme: Boolean,
    accentColor: Color,
    alertColor: Color,
    successColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    fullDateFormatter: DateTimeFormatter,
    canEditPlan: Boolean,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onEditPlanClick: () -> Unit,
    onDeletePlanClick: () -> Unit,
    onPaySliceNow: (sliceId: String) -> Unit,
    onEditSliceClick: (InstallmentSliceUiModel) -> Unit
) {
    val pct = (model.progress * 100f).toInt()
    val isCompleted = model.nextUnpaidSlice == null && model.paidInstallmentsCount >= model.totalInstallments

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to plans list"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isNothingTheme) model.plan.title.uppercase(Locale.ROOT) else model.plan.title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${model.paidInstallmentsCount}/${model.totalInstallments} slices paid • ${model.categoryName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (canEditPlan) {
            IconButton(onClick = onEditPlanClick) {
                Icon(Icons.Default.Edit, contentDescription = "Edit plan", tint = accentColor)
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(
                    1.dp,
                    if (isCompleted) successColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val settlementHint = when (model.card?.settlementMode) {
                            "DEFERRED_MONTHLY" -> "${model.cardName} • Deferred Debit Day ${model.card.debitDayOfMonth}"
                            "RINGFENCED" -> "${model.cardName} • Ring-Fenced"
                            else -> "${model.cardName} • Immediate Debit"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = settlementHint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }

                        if (!model.tripTag.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = model.tripTag,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (!model.plan.autoScheduleFuture) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "Manual future slices",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Plan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatEuro(model.plan.totalAmount),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            InstallmentMetricInline(
                                label = "Paid",
                                value = formatEuro(model.paidAmount),
                                valueColor = successColor
                            )
                            InstallmentMetricInline(
                                label = "Remaining",
                                value = formatEuro(model.remainingAmount),
                                valueColor = if (isCompleted) successColor else accentColor
                            )
                            InstallmentMetricInline(
                                label = "Progress",
                                value = "$pct%",
                                valueColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(model.progress.coerceIn(0.03f, 1f))
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isCompleted) successColor else accentColor)
                        )
                    }

                    if (model.notes.isNotBlank()) {
                        Text(
                            text = "Notes: ${model.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val nextSlice = model.nextUnpaidSlice
                    if (nextSlice != null) {
                        Button(
                            onClick = { onPaySliceNow(nextSlice.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isNothingTheme) {
                                    "PAY NOW • SLICE ${nextSlice.installmentIndex}/${model.totalInstallments} (${formatEuro(nextSlice.amount)})"
                                } else {
                                    "Pay Now • Slice ${nextSlice.installmentIndex}/${model.totalInstallments} (${formatEuro(nextSlice.amount)})"
                                },
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isNothingTheme) {
                    "ALL INSTALLMENT SLICES (${model.slices.size})"
                } else {
                    "Installment Schedule (${model.slices.size} slices • Tap any slice to edit)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(model.slices, key = { it.slice.id }) { sliceUi ->
            val slice = sliceUi.slice
            val isPaid = sliceUi.isPaid
            val paidEarly = isPaid && slice.paidLocalDate != null && slice.paidLocalDate!!.isBefore(slice.dueLocalDate)
            val statusColor = when {
                isPaid -> successColor
                sliceUi.isOverdueOrDueToday -> alertColor
                else -> accentColor
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditSliceClick(sliceUi) },
                shape = RoundedCornerShape(if (isNothingTheme) 10.dp else 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColor.copy(alpha = if (isPaid) 0.45f else 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isPaid) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Slice ${slice.installmentIndex}/${model.totalInstallments}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = if (isPaid) {
                                        if (isNothingTheme) "PAID" else "Paid"
                                    } else {
                                        if (isNothingTheme) "NOT PAID" else "Not Paid"
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                            if (paidEarly) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "Paid early",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatEuro(slice.amount),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val cycleTag = sliceUi.billingCycleLabel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            Text(
                                text = "Due Date: ${slice.dueLocalDate.format(fullDateFormatter)}$cycleTag",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!isPaid && sliceUi.isOverdueOrDueToday) alertColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isPaid) {
                                val paidStr = (slice.paidLocalDate ?: slice.dueLocalDate).format(fullDateFormatter)
                                Text(
                                    text = "Paid Date: $paidStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = successColor
                                )
                            } else if (slice.transactionId == null) {
                                Text(
                                    text = "Not scheduled in ledger yet — Pay Now bills today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!isPaid) {
                                OutlinedButton(
                                    onClick = { onPaySliceNow(slice.id) },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isNothingTheme) "PAY NOW" else "Pay Now",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onEditSliceClick(sliceUi) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit slice",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Plan Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canEditPlan) {
                    OutlinedButton(
                        onClick = onEditPlanClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isNothingTheme) "EDIT PLAN" else "Edit Plan",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedButton(
                    onClick = onDeletePlanClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, alertColor.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = alertColor)
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothingTheme) "DELETE PLAN" else "Delete Plan",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditSliceDialog(
    sliceUi: InstallmentSliceUiModel,
    totalInstallments: Int,
    currencySymbol: String,
    isNothingTheme: Boolean,
    accentColor: Color,
    successColor: Color,
    titleFont: FontFamily,
    fullDateFormatter: DateTimeFormatter,
    onDismiss: () -> Unit,
    onSave: (dueDate: LocalDate, paidDate: LocalDate?, status: String, amount: Double) -> Unit
) {
    val slice = sliceUi.slice
    var isPaid by remember(slice.id) { mutableStateOf(sliceUi.isPaid) }
    var dueDate by remember(slice.id) { mutableStateOf(slice.dueLocalDate) }
    var paidDate by remember(slice.id) {
        mutableStateOf(slice.paidLocalDate ?: LocalDate.now())
    }
    var amountText by remember(slice.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", slice.amount))
    }
    var pickingDueDate by remember { mutableStateOf(false) }
    var pickingPaidDate by remember { mutableStateOf(false) }

    val parsedAmount = amountText
        .replace(",", ".")
        .replace("€", "")
        .replace(currencySymbol, "")
        .trim()
        .toDoubleOrNull()
        ?.let { abs(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNothingTheme) {
                    "EDIT SLICE ${slice.installmentIndex}/$totalInstallments"
                } else {
                    "Edit Slice ${slice.installmentIndex}/$totalInstallments"
                },
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isNothingTheme) "STATUS" else "Payment Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isPaid,
                        onClick = { isPaid = false },
                        label = {
                            Text(
                                text = if (isNothingTheme) "NOT PAID" else "Not Paid",
                                fontFamily = titleFont,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = isPaid,
                        onClick = { isPaid = true },
                        label = {
                            Text(
                                text = if (isNothingTheme) "PAID" else "Paid",
                                fontFamily = titleFont,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = successColor,
                            selectedLabelColor = if (isNothingTheme) MaterialTheme.colorScheme.surface else Color.White
                        )
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Slice Amount ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isNothingTheme) "DUE DATE" else "Scheduled Due Date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { pickingDueDate = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dueDate.format(fullDateFormatter),
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (isPaid) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isNothingTheme) "PAYMENT DATE (BILLED TO LEDGER)" else "Actual Payment Date (billed to ledger)",
                            style = MaterialTheme.typography.labelSmall,
                            color = successColor
                        )
                        OutlinedButton(
                            onClick = { pickingPaidDate = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, successColor.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = successColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = paidDate.format(fullDateFormatter),
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = successColor
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Marked Not Paid: excluded from confirmed spend & account balance until paid.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeAmt = parsedAmount ?: slice.amount
                    onSave(
                        dueDate,
                        if (isPaid) paidDate else null,
                        if (isPaid) "PAID" else "UNPAID",
                        safeAmt
                    )
                },
                enabled = parsedAmount != null && parsedAmount >= 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPaid) successColor else accentColor,
                    contentColor = if (isPaid && isNothingTheme) MaterialTheme.colorScheme.surface else Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (isNothingTheme) "SAVE" else "Save Slice",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isNothingTheme) "CANCEL" else "Cancel", fontFamily = titleFont)
            }
        }
    )

    if (pickingDueDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingDueDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dueDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        pickingDueDate = false
                    }
                ) {
                    Text("OK", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingDueDate = false }) {
                    Text("CANCEL")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    selectedDayContainerColor = accentColor,
                    todayDateBorderColor = accentColor
                )
            )
        }
    }

    if (pickingPaidDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = paidDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingPaidDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            paidDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        pickingPaidDate = false
                    }
                ) {
                    Text("OK", color = successColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingPaidDate = false }) {
                    Text("CANCEL")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    selectedDayContainerColor = successColor,
                    todayDateBorderColor = successColor
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivePlanCard(
    model: InstallmentPlanUiModel,
    shortDateFormatter: DateTimeFormatter,
    isNothingTheme: Boolean,
    accentColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    onOpenDetail: () -> Unit,
    onPayNextSliceNow: (sliceId: String) -> Unit,
    onDeletePlan: () -> Unit
) {
    val pct = (model.progress * 100f).toInt()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() },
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isNothingTheme) {
                                model.plan.title.uppercase(Locale.ROOT)
                            } else {
                                model.plan.title
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = accentColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = if (isNothingTheme) model.cardName.uppercase(Locale.ROOT) else model.cardName,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${model.paidInstallmentsCount}/${model.totalInstallments} slices paid • Tap for schedule",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatEuro(model.plan.totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDeletePlan, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete plan",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Inline metric strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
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
                    InstallmentMetricInline(
                        label = "Paid",
                        value = formatEuro(model.paidAmount),
                        valueColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
                    )
                    InstallmentMetricInline(
                        label = "Remaining",
                        value = formatEuro(model.remainingAmount),
                        valueColor = accentColor
                    )
                    InstallmentMetricInline(
                        label = "Progress",
                        value = "$pct%",
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Smooth rounded progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(model.progress.coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val nextDate = model.nextDebitDate
                val nextText = if (nextDate != null) {
                    val labelPrefix = if (model.paidInstallmentsCount + 1 == model.totalInstallments) "Final debit" else "Next debit"
                    val cyclePart = model.nextDebitCycleLabel?.let { " ($it)" } ?: ""
                    "$labelPrefix: ${formatEuro(model.nextDebitAmount)} on ${nextDate.format(shortDateFormatter)}$cyclePart"
                } else {
                    "Remaining: ${formatEuro(model.remainingAmount)}"
                }
                Text(
                    text = nextText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                val nextSlice = model.nextUnpaidSlice
                if (nextSlice != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { onPayNextSliceNow(nextSlice.id) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (isNothingTheme) "PAY NOW" else "Pay Now",
                            style = MaterialTheme.typography.labelMedium,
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

@Composable
private fun InstallmentMetricInline(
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
