package com.expenseless.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.MerchantSuggestion
import com.expenseless.app.data.RentalPropertyEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.TripClusterCalculator
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionSheet(
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    accounts: List<AccountEntity> = emptyList(),
    rentalProperties: List<RentalPropertyEntity> = emptyList(),
    merchantSuggestions: List<MerchantSuggestion>,
    existingTripTags: List<String> = emptyList(),
    editingTransaction: TransactionEntity? = null,
    initialPlace: String = "",
    initialAmount: Double? = null,
    initialCardId: String? = null,
    initialCategoryId: String? = null,
    initialComments: String = "",
    initialTripTag: String = "",
    initialStartInInstallmentMode: Boolean = false,
    autoStartVoice: Boolean = false,
    isDeepLinkPrefill: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (
        date: LocalDate,
        place: String,
        comments: String,
        amount: Double,
        cardId: String?,
        categoryId: String?,
        isInstallment: Boolean,
        installmentCount: Int,
        isAmountTotal: Boolean,
        autoScheduleFuture: Boolean,
        tripTag: String?,
        propertyId: String?
    ) -> Unit,
    onUpdateExisting: ((
        original: TransactionEntity,
        date: LocalDate,
        place: String,
        comments: String,
        amount: Double,
        cardId: String?,
        categoryId: String?,
        transactionStatus: String,
        tripTag: String?,
        propertyId: String?
    ) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT) }
    val currencySymbol = LocalCurrencySymbol.current
    val isEditMode = editingTransaction != null

    var place by remember(editingTransaction, initialPlace) {
        mutableStateOf(editingTransaction?.place ?: initialPlace)
    }
    var amountText by remember(editingTransaction, initialAmount) {
        mutableStateOf(
            when {
                editingTransaction != null -> String.format(Locale.US, "%.2f", abs(editingTransaction.amount))
                initialAmount != null && initialAmount > 0 -> String.format(Locale.US, "%.2f", initialAmount)
                else -> ""
            }
        )
    }
    var isNegativeSign by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.let { it.amount < 0.0 } ?: false)
    }
    var selectedDate by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.localDate ?: LocalDate.now())
    }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var comments by remember(editingTransaction, initialComments) {
        mutableStateOf(editingTransaction?.comments ?: initialComments)
    }
    var tripTagInput by remember(editingTransaction, initialTripTag) {
        mutableStateOf(editingTransaction?.tripTag ?: initialTripTag)
    }
    var selectedPropertyId by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.propertyId)
    }
    var editedStatus by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.transactionStatus ?: "CONFIRMED")
    }
    var selectedCardId by remember(editingTransaction, initialCardId, cards) {
        val targetCardId = editingTransaction?.cardId ?: initialCardId
        mutableStateOf(
            if (targetCardId != null && cards.any { it.id == targetCardId }) {
                targetCardId
            } else {
                cards.firstOrNull()?.id
            }
        )
    }
    var selectedCategoryId by remember(editingTransaction, initialCategoryId, categories) {
        val targetCatId = editingTransaction?.categoryId ?: initialCategoryId
        mutableStateOf(
            if (targetCatId != null && categories.any { it.id == targetCatId }) {
                targetCatId
            } else {
                categories.firstOrNull()?.id
            }
        )
    }

    // Phase 3: Pay in X (BNPL) Installment scheduler state
    var isInstallmentMode by remember(editingTransaction, initialStartInInstallmentMode) {
        mutableStateOf(!isEditMode && initialStartInInstallmentMode)
    }
    var installmentCount by remember { mutableIntStateOf(4) }
    var isAmountTotal by remember { mutableStateOf(true) }
    var autoScheduleFuture by remember { mutableStateOf(true) }

    val matchingSuggestions = remember(place, merchantSuggestions) {
        if (place.isBlank()) {
            merchantSuggestions.take(5)
        } else {
            merchantSuggestions.filter {
                it.place.contains(place.trim(), ignoreCase = true) &&
                    !it.place.equals(place.trim(), ignoreCase = true)
            }.take(4)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            var quickEntryText by remember { mutableStateOf("") }
            var showReceiptScanner by remember { mutableStateOf(false) }

            val voiceContext = androidx.compose.ui.platform.LocalContext.current
            val voiceScope = androidx.compose.runtime.rememberCoroutineScope()
            val geminiPrefs = remember(voiceContext) {
                voiceContext.getSharedPreferences("expenseless_preferences", android.content.Context.MODE_PRIVATE)
            }
            val voiceRecorder = remember(voiceContext) { com.expenseless.app.data.VoiceAudioRecorder(voiceContext) }
            var isRecordingGeminiVoice by remember { mutableStateOf(false) }
            var isParsingGeminiVoice by remember { mutableStateOf(false) }
            var voiceStatusHint by remember { mutableStateOf<String?>(null) }

            val audioPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    runCatching {
                        voiceRecorder.startRecording()
                        isRecordingGeminiVoice = true
                        voiceStatusHint = "Listening… tap mic again to parse"
                    }.onFailure {
                        voiceStatusHint = "Could not start microphone"
                    }
                } else {
                    voiceStatusHint = "Microphone permission required for Gemini Voice"
                }
            }

            val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val spoken = result.data
                    ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    quickEntryText = spoken
                    val parsed = com.expenseless.app.domain.NaturalLanguageExpenseParser.parse(
                        input = spoken,
                        cards = cards,
                        categories = categories
                    )
                    parsed.totalAmount?.let { amountText = String.format(java.util.Locale.US, "%.2f", it) }
                    if (parsed.place.isNotBlank()) place = parsed.place
                    parsed.categoryId?.let { selectedCategoryId = it }
                    (parsed.primaryCardId ?: parsed.legs.firstOrNull()?.cardId)?.let { selectedCardId = it }
                    parsed.dateEpochDay?.let { selectedDate = LocalDate.ofEpochDay(it) }
                    if (parsed.isNdf) isNegativeSign = true
                    if (!parsed.tripTag.isNullOrBlank()) tripTagInput = parsed.tripTag
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isEditMode -> "EDIT TRANSACTION"
                        isInstallmentMode -> "NEW INSTALLMENT PLAN"
                        else -> "NEW TRANSACTION"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (isDeepLinkPrefill && !isEditMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Prefilled from Shortcut / Routine",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val startVoiceFlow: () -> Unit = {
                val apiKey = geminiPrefs.getString(
                    com.expenseless.app.data.GeminiAdvisorService.PREF_GEMINI_API_KEY,
                    ""
                ).orEmpty().trim()
                val geminiVoiceEnabled = geminiPrefs.getBoolean(
                    com.expenseless.app.data.PreferencesKeys.GEMINI_VOICE_ENABLED,
                    true
                )
                if (apiKey.isNotBlank() && geminiVoiceEnabled) {
                    if (isRecordingGeminiVoice) {
                        isRecordingGeminiVoice = false
                        val audioFile = voiceRecorder.stopRecording()
                        if (audioFile != null) {
                            isParsingGeminiVoice = true
                            voiceStatusHint = "Gemini parsing audio…"
                            voiceScope.launch {
                                try {
                                    val modelId = geminiPrefs.getString(
                                        com.expenseless.app.data.GeminiAdvisorService.PREF_GEMINI_MODEL_ID,
                                        com.expenseless.app.data.GeminiAdvisorService.FAST_EXTRACTION_MODEL_ID
                                    ) ?: com.expenseless.app.data.GeminiAdvisorService.FAST_EXTRACTION_MODEL_ID
                                    val result = com.expenseless.app.data.GeminiAdvisorService.extractExpenseFromAudio(
                                        apiKey = apiKey,
                                        audioFile = audioFile,
                                        cardOptions = cards.map { it.id to it.name },
                                        categoryOptions = categories.map { it.id to it.name },
                                        modelId = modelId
                                    )
                                    result.onSuccess { items ->
                                        val first = items.firstOrNull()
                                        if (first != null) {
                                            amountText = String.format(java.util.Locale.US, "%.2f", first.amount)
                                            place = first.place
                                            first.categoryId?.let { selectedCategoryId = it }
                                            first.cardId?.let { selectedCardId = it }
                                            first.tripTag?.let { tripTagInput = it }
                                            if (first.isNdf && !comments.contains("#ndf", ignoreCase = true)) {
                                                comments = listOf(comments, "#ndf").filter { it.isNotBlank() }.joinToString(" ")
                                            }
                                            first.dateIso?.let { iso ->
                                                try {
                                                    selectedDate = java.time.LocalDate.parse(iso)
                                                } catch (_: Exception) {}
                                            }
                                            if (first.comments.isNotBlank()) comments = first.comments
                                            voiceStatusHint = if (items.size > 1) {
                                                "Gemini filled #1 of ${items.size} expenses"
                                            } else {
                                                "Gemini Helium filled expense"
                                            }
                                        } else {
                                            voiceStatusHint = "No expense detected in audio"
                                        }
                                    }.onFailure { err ->
                                        android.util.Log.e("ExpenselessVoice", "Gemini Voice failed", err)
                                        voiceStatusHint = err.message ?: "Gemini Voice failed"
                                    }
                                } finally {
                                    voiceRecorder.deleteTempFile(audioFile)
                                    isParsingGeminiVoice = false
                                }
                            }
                        } else {
                            voiceStatusHint = "Recording was empty"
                        }
                    } else {
                        val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
                            voiceContext,
                            android.Manifest.permission.RECORD_AUDIO
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            runCatching {
                                voiceRecorder.startRecording()
                                isRecordingGeminiVoice = true
                                voiceStatusHint = "Listening… tap mic again to parse"
                            }.onFailure {
                                voiceStatusHint = "Could not start microphone"
                            }
                        } else {
                            audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    }
                } else {
                    val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak expense (e.g. 15€ Lunch Edenred)")
                    }
                    try {
                        voiceLauncher.launch(intent)
                    } catch (_: Exception) {
                        voiceStatusHint = "Speech recognizer unavailable on device"
                    }
                }
            }

            var autoVoiceTriggered by remember { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(autoStartVoice) {
                if (autoStartVoice && !autoVoiceTriggered && !isEditMode) {
                    autoVoiceTriggered = true
                    startVoiceFlow()
                }
            }

            if (!isEditMode) {
                val liveParsed = remember(quickEntryText, cards, categories) {
                    if (quickEntryText.isBlank()) null
                    else com.expenseless.app.domain.NaturalLanguageExpenseParser.parse(
                        input = quickEntryText,
                        cards = cards,
                        categories = categories
                    )
                }
                OutlinedTextField(
                    value = quickEntryText,
                    onValueChange = { quickEntryText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    placeholder = { Text("Type, speak, or scan: e.g. 32€ Carrefour") },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = startVoiceFlow,
                                enabled = !isParsingGeminiVoice
                            ) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = if (isRecordingGeminiVoice) "Stop recording" else "Voice input",
                                    tint = if (isRecordingGeminiVoice) Color(0xFFE11D48) else androidx.compose.material3.LocalContentColor.current
                                )
                            }
                            IconButton(onClick = { showReceiptScanner = true }) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Scan receipt")
                            }
                        }
                    }
                )
                voiceStatusHint?.let { hint ->
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRecordingGeminiVoice) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }
                if (liveParsed != null && (liveParsed.totalAmount != null || liveParsed.place.isNotBlank())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = {
                                liveParsed.totalAmount?.let { amountText = String.format(java.util.Locale.US, "%.2f", it) }
                                if (liveParsed.place.isNotBlank()) place = liveParsed.place
                                liveParsed.categoryId?.let { selectedCategoryId = it }
                                (liveParsed.primaryCardId ?: liveParsed.legs.firstOrNull()?.cardId)?.let { selectedCardId = it }
                                liveParsed.dateEpochDay?.let { selectedDate = LocalDate.ofEpochDay(it) }
                                if (liveParsed.isNdf) isNegativeSign = true
                                if (!liveParsed.tripTag.isNullOrBlank()) tripTagInput = liveParsed.tripTag
                                quickEntryText = ""
                            },
                            label = {
                                val amtLabel = liveParsed.totalAmount?.let { String.format(java.util.Locale.US, "%.2f€", it) } ?: ""
                                val placeLabel = liveParsed.place
                                Text("Apply: $amtLabel $placeLabel".trim())
                            }
                        )
                    }
                }
            }

            if (showReceiptScanner) {
                com.expenseless.app.ui.sheets.ReceiptCaptureSheet(
                    onDismiss = { showReceiptScanner = false },
                    onApplyDraft = { draft, _ ->
                        draft.totalAmount?.let { amountText = String.format(java.util.Locale.US, "%.2f", it) }
                        draft.merchant?.let { place = it }
                        draft.dateEpochDay?.let { selectedDate = LocalDate.ofEpochDay(it) }
                        draft.totalVatAmount?.let { vat ->
                            if (comments.isBlank()) comments = "TVA: ${String.format(java.util.Locale.US, "%.2f €", vat)}"
                        }
                        showReceiptScanner = false
                    }
                )
            }

            // Sign selector: Standard Expense (+) vs Negative / NDF (-)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isNegativeSign,
                    onClick = { isNegativeSign = false },
                    label = { Text("+ EXPENSE", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                        selectedLabelColor = MaterialTheme.colorScheme.surface
                    )
                )
                FilterChip(
                    selected = isNegativeSign,
                    onClick = {
                        isNegativeSign = true
                        isInstallmentMode = false
                        categories.find { it.name.equals("NDF", ignoreCase = true) }?.let {
                            selectedCategoryId = it.id
                        }
                    },
                    label = { Text("- NEGATIVE / NDF", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NothingRed,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        if (it.trim().startsWith("-")) {
                            isNegativeSign = true
                            isInstallmentMode = false
                        }
                    },
                    label = {
                        Text(
                            when {
                                isNegativeSign -> "AMOUNT (-$currencySymbol)"
                                isInstallmentMode && isAmountTotal -> "TOTAL AMOUNT ($currencySymbol)"
                                isInstallmentMode -> "PER SLICE ($currencySymbol)"
                                else -> "AMOUNT ($currencySymbol)"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp)
                )

                // Calendar field (tap to open interactive DatePickerDialog)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showCalendarDialog = true }
                ) {
                    OutlinedTextField(
                        value = selectedDate.format(dateFormatter),
                        onValueChange = {},
                        enabled = false,
                        readOnly = true,
                        label = { Text(if (isInstallmentMode) "1ST DEBIT" else "DATE") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Select Date"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = NothingRed
                        )
                    )
                }
            }

            if (isEditMode) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "TRANSACTION STATUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editedStatus != "SCHEDULED",
                            onClick = { editedStatus = "CONFIRMED" },
                            label = { Text("CONFIRMED", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                                selectedLabelColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        FilterChip(
                            selected = editedStatus == "SCHEDULED",
                            onClick = { editedStatus = "SCHEDULED" },
                            label = { Text("SCHEDULED", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NothingRed,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (!isNegativeSign && !isEditMode) {
                // Phase 3: Pay in X (BNPL) Option
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PAYMENT SCHEDULE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isInstallmentMode,
                            onClick = { isInstallmentMode = false },
                            label = { Text("1X STANDARD", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                                selectedLabelColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        FilterChip(
                            selected = isInstallmentMode,
                            onClick = { isInstallmentMode = true },
                            label = { Text("PAY IN X (BNPL)", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NothingRed,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }

                    if (isInstallmentMode) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(2, 3, 4, 6).forEach { count ->
                                        FilterChip(
                                            selected = installmentCount == count,
                                            onClick = { installmentCount = count },
                                            label = {
                                                Text("${count}X", style = MaterialTheme.typography.labelSmall)
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                                                selectedLabelColor = MaterialTheme.colorScheme.surface
                                            )
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = isAmountTotal,
                                        onClick = { isAmountTotal = true },
                                        label = {
                                            Text("TOTAL AMOUNT", style = MaterialTheme.typography.labelSmall)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                                            selectedLabelColor = MaterialTheme.colorScheme.surface
                                        )
                                    )
                                    FilterChip(
                                        selected = !isAmountTotal,
                                        onClick = { isAmountTotal = false },
                                        label = {
                                            Text("PER PAYMENT", style = MaterialTheme.typography.labelSmall)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                                            selectedLabelColor = MaterialTheme.colorScheme.surface
                                        )
                                    )
                                }

                                val previewAmt = amountText
                                    .replace(",", ".")
                                    .replace("€", "")
                                    .replace(currencySymbol, "")
                                    .trim()
                                    .toDoubleOrNull()
                                    ?.let { abs(it) } ?: 0.0

                                if (previewAmt > 0.0) {
                                    val perSlice = if (isAmountTotal) previewAmt / installmentCount else previewAmt
                                    val totalAmt = if (isAmountTotal) previewAmt else previewAmt * installmentCount
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%d × %.2f %s = %.2f %s TOTAL",
                                            installmentCount,
                                            perSlice,
                                            currencySymbol,
                                            totalAmt,
                                            currencySymbol
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = NothingRed
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AUTO-SCHEDULE +30D DEBITS",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = autoScheduleFuture,
                                        onCheckedChange = { autoScheduleFuture = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = NothingRed,
                                            checkedTrackColor = NothingRed.copy(alpha = 0.4f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = place,
                onValueChange = { place = it },
                label = { Text("MERCHANT / PLACE") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(8.dp)
            )

            if (matchingSuggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "AUTO-FILL MERCHANT:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchingSuggestions.forEach { suggestion ->
                            AssistChip(
                                onClick = {
                                    place = suggestion.place
                                    suggestion.cardId?.let { selectedCardId = it }
                                    suggestion.categoryId?.let { selectedCategoryId = it }
                                },
                                label = {
                                    Text(
                                        text = suggestion.place.uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Text(
                text = "PAYMENT CARD",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val parsedAmountForOpt = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
            val selectedCategoryName = categories.firstOrNull { it.id == selectedCategoryId }?.name
            val cardRecommendation = remember(cards, accounts, parsedAmountForOpt, selectedDate, selectedCategoryName, place) {
                if (parsedAmountForOpt > 0.0 && cards.size >= 2) {
                    com.expenseless.app.domain.SmartCardOptimizer.recommend(
                        cards = cards,
                        accounts = accounts,
                        amountEur = parsedAmountForOpt,
                        currencyCode = "EUR",
                        date = selectedDate,
                        categoryName = selectedCategoryName,
                        merchantName = place
                    )
                } else {
                    null
                }
            }
            if (cardRecommendation != null && cardRecommendation.bestCard.id != selectedCardId) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Best card: ${cardRecommendation.bestCard.name}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = cardRecommendation.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(onClick = { selectedCardId = cardRecommendation.bestCard.id }) {
                            Text("Use", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                cards.forEach { card ->
                    FilterChip(
                        selected = selectedCardId == card.id,
                        onClick = { selectedCardId = card.id },
                        label = {
                            Text(
                                text = card.name.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                            selectedLabelColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }

            if (accounts.isNotEmpty() || selectedCardId != null) {
                val selectedCard = cards.firstOrNull { it.id == selectedCardId }
                Text(
                    text = CashFlowForecastEngine.formatCardRoutingHint(selectedCard, accounts),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "CATEGORY",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = {
                            Text(
                                text = cat.name.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                            selectedLabelColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }

            val isNothingTheme = LocalIsNothingTheme.current
            val normalizedPreview = TripClusterCalculator.normalizeTripTag(tripTagInput)
            var showMoreDetails by remember(editingTransaction) {
                mutableStateOf(
                    isEditMode ||
                        comments.isNotBlank() ||
                        tripTagInput.isNotBlank() ||
                        selectedPropertyId != null
                )
            }

            Surface(
                shape = RoundedCornerShape(if (isNothingTheme) 8.dp else 14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMoreDetails = !showMoreDetails }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothingTheme) "MORE DETAILS" else "More details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = buildList {
                                add("Notes")
                                add(normalizedPreview ?: "Trip tag")
                                if (rentalProperties.isNotEmpty()) add("Property")
                            }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showMoreDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showMoreDetails) "Collapse details" else "Expand details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = showMoreDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = comments,
                        onValueChange = { comments = it },
                        label = { Text("COMMENTS / NOTES (OPTIONAL)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = tripTagInput,
                        onValueChange = { tripTagInput = it },
                        label = {
                            Text(
                                if (isNothingTheme) "TRIP / GETAWAY TAG (OPTIONAL)"
                                else "Trip / Getaway Tag (optional)"
                            )
                        },
                        placeholder = { Text("#WeekendTrip, #Lisbon, #Tokyo27") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Flight,
                                contentDescription = null,
                                tint = if (normalizedPreview != null) {
                                    if (isNothingTheme) NothingRed else WarmAmber
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        trailingIcon = {
                            if (tripTagInput.isNotBlank()) {
                                TextButton(onClick = { tripTagInput = "" }) {
                                    Text("CLEAR", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        supportingText = if (normalizedPreview != null) {
                            {
                                Text(
                                    text = "Clustered under $normalizedPreview",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isNothingTheme) NothingRed else WarmAmber
                                )
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    if (existingTripTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            existingTripTags.forEach { tag ->
                                val selected = normalizedPreview?.equals(tag, ignoreCase = true) == true
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        tripTagInput = if (selected) "" else tag
                                    },
                                    label = {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (isNothingTheme) NothingRed else WarmAmber,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    if (rentalProperties.isNotEmpty()) {
                        Text(
                            text = if (isNothingTheme) "RENTAL PROPERTY REPAIR (OPTIONAL)" else "Rental Property Tag (optional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rentalProperties.forEach { prop ->
                                val isSelected = selectedPropertyId == prop.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedPropertyId = if (isSelected) null else prop.id },
                                    label = { Text(prop.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "CANCEL",
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        val rawAmount = amountText
                            .replace(",", ".")
                            .replace("€", "")
                            .trim()
                            .toDoubleOrNull() ?: return@Button

                        val signedAmount = if (isNegativeSign || rawAmount < 0.0) {
                            -abs(rawAmount)
                        } else {
                            abs(rawAmount)
                        }

                        val normalizedTripTag = TripClusterCalculator.normalizeTripTag(tripTagInput)

                        if (editingTransaction != null && onUpdateExisting != null) {
                            onUpdateExisting(
                                editingTransaction,
                                selectedDate,
                                place,
                                comments,
                                signedAmount,
                                selectedCardId,
                                selectedCategoryId,
                                editedStatus,
                                normalizedTripTag,
                                selectedPropertyId
                            )
                        } else {
                            onSave(
                                selectedDate,
                                place,
                                comments,
                                signedAmount,
                                selectedCardId,
                                selectedCategoryId,
                                isInstallmentMode && signedAmount > 0.0,
                                installmentCount,
                                isAmountTotal,
                                autoScheduleFuture,
                                normalizedTripTag,
                                selectedPropertyId
                            )
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            isEditMode -> "SAVE CHANGES"
                            isInstallmentMode && !isNegativeSign -> "SCHEDULE PLAN"
                            else -> "CREATE TRANSACTION"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCalendarDialog) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )

        DatePickerDialog(
            onDismissRequest = { showCalendarDialog = false },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showCalendarDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("SELECT", fontFamily = FontFamily.Monospace)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarDialog = false }) {
                    Text(
                        text = "CANCEL",
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedDayContainerColor = NothingRed,
                    selectedDayContentColor = Color.White,
                    todayDateBorderColor = NothingRed,
                    todayContentColor = NothingRed
                )
            )
        }
    }
}
