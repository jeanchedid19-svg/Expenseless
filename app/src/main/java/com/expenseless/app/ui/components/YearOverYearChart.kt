package com.expenseless.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald

/**
 * Dual-bar Year-over-Year comparison chart (Current Year vs. Previous Year) honoring
 * Warm/Nothing themes and Privacy Blur masking.
 */
@Composable
fun YearOverYearChart(
    currentYearLabel: String,
    previousYearLabel: String,
    currentValues: List<Double>,
    previousValues: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val isNothing = LocalIsNothingTheme.current
    val isPrivacy = LocalPrivacyBlurEnabled.current
    val currentColor = if (isNothing) NothingRed else WarmCoral
    val previousColor = if (isNothing) Color.White.copy(alpha = 0.4f) else WarmEmerald.copy(alpha = 0.55f)
    val maxVal = (currentValues + previousValues).maxOrNull()?.takeIf { it > 0.0 } ?: 1.0

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$currentYearLabel vs $previousYearLabel", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (isPrivacy) {
                Text("Masked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = labels.size.coerceAtLeast(1)
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.3f).coerceAtLeast(8f)
            val maxHeight = size.height - 12f
            for (i in 0 until count) {
                val curRatio = if (isPrivacy) 0.45f else ((currentValues.getOrNull(i) ?: 0.0) / maxVal).toFloat().coerceIn(0f, 1f)
                val prevRatio = if (isPrivacy) 0.35f else ((previousValues.getOrNull(i) ?: 0.0) / maxVal).toFloat().coerceIn(0f, 1f)
                val centerX = groupWidth * i + groupWidth / 2f
                val prevH = prevRatio * maxHeight
                val curH = curRatio * maxHeight
                drawRect(
                    color = previousColor,
                    topLeft = Offset(centerX - barWidth - 3f, size.height - prevH),
                    size = Size(barWidth, prevH)
                )
                drawRect(
                    color = currentColor,
                    topLeft = Offset(centerX + 3f, size.height - curH),
                    size = Size(barWidth, curH)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            labels.forEach { label ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
