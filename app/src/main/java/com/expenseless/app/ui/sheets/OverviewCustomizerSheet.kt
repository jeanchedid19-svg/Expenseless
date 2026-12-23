package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.DashboardLayoutConfig
import com.expenseless.app.domain.QuickToolId
import com.expenseless.app.ui.theme.LocalIsNothingTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverviewCustomizerSheet(
    config: DashboardLayoutConfig,
    onConfigChange: (DashboardLayoutConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNothing) "CUSTOMIZE OVERVIEW" else "Customize Overview",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onConfigChange(DashboardLayoutConfig.default()) }) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset to Default")
                    Text(" Reset")
                }
            }

            Text(
                text = if (isNothing) "SECTIONS ORDER & VISIBILITY" else "Sections Order & Visibility",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            config.sections.forEachIndexed { index, item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.id.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onConfigChange(config.moveSectionUp(item.id)) },
                                enabled = index > 0
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move ${item.id.label} up")
                            }
                            IconButton(
                                onClick = { onConfigChange(config.moveSectionDown(item.id)) },
                                enabled = index < config.sections.lastIndex
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move ${item.id.label} down")
                            }
                            Switch(
                                checked = item.visible,
                                onCheckedChange = { onConfigChange(config.toggleSection(item.id)) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pinned Quick Tools (${config.pinnedQuickTools.size}/${DashboardLayoutConfig.MAX_PINNED_TOOLS})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickToolId.entries.forEach { tool ->
                    val selected = tool in config.pinnedQuickTools
                    FilterChip(
                        selected = selected,
                        onClick = { onConfigChange(config.toggleQuickTool(tool)) },
                        enabled = selected || config.pinnedQuickTools.size < DashboardLayoutConfig.MAX_PINNED_TOOLS,
                        label = { Text(tool.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
