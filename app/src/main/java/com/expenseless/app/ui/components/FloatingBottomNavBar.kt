package com.expenseless.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.ui.theme.LocalIsDarkTheme
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import kotlin.math.abs
import kotlin.math.roundToInt

private data class FloatingNavTabItem(
    val label: String,
    val nothingLabel: String,
    val icon: ImageVector
)

private val navTabs = listOf(
    FloatingNavTabItem("Overview", "HOME", Icons.Default.Dashboard),
    FloatingNavTabItem("Activity", "LIST", Icons.AutoMirrored.Filled.ReceiptLong),
    FloatingNavTabItem("Cash Flow", "FLOW", Icons.Default.AccountBalance),
    FloatingNavTabItem("Invest", "INV", Icons.AutoMirrored.Filled.TrendingUp),
    FloatingNavTabItem("Hubs", "HUBS", Icons.Default.GridView)
)

@Composable
fun FloatingBottomNavBar(
    currentPageProvider: () -> Int,
    offsetFractionProvider: () -> Float,
    onSelectPage: (Int) -> Unit,
    onAddExpense: (() -> Unit)? = null,
    onAddExpenseByVoice: (() -> Unit)? = null,
    onAddExpenseByCamera: (() -> Unit)? = null,
    onOpenTransfer: (() -> Unit)? = null,
    onAddStock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current

    val outerShape = RoundedCornerShape(if (isNothing) 24.dp else 32.dp)
    val pillShape = RoundedCornerShape(if (isNothing) 18.dp else 26.dp)
    val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var lastScrubTab by remember { mutableIntStateOf(0) }
    var isQuickCaptureExpanded by remember { mutableStateOf(false) }

    // Recomputes only when crossing integer page boundaries (never on every swipe frame)
    val activeTab by remember(currentPageProvider) {
        derivedStateOf { currentPageProvider().coerceIn(0, navTabs.size - 1) }
    }
    LaunchedEffect(activeTab) {
        isQuickCaptureExpanded = false
    }
    val supportsQuickCaptureMenu = (onAddExpenseByVoice != null || onAddExpenseByCamera != null) &&
        activeTab != 2 && activeTab != 3
    val fabRotation by animateFloatAsState(
        targetValue = if (isQuickCaptureExpanded && supportsQuickCaptureMenu) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "fab_rotation"
    )

    val glassWashBrush = remember(isNothing, isDark) {
        when {
            isNothing -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF141414).copy(alpha = 0.90f),
                    Color(0xFF0A0A0A).copy(alpha = 0.84f)
                )
            )
            isDark -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF241E33).copy(alpha = 0.88f),
                    Color(0xFF14101E).copy(alpha = 0.80f)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFFFDF8F5).copy(alpha = 0.78f)
                )
            )
        }
    }

    val lensTopSheenBrush = remember(isNothing, isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark || isNothing) 0.16f else 0.45f),
                Color.Transparent
            )
        )
    }

    val topSheenBrush = remember(isNothing, isDark) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isDark || isNothing) 0.14f else 0.36f),
            0.38f to Color.Transparent
        )
    }

    val outerSpecularRim = remember(isNothing, isDark, accentColor) {
        when {
            isNothing -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.32f),
                    Color.White.copy(alpha = 0.08f),
                    NothingRed.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.18f)
                )
            )
            isDark -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.10f),
                    accentColor.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.22f)
                )
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color.White.copy(alpha = 0.28f),
                    accentColor.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.62f)
                )
            )
        }
    }

    val lensFillBrush = remember(isNothing, isDark, accentColor) {
        when {
            isNothing -> Brush.verticalGradient(
                colors = listOf(
                    NothingRed.copy(alpha = 0.28f),
                    NothingRed.copy(alpha = 0.16f)
                )
            )
            isDark -> Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.30f),
                    accentColor.copy(alpha = 0.16f)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.68f),
                    accentColor.copy(alpha = 0.14f)
                )
            )
        }
    }

    val lensSpecularRim = remember(isNothing, isDark, accentColor) {
        when {
            isNothing -> Brush.linearGradient(
                colors = listOf(
                    NothingRed.copy(alpha = 0.82f),
                    Color.White.copy(alpha = 0.24f),
                    NothingRed.copy(alpha = 0.45f)
                )
            )
            isDark -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.42f),
                    accentColor.copy(alpha = 0.32f),
                    Color.White.copy(alpha = 0.20f)
                )
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.55f)
                )
            )
        }
    }

    val scrubStretch by animateFloatAsState(
        targetValue = if (isScrubbing) 0.08f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquidLensScrubStretch"
    )

    val hasInlineFab = onAddExpense != null || onOpenTransfer != null || onAddStock != null
    val fabRimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.56f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    }

    Box(modifier = modifier.fillMaxWidth()) {
        androidx.activity.compose.BackHandler(enabled = isQuickCaptureExpanded && supportsQuickCaptureMenu) {
            isQuickCaptureExpanded = false
        }

        AnimatedVisibility(
            visible = isQuickCaptureExpanded && supportsQuickCaptureMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isDark || isNothing) 0.45f else 0.25f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { isQuickCaptureExpanded = false }
            )
        }

        AnimatedVisibility(
            visible = isQuickCaptureExpanded && supportsQuickCaptureMenu,
            enter = fadeIn() + slideInVertically { it / 2 } + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + slideOutVertically { it / 2 } + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 88.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onAddExpenseByCamera != null) {
                    QuickCaptureMenuRow(
                        label = "Camera / Invoice",
                        icon = Icons.Default.CameraAlt,
                        accentColor = accentColor,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isQuickCaptureExpanded = false
                            onAddExpenseByCamera()
                        }
                    )
                }
                if (onAddExpenseByVoice != null) {
                    QuickCaptureMenuRow(
                        label = "Voice",
                        icon = Icons.Default.Mic,
                        accentColor = accentColor,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isQuickCaptureExpanded = false
                            onAddExpenseByVoice()
                        }
                    )
                }
                if (onAddExpense != null) {
                    QuickCaptureMenuRow(
                        label = "New Transaction",
                        icon = Icons.Default.Edit,
                        accentColor = accentColor,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isQuickCaptureExpanded = false
                            onAddExpense()
                        }
                    )
                }
            }
        }

    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .shadow(
                    elevation = if (isNothing) 8.dp else 18.dp,
                    shape = outerShape,
                    clip = false,
                    ambientColor = if (isDark || isNothing) Color.Black else Color.Black.copy(alpha = 0.24f),
                    spotColor = if (isDark || isNothing) Color.Black else Color.Black.copy(alpha = 0.28f)
                )
                .clip(outerShape)
        ) {
        // Translucent frosted glass wash + inner top highlight sheen + 3D specular rim
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(glassWashBrush)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(topSheenBrush)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(width = 1.2.dp, brush = outerSpecularRim, shape = outerShape)
        )

        // Interactive Liquid Lens & tab slots with horizontal drag-to-scrub (committed on release)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(navTabs.size) {
                    val totalWidthPx = size.width.toFloat().coerceAtLeast(1f)
                    val slotWidthPx = totalWidthPx / navTabs.size
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isScrubbing = true
                            val targetTab = (startOffset.x / slotWidthPx)
                                .toInt()
                                .coerceIn(0, navTabs.size - 1)
                            scrubFraction = ((startOffset.x / totalWidthPx) * navTabs.size - 0.5f)
                                .coerceIn(0f, (navTabs.size - 1).toFloat())
                            lastScrubTab = targetTab
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = ((change.position.x / totalWidthPx) * navTabs.size - 0.5f)
                                .coerceIn(0f, (navTabs.size - 1).toFloat())
                            val hoveredTab = (change.position.x / slotWidthPx)
                                .toInt()
                                .coerceIn(0, navTabs.size - 1)
                            if (hoveredTab != lastScrubTab) {
                                lastScrubTab = hoveredTab
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val target = lastScrubTab
                            isScrubbing = false
                            onSelectPage(target)
                        },
                        onDragCancel = {
                            isScrubbing = false
                        }
                    )
                }
        ) {
            val slotWidth = maxWidth / navTabs.size

            // Glossy Liquid Lens active indicator: reads offsetFractionProvider ONLY inside layout/draw phases
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .offset {
                        val pos = if (isScrubbing) {
                            scrubFraction
                        } else {
                            (currentPageProvider() + offsetFractionProvider())
                                .coerceIn(0f, (navTabs.size - 1).toFloat())
                        }
                        IntOffset(
                            x = (pos * slotWidth.toPx()).roundToInt(),
                            y = 0
                        )
                    }
                    .graphicsLayer {
                        val swipeStretch = if (isScrubbing) {
                            scrubStretch
                        } else {
                            (abs(offsetFractionProvider()) * 0.22f).coerceIn(0f, 0.14f)
                        }
                        scaleX = 1f + swipeStretch
                        scaleY = 1f - swipeStretch * 0.35f
                    }
                    .clip(pillShape)
                    .background(lensFillBrush)
                    .border(width = 1.dp, brush = lensSpecularRim, shape = pillShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(lensTopSheenBrush)
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navTabs.forEachIndexed { index, item ->
                    val isSelected = if (isScrubbing) lastScrubTab == index else activeTab == index
                    val contentColor = when {
                        isSelected -> accentColor
                        isNothing -> Color.White.copy(alpha = 0.72f)
                        isDark -> Color.White.copy(alpha = 0.74f)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectPage(index)
                            }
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
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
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

        if (hasInlineFab) {
            val fabShape = if (isNothing) RoundedCornerShape(18.dp) else CircleShape
            val fabIcon = if (activeTab == 2) Icons.AutoMirrored.Filled.CompareArrows else Icons.Default.Add
            val fabDescription = when {
                isQuickCaptureExpanded && supportsQuickCaptureMenu -> "Close Quick Capture Menu"
                activeTab == 2 -> "Internal Transfer"
                activeTab == 3 -> "Track Stock"
                else -> "Add Expense"
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(
                        elevation = if (isNothing) 8.dp else 14.dp,
                        shape = fabShape,
                        clip = false,
                        ambientColor = accentColor.copy(alpha = 0.35f),
                        spotColor = accentColor.copy(alpha = 0.40f)
                    )
                    .clip(fabShape)
                    .background(accentColor)
                    .border(1.dp, fabRimBrush, fabShape)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (activeTab) {
                            2 -> onOpenTransfer?.invoke()
                            3 -> onAddStock?.invoke()
                            else -> {
                                if (supportsQuickCaptureMenu) {
                                    isQuickCaptureExpanded = !isQuickCaptureExpanded
                                } else {
                                    onAddExpense?.invoke()
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fabIcon,
                    contentDescription = fabDescription,
                    tint = Color.White,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = fabRotation }
                )
            }
        }
    }
    }
}

@Composable
private fun QuickCaptureMenuRow(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    isNothing: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (isNothing) 16.dp else 24.dp)
    val bgColor = when {
        isNothing -> Color(0xFF141414)
        isDark -> Color(0xFF241E33)
        else -> Color.White
    }
    val borderColor = if (isNothing) Color.White.copy(alpha = 0.2f) else accentColor.copy(alpha = 0.22f)
    val textColor = if (isDark || isNothing) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onClick,
        shape = shape,
        color = bgColor,
        shadowElevation = if (isNothing) 6.dp else 10.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNothing) label.uppercase() else label,
                fontSize = 13.sp,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(if (isNothing) RoundedCornerShape(12.dp) else CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
