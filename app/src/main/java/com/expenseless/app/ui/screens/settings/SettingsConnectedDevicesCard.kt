package com.expenseless.app.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.ui.theme.LocalIsNothingTheme

/**
 * v5.0.0 modular Settings card: Connected Devices & Zero-Knowledge E2EE Sync status.
 * Extracted under `ui/screens/settings/` as part of the SettingsSheet strangler refactor.
 */
@Composable
fun SettingsConnectedDevicesCard(
    e2eeSpaceCount: Int,
    e2eeSyncedCount: Int,
    driveLinked: Boolean,
    onOpenSplits: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNothing = LocalIsNothingTheme.current
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isNothing) 0.35f else 0.5f)
    val fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (isNothing) 12.dp else 18.dp),
        color = surfaceColor
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isNothing) "CONNECTED DEVICES & E2EE SYNC" else "Connected Devices & E2EE Sync",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isNothing) {
                            "E2EE SPACES: $e2eeSyncedCount/$e2eeSpaceCount SYNCED"
                        } else {
                            "Shared E2EE spaces: $e2eeSyncedCount of $e2eeSpaceCount synced"
                        },
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (driveLinked) {
                                "Google Drive linked · Zero-knowledge AES-256-GCM"
                            } else {
                                "Offline QR mode · Link Drive for partner sync"
                            },
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(onClick = onOpenSplits) {
                    Text(
                        text = if (isNothing) "MANAGE" else "Manage",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
