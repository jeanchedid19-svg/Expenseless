package com.expenseless.app.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.expenseless.app.data.InstalledAppsHelper
import com.expenseless.app.data.NotificationAppItem
import com.expenseless.app.domain.BankNotificationParser
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppPickerFilter(val label: String) {
    ALL("All"),
    SELECTED("Selected"),
    FINANCE("Finance")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationAppsPickerSheet(
    selectedPackages: Set<String>,
    onTogglePackage: (String, Boolean) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 10.dp else 16.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val headerFont = if (isNothing) FontFamily.Monospace else FontFamily.Default

    val normalizedSelected = remember(selectedPackages) {
        selectedPackages
            .map(BankNotificationParser::normalizePackageName)
            .filter(String::isNotBlank)
            .toSet()
    }

    var loadedApps by remember { mutableStateOf<List<NotificationAppItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(AppPickerFilter.ALL) }
    var showManualEntry by remember { mutableStateOf(false) }
    var manualPackageDraft by remember { mutableStateOf("") }
    var manualPackageError by remember { mutableStateOf<String?>(null) }

    val missingSelected = normalizedSelected.any { pkg ->
        loadedApps.none { it.packageName == pkg }
    }

    LaunchedEffect(Unit) {
        loadedApps = InstalledAppsHelper.loadLaunchableApps(context, normalizedSelected)
        isLoading = false
    }

    LaunchedEffect(missingSelected, normalizedSelected) {
        if (!isLoading && missingSelected) {
            loadedApps = InstalledAppsHelper.loadLaunchableApps(context, normalizedSelected)
        }
    }

    val displayedApps = remember(loadedApps, normalizedSelected, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        loadedApps.map { item ->
            item.copy(isSelected = item.packageName in normalizedSelected)
        }.filter { item ->
            val passesFilter = when (activeFilter) {
                AppPickerFilter.ALL -> true
                AppPickerFilter.SELECTED -> item.isSelected
                AppPickerFilter.FINANCE -> item.isSuggestedFinance || item.isGoogleWallet
            }
            val passesQuery = q.isBlank() ||
                item.label.lowercase().contains(q) ||
                item.packageName.contains(q)
            passesFilter && passesQuery
        }
    }

    val summaryText = when {
        normalizedSelected.isEmpty() -> "No apps selected"
        normalizedSelected == BankNotificationParser.DEFAULT_ALLOWED_PACKAGES -> "Google Wallet (default)"
        normalizedSelected.size == 1 -> "1 app selected"
        else -> "${normalizedSelected.size} apps selected"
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
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "NOTIFICATION SOURCE APPS" else "Notification Source Apps",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = headerFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = headerFont,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // 0-selected warning banner
            AnimatedVisibility(visible = normalizedSelected.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(cardCorner),
                    color = WarmAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Warning",
                            tint = WarmAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "No apps selected. Payment notification detection will stay paused until you select at least one app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps or package name") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search apps")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(cardCorner),
                modifier = Modifier.fillMaxWidth()
            )

            // Filter chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppPickerFilter.entries.forEach { filter ->
                    val label = if (filter == AppPickerFilter.SELECTED) {
                        "${filter.label} (${normalizedSelected.size})"
                    } else {
                        filter.label
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = if (isNothing) label.uppercase() else label,
                                fontFamily = headerFont,
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f),
                            selectedLabelColor = if (isNothing) MaterialTheme.colorScheme.onSurface else primaryAccent
                        )
                    )
                }
            }

            // App list
            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isNothing) 0.55f else 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = primaryAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    displayedApps.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching apps found. Try clearing the search or add a package manually below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(
                                items = displayedApps,
                                key = { it.packageName }
                            ) { item ->
                                NotificationAppRow(
                                    item = item,
                                    isNothing = isNothing,
                                    primaryAccent = primaryAccent,
                                    onToggle = { onTogglePackage(item.packageName, !item.isSelected) }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible manual package add
            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { showManualEntry = !showManualEntry }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isNothing) "ADD PACKAGE MANUALLY" else "Add package manually",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = headerFont,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showManualEntry) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showManualEntry) "Collapse manual package input" else "Expand manual package input",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = showManualEntry) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualPackageDraft,
                                    onValueChange = {
                                        manualPackageDraft = it
                                        if (manualPackageError != null) manualPackageError = null
                                    },
                                    placeholder = { Text("com.example.bank") },
                                    singleLine = true,
                                    isError = manualPackageError != null,
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val normalized = BankNotificationParser.normalizePackageName(manualPackageDraft)
                                        if (!InstalledAppsHelper.isValidPackageName(normalized)) {
                                            manualPackageError = "Enter a valid package name (e.g. com.example.bank)"
                                        } else {
                                            onTogglePackage(normalized, true)
                                            manualPackageDraft = ""
                                            manualPackageError = null
                                        }
                                    },
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add package",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isNothing) "ADD" else "Add",
                                        fontFamily = headerFont,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            if (manualPackageError != null) {
                                Text(
                                    text = manualPackageError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text(
                                    text = "For headless or work-profile banking apps not shown in launcher queries.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onResetToDefault,
                    enabled = normalizedSelected != BankNotificationParser.DEFAULT_ALLOWED_PACKAGES
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset to Google Wallet",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "RESET TO WALLET" else "Reset to Google Wallet",
                        fontFamily = headerFont,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(buttonCorner),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryAccent)
                ) {
                    Text(
                        text = if (isNothing) "DONE" else "Done",
                        fontFamily = headerFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationAppRow(
    item: NotificationAppItem,
    isNothing: Boolean,
    primaryAccent: Color,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.packageName, key2 = item.isInstalled) {
        value = if (!item.isInstalled) {
            null
        } else {
            val drawable = InstalledAppsHelper.loadAppIcon(context, item.packageName) ?: return@produceState
            withContext(Dispatchers.IO) {
                runCatching {
                    drawable.toBitmap(width = 96, height = 96).asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val loaded = iconBitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = item.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(if (isNothing) 8.dp else 10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(primaryAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.label.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontWeight = FontWeight.Bold,
                    color = primaryAccent,
                    fontSize = 14.sp
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isGoogleWallet) {
                    AppBadge(
                        text = if (isNothing) "DEFAULT" else "Default",
                        color = WarmEmerald,
                        isNothing = isNothing
                    )
                } else if (item.isSuggestedFinance) {
                    AppBadge(
                        text = if (isNothing) "FINANCE" else "Finance",
                        color = WarmIndigo,
                        isNothing = isNothing
                    )
                }
                if (!item.isInstalled) {
                    AppBadge(
                        text = if (isNothing) "NOT INSTALLED" else "Not installed",
                        color = WarmAmber,
                        isNothing = isNothing
                    )
                }
            }
            Text(
                text = item.packageName,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Checkbox(
            checked = item.isSelected,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = primaryAccent
            )
        )
    }
}

@Composable
private fun AppBadge(
    text: String,
    color: Color,
    isNothing: Boolean
) {
    Surface(
        shape = RoundedCornerShape(if (isNothing) 4.dp else 6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}
