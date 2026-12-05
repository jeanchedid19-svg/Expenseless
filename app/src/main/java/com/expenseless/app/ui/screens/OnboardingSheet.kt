package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardSheet(
    initialCurrency: String,
    initialStartDay: Int,
    initialBudget: Double,
    currentThemeStyle: String,
    onPreviewThemeStyle: (String) -> Unit,
    onSkip: () -> Unit = {},
    onComplete: (
        currency: String,
        startDay: Int,
        budget: Double,
        selectedCards: List<String>,
        loadSampleData: Boolean,
        themeStyle: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current || currentThemeStyle == "NOTHING"
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 10.dp else 18.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val buttonFont = if (isNothing) FontFamily.Monospace else FontFamily.Default

    var currentStep by remember { mutableIntStateOf(1) }
    var selectedCurrency by remember { mutableStateOf(initialCurrency) }
    var startDayText by remember { mutableStateOf(initialStartDay.coerceIn(1, 28).toString()) }
    var budgetText by remember { mutableStateOf(initialBudget.coerceAtLeast(100.0).toInt().toString()) }

    val presetCardOptions = remember {
        listOf("AMEX", "SG", "Edenred", "Revolut", "Visa", "Mastercard")
    }
    var availableCards by remember { mutableStateOf(presetCardOptions) }
    var selectedCards by remember { mutableStateOf(listOf("AMEX", "SG", "Revolut")) }
    var customCardInput by remember { mutableStateOf("") }
    var loadSampleData by remember { mutableStateOf(false) }
    var selectedThemeStyle by remember(currentThemeStyle) { mutableStateOf(currentThemeStyle) }

    ModalBottomSheet(
        onDismissRequest = onSkip,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Welcome Header + Step Progress Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "EXPENSELESS // SETUP" else "👋 Welcome to Expenseless",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNothing) {
                            "INITIALIZE YOUR OFFLINE EXPENSE LEDGER"
                        } else {
                            "Personalize your payday cycle, cards & visual theme"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = primaryAccent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isNothing) "STEP $currentStep/3" else "Step $currentStep of 3",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    TextButton(onClick = onSkip) {
                        Text(
                            text = if (isNothing) "SKIP" else "Skip",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..3).forEach { step ->
                    val isActiveOrDone = step <= currentStep
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isActiveOrDone) {
                                    primaryAccent
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            when (currentStep) {
                1 -> {
                    Text(
                        text = if (isNothing) "01 / CURRENCY & PAYDAY CYCLE" else "Currency, Payday Cycle & Budget",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = if (isNothing) "SELECT DISPLAY CURRENCY" else "Choose your currency symbol",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CurrencyFormatConfig.supportedCurrencies.forEach { symbol ->
                            val isSelected = selectedCurrency == symbol
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCurrency = symbol },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = {
                                    Text(
                                        text = symbol,
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = primaryAccent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                )
                            )
                        }
                    }

                    Text(
                        text = if (isNothing) "PAYDAY CYCLE RESET DAY (1-28)" else "Payday cycle start day",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 15, 25, 26, 28).forEach { presetDay ->
                            val isSelected = startDayText.trim().toIntOrNull() == presetDay
                            FilterChip(
                                selected = isSelected,
                                onClick = { startDayText = presetDay.toString() },
                                label = {
                                    Text(
                                        text = if (isNothing) "DAY $presetDay" else "Day $presetDay",
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = primaryAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = startDayText,
                            onValueChange = { startDayText = it },
                            label = { Text(if (isNothing) "START DAY (1-28)" else "Start day (1–28)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(buttonCorner),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = {
                                Text(
                                    if (isNothing) {
                                        "MONTHLY BUDGET ($selectedCurrency)"
                                    } else {
                                        "Monthly budget ($selectedCurrency)"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(buttonCorner),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(cardCorner),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isNothing) 1f else 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val previewDay = startDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: 26
                        val previewBudget = budgetText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(100.0) ?: 2200.0
                        Text(
                            text = if (isNothing) {
                                "CYCLE RESETS EVERY MONTH ON DAY $previewDay • TARGET ${CurrencyFormatConfig.format(previewBudget, selectedCurrency)}"
                            } else {
                                "Your spending cycle will reset on day $previewDay each month with a ${CurrencyFormatConfig.format(previewBudget, selectedCurrency)} target."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                2 -> {
                    Text(
                        text = if (isNothing) "02 / PAYMENT CARDS & STARTING LEDGER" else "Payment Cards & Starting Data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = if (isNothing) "TOGGLE YOUR CARDS OR ADD A CUSTOM ONE" else "Select the cards or wallets you use",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCards.forEach { cardName ->
                            val isSelected = selectedCards.any { it.equals(cardName, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCards = if (isSelected) {
                                        selectedCards.filterNot { it.equals(cardName, ignoreCase = true) }
                                    } else {
                                        selectedCards + cardName
                                    }
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = {
                                    Text(
                                        text = if (isNothing) cardName.uppercase(Locale.ROOT) else cardName,
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = primaryAccent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customCardInput,
                            onValueChange = { customCardInput = it },
                            placeholder = { Text("Custom card (e.g. BoursoBank, Apple Pay)") },
                            shape = RoundedCornerShape(buttonCorner),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = customCardInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    if (availableCards.none { it.equals(trimmed, ignoreCase = true) }) {
                                        availableCards = availableCards + trimmed
                                    }
                                    if (selectedCards.none { it.equals(trimmed, ignoreCase = true) }) {
                                        selectedCards = selectedCards + trimmed
                                    }
                                    customCardInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add card", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isNothing) "ADD" else "Add",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = if (isNothing) "STARTING DATABASE MODE" else "How would you like to start?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OnboardingDataModeCard(
                        title = if (isNothing) "CLEAN SLATE (0 TRANSACTIONS)" else "Start with a clean slate (0 transactions)",
                        subtitle = "Empty ledger ready for your own daily tracking or CSV/JSON import.",
                        badgeText = "RECOMMENDED",
                        badgeColor = WarmEmerald,
                        isSelected = !loadSampleData,
                        isNothing = isNothing,
                        cardCorner = cardCorner,
                        primaryAccent = primaryAccent,
                        onClick = { loadSampleData = false }
                    )

                    OnboardingDataModeCard(
                        title = if (isNothing) "LOAD DEMO SAMPLE DATA" else "Load demo / sample data",
                        subtitle = "Pre-populates sample expenses, BNPL 4x plans, NDF receipts, subscriptions, loans & trips.",
                        badgeText = "DEMO",
                        badgeColor = WarmAmber,
                        isSelected = loadSampleData,
                        isNothing = isNothing,
                        cardCorner = cardCorner,
                        primaryAccent = primaryAccent,
                        onClick = { loadSampleData = true }
                    )
                }

                else -> {
                    Text(
                        text = if (isNothing) "03 / VISUAL THEME & PRIVACY" else "Choose App Theme",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = if (isNothing) {
                            "TAP TO PREVIEW LIVE • CAN BE CHANGED ANYTIME IN SETTINGS"
                        } else {
                            "Tap a style to preview live. You can change this anytime in Settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OnboardingThemeChoiceCard(
                        emoji = "☀️",
                        title = "Warm & Playful (Light)",
                        subtitle = "Soft cream canvas, coral accents & rounded cards",
                        badgeText = "DEFAULT",
                        badgeColor = WarmEmerald,
                        swatchColors = listOf(WarmCoral, WarmAmber),
                        swatchBorderColor = null,
                        isSelected = selectedThemeStyle == "WARM_LIGHT",
                        isNothing = isNothing,
                        cardCorner = cardCorner,
                        primaryAccent = primaryAccent,
                        onClick = {
                            selectedThemeStyle = "WARM_LIGHT"
                            onPreviewThemeStyle("WARM_LIGHT")
                        }
                    )

                    OnboardingThemeChoiceCard(
                        emoji = "🌙",
                        title = "Warm & Playful (Cozy Dark)",
                        subtitle = "Deep plum slate with warm sunset tones",
                        badgeText = null,
                        badgeColor = WarmEmerald,
                        swatchColors = listOf(Color(0xFF2D2640), Color(0xFFE85D75)),
                        swatchBorderColor = null,
                        isSelected = selectedThemeStyle == "WARM_DARK",
                        isNothing = isNothing,
                        cardCorner = cardCorner,
                        primaryAccent = primaryAccent,
                        onClick = {
                            selectedThemeStyle = "WARM_DARK"
                            onPreviewThemeStyle("WARM_DARK")
                        }
                    )

                    OnboardingThemeChoiceCard(
                        emoji = "🤖",
                        title = "Nothing OS (Terminal)",
                        subtitle = "Pure black, monospace & high-contrast Nothing Red",
                        badgeText = "CLASSIC",
                        badgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        swatchColors = listOf(Color(0xFF000000), Color(0xFF171717)),
                        swatchBorderColor = Color(0xFF3F3F46),
                        isSelected = selectedThemeStyle == "NOTHING",
                        isNothing = isNothing,
                        cardCorner = cardCorner,
                        primaryAccent = primaryAccent,
                        onClick = {
                            selectedThemeStyle = "NOTHING"
                            onPreviewThemeStyle("NOTHING")
                        }
                    )

                    Surface(
                        shape = RoundedCornerShape(cardCorner),
                        color = WarmEmerald.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, WarmEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WarmEmerald.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = WarmEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = WarmEmerald,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isNothing) "100% OFFLINE & PRIVATE" else "100% Offline & Private",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmEmerald
                                    )
                                }
                                Text(
                                    text = "Local SQLite storage on your device only. Zero accounts, zero telemetry, zero cloud sync.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStep > 1) {
                    OutlinedButton(
                        onClick = { currentStep -= 1 },
                        shape = RoundedCornerShape(buttonCorner),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (isNothing) "BACK" else "Back",
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Button(
                    onClick = {
                        if (currentStep < 3) {
                            currentStep += 1
                        } else {
                            val parsedDay = startDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: 26
                            val parsedBudget = budgetText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(100.0) ?: 2200.0
                            onComplete(
                                selectedCurrency,
                                parsedDay,
                                parsedBudget,
                                selectedCards,
                                loadSampleData,
                                selectedThemeStyle
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier
                        .weight(if (currentStep > 1) 1.5f else 1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = when {
                            currentStep < 3 && isNothing -> "NEXT ->"
                            currentStep < 3 -> "Next"
                            isNothing -> "LAUNCH EXPENSELESS"
                            else -> "Get Started"
                        },
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isNothing) "SKIP & USE DEFAULT SETTINGS" else "Skip & use default settings",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = buttonFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OnboardingDataModeCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    isSelected: Boolean,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    primaryAccent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = if (isSelected) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) primaryAccent else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(primaryAccent)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingThemeChoiceCard(
    emoji: String,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeColor: Color,
    swatchColors: List<Color>,
    swatchBorderColor: Color?,
    isSelected: Boolean,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    primaryAccent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = if (isSelected) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) primaryAccent else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(if (isNothing) 8.dp else 12.dp))
                        .background(Brush.linearGradient(colors = swatchColors))
                        .then(
                            if (swatchBorderColor != null) {
                                Modifier.border(
                                    1.dp,
                                    swatchBorderColor,
                                    RoundedCornerShape(if (isNothing) 8.dp else 12.dp)
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 18.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (badgeText != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(primaryAccent)
                    )
                }
            }
        }
    }
}
