package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.GeminiChatMessage
import com.expenseless.app.ui.components.GeminiMarkdownContent
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmViolet

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiAdvisorSheet(
    apiKey: String,
    modelId: String,
    thinkingLevel: String,
    currencySymbol: String,
    messages: List<GeminiChatMessage>,
    isLoading: Boolean,
    loadingStatus: String? = null,
    errorMessage: String?,
    initialDraftPrompt: String = "",
    onSaveConfig: (apiKey: String, modelId: String, thinkingLevel: String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRetryLastPrompt: () -> Unit = {},
    onClearChat: () -> Unit,
    onDismiss: () -> Unit,
    onRunLocalLedgerTool: ((String) -> com.expenseless.app.domain.LedgerToolResult)? = null
) {
    var localToolOutput by remember { mutableStateOf<com.expenseless.app.domain.LedgerToolResult?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothingTheme = LocalIsNothingTheme.current
    val accentColor = if (isNothingTheme) NothingRed else WarmViolet
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif
    val clipboardManager = LocalClipboardManager.current

    var showKeySetup by remember(apiKey) { mutableStateOf(apiKey.isBlank()) }
    var apiKeyDraft by remember(apiKey) { mutableStateOf(apiKey) }
    var showApiKeyText by remember { mutableStateOf(false) }
    var inputPrompt by remember(initialDraftPrompt) { mutableStateOf(initialDraftPrompt) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val quickPrompts = remember(currencySymbol) {
        listOf(
            "Check my budget & upcoming bills — am I on track?",
            "Can I afford a 150 $currencySymbol purchase this week?",
            "Audit my top spending categories this cycle",
            "Forecast my foreseen expenses for next cycle"
        )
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
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isNothingTheme) "GEMINI // 3.8 FLASH" else "✨ Ask Gemini Coach",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$modelId • thinking: $thinkingLevel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showKeySetup = !showKeySetup }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Configure Gemini API Key",
                            tint = if (apiKey.isBlank()) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Clear conversation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1-Step BYOK API Key Setup Card
            if (showKeySetup) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(
                        containerColor = accentColor.copy(alpha = if (isNothingTheme) 0.14f else 0.08f)
                    ),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isNothingTheme) "GOOGLE AI STUDIO API KEY (BYOK)" else "1-Step Gemini API Key Setup",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = "Create a key in Google AI Studio (aistudio.google.com/apikey). Your key stays strictly inside device SharedPreferences and is only sent directly to Gemini when you ask a question.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("AIza...") },
                            singleLine = true,
                            visualTransformation = if (showApiKeyText) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showApiKeyText = !showApiKeyText }) {
                                    Icon(
                                        imageVector = if (showApiKeyText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (apiKey.isNotBlank()) {
                                TextButton(onClick = { showKeySetup = false }) {
                                    Text("Cancel")
                                }
                            }
                            Button(
                                onClick = {
                                    onSaveConfig(apiKeyDraft.trim(), modelId, thinkingLevel)
                                    if (apiKeyDraft.trim().isNotBlank()) {
                                        showKeySetup = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (isNothingTheme) "SAVE KEY" else "Save API Key",
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // "Ask My Ledger" deterministic offline tools (v5.4.0)
            if (onRunLocalLedgerTool != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Top Merchants", "Compare Category", "Largest Spends", "Velocity").forEach { toolLabel ->
                        AssistChip(
                            onClick = { localToolOutput = onRunLocalLedgerTool(toolLabel) },
                            label = { Text(toolLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                localToolOutput?.let { res ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ledger Tool: ${res.toolName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                                TextButton(onClick = { localToolOutput = null }) {
                                    Text("Hide", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(res.summaryText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (res.markdownTable != res.summaryText && res.markdownTable.isNotBlank()) {
                                Text(
                                    res.markdownTable,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Smart Prompt Chips
            if (messages.isEmpty() && !isLoading) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickPrompts.forEach { suggestion ->
                        AssistChip(
                            onClick = {
                                if (apiKey.isBlank()) {
                                    showKeySetup = true
                                    inputPrompt = suggestion
                                } else {
                                    onSendPrompt(suggestion)
                                }
                            },
                            label = {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Multi-turn Chat History
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (messages.isEmpty() && !isLoading) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isNothingTheme) "READY FOR FINANCIAL BRIEFING" else "Ask anything about your budget",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap a smart prompt above or ask whether you can afford a purchase alongside your upcoming BNPL splits, subscriptions, loans, and NDF reimbursements.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isUser) 16.dp else 4.dp,
                                    bottomEnd = if (isUser) 4.dp else 16.dp
                                ),
                                color = if (isUser) accentColor else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = if (isUser) 12.dp else 14.dp,
                                        vertical = 12.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isUser) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White
                                        )
                                    } else {
                                        GeminiMarkdownContent(
                                            markdown = msg.text,
                                            accentColor = accentColor,
                                            isNothingTheme = isNothingTheme,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (!isUser) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (!msg.modelUsed.isNullOrBlank()) {
                                                val badgeText = if (!msg.modelUsed.equals(modelId, ignoreCase = true)) {
                                                    "via ${msg.modelUsed} (fallback)"
                                                } else {
                                                    msg.modelUsed
                                                }
                                                Text(
                                                    text = badgeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.width(1.dp))
                                            }
                                            TextButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(msg.text))
                                                    copiedMessageId = msg.id
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = "Copy response",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = if (copiedMessageId == msg.id) WarmEmerald else accentColor
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (copiedMessageId == msg.id) "Copied" else "Copy",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (copiedMessageId == msg.id) WarmEmerald else accentColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = accentColor
                                    )
                                    Text(
                                        text = loadingStatus?.takeIf { it.isNotBlank() } ?: "$modelId is thinking...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = WarmCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmCoral,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isLoading && messages.lastOrNull()?.role == "user") {
                            TextButton(
                                onClick = onRetryLastPrompt,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry last prompt",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isNothingTheme) "RETRY" else "Retry",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmCoral
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // Prompt Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputPrompt,
                    onValueChange = { inputPrompt = it },
                    placeholder = { Text("Ask about budgets, BNPL or upcoming bills...") },
                    maxLines = 3,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val trimmed = inputPrompt.trim()
                        if (trimmed.isNotEmpty() && !isLoading) {
                            if (apiKey.isBlank()) {
                                showKeySetup = true
                            } else {
                                onSendPrompt(trimmed)
                                inputPrompt = ""
                            }
                        }
                    },
                    enabled = inputPrompt.isNotBlank() && !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send prompt",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
