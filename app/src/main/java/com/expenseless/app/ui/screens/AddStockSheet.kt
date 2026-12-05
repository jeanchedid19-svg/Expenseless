package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.StockSearchResult
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmEmerald
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddStockSheet(
    existingSymbols: Set<String>,
    searchResults: List<StockSearchResult>,
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
    onAddStock: (symbol: String, displayName: String, exchange: String, currency: String, assetType: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    var query by remember { mutableStateOf("") }
    val normalizedExisting = remember(existingSymbols) {
        existingSymbols.map { it.trim().uppercase(Locale.ROOT) }.toSet()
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
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "TRACK STOCK / ETF" else "Track Stock or ETF",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Search live symbols (Yahoo Finance) or tap a popular ticker",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { next ->
                    query = next
                    onQueryChanged(next)
                },
                label = { Text(if (isNothing) "SYMBOL OR COMPANY" else "Search ticker or company") },
                placeholder = { Text("AAPL, CW8.PA, NVDA, LVMH...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            onQueryChanged("")
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )

            if (isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = accentColor
                )
            }

            val cleanManualSymbol = query.trim().uppercase(Locale.ROOT)
            if (cleanManualSymbol.isNotEmpty()) {
                val alreadyTracked = cleanManualSymbol in normalizedExisting
                OutlinedButton(
                    onClick = {
                        if (!alreadyTracked) {
                            onAddStock(
                                cleanManualSymbol,
                                cleanManualSymbol,
                                "",
                                StockMarketParser.inferCurrencyForSymbol(cleanManualSymbol),
                                "STOCK"
                            )
                            onDismiss()
                        }
                    },
                    enabled = !alreadyTracked,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (alreadyTracked) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (alreadyTracked) {
                            "$cleanManualSymbol is already in watchlist"
                        } else {
                            "Track symbol \"$cleanManualSymbol\" directly"
                        },
                        fontFamily = titleFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (searchResults.isNotEmpty()) {
                Text(
                    text = if (isNothing) "LIVE RESULTS" else "Search Results",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchResults, key = { it.symbol }) { result ->
                        val isTracked = result.symbol.uppercase(Locale.ROOT) in normalizedExisting
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isTracked) {
                                    onAddStock(
                                        result.symbol,
                                        result.displayName,
                                        result.exchange,
                                        result.currency,
                                        result.assetType
                                    )
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${result.symbol} • ${result.displayName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            result.exchange.takeIf { it.isNotBlank() },
                                            result.assetType,
                                            result.currency
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isTracked) "ADDED" else "+ ADD",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTracked) WarmEmerald else accentColor
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (isNothing) "POPULAR PRESETS" else "Popular Stocks & ETFs",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StockMarketParser.popularPresets.forEach { preset ->
                    val isAdded = preset.symbol.uppercase(Locale.ROOT) in normalizedExisting
                    FilterChip(
                        selected = isAdded,
                        onClick = {
                            if (!isAdded) {
                                onAddStock(
                                    preset.symbol,
                                    preset.displayName,
                                    preset.exchange,
                                    preset.currency,
                                    preset.assetType
                                )
                                onDismiss()
                            }
                        },
                        leadingIcon = if (isAdded) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = preset.symbol,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmEmerald,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
