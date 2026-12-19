package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.MileageEntryEntity
import com.expenseless.app.domain.FrenchMileageCalculator
import com.expenseless.app.domain.VehicleType
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MileageSheet(
    entries: List<MileageEntryEntity>,
    onAddEntry: (MileageEntryEntity) -> Unit,
    onDeleteEntry: (MileageEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var origin by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var distanceText by remember { mutableStateOf("") }
    var isRoundTrip by remember { mutableStateOf(true) }
    var cv by remember { mutableIntStateOf(5) }
    var isElectric by remember { mutableStateOf(false) }

    val oneWayKm = distanceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalKm = if (isRoundTrip) oneWayKm * 2.0 else oneWayKm
    val ytdKm = remember(entries) {
        val currentYear = LocalDate.now().year
        entries.filter { it.fiscalYear == currentYear }.sumOf { it.totalDistanceKm }
    }
    val previewAllowance = remember(ytdKm, totalKm, cv, isElectric) {
        FrenchMileageCalculator.calculateMarginalAllowance(
            ytdKmBefore = ytdKm,
            tripKm = totalKm,
            vehicleType = VehicleType.CAR,
            fiscalHorsepowerCv = cv,
            isElectric = isElectric
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Mileage Allowance (Barème FR)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.US, "YTD Logged: %.0f km • Total Claimed: %.2f €", ytdKm, entries.sumOf { it.calculatedAmountEur }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("Origin") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destination") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = distanceText,
                onValueChange = { distanceText = it },
                label = { Text("One-way distance (km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(3, 4, 5, 6, 7).forEach { value ->
                    FilterChip(
                        selected = cv == value,
                        onClick = { cv = value },
                        label = { Text("${value}CV") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Round trip (×2)")
                Switch(checked = isRoundTrip, onCheckedChange = { isRoundTrip = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Electric vehicle (+20%)")
                Switch(checked = isElectric, onCheckedChange = { isElectric = it })
            }

            Button(
                onClick = {
                    if (totalKm <= 0.0) return@Button
                    val today = LocalDate.now()
                    onAddEntry(
                        MileageEntryEntity(
                            dateEpochDay = today.toEpochDay(),
                            fiscalYear = today.year,
                            origin = origin.ifBlank { "Home" },
                            destination = destination.ifBlank { "Client" },
                            isRoundTrip = isRoundTrip,
                            oneWayDistanceKm = oneWayKm,
                            totalDistanceKm = totalKm,
                            vehicleType = "CAR",
                            fiscalHorsepowerCv = cv,
                            isElectric = isElectric,
                            ytdKmBeforeEntry = ytdKm,
                            calculatedAmountEur = previewAllowance
                        )
                    )
                    origin = ""
                    destination = ""
                    distanceText = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = totalKm > 0.0
            ) {
                Text(String.format(Locale.US, "Log %.0f km (+%.2f €)", totalKm, previewAllowance))
            }

            if (entries.isNotEmpty()) {
                entries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${entry.origin} → ${entry.destination}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = String.format(Locale.US, "%.0f km • %dCV%s • %.2f €", entry.totalDistanceKm, entry.fiscalHorsepowerCv, if (entry.isElectric) " EV" else "", entry.calculatedAmountEur),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteEntry(entry) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
