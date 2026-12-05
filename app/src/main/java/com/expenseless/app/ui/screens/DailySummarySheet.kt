package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.DailyLimitVerdict
import com.expenseless.app.domain.DailySummaryCalculator
import com.expenseless.app.domain.DailySummaryReport
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmViolet
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySummarySheet(
    report: DailySummaryReport,
    onAskGeminiClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothingTheme = LocalIsNothingTheme.current
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.ENGLISH) }

    val verdictColor = when (report.verdict) {
        DailyLimitVerdict.ZERO_SPEND -> WarmEmerald
        DailyLimitVerdict.UNDER_LIMIT -> WarmEmerald
        DailyLimitVerdict.OVER_LIMIT -> if (isNothingTheme) NothingRed else WarmCoral
    }
    val geminiAccent = if (isNothingTheme) NothingRed else WarmViolet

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
                        text = if (isNothingTheme) "DAILY SUMMARY // BRIEF" else "Daily Spending Summary",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${report.date.format(dateFormatter)} • ${report.cycleLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Hero Card with Today's Spend & Verdict
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(cardCorner),
                        colors = CardDefaults.cardColors(
                            containerColor = verdictColor.copy(alpha = if (isNothingTheme) 0.14f else 0.10f)
                        ),
                        border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isNothingTheme) "TODAY'S SPEND" else "Today's Total Spend",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = verdictColor.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = when (report.verdict) {
                                            DailyLimitVerdict.ZERO_SPEND -> if (isNothingTheme) "ZERO-SPEND" else "Zero-spend day"
                                            DailyLimitVerdict.UNDER_LIMIT -> if (isNothingTheme) "ON TRACK" else "Under limit"
                                            DailyLimitVerdict.OVER_LIMIT -> if (isNothingTheme) "OVER LIMIT" else "Over limit"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = verdictColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = DailySummaryCalculator.formatMoney(report.todayTotalSpend, report.currencySymbol),
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = report.statusNote,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = verdictColor
                            )

                            if (report.excludeFixedBillsFromLimit && abs(report.todayTotalSpend - report.todayEvaluatedSpend) > 0.01) {
                                Text(
                                    text = "Day-to-day checked against limit: ${DailySummaryCalculator.formatMoney(report.todayEvaluatedSpend, report.currencySymbol)} (fixed bills excluded)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Daily Limit Comparison Card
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
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isNothingTheme) "DAILY SAFE PACE UPDATE" else "Daily Limit Adjustment",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val deltaPositive = report.dailyLimitDelta >= -0.005
                                val deltaColor = if (deltaPositive) WarmEmerald else verdictColor
                                val deltaSign = if (report.dailyLimitDelta >= 0.0) "+" else "-"
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = deltaColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "$deltaSign${DailySummaryCalculator.formatMoney(abs(report.dailyLimitDelta), report.currencySymbol)}/day",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Entering Today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${DailySummaryCalculator.formatMoney(report.dailyLimitBeforeToday, report.currencySymbol)}/d",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${report.remainingDaysIncludingToday}d left incl. today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "New Safe Pace",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${DailySummaryCalculator.formatMoney(report.updatedDailyLimit, report.currencySymbol)}/d",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold,
                                            color = verdictColor
                                        )
                                        Text(
                                            text = if (report.remainingDaysAfterToday > 0) {
                                                "${report.remainingDaysAfterToday}d remaining after today"
                                            } else {
                                                "Final cycle day"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Today's Merchant List Header
                item {
                    Text(
                        text = if (isNothingTheme) {
                            "TODAY'S MERCHANTS (${report.todayTransactions.size})"
                        } else {
                            "Today's Transactions (${report.todayTransactions.size})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (report.todayTransactions.isEmpty()) {
                    item {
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
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = WarmEmerald,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = if (isNothingTheme) "ZERO TRANSACTIONS TODAY" else "Zero-spend day!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "No confirmed spending recorded today — your daily allowance for the rest of the cycle rose to ${DailySummaryCalculator.formatMoney(report.updatedDailyLimit, report.currencySymbol)}/day.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(report.todayTransactions, key = { it.id }) { tx ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isNothingTheme) tx.place.uppercase(Locale.ROOT) else tx.place,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (tx.isFixedBill) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = WarmIndigo.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (isNothingTheme) "FIXED" else "Fixed",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WarmIndigo,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${tx.cardName} • ${tx.categoryName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = DailySummaryCalculator.formatMoney(tx.amount, report.currencySymbol),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.amount < 0.0) WarmEmerald else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Quick link to Ask Gemini About Today
                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val prompt = "Review my spending today (${DailySummaryCalculator.formatMoney(report.todayTotalSpend, report.currencySymbol)}), my new ${DailySummaryCalculator.formatMoney(report.updatedDailyLimit, report.currencySymbol)}/day safe limit, and my upcoming foreseen expenses."
                            onAskGeminiClick(prompt)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(if (isNothingTheme) 10.dp else 14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = geminiAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothingTheme) "ASK GEMINI ABOUT TODAY" else "Ask Gemini About Today",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
