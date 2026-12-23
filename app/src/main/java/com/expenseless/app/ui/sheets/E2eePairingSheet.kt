package com.expenseless.app.ui.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.data.E2eeCryptoEngine
import com.expenseless.app.data.E2eeSyncSpaceEntity
import com.expenseless.app.domain.E2eePairingCodec
import com.expenseless.app.ui.components.QrCodeGenerator
import com.expenseless.app.ui.theme.LocalIsNothingTheme

/**
 * Guided 2-step zero-knowledge E2EE pairing sheet for shared Split Ledgers (v5.0.0).
 *
 * Allows generating/displaying a 1-time pairing QR (`expenseless-e2ee://v1/...`),
 * pasting a partner pairing URI, verifying the 8-character Safety Fingerprint visually,
 * linking an optional Google Drive file ID, and rotating or revoking the space key.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun E2eePairingSheet(
    groupId: String,
    groupName: String,
    existingSpace: E2eeSyncSpaceEntity?,
    onSaveSpace: (E2eeSyncSpaceEntity) -> Unit,
    onRevokeSpace: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isNothing = LocalIsNothingTheme.current
    val fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default

    val alias = remember(groupId) {
        existingSpace?.wrappedKeyAlias ?: E2eeCryptoEngine.aliasForGroup(groupId)
    }

    var currentFingerprint by remember(existingSpace) {
        mutableStateOf(existingSpace?.keyFingerprintHex)
    }
    var pairingUri by remember { mutableStateOf<String?>(null) }
    var driveFileIdInput by remember(existingSpace) {
        mutableStateOf(existingSpace?.driveFileId.orEmpty())
    }
    var autoSyncEnabled by remember(existingSpace) {
        mutableStateOf(existingSpace?.autoSyncEnabled ?: false)
    }
    var pasteInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(groupId, existingSpace) {
        val loadedKey = E2eeCryptoEngine.loadWrappedSpaceKey(context, alias)
        if (loadedKey != null) {
            pairingUri = E2eePairingCodec.encode(groupId, loadedKey)
            currentFingerprint = E2eeCryptoEngine.fingerprintHex(loadedKey)
        }
    }

    val qrBitmap = remember(pairingUri) {
        pairingUri?.let { QrCodeGenerator.generate(it, sizePx = 560) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = if (isNothing) "E2EE PARTNER PAIRING" else "E2EE Partner Pairing",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = groupName,
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Keys stay wrapped in Android Keystore and are shared only in person via QR. Google Drive stores opaque AES-256-GCM ciphertext only.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Safety Fingerprint Card
            if (currentFingerprint != null) {
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "SAFETY FINGERPRINT",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = E2eePairingCodec.formatFingerprintForDisplay(currentFingerprint!!),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = 2.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // QR Code display
            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "E2EE Pairing QR Code",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Text(
                    text = "Have your partner scan this QR and confirm both phones show the exact same 8-character Safety Fingerprint.",
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Generate / Rotate Key button
            Button(
                onClick = {
                    val newKey = E2eeCryptoEngine.generateSpaceKey()
                    E2eeCryptoEngine.storeWrappedSpaceKey(context, alias, newKey)
                    val fp = E2eeCryptoEngine.fingerprintHex(newKey)
                    currentFingerprint = fp
                    pairingUri = E2eePairingCodec.encode(groupId, newKey)
                    val space = E2eeSyncSpaceEntity(
                        groupId = groupId,
                        driveFileId = driveFileIdInput.trim().ifEmpty { null },
                        lastEtag = existingSpace?.lastEtag,
                        wrappedKeyAlias = alias,
                        keyFingerprintHex = fp,
                        syncStatus = if (driveFileIdInput.isBlank()) "LOCAL_ONLY" else "SYNCED",
                        lastSyncedAtEpochMs = existingSpace?.lastSyncedAtEpochMs,
                        autoSyncEnabled = autoSyncEnabled
                    )
                    onSaveSpace(space)
                    errorMessage = null
                    statusMessage = "New 256-bit key generated & stored in Android Keystore."
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (currentFingerprint == null) Icons.Rounded.Key else Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (currentFingerprint == null) "Generate Space Key & QR" else "Rotate Space Key")
            }

            HorizontalDivider()

            // Partner pairing URI paste fallback
            Text(
                text = "Import Partner Pairing Code",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            OutlinedTextField(
                value = pasteInput,
                onValueChange = { pasteInput = it },
                label = { Text("expenseless-e2ee://v1/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    E2eePairingCodec.decode(pasteInput).onSuccess { payload ->
                        E2eeCryptoEngine.storeWrappedSpaceKey(context, alias, payload.keyBytes)
                        currentFingerprint = payload.fingerprintHex
                        pairingUri = E2eePairingCodec.encode(groupId, payload.keyBytes)
                        onSaveSpace(
                            E2eeSyncSpaceEntity(
                                groupId = groupId,
                                driveFileId = driveFileIdInput.trim().ifEmpty { null },
                                wrappedKeyAlias = alias,
                                keyFingerprintHex = payload.fingerprintHex,
                                syncStatus = "LOCAL_ONLY",
                                autoSyncEnabled = autoSyncEnabled
                            )
                        )
                        pasteInput = ""
                        errorMessage = null
                        statusMessage = "Paired! Verify fingerprint: ${E2eePairingCodec.formatFingerprintForDisplay(payload.fingerprintHex)}"
                    }.onFailure {
                        errorMessage = it.message ?: "Invalid pairing code"
                    }
                },
                enabled = pasteInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Verify & Import Key")
            }

            // Optional Drive file link
            OutlinedTextField(
                value = driveFileIdInput,
                onValueChange = { driveFileIdInput = it },
                label = { Text("Shared Google Drive File ID (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-sync encrypted blob", fontSize = 13.sp)
                Switch(checked = autoSyncEnabled, onCheckedChange = { autoSyncEnabled = it })
            }

            if (currentFingerprint != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            E2eeCryptoEngine.deleteWrappedSpaceKey(context, alias)
                            currentFingerprint = null
                            pairingUri = null
                            onRevokeSpace(groupId)
                            statusMessage = "Space key revoked from this device."
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Revoke Key")
                    }
                    Button(
                        onClick = {
                            onSaveSpace(
                                E2eeSyncSpaceEntity(
                                    groupId = groupId,
                                    driveFileId = driveFileIdInput.trim().ifEmpty { null },
                                    lastEtag = existingSpace?.lastEtag,
                                    wrappedKeyAlias = alias,
                                    keyFingerprintHex = currentFingerprint!!,
                                    syncStatus = existingSpace?.syncStatus ?: "LOCAL_ONLY",
                                    lastSyncedAtEpochMs = existingSpace?.lastSyncedAtEpochMs,
                                    autoSyncEnabled = autoSyncEnabled
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save")
                    }
                }
            }

            statusMessage?.let {
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
            errorMessage?.let {
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
