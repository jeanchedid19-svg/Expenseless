package com.expenseless.app.ui.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.E2eeSyncSpaceEntity
import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.ui.components.QrCodeGenerator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitLedgerHubSheet(
    groups: List<SplitGroupEntity>,
    onCreateGroup: (String) -> Unit,
    onExportGroupPayload: suspend (SplitGroupEntity) -> String = { "" },
    onImportPayload: suspend (String) -> Result<String> = { Result.failure(IllegalStateException("Import unavailable")) },
    e2eeSpaces: Map<String, E2eeSyncSpaceEntity> = emptyMap(),
    onSaveE2eeSpace: (E2eeSyncSpaceEntity) -> Unit = {},
    onRevokeE2eeSpace: (String) -> Unit = {},
    onSyncE2eeSpace: (suspend (SplitGroupEntity, E2eeSyncSpaceEntity) -> String)? = null,
    onSyncHouseholdSpace: (suspend (E2eeSyncSpaceEntity) -> String)? = null,
    onDeleteGroup: (SplitGroupEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var newGroupName by remember { mutableStateOf("") }
    var importCode by remember { mutableStateOf("") }
    var showImportBox by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var activeQrGroup by remember { mutableStateOf<Pair<SplitGroupEntity, String>?>(null) }
    var activeE2eeGroup by remember { mutableStateOf<SplitGroupEntity?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<SplitGroupEntity?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Couple & Group Splits",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showQrScanner = true }) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = "Scan QR",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scan QR")
                    }
                    OutlinedButton(
                        onClick = {
                            showImportBox = !showImportBox
                            statusMessage = null
                        }
                    ) {
                        Text(if (showImportBox) "Close" else "Import P2P")
                    }
                }
            }

            if (showImportBox) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Offline P2P QR Sync Import",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = importCode,
                            onValueChange = { importCode = it },
                            label = { Text("Paste expenseless-split://v1/... code") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    val raw = importCode.trim()
                                    if (raw.isEmpty()) return@Button
                                    scope.launch {
                                        val res = onImportPayload(raw)
                                        res.onSuccess { msg ->
                                            statusMessage = msg
                                            isErrorStatus = false
                                            importCode = ""
                                            showImportBox = false
                                        }.onFailure { err ->
                                            statusMessage = err.message ?: "Invalid sync code"
                                            isErrorStatus = true
                                        }
                                    }
                                }
                            ) {
                                Text("Merge Ledger")
                            }
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isErrorStatus) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErrorStatus) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    label = { Text("New group (e.g. Household)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val name = newGroupName.trim()
                        if (name.isNotEmpty()) {
                            onCreateGroup(name)
                            newGroupName = ""
                        }
                    }
                ) {
                    Text("Add")
                }
            }
            if (groups.isEmpty()) {
                Text(
                    text = "No shared groups yet. Create one or import an offline P2P QR sync code to merge a shared ledger.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                groups.forEach { group ->
                    val space = e2eeSpaces[group.id]
                    val syncPillLabel = when {
                        space == null -> "Local Only"
                        space.syncStatus == "SYNCED" -> "E2EE Synced"
                        space.syncStatus == "SYNCING" -> "Syncing…"
                        space.syncStatus == "CONFLICT" -> "Conflict"
                        space.syncStatus == "ERROR" -> "Sync Error"
                        !space.driveFileId.isNullOrBlank() -> "E2EE Ready"
                        else -> "E2EE Paired"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(group.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${group.currency} • Default ratio: ${group.defaultRatioMePercent.toInt()}% / ${(100 - group.defaultRatioMePercent).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (space != null) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ) {
                                    Text(
                                        text = syncPillLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (space != null) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteGroup = group },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete ${group.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (space != null) {
                                val scopes = com.expenseless.app.domain.HouseholdSyncCodec.parseScopes(space.syncScopesCsv)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_SPLITS to "Splits",
                                        com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_ENVELOPES to "Envelopes",
                                        com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_GOALS to "Goals"
                                    ).forEach { (scopeKey, label) ->
                                        val enabled = scopeKey in scopes
                                        androidx.compose.material3.FilterChip(
                                            selected = enabled,
                                            onClick = {
                                                val updated = if (enabled) scopes - scopeKey else scopes + scopeKey
                                                onSaveE2eeSpace(
                                                    space.copy(
                                                        syncScopesCsv = com.expenseless.app.domain.HouseholdSyncCodec.formatScopes(updated)
                                                    )
                                                )
                                            },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                if (onSyncHouseholdSpace != null &&
                                    (com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_ENVELOPES in scopes ||
                                        com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_GOALS in scopes)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val msg = onSyncHouseholdSpace(space)
                                                statusMessage = msg
                                                isErrorStatus = msg.startsWith("Failed", ignoreCase = true) ||
                                                    msg.contains("error", ignoreCase = true)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Sync Household (Envelopes & Goals)")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { activeE2eeGroup = group },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "E2EE Sync",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (space != null) "E2EE" else "Enable E2EE")
                                }
                                if (space != null && !space.driveFileId.isNullOrBlank() && onSyncE2eeSpace != null) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val msg = onSyncE2eeSpace(group, space)
                                                statusMessage = msg
                                                isErrorStatus = msg.startsWith("Failed", ignoreCase = true) ||
                                                    msg.startsWith("Drive upload failed", ignoreCase = true) ||
                                                    msg.contains("unavailable", ignoreCase = true)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = "Sync Now",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sync")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val payload = onExportGroupPayload(group)
                                            if (payload.isNotBlank()) {
                                                activeQrGroup = group to payload
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = "Share QR",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("QR")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    activeQrGroup?.let { (group, payload) ->
        val qrBitmap = remember(payload) { QrCodeGenerator.generate(payload, 512) }
        AlertDialog(
            onDismissRequest = { activeQrGroup = null },
            title = { Text("Sync \"${group.name}\"") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Split ledger sync QR code",
                                modifier = Modifier.size(210.dp)
                            )
                        }
                    }
                    Text(
                        text = "Scan or share this offline LWW sync code. Merging combines changes without a cloud server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Expenseless Split Sync", payload))
                                statusMessage = "Copied sync code for \"${group.name}\""
                                isErrorStatus = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Expenseless Split Sync: ${group.name}")
                                    putExtra(Intent.EXTRA_TEXT, payload)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Split Sync Code"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeQrGroup = null }) {
                    Text("Done")
                }
            }
        )
    }

    if (showQrScanner) {
        SplitQrScannerSheet(
            onPayloadScanned = { payload ->
                showQrScanner = false
                scope.launch {
                    val result = onImportPayload(payload)
                    result.onSuccess { msg ->
                        isErrorStatus = false
                        statusMessage = msg
                    }.onFailure { err ->
                        isErrorStatus = true
                        statusMessage = err.message ?: "Failed to import scanned QR"
                    }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }

    activeE2eeGroup?.let { targetGroup ->
        E2eePairingSheet(
            groupId = targetGroup.id,
            groupName = targetGroup.name,
            existingSpace = e2eeSpaces[targetGroup.id],
            onSaveSpace = { space -> onSaveE2eeSpace(space) },
            onRevokeSpace = { groupId -> onRevokeE2eeSpace(groupId) },
            onDismiss = { activeE2eeGroup = null }
        )
    }

    pendingDeleteGroup?.let { groupToDelete ->
        val hasE2ee = e2eeSpaces.containsKey(groupToDelete.id)
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("Delete \"${groupToDelete.name}\"?") },
            text = {
                Text(
                    text = buildString {
                        append("This will remove \"${groupToDelete.name}\", its participants, and its split ledger entries from this device.")
                        if (hasE2ee) {
                            append(" Any linked E2EE sync pairing and local encryption key on this device will also be removed.")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGroup(groupToDelete)
                        statusMessage = "Deleted group \"${groupToDelete.name}\""
                        isErrorStatus = false
                        pendingDeleteGroup = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGroup = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
