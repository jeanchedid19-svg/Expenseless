package com.expenseless.app.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.FrenchPayrollOcrExtractor
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.SalaryProfileEntity
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.FrenchPayrollDocumentParser
import com.expenseless.app.domain.FrenchSalaryTaxCalculator
import com.expenseless.app.domain.ParsedPayslip
import com.expenseless.app.domain.ParsedTaxNotice
import com.expenseless.app.domain.PayrollAutofillResult
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

private const val TAB_SALARY_TAX = 0
private const val TAB_ALL_INCOMES = 1

/**
 * Unified **Income Hub** consolidating:
 * - **Tab 1 (`Salary & Tax`)**: Single source of truth for salary (Simple Net OR Detailed FR Gross-to-Net & Tax + optional on-device OCR for up to 3 payslips & 1 avis d'impôt).
 * - **Tab 2 (`All Incomes & Buffer`)**: Vouchers (*Tickets Resto*), rent income, expected bonuses, other recurring inflows, safety buffer, and linked salary shortcut back to Tab 1.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IncomeHubSheet(
    incomeSources: List<IncomeSourceEntity>,
    accounts: List<AccountEntity>,
    cards: List<CardEntity>,
    initialSafetyBuffer: Double,
    currencySymbol: String,
    onSaveSafetyBuffer: (Double) -> Unit,
    onSyncSalaryToIncome: (netMonthly: Double, payDayOfMonth: Int, targetAccountId: String?) -> Unit,
    onAddIncomeSource: (
        title: String,
        monthlyAmount: Double,
        payDayOfMonth: Int,
        targetAccountId: String?,
        incomeKind: String
    ) -> Unit,
    onToggleIncomeActive: (IncomeSourceEntity) -> Unit,
    onDeleteIncomeSource: (IncomeSourceEntity) -> Unit,
    onProfileSaved: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { AppDatabase.getInstance(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val cardCorner = if (isNothing) 10.dp else 16.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.Default
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    var activeTab by remember { mutableIntStateOf(TAB_SALARY_TAX) }

    // --- Salary & French Tax Profile state ---
    var loaded by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(SalaryProfileEntity.MODE_SIMPLE_NET) }
    var simpleNetText by remember { mutableStateOf("") }
    var payDayText by remember { mutableStateOf("28") }
    var linkedSalarySourceId by remember { mutableStateOf<String?>(null) }
    var salaryTargetAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.type == "CHECKING" }?.id ?: accounts.firstOrNull()?.id)
    }

    var annualGrossText by remember { mutableStateOf("") }
    var employmentStatus by remember { mutableStateOf(SalaryProfileEntity.STATUS_CADRE) }
    var monthsPaid by remember { mutableIntStateOf(12) }
    var annualBonusText by remember { mutableStateOf("") }
    var customSocialRateText by remember { mutableStateOf("") }

    var mutuelleText by remember { mutableStateOf("") }
    var titresRestoText by remember { mutableStateOf("") }
    var transportText by remember { mutableStateOf("") }
    var netImposableOverrideText by remember { mutableStateOf("") }

    var useAutoPas by remember { mutableStateOf(true) }
    var pasRateText by remember { mutableStateOf("") }
    var taxPartsText by remember { mutableStateOf("1.0") }
    var isCouple by remember { mutableStateOf(false) }

    var useFraisReels by remember { mutableStateOf(false) }
    var manualFraisReelsText by remember { mutableStateOf("") }
    var perText by remember { mutableStateOf("") }
    var dons66Text by remember { mutableStateOf("") }
    var dons75Text by remember { mutableStateOf("") }
    var emploiDomicileText by remember { mutableStateOf("") }
    var fraisGardeText by remember { mutableStateOf("") }
    var pinelText by remember { mutableStateOf("") }
    var otherReductionText by remember { mutableStateOf("") }
    var otherCreditText by remember { mutableStateOf("") }

    var importedPayslipCount by remember { mutableIntStateOf(0) }
    var importedTaxNoticeYear by remember { mutableStateOf<Int?>(null) }
    var lastImportEpochMs by remember { mutableStateOf<Long?>(null) }
    var annualMileageEur by remember { mutableDoubleStateOf(0.0) }

    var expandComp by remember { mutableStateOf(true) }
    var expandPerks by remember { mutableStateOf(false) }
    var expandPas by remember { mutableStateOf(true) }
    var expandDefisc by remember { mutableStateOf(false) }

    var parsedPayslips by remember { mutableStateOf<List<ParsedPayslip>>(emptyList()) }
    var parsedTaxNotice by remember { mutableStateOf<ParsedTaxNotice?>(null) }
    var isParsingDocs by remember { mutableStateOf(false) }
    var docStatusMessage by remember { mutableStateOf<String?>(null) }

    // --- Other Recurring Incomes & Safety Buffer state ---
    var bufferText by remember(initialSafetyBuffer) {
        mutableStateOf(String.format(Locale.US, "%.0f", initialSafetyBuffer))
    }
    var newTitle by remember { mutableStateOf("") }
    var newAmountText by remember { mutableStateOf("") }
    var newPayDayText by remember { mutableStateOf("26") }
    var selectedIncomeAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.type == "CHECKING" }?.id ?: accounts.firstOrNull()?.id)
    }
    var selectedIncomeKind by remember { mutableStateOf("FIXED") }

    LaunchedEffect(Unit) {
        val currentYear = LocalDate.now().year
        annualMileageEur = db.mileageDao().getByFiscalYear(currentYear).sumOf { it.calculatedAmountEur }
        val existing = db.salaryProfileDao().getProfileOnce()
        if (existing != null) {
            mode = existing.mode
            simpleNetText = existing.simpleNetMonthly.formatBlankIfZero()
            payDayText = existing.simplePayDayOfMonth.toString()
            linkedSalarySourceId = existing.linkedIncomeSourceId
            annualGrossText = existing.annualGrossSalary.formatBlankIfZero()
            employmentStatus = existing.employmentStatus
            monthsPaid = existing.monthsPaidPerYear.coerceIn(12, 13)
            annualBonusText = existing.annualBonusGross.formatBlankIfZero()
            customSocialRateText = existing.customSocialRatePercent?.let { formatNum(it) }.orEmpty()
            mutuelleText = existing.monthlyMutuelleEmployee.formatBlankIfZero()
            titresRestoText = existing.monthlyTitresRestoEmployee.formatBlankIfZero()
            transportText = existing.monthlyTransportReimbursed.formatBlankIfZero()
            netImposableOverrideText = existing.manualNetImposableMonthlyOverride?.let { formatNum(it) }.orEmpty()
            useAutoPas = existing.useAutomaticPasEstimate
            pasRateText = existing.pasRatePercent.formatBlankIfZero()
            taxPartsText = formatNum(existing.taxParts)
            isCouple = existing.isCoupleDeclaration
            useFraisReels = existing.useFraisReels
            manualFraisReelsText = existing.manualFraisReelsAnnual.formatBlankIfZero()
            perText = existing.perAnnualContribution.formatBlankIfZero()
            dons66Text = existing.dons66Annual.formatBlankIfZero()
            dons75Text = existing.dons75Annual.formatBlankIfZero()
            emploiDomicileText = existing.emploiDomicileAnnual.formatBlankIfZero()
            fraisGardeText = existing.fraisGardeAnnual.formatBlankIfZero()
            pinelText = existing.pinelAnnualReduction.formatBlankIfZero()
            otherReductionText = existing.otherTaxReductionAnnual.formatBlankIfZero()
            otherCreditText = existing.otherTaxCreditAnnual.formatBlankIfZero()
            importedPayslipCount = existing.importedPayslipCount
            importedTaxNoticeYear = existing.importedTaxNoticeYear
            lastImportEpochMs = existing.lastDocumentImportEpochMs
            // Pre-select deposit account from linked salary income source if present
            val linkedSrc = existing.linkedIncomeSourceId?.let { id -> incomeSources.firstOrNull { it.id == id } }
            if (linkedSrc?.targetAccountId != null) {
                salaryTargetAccountId = linkedSrc.targetAccountId
            }
        }
        loaded = true
    }

    val payslipsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isParsingDocs = true
            docStatusMessage = "Scanning ${uris.take(3).size} payslip(s) on-device..."
            val extracted = FrenchPayrollOcrExtractor.extractPayslips(context, uris.take(3))
            parsedPayslips = extracted
            val validCount = extracted.count { it.hasAnyValue }
            docStatusMessage = if (validCount > 0) {
                "Extracted fields from $validCount / ${extracted.size} payslip(s). Tap Apply below."
            } else {
                "Could not detect clear payslip figures. Try a sharper PDF or photo."
            }
            isParsingDocs = false
        }
    }

    val taxNoticeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isParsingDocs = true
            docStatusMessage = "Scanning tax notice on-device..."
            val extracted = FrenchPayrollOcrExtractor.extractTaxNotice(context, uri)
            parsedTaxNotice = extracted
            docStatusMessage = if (extracted.hasAnyValue) {
                "Tax notice parsed${extracted.taxYear?.let { " ($it)" }.orEmpty()}. Tap Apply below."
            } else {
                "Could not detect tax notice totals. Try uploading the first page PDF/photo."
            }
            isParsingDocs = false
        }
    }

    val currentProfile = SalaryProfileEntity(
        id = 1,
        mode = mode,
        simpleNetMonthly = simpleNetText.toParsedDouble() ?: 0.0,
        simplePayDayOfMonth = (payDayText.toIntOrNull() ?: 28).coerceIn(1, 28),
        annualGrossSalary = annualGrossText.toParsedDouble() ?: 0.0,
        employmentStatus = employmentStatus,
        monthsPaidPerYear = monthsPaid,
        annualBonusGross = annualBonusText.toParsedDouble() ?: 0.0,
        customSocialRatePercent = customSocialRateText.toParsedDouble(),
        monthlyMutuelleEmployee = mutuelleText.toParsedDouble() ?: 0.0,
        monthlyTitresRestoEmployee = titresRestoText.toParsedDouble() ?: 0.0,
        monthlyTransportReimbursed = transportText.toParsedDouble() ?: 0.0,
        pasRatePercent = pasRateText.toParsedDouble() ?: 0.0,
        useAutomaticPasEstimate = useAutoPas,
        taxParts = (taxPartsText.toParsedDouble() ?: 1.0).coerceAtLeast(1.0),
        isCoupleDeclaration = isCouple,
        useFraisReels = useFraisReels,
        manualFraisReelsAnnual = manualFraisReelsText.toParsedDouble() ?: 0.0,
        perAnnualContribution = perText.toParsedDouble() ?: 0.0,
        dons66Annual = dons66Text.toParsedDouble() ?: 0.0,
        dons75Annual = dons75Text.toParsedDouble() ?: 0.0,
        emploiDomicileAnnual = emploiDomicileText.toParsedDouble() ?: 0.0,
        fraisGardeAnnual = fraisGardeText.toParsedDouble() ?: 0.0,
        pinelAnnualReduction = pinelText.toParsedDouble() ?: 0.0,
        otherTaxReductionAnnual = otherReductionText.toParsedDouble() ?: 0.0,
        otherTaxCreditAnnual = otherCreditText.toParsedDouble() ?: 0.0,
        manualNetImposableMonthlyOverride = netImposableOverrideText.toParsedDouble(),
        importedPayslipCount = importedPayslipCount,
        importedTaxNoticeYear = importedTaxNoticeYear,
        lastDocumentImportEpochMs = lastImportEpochMs,
        linkedIncomeSourceId = linkedSalarySourceId,
        updatedAtEpochMs = System.currentTimeMillis()
    )

    val summary = remember(currentProfile, annualMileageEur) {
        FrenchSalaryTaxCalculator.compute(currentProfile, annualMileageEur)
    }

    val autofillPreview: PayrollAutofillResult? = remember(parsedPayslips, parsedTaxNotice, monthsPaid) {
        if (parsedPayslips.isEmpty() && parsedTaxNotice == null) null
        else FrenchPayrollDocumentParser.mergeDocuments(parsedPayslips, parsedTaxNotice, monthsPaid)
    }

    fun applyAutofill(result: PayrollAutofillResult) {
        mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX
        result.estimatedAnnualGross?.let { annualGrossText = formatNum(it) }
        result.employmentStatusHint?.let { employmentStatus = it }
        result.averageNetImposable?.let { netImposableOverrideText = formatNum(it) }
        result.averageMutuelle?.let { mutuelleText = formatNum(it) }
        result.averageTitresResto?.let { titresRestoText = formatNum(it) }
        result.averageTransportReimbursed?.let { transportText = formatNum(it) }
        result.pasRatePercent?.let {
            pasRateText = formatNum(it)
            useAutoPas = false
        }
        result.taxParts?.let { taxPartsText = formatNum(it) }
        result.isCoupleHint?.let { isCouple = it }
        if (result.payslipCount > 0) importedPayslipCount = result.payslipCount
        if (result.taxYear != null) importedTaxNoticeYear = result.taxYear
        lastImportEpochMs = System.currentTimeMillis()
        docStatusMessage = "Applied extracted fields — review figures before saving."
    }

    fun saveAndSyncSalary() {
        scope.launch {
            db.salaryProfileDao().upsertProfile(currentProfile)
            if (summary.monthlyNetAPayer > 0.0) {
                onSyncSalaryToIncome(
                    summary.monthlyNetAPayer,
                    currentProfile.simplePayDayOfMonth,
                    salaryTargetAccountId
                )
            } else {
                onProfileSaved("Salary profile draft saved")
            }
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = if (isNothing) 20.dp else 28.dp,
            topEnd = if (isNothing) 20.dp else 28.dp
        ),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = accent
                    )
                    Column {
                        Text(
                            text = if (isNothing) "INCOME HUB" else "Income Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Salary, vouchers, rent, bonuses & French tax",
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

            // Primary 2-tab switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == TAB_SALARY_TAX,
                    onClick = { activeTab = TAB_SALARY_TAX },
                    label = {
                        Text(
                            if (isNothing) "SALARY & TAX" else "Salary & Tax",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.16f),
                        selectedLabelColor = accent
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = activeTab == TAB_ALL_INCOMES,
                    onClick = { activeTab = TAB_ALL_INCOMES },
                    label = {
                        Text(
                            if (isNothing) "ALL INCOMES (${incomeSources.size})" else "All Incomes (${incomeSources.size})",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.16f),
                        selectedLabelColor = accent
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == TAB_SALARY_TAX) {
                // Salary sub-mode toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = mode == SalaryProfileEntity.MODE_SIMPLE_NET,
                        onClick = { mode = SalaryProfileEntity.MODE_SIMPLE_NET },
                        label = { Text(if (isNothing) "SIMPLE NET" else "Simple Net") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mode == SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                        onClick = { mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX },
                        label = { Text(if (isNothing) "DETAILED FR & TAX" else "Detailed FR & Tax") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (!loaded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (mode == SalaryProfileEntity.MODE_SIMPLE_NET) {
                            Card(
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Single source of truth for your salary: enter your expected monthly net (adjust it anytime once paid). Add vouchers, rent, or bonuses under All Incomes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IncomeNumberField(
                                        label = "Monthly Net Salary ($currencySymbol)",
                                        value = simpleNetText,
                                        onValueChange = { simpleNetText = it },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    IncomeNumberField(
                                        label = "Typical Payday (1–28)",
                                        value = payDayText,
                                        onValueChange = { payDayText = it.filter(Char::isDigit).take(2) },
                                        isInteger = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            // Hero Summary Card
                            Card(
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(
                                    containerColor = accent.copy(alpha = if (isNothing) 0.14f else 0.10f)
                                ),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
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
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column {
                                            Text(
                                                text = if (isNothing) "EST. MONTHLY NET À PAYER" else "Est. Monthly Net à Payer",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = titleFont,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = formatMaskedAmount(summary.monthlyNetAPayer, currencySymbol),
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontFamily = titleFont,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = "TMI ${summary.marginalTaxRatePercent}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = accent.copy(alpha = 0.2f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        IncomeMetricMini("Net avant impôt", formatMaskedAmount(summary.monthlyNetBeforeTax, currencySymbol))
                                        IncomeMetricMini("PAS (${formatNum(summary.appliedPasRatePercent)}%)", formatMaskedAmount(summary.monthlyPasWithheld, currencySymbol))
                                        IncomeMetricMini("Est. Annual IR", formatMaskedAmount(summary.annualIncomeTaxNet, currencySymbol))
                                    }

                                    val septLabel = when {
                                        summary.estimatedSeptemberBalance > 1.0 ->
                                            "Sept. balance to pay: ${formatMaskedAmount(summary.estimatedSeptemberBalance, currencySymbol)}"
                                        summary.estimatedSeptemberBalance < -1.0 ->
                                            "Sept. est. refund: ${formatMaskedAmount(-summary.estimatedSeptemberBalance, currencySymbol)}"
                                        else -> "PAS closely aligned with est. annual IR"
                                    }
                                    val septColor = when {
                                        summary.estimatedSeptemberBalance > 1.0 -> WarmAmber
                                        summary.estimatedSeptemberBalance < -1.0 -> WarmEmerald
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = septColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = septLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = septColor,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            // Optional Document Auto-Fill Card
                            Card(
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = if (isNothing) "AUTO-FILL FROM DOCUMENTS" else "Auto-Fill from Documents (Optional)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = WarmEmerald, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "Processed 100% on-device via OCR — raw PDFs/images are never stored.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { payslipsLauncher.launch(arrayOf("application/pdf", "image/*")) },
                                            enabled = !isParsingDocs,
                                            shape = RoundedCornerShape(buttonCorner),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Payslips (≤3)", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { taxNoticeLauncher.launch(arrayOf("application/pdf", "image/*")) },
                                            enabled = !isParsingDocs,
                                            shape = RoundedCornerShape(buttonCorner),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Avis d'impôt", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }

                                    if (isParsingDocs) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                                            Text(docStatusMessage ?: "Analyzing...", style = MaterialTheme.typography.bodySmall)
                                        }
                                    } else if (docStatusMessage != null) {
                                        Text(
                                            text = docStatusMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (autofillPreview != null && autofillPreview.extractedFieldsSummary.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            autofillPreview.extractedFieldsSummary.forEach { label ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = accent.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = accent,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { applyAutofill(autofillPreview) },
                                            shape = RoundedCornerShape(buttonCorner),
                                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Apply Extracted Figures")
                                        }
                                    } else if (importedPayslipCount > 0 || importedTaxNoticeYear != null) {
                                        Text(
                                            text = "Last import: $importedPayslipCount payslip(s)" +
                                                (importedTaxNoticeYear?.let { " • Avis $it" }.orEmpty()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmEmerald
                                        )
                                    }
                                }
                            }

                            // Section 1: Compensation & Status
                            IncomeCollapsibleSection(
                                title = if (isNothing) "1. COMPENSATION & STATUS" else "1. Compensation & Status",
                                expanded = expandComp,
                                onToggle = { expandComp = !expandComp },
                                cardCorner = cardCorner,
                                titleFont = titleFont
                            ) {
                                IncomeNumberField(
                                    label = "Annual Gross Salary ($currencySymbol)",
                                    value = annualGrossText,
                                    onValueChange = { annualGrossText = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Employment Status",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        SalaryProfileEntity.STATUS_CADRE to "Cadre (~25%)",
                                        SalaryProfileEntity.STATUS_NON_CADRE to "Non-Cadre (~22%)",
                                        SalaryProfileEntity.STATUS_FONCTION_PUBLIQUE to "Public (~17%)"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = employmentStatus == key,
                                            onClick = { employmentStatus = key },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = monthsPaid == 12,
                                        onClick = { monthsPaid = 12 },
                                        label = { Text("12 months") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = monthsPaid == 13,
                                        onClick = { monthsPaid = 13 },
                                        label = { Text("13 months") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(
                                        label = "Annual Bonus Gross",
                                        value = annualBonusText,
                                        onValueChange = { annualBonusText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IncomeNumberField(
                                        label = "Social Rate % (opt.)",
                                        value = customSocialRateText,
                                        onValueChange = { customSocialRateText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                IncomeNumberField(
                                    label = "Payday of Month (1–28)",
                                    value = payDayText,
                                    onValueChange = { payDayText = it.filter(Char::isDigit).take(2) },
                                    isInteger = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Section 2: Payslip Deductions & Perks
                            IncomeCollapsibleSection(
                                title = if (isNothing) "2. DEDUCTIONS & PERKS" else "2. Payslip Deductions & Perks",
                                expanded = expandPerks,
                                onToggle = { expandPerks = !expandPerks },
                                cardCorner = cardCorner,
                                titleFont = titleFont
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(
                                        label = "Mutuelle /mo",
                                        value = mutuelleText,
                                        onValueChange = { mutuelleText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IncomeNumberField(
                                        label = "Titres-Resto /mo",
                                        value = titresRestoText,
                                        onValueChange = { titresRestoText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(
                                        label = "Navigo Reimb. /mo",
                                        value = transportText,
                                        onValueChange = { transportText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IncomeNumberField(
                                        label = "Net Imp. /mo (opt.)",
                                        value = netImposableOverrideText,
                                        onValueChange = { netImposableOverrideText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Section 3: PAS & Household
                            IncomeCollapsibleSection(
                                title = if (isNothing) "3. PAS & HOUSEHOLD" else "3. PAS & Household",
                                expanded = expandPas,
                                onToggle = { expandPas = !expandPas },
                                cardCorner = cardCorner,
                                titleFont = titleFont
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-estimate PAS rate", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            "Uses estimated effective IR rate (${formatNum(summary.effectiveTaxRatePercent)}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = useAutoPas,
                                        onCheckedChange = { useAutoPas = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.4f))
                                    )
                                }
                                if (!useAutoPas) {
                                    IncomeNumberField(
                                        label = "PAS Rate (%)",
                                        value = pasRateText,
                                        onValueChange = { pasRateText = it },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IncomeNumberField(
                                        label = "Parts fiscales",
                                        value = taxPartsText,
                                        onValueChange = { taxPartsText = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                isCouple = !isCouple
                                                if (isCouple && (taxPartsText.toParsedDouble() ?: 1.0) < 2.0) {
                                                    taxPartsText = "2.0"
                                                }
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Text("Couple", style = MaterialTheme.typography.bodySmall)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = isCouple,
                                            onCheckedChange = {
                                                isCouple = it
                                                if (it && (taxPartsText.toParsedDouble() ?: 1.0) < 2.0) {
                                                    taxPartsText = "2.0"
                                                }
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.4f))
                                        )
                                    }
                                }
                            }

                            // Section 4: Défiscalisation & Frais Réels
                            IncomeCollapsibleSection(
                                title = if (isNothing) "4. DÉFISCALISATION & FRAIS RÉELS" else "4. Défiscalisation & Frais Réels",
                                expanded = expandDefisc,
                                onToggle = { expandDefisc = !expandDefisc },
                                cardCorner = cardCorner,
                                titleFont = titleFont
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Use Frais Réels (instead of 10%)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "Live Mileage YTD: ${formatMaskedAmount(annualMileageEur, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = useFraisReels,
                                        onCheckedChange = { useFraisReels = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.4f))
                                    )
                                }

                                val diff = summary.fraisReelsAdvantageEur
                                val badgeColor = if (diff > 0.0) WarmEmerald else WarmAmber
                                val badgeText = if (diff > 0.0) {
                                    "Frais réels deducts ${formatMaskedAmount(diff, currencySymbol)} more than 10% abattement"
                                } else {
                                    "10% abattement deducts ${formatMaskedAmount(-diff, currencySymbol)} more than frais réels"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }

                                IncomeNumberField(
                                    label = "Other Frais Réels /yr",
                                    value = manualFraisReelsText,
                                    onValueChange = { manualFraisReelsText = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(label = "PER /yr (deduct.)", value = perText, onValueChange = { perText = it }, modifier = Modifier.weight(1f))
                                    IncomeNumberField(label = "Pinel/Denorm. /yr", value = pinelText, onValueChange = { pinelText = it }, modifier = Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(label = "Dons 66% /yr", value = dons66Text, onValueChange = { dons66Text = it }, modifier = Modifier.weight(1f))
                                    IncomeNumberField(label = "Dons 75% /yr", value = dons75Text, onValueChange = { dons75Text = it }, modifier = Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(label = "Emploi dom. (50%)", value = emploiDomicileText, onValueChange = { emploiDomicileText = it }, modifier = Modifier.weight(1f))
                                    IncomeNumberField(label = "Frais garde (50%)", value = fraisGardeText, onValueChange = { fraisGardeText = it }, modifier = Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IncomeNumberField(label = "Other Reduction /yr", value = otherReductionText, onValueChange = { otherReductionText = it }, modifier = Modifier.weight(1f))
                                    IncomeNumberField(label = "Other Credit /yr", value = otherCreditText, onValueChange = { otherCreditText = it }, modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        // Deposit target account for salary
                        if (accounts.isNotEmpty()) {
                            Card(
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Salary Deposit Account",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        accounts.forEach { acc ->
                                            FilterChip(
                                                selected = salaryTargetAccountId == acc.id,
                                                onClick = { salaryTargetAccountId = acc.id },
                                                label = { Text(CashFlowForecastEngine.formatAccountLabelWithLinkedCards(acc, cards)) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = accent.copy(alpha = 0.16f)
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // Single Save & Sync button (one source of truth for salary)
                    Button(
                        onClick = { saveAndSyncSalary() },
                        shape = RoundedCornerShape(buttonCorner),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (summary.monthlyNetAPayer > 0.0) {
                                "Save & Sync Salary (${formatMaskedAmount(summary.monthlyNetAPayer, currencySymbol)}/mo)"
                            } else {
                                "Save Salary Draft"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // TAB 2: All Incomes & Buffer (vouchers, rent, bonuses, freelance, safety buffer)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick-add presets
                    Text(
                        text = if (isNothing) "QUICK-ADD INFLOW" else "Quick-Add Recurring Inflow",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("Vouchers (Ticket Resto)", "VARIABLE_RECURRING", true),
                            Triple("Rent Income", "FIXED", false),
                            Triple("Expected Bonus", "VARIABLE_RECURRING", false),
                            Triple("Freelance", "VARIABLE_RECURRING", false)
                        ).forEach { (presetTitle, presetKind, preferVoucherAccount) ->
                            FilterChip(
                                selected = newTitle == presetTitle,
                                onClick = {
                                    newTitle = presetTitle
                                    selectedIncomeKind = presetKind
                                    if (preferVoucherAccount) {
                                        accounts.firstOrNull {
                                            it.type == "VOUCHER" || it.name.contains("edenred", true) || it.name.contains("swile", true)
                                        }?.let { selectedIncomeAccountId = it.id }
                                    } else {
                                        accounts.firstOrNull { it.type == "CHECKING" }?.let {
                                            selectedIncomeAccountId = it.id
                                        }
                                    }
                                },
                                label = { Text(presetTitle, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Add non-salary inflow form
                    Card(
                        shape = RoundedCornerShape(cardCorner),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Configure your main salary in the Salary & Tax tab to avoid duplicates. Use this form for vouchers, rent, bonuses, and other inflows.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = newTitle,
                                onValueChange = { newTitle = it },
                                label = { Text("Income Label") },
                                placeholder = { Text("e.g., Ticket Resto, Rent, Bonus") },
                                singleLine = true,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = newAmountText,
                                    onValueChange = { newAmountText = it },
                                    label = { Text("Net Monthly ($currencySymbol)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = newPayDayText,
                                    onValueChange = { newPayDayText = it.filter(Char::isDigit).take(2) },
                                    label = { Text("Pay Day") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            if (accounts.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    accounts.forEach { acc ->
                                        FilterChip(
                                            selected = selectedIncomeAccountId == acc.id,
                                            onClick = { selectedIncomeAccountId = acc.id },
                                            label = { Text(CashFlowForecastEngine.formatAccountLabelWithLinkedCards(acc, cards)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = accent.copy(alpha = 0.16f)
                                            )
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedIncomeKind == "FIXED",
                                    onClick = { selectedIncomeKind = "FIXED" },
                                    label = { Text("Fixed (e.g. Rent)") }
                                )
                                FilterChip(
                                    selected = selectedIncomeKind == "VARIABLE_RECURRING",
                                    onClick = { selectedIncomeKind = "VARIABLE_RECURRING" },
                                    label = { Text("Variable (Vouchers/Bonus)") }
                                )
                            }
                            val parsedNewAmount = newAmountText.toParsedDouble() ?: 0.0
                            Button(
                                onClick = {
                                    val day = newPayDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: 26
                                    onAddIncomeSource(
                                        newTitle.trim(),
                                        parsedNewAmount,
                                        day,
                                        selectedIncomeAccountId,
                                        selectedIncomeKind
                                    )
                                    newTitle = ""
                                    newAmountText = ""
                                },
                                enabled = newTitle.isNotBlank() && parsedNewAmount > 0.0,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarmEmerald,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isNothing) "ADD INCOME SOURCE" else "Add Income Source",
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Existing configured inflows
                    if (incomeSources.isNotEmpty()) {
                        Text(
                            text = if (isNothing) "CONFIGURED INFLOWS (${incomeSources.size})" else "Configured Income Sources",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        incomeSources.forEach { source ->
                            val targetName = source.targetAccountId?.let { accountMap[it]?.name }
                            val kindLabel = if (source.incomeKind == "FIXED") "Fixed" else "Variable"
                            val isLinkedSalary = source.id == linkedSalarySourceId ||
                                source.title.contains("salary", true) ||
                                source.title.contains("salaire", true)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isLinkedSalary) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Switch(
                                        checked = source.isActive,
                                        onCheckedChange = { onToggleIncomeActive(source) }
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(enabled = isLinkedSalary) { activeTab = TAB_SALARY_TAX }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = source.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isLinkedSalary) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = accent.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "Salary & Tax",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = accent,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append("${CurrencyFormatConfig.format(source.monthlyAmount, currencySymbol)} • Day ${source.payDayOfMonth} • $kindLabel")
                                                if (targetName != null) append(" -> $targetName")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteIncomeSource(source) }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete ${source.title}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Safety Buffer Card
                    Text(
                        text = if (isNothing) "SAFETY BUFFER" else "Minimum Cash Cushion",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = bufferText,
                            onValueChange = { bufferText = it },
                            label = { Text("Safety Buffer ($currencySymbol)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val parsed = bufferText.toParsedDouble()
                                if (parsed != null && parsed >= 0.0) {
                                    onSaveSafetyBuffer(parsed)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text(
                                text = if (isNothing) "SAVE" else "Update",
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

@Composable
private fun IncomeCollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    cardCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun IncomeMetricMini(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun IncomeNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isInteger: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isInteger) KeyboardType.Number else KeyboardType.Decimal
        ),
        modifier = modifier
    )
}

private fun String.toParsedDouble(): Double? =
    trim().replace(" ", "").replace(',', '.').toDoubleOrNull()

private fun Double.formatBlankIfZero(): String =
    if (this == 0.0) "" else formatNum(this)

private fun formatNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
