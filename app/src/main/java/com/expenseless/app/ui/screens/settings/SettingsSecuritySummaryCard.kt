package com.expenseless.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.ui.theme.LocalIsNothingTheme

/**
 * Modular security & hardening summary badge for Settings (v5.0.0 strangler split).
 */
@Composable
fun SettingsSecuritySummaryCard(
    backupSchemaVersion: Int,
    dbVersion: Int,
    r8EnabledLabel: String = "R8 Minify & Shrink (Release)",
    modifier: Modifier = Modifier
) {
    val isNothing = LocalIsNothingTheme.current
    val fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (isNothing) 12.dp else 18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isNothing) 0.35f else 0.45f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isNothing) "HARDENING STATUS" else "Security & Hardening",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
                Text(
                    text = "Room v$dbVersion · Backup v$backupSchemaVersion · $r8EnabledLabel",
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
