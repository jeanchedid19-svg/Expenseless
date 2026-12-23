package com.expenseless.app.ui.sheets

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.NfcAvailability
import com.expenseless.app.data.NfcTagHelper
import com.expenseless.app.domain.IntentRouter
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NfcQuickLogSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else WarmIndigo
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    val availability = remember(context) { NfcTagHelper.checkAvailability(context) }
    var selectedPresetUri by remember { mutableStateOf(IntentRouter.NFC_PRESETS.first().second) }
    var useCustom by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("15") }
    var placeText by remember { mutableStateOf("") }
    var tripText by remember { mutableStateOf("") }
    var isWriteArmed by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val targetUri = if (useCustom) {
        IntentRouter.buildQuickLogUri(
            amount = amountText.replace(",", ".").toDoubleOrNull(),
            place = placeText,
            trip = tripText
        )
    } else {
        selectedPresetUri
    }

    DisposableEffect(isWriteArmed, targetUri, availability) {
        val adapter = if (availability == NfcAvailability.AVAILABLE_ENABLED && activity != null) {
            runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull()
        } else null

        if (isWriteArmed && adapter != null && activity != null) {
            val flags = NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V
            adapter.enableReaderMode(
                activity,
                { tag ->
                    val result = NfcTagHelper.writeUriTag(tag, targetUri)
                    activity.runOnUiThread {
                        isWriteArmed = false
                        statusMessage = result.fold(
                            onSuccess = { "NFC tag written successfully! Tap anytime to launch." },
                            onFailure = { "Write failed: ${it.message}" }
                        )
                    }
                },
                flags,
                null
            )
        }
        onDispose {
            if (adapter != null && activity != null) {
                runCatching { adapter.disableReaderMode(activity) }
            }
        }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "NFC QUICK-LOG TAGS" else "NFC Quick-Log Tags",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Write NDEF deep-link stickers for 1-tap logging",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Availability status card
            val statusColor = when (availability) {
                NfcAvailability.AVAILABLE_ENABLED -> WarmEmerald
                NfcAvailability.AVAILABLE_DISABLED -> WarmAmber
                NfcAvailability.UNSUPPORTED -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (availability) {
                                NfcAvailability.AVAILABLE_ENABLED -> "NFC Ready"
                                NfcAvailability.AVAILABLE_DISABLED -> "NFC Disabled"
                                NfcAvailability.UNSUPPORTED -> "NFC Not Available"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                        Text(
                            text = when (availability) {
                                NfcAvailability.AVAILABLE_ENABLED -> "Select a preset or custom URI, then tap Write Tag."
                                NfcAvailability.AVAILABLE_DISABLED -> "Turn on NFC in system settings to write stickers."
                                NfcAvailability.UNSUPPORTED -> "This device has no NFC hardware — copy the URI for Routines/Tasker."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (availability == NfcAvailability.AVAILABLE_DISABLED) {
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                        }) { Text("Enable") }
                    }
                }
            }

            Text("Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IntentRouter.NFC_PRESETS.forEach { (label, uri) ->
                    FilterChip(
                        selected = !useCustom && selectedPresetUri == uri,
                        onClick = {
                            useCustom = false
                            selectedPresetUri = uri
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                FilterChip(
                    selected = useCustom,
                    onClick = { useCustom = true },
                    label = { Text("Custom", style = MaterialTheme.typography.labelSmall) }
                )
            }

            if (useCustom) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = placeText,
                        onValueChange = { placeText = it },
                        label = { Text("Place (opt.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedTextField(
                    value = tripText,
                    onValueChange = { tripText = it },
                    label = { Text("Trip Tag (opt.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Text(
                    text = targetUri,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Expenseless NFC URI", targetUri))
                        statusMessage = "Copied URI to clipboard."
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy URI")
                }
                Button(
                    onClick = {
                        isWriteArmed = !isWriteArmed
                        statusMessage = if (isWriteArmed) "Hold an NDEF-compatible NFC tag against the back of your phone..." else "Write cancelled."
                    },
                    enabled = availability == NfcAvailability.AVAILABLE_ENABLED,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isWriteArmed) "Tap Tag..." else "Write Tag", fontWeight = FontWeight.Bold)
                }
            }

            statusMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}
