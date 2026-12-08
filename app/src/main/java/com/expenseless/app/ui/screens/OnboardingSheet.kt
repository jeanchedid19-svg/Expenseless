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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.domain.OnboardingCardDraft
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmViolet
import kotlinx.coroutines.launch
import java.util.Locale

private data class FeatureTourSlide(
    val badge: String,
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val icon: ImageVector,
    val accent: Color
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardSheet(
    initialCurrency: String,
    initialStartDay: Int,
    initialBudget: Double,
    currentThemeStyle: String,
    tourOnlyMode: Boolean = false,
    onPreviewThemeStyle: (String) -> Unit,
    onSkip: () -> Unit = {},
    onTourReplayFinish: () -> Unit = {},
    onComplete: (
        currency: String,
        startDay: Int,
        budget: Double,
        starterTemplateId: String,
        primaryCheckingName: String,
        primaryCheckingBalance: Double,
        optionalSavingsName: String,
        optionalSavingsBalance: Double,
        cardDrafts: List<OnboardingCardDraft>,
        firstIncomeTitle: String,
        firstIncomeAmount: Double,
        firstIncomeDay: Int,
        loadSampleData: Boolean,
        themeStyle: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val isNothing = LocalIsNothingTheme.current || currentThemeStyle == "NOTHING"
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 10.dp else 18.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val buttonFont = if (isNothing) FontFamily.Monospace else FontFamily.Default

    // Stage 0 = Stage A (Interactive Feature Tour), Stage 1..4 = Stage B (Guided Setup Wizard)
    var wizardStage by remember(tourOnlyMode) { mutableIntStateOf(0) }

    // Stage A slides
    val tourSlides = remember {
        listOf(
            FeatureTourSlide(
                badge = "01 / OVERVIEW",
                title = "Overview & Safe-to-Spend",
                subtitle = "See your true cycle pace before every purchase.",
                bullets = listOf(
                    "Live monthly budget ring synchronized with your payday cycle",
                    "Daily spending allowance that adjusts around fixed & BNPL bills",
                    "True Free Cash combining checking minus deferred statements"
                ),
                icon = Icons.Default.Dashboard,
                accent = WarmCoral
            ),
            FeatureTourSlide(
                badge = "02 / ACTIVITY",
                title = "Fast Logging, BNPL & Trips",
                subtitle = "Every receipt and split schedule in one searchable timeline.",
                bullets = listOf(
                    "1-tap transaction logger with category memory & recurring subscriptions",
                    "Track x3 / x4 installments, loans, and reimbursable work expenses",
                    "Automatic trip clustering so getaway budgets stay separate"
                ),
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                accent = WarmAmber
            ),
            FeatureTourSlide(
                badge = "03 / CASH FLOW",
                title = "Accounts, Cards & Yield Vaults",
                subtitle = "Separate daily checking from savings vaults & credit card bills.",
                bullets = listOf(
                    "Link Immediate Debit or Deferred Monthly Credit cards to checking",
                    "Track savings interest (APY) and regulated account caps cleanly",
                    "Record paychecks early or on payday for forward cash forecasts"
                ),
                icon = Icons.Default.AccountBalance,
                accent = WarmEmerald
            ),
            FeatureTourSlide(
                badge = "04 / INVEST",
                title = "Portfolio, Allocation & Net Worth",
                subtitle = "Track long-term wealth without cloud lock-in.",
                bullets = listOf(
                    "Monitor stock/ETF watchlist prices, cost basis (PRU) & target splits",
                    "Track historical Net Worth snapshots & compound milestones",
                    "Optional AI Coach & Investment Co-Pilot using your own Gemini key"
                ),
                icon = Icons.AutoMirrored.Filled.ShowChart,
                accent = WarmIndigo
            ),
            FeatureTourSlide(
                badge = "05 / SETUP & PRIVACY",
                title = "Centralized Setup Hub & Local Privacy",
                subtitle = "100% on-device Room storage with optional Drive backup.",
                bullets = listOf(
                    "Rename any account, customize cards & adjust budgets anytime",
                    "Biometric App Lock & Discreet Privacy Blur for public spaces",
                    "Replay this feature tour anytime from Group 4 in Settings"
                ),
                icon = Icons.Default.Settings,
                accent = WarmViolet
            )
        )
    }
    val tourPagerState = rememberPagerState(initialPage = 0, pageCount = { tourSlides.size })

    // Stage B Setup Wizard State
    var selectedCurrency by remember { mutableStateOf(initialCurrency) }
    var startDayText by remember { mutableStateOf(initialStartDay.coerceIn(1, 28).toString()) }
    var budgetText by remember { mutableStateOf(initialBudget.coerceAtLeast(100.0).toInt().toString()) }

    var starterTemplateId by remember { mutableStateOf("neutral") }
    var checkingNameDraft by remember { mutableStateOf("Main Checking") }
    var checkingBalanceDraft by remember { mutableStateOf("0") }
    var savingsNameDraft by remember { mutableStateOf("") }
    var savingsBalanceDraft by remember { mutableStateOf("") }

    val selectedCardDrafts = remember {
        mutableStateListOf(
            OnboardingCardDraft(
                name = "Debit Card",
                settlementMode = "IMMEDIATE",
                type = "DEBIT",
                colorHex = "#1E293B"
            )
        )
    }
    var customCardNameDraft by remember { mutableStateOf("") }
    var customCardDeferred by remember { mutableStateOf(false) }

    var firstIncomeTitleDraft by remember { mutableStateOf("") }
    var firstIncomeAmountDraft by remember { mutableStateOf("") }
    var firstIncomeDayDraft by remember { mutableStateOf(initialStartDay.coerceIn(1, 28).toString()) }
    var loadSampleData by remember { mutableStateOf(false) }

    val quickPresetCards = remember {
        listOf(
            OnboardingCardDraft("Debit Card", "IMMEDIATE", "DEBIT", 31, 1, "#1E293B"),
            OnboardingCardDraft("Credit Card", "DEFERRED_MONTHLY", "CREDIT", 25, 2, "#006FCF"),
            OnboardingCardDraft("Visa", "IMMEDIATE", "DEBIT", 31, 1, "#1D4ED8"),
            OnboardingCardDraft("Mastercard", "IMMEDIATE", "DEBIT", 31, 1, "#EA580C"),
            OnboardingCardDraft("AMEX", "DEFERRED_MONTHLY", "CREDIT", 25, 2, "#006FCF"),
            OnboardingCardDraft("Revolut", "IMMEDIATE", "DEBIT", 31, 2, "#3B82F6"),
            OnboardingCardDraft("Meal Voucher", "RINGFENCED", "MEAL_VOUCHER", 31, 31, "#FF5A5F")
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (tourOnlyMode) onTourReplayFinish() else onSkip() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (wizardStage == 0) {
                // STAGE A: 5-Slide Interactive Visual Tour
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNothing) "EXPENSELESS TOUR // ${tourPagerState.currentPage + 1}/${tourSlides.size}" else "Welcome Tour (${tourPagerState.currentPage + 1}/${tourSlides.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent
                    )
                    TextButton(
                        onClick = {
                            if (tourOnlyMode) onTourReplayFinish() else wizardStage = 1
                        }
                    ) {
                        Text(
                            text = if (tourOnlyMode) "Close" else "Skip Tour",
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalPager(
                    state = tourPagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { pageIndex ->
                    val slide = tourSlides[pageIndex]
                    Surface(
                        shape = RoundedCornerShape(cardCorner),
                        color = slide.accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, slide.accent.copy(alpha = 0.32f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(if (isNothing) 8.dp else 14.dp))
                                        .background(slide.accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = slide.icon,
                                        contentDescription = null,
                                        tint = slide.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = slide.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = slide.accent
                                    )
                                    Text(
                                        text = slide.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = slide.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )

                            HorizontalDivider(color = slide.accent.copy(alpha = 0.2f))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                slide.bullets.forEach { bullet ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = slide.accent,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pager Dots Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(tourSlides.size) { index ->
                        val active = index == tourPagerState.currentPage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(6.dp)
                                .width(if (active) 22.dp else 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (active) primaryAccent else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tourPagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    tourPagerState.animateScrollToPage(tourPagerState.currentPage - 1)
                                }
                            },
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous", fontFamily = buttonFont)
                        }
                    } else if (!tourOnlyMode) {
                        OutlinedButton(
                            onClick = onSkip,
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Skip Setup", fontFamily = buttonFont)
                        }
                    }

                    val isLastSlide = tourPagerState.currentPage == tourSlides.lastIndex
                    Button(
                        onClick = {
                            if (!isLastSlide) {
                                coroutineScope.launch {
                                    tourPagerState.animateScrollToPage(tourPagerState.currentPage + 1)
                                }
                            } else if (tourOnlyMode) {
                                onTourReplayFinish()
                            } else {
                                wizardStage = 1
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Text(
                            text = when {
                                !isLastSlide -> if (isNothing) "NEXT SLIDE" else "Next"
                                tourOnlyMode -> if (isNothing) "DONE" else "Finish Tour"
                                else -> if (isNothing) "START SETUP" else "Start Setup"
                            },
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // STAGE B: 4-Step Guided Setup Wizard
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNothing) "GUIDED SETUP // 0$wizardStage OF 04" else "Guided Setup • Step $wizardStage of 4",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent
                    )
                    TextButton(onClick = onSkip) {
                        Text("Use Defaults", fontFamily = buttonFont)
                    }
                }

                // 4-step progress strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..4).forEach { step ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (step <= wizardStage) primaryAccent else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                when (wizardStage) {
                    1 -> {
                        Text(
                            text = "Style, Currency & Pay Cycle",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Preview themes live and match Expenseless to your monthly pay schedule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OnboardingThemeChoiceCard(
                                emoji = "☀️",
                                title = "Warm & Playful (Light)",
                                subtitle = "Soft cream canvas, coral accents & clean depth",
                                badgeText = "DEFAULT",
                                badgeColor = WarmEmerald,
                                swatchColors = listOf(Color(0xFFFF6B6B), Color(0xFFFFB347)),
                                swatchBorderColor = null,
                                isSelected = currentThemeStyle == "WARM_LIGHT",
                                isNothing = isNothing,
                                cardCorner = cardCorner,
                                primaryAccent = primaryAccent,
                                onClick = { onPreviewThemeStyle("WARM_LIGHT") }
                            )
                            OnboardingThemeChoiceCard(
                                emoji = "🌙",
                                title = "Warm & Playful (Cozy Dark)",
                                subtitle = "Deep plum slate with warm sunset tones",
                                badgeText = null,
                                badgeColor = WarmEmerald,
                                swatchColors = listOf(Color(0xFF2D2640), Color(0xFFE85D75)),
                                swatchBorderColor = null,
                                isSelected = currentThemeStyle == "WARM_DARK",
                                isNothing = isNothing,
                                cardCorner = cardCorner,
                                primaryAccent = primaryAccent,
                                onClick = { onPreviewThemeStyle("WARM_DARK") }
                            )
                            OnboardingThemeChoiceCard(
                                emoji = "⚡",
                                title = "Nothing OS (Minimalist Dark)",
                                subtitle = "Pure OLED black with red accents & monospace type",
                                badgeText = null,
                                badgeColor = NothingRed,
                                swatchColors = listOf(Color(0xFF000000), NothingRed),
                                swatchBorderColor = Color(0xFF333333),
                                isSelected = currentThemeStyle == "NOTHING",
                                isNothing = isNothing,
                                cardCorner = cardCorner,
                                primaryAccent = primaryAccent,
                                onClick = { onPreviewThemeStyle("NOTHING") }
                            )
                        }

                        Text(
                            text = "Primary Currency",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CurrencyFormatConfig.supportedCurrencies.forEach { symbol ->
                                val selected = selectedCurrency == symbol
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCurrency = symbol },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(symbol, fontWeight = FontWeight.Bold) },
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = startDayText,
                                onValueChange = { startDayText = it },
                                label = { Text("Cycle Day (1–28)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(buttonCorner),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = budgetText,
                                onValueChange = { budgetText = it },
                                label = { Text("Monthly Budget ($selectedCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(buttonCorner),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    2 -> {
                        Text(
                            text = "Starter Template & Accounts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Choose a clean neutral starter or an optional regional pack, and customize your checking name.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(cardCorner),
                                color = if (starterTemplateId == "neutral") primaryAccent.copy(alpha = 0.08f) else Color.Transparent,
                                border = BorderStroke(
                                    if (starterTemplateId == "neutral") 1.5.dp else 1.dp,
                                    if (starterTemplateId == "neutral") primaryAccent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        starterTemplateId = "neutral"
                                        if (checkingNameDraft == "SG Checking") checkingNameDraft = "Main Checking"
                                        if (startDayText == "26") startDayText = "1"
                                        if (budgetText == "2200") budgetText = "2000"
                                        selectedCardDrafts.clear()
                                        selectedCardDrafts.add(
                                            OnboardingCardDraft("Debit Card", "IMMEDIATE", "DEBIT", 31, 1, "#1E293B")
                                        )
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Clean Neutral Starter (Recommended)", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Main Checking + Debit Card, cycle day 1. Zero pre-filled regional banks.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(cardCorner),
                                color = if (starterTemplateId == "french_pack") primaryAccent.copy(alpha = 0.08f) else Color.Transparent,
                                border = BorderStroke(
                                    if (starterTemplateId == "french_pack") 1.5.dp else 1.dp,
                                    if (starterTemplateId == "french_pack") primaryAccent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        starterTemplateId = "french_pack"
                                        if (checkingNameDraft == "Main Checking") checkingNameDraft = "SG Checking"
                                        if (savingsNameDraft.isBlank()) savingsNameDraft = "Livret A"
                                        if (startDayText == "1") startDayText = "26"
                                        if (budgetText == "2000") budgetText = "2200"
                                        selectedCardDrafts.clear()
                                        selectedCardDrafts.addAll(
                                            listOf(
                                                OnboardingCardDraft("AMEX", "DEFERRED_MONTHLY", "CREDIT", 25, 2, "#006FCF"),
                                                OnboardingCardDraft("SG", "IMMEDIATE", "DEBIT", 25, 2, "#1E293B"),
                                                OnboardingCardDraft("Edenred", "RINGFENCED", "MEAL_VOUCHER", 31, 31, "#FF5A5F"),
                                                OnboardingCardDraft("Revolut", "IMMEDIATE", "DEBIT", 31, 2, "#3B82F6")
                                            )
                                        )
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("French Bank & Voucher Pack (Optional)", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "SG Checking, Livret A (22,950 € cap / 2.4%), Edenred, AMEX & Revolut, cycle day 26.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = checkingNameDraft,
                                onValueChange = { checkingNameDraft = it },
                                label = { Text("Primary Checking Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = checkingBalanceDraft,
                                onValueChange = { checkingBalanceDraft = it },
                                label = { Text("Balance ($selectedCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(0.9f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = savingsNameDraft,
                                onValueChange = { savingsNameDraft = it },
                                label = { Text("Savings Vault (Optional)") },
                                placeholder = { Text("e.g., High-Yield Savings") },
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = savingsBalanceDraft,
                                onValueChange = { savingsBalanceDraft = it },
                                label = { Text("Balance ($selectedCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }

                    3 -> {
                        Text(
                            text = "Payment Cards",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pick preset cards or add your own. Cards link cleanly to your Checking account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickPresetCards.forEach { preset ->
                                val isAdded = selectedCardDrafts.any {
                                    it.name.equals(preset.name, ignoreCase = true)
                                }
                                FilterChip(
                                    selected = isAdded,
                                    onClick = {
                                        if (isAdded) {
                                            selectedCardDrafts.removeAll { it.name.equals(preset.name, ignoreCase = true) }
                                        } else {
                                            selectedCardDrafts.add(preset)
                                        }
                                    },
                                    leadingIcon = if (isAdded) {
                                        { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(preset.name, fontWeight = FontWeight.SemiBold) },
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
                                value = customCardNameDraft,
                                onValueChange = { customCardNameDraft = it },
                                label = { Text("Custom Card Name") },
                                placeholder = { Text("e.g., Chase Sapphire, Monzo") },
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val clean = customCardNameDraft.trim()
                                    if (clean.isNotEmpty() && selectedCardDrafts.none { it.name.equals(clean, ignoreCase = true) }) {
                                        selectedCardDrafts.add(
                                            OnboardingCardDraft(
                                                name = clean,
                                                settlementMode = if (customCardDeferred) "DEFERRED_MONTHLY" else "IMMEDIATE",
                                                type = if (customCardDeferred) "CREDIT" else "DEBIT",
                                                billingCutoffDay = if (customCardDeferred) 25 else 31,
                                                debitDayOfMonth = if (customCardDeferred) 2 else 1
                                            )
                                        )
                                        customCardNameDraft = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryAccent, contentColor = Color.White),
                                shape = RoundedCornerShape(buttonCorner)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(18.dp))
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !customCardDeferred,
                                onClick = { customCardDeferred = false },
                                label = { Text("Immediate Debit") }
                            )
                            FilterChip(
                                selected = customCardDeferred,
                                onClick = { customCardDeferred = true },
                                label = { Text("Deferred Monthly Credit") }
                            )
                        }

                        if (selectedCardDrafts.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Selected (${selectedCardDrafts.size}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                selectedCardDrafts.forEach { card ->
                                    Text(
                                        text = "• ${card.name} (${card.settlementMode.lowercase(Locale.ROOT).replace('_', ' ')})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    4 -> {
                        Text(
                            text = "Recurring Income & Launch",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Optionally add your primary paycheck (or skip and add later from Setup Hub), then pick how to start.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = firstIncomeTitleDraft,
                            onValueChange = { firstIncomeTitleDraft = it },
                            label = { Text("First Recurring Income (Optional)") },
                            placeholder = { Text("e.g., Monthly Salary") },
                            singleLine = true,
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = firstIncomeAmountDraft,
                                onValueChange = { firstIncomeAmountDraft = it },
                                label = { Text("Amount ($selectedCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = firstIncomeDayDraft,
                                onValueChange = { firstIncomeDayDraft = it },
                                label = { Text("Pay Day (1–28)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(0.9f)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Surface(
                            shape = RoundedCornerShape(cardCorner),
                            color = if (!loadSampleData) primaryAccent.copy(alpha = 0.08f) else Color.Transparent,
                            border = BorderStroke(
                                if (!loadSampleData) 1.5.dp else 1.dp,
                                if (!loadSampleData) primaryAccent else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { loadSampleData = false }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Start Fresh (Clean Slate)", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Launch with your customized accounts, cards & empty ledger.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(cardCorner),
                            color = if (loadSampleData) primaryAccent.copy(alpha = 0.08f) else Color.Transparent,
                            border = BorderStroke(
                                if (loadSampleData) 1.5.dp else 1.dp,
                                if (loadSampleData) primaryAccent else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { loadSampleData = true }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Explore with Generic Demo Data", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Pre-fill sample Main Checking, Savings Vault, subscriptions & trips to test every tab right away.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Local-First Privacy Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarmEmerald.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, WarmEmerald.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = WarmEmerald, modifier = Modifier.size(16.dp))
                        Text(
                            text = "100% private & offline-first. No bank credentials or telemetry.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { wizardStage = (wizardStage - 1).coerceAtLeast(0) },
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (wizardStage == 1) "Back to Tour" else "Back",
                            fontFamily = buttonFont
                        )
                    }

                    Button(
                        onClick = {
                            if (wizardStage < 4) {
                                wizardStage += 1
                            } else {
                                val parsedStartDay = (startDayText.toIntOrNull() ?: initialStartDay).coerceIn(1, 28)
                                val parsedBudget = (budgetText.replace(",", ".").toDoubleOrNull() ?: initialBudget).coerceAtLeast(100.0)
                                val parsedCheckingBal = checkingBalanceDraft.replace(",", ".").toDoubleOrNull() ?: 0.0
                                val parsedSavingsBal = savingsBalanceDraft.replace(",", ".").toDoubleOrNull() ?: 0.0
                                val parsedIncomeAmt = firstIncomeAmountDraft.replace(",", ".").toDoubleOrNull() ?: 0.0
                                val parsedIncomeDay = (firstIncomeDayDraft.toIntOrNull() ?: parsedStartDay).coerceIn(1, 28)
                                onComplete(
                                    selectedCurrency,
                                    parsedStartDay,
                                    parsedBudget,
                                    starterTemplateId,
                                    checkingNameDraft,
                                    parsedCheckingBal,
                                    savingsNameDraft,
                                    parsedSavingsBal,
                                    selectedCardDrafts.toList(),
                                    firstIncomeTitleDraft,
                                    parsedIncomeAmt,
                                    parsedIncomeDay,
                                    loadSampleData,
                                    currentThemeStyle
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Text(
                            text = if (wizardStage < 4) {
                                if (isNothing) "CONTINUE" else "Continue"
                            } else {
                                if (isNothing) "FINISH SETUP" else "Finish Setup"
                            },
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
