package com.expenseless.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import kotlin.math.roundToInt

private data class FloatingNavTabItem(
    val label: String,
    val nothingLabel: String,
    val icon: ImageVector
)

private val navTabs = listOf(
    FloatingNavTabItem("Overview", "OVERVIEW", Icons.Default.Dashboard),
    FloatingNavTabItem("Activity", "ACTIVITY", Icons.AutoMirrored.Filled.ReceiptLong),
    FloatingNavTabItem("Cash Flow", "CASH FLOW", Icons.Default.AccountBalance),
    FloatingNavTabItem("Invest", "INVEST", Icons.AutoMirrored.Filled.TrendingUp)
)

@Composable
fun FloatingBottomNavBar(
    currentPage: Int,
    pageOffsetFraction: Float,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isNothing = LocalIsNothingTheme.current
    val outerShape = RoundedCornerShape(if (isNothing) 22.dp else 30.dp)
    val pillShape = RoundedCornerShape(if (isNothing) 16.dp else 24.dp)
    val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val containerColor = if (isNothing) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val borderColor = if (isNothing) {
        MaterialTheme.colorScheme.outline
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
    }
    val indicatorFill = if (isNothing) {
        NothingRed.copy(alpha = 0.18f)
    } else {
        accentColor.copy(alpha = 0.14f)
    }
    val indicatorBorder = if (isNothing) {
        NothingRed.copy(alpha = 0.72f)
    } else {
        accentColor.copy(alpha = 0.35f)
    }
    val fractionalPosition = (currentPage + pageOffsetFraction).coerceIn(0f, (navTabs.size - 1).toFloat())

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(64.dp),
        shape = outerShape,
        color = containerColor,
        shadowElevation = if (isNothing) 4.dp else 12.dp,
        tonalElevation = if (isNothing) 0.dp else 4.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val slotWidth = maxWidth / navTabs.size

            // Smooth sliding active pill synced directly to pager swipe offset
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .offset {
                        IntOffset(
                            x = (fractionalPosition * slotWidth.toPx()).roundToInt(),
                            y = 0
                        )
                    }
                    .clip(pillShape)
                    .background(indicatorFill)
                    .border(1.dp, indicatorBorder, pillShape)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navTabs.forEachIndexed { index, item ->
                    val isSelected = currentPage == index
                    val contentColor = if (isSelected) {
                        accentColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable { onSelectPage(index) }
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isNothing) item.nothingLabel else item.label,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
