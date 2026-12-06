package com.expenseless.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
    FloatingNavTabItem("Overview", "OVERVIEW", Icons.Default.Dashboard),
    FloatingNavTabItem("Activity", "ACTIVITY", Icons.AutoMirrored.Filled.ReceiptLong),
    FloatingNavTabItem("Cash Flow", "CASH FLOW", Icons.Default.AccountBalance),
    FloatingNavTabItem("Invest", "INVEST", Icons.AutoMirrored.Filled.TrendingUp)
)

@RequiresApi(Build.VERSION_CODES.S)
private fun createLiquidGlassRenderEffect(): androidx.compose.ui.graphics.RenderEffect {
    val blurEffect = RenderEffect.createBlurEffect(20f, 20f, Shader.TileMode.CLAMP)
    val saturationMatrix = ColorMatrix().apply { setSaturation(1.35f) }
    val colorEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(saturationMatrix))
    return RenderEffect.createChainEffect(colorEffect, blurEffect).asComposeRenderEffect()
}

@Composable
fun FloatingBottomNavBar(
    currentPageProvider: () -> Int,
    offsetFractionProvider: () -> Float,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdropLayer: GraphicsLayer? = null,
    backdropOriginInRoot: Offset = Offset.Zero
) {
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current

    val outerShape = RoundedCornerShape(if (isNothing) 24.dp else 32.dp)
    val pillShape = RoundedCornerShape(if (isNothing) 18.dp else 26.dp)
    val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary

    var barOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var lastScrubTab by remember { mutableIntStateOf(0) }

    // Recomputes only when crossing integer page boundaries (never on every swipe frame)
    val activeTab by remember(currentPageProvider) {
        derivedStateOf { currentPageProvider().coerceIn(0, navTabs.size - 1) }
    }

    // Memoize RenderEffect once so graphicsLayer does zero allocations per frame
    val memoizedGlassRenderEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            createLiquidGlassRenderEffect()
        } else {
            null
        }
    }

    val glassWashBrush = remember(isNothing, isDark) {
        when {
            isNothing -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF141414).copy(alpha = 0.64f),
                    Color(0xFF0A0A0A).copy(alpha = 0.54f)
                )
            )
            isDark -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF241E33).copy(alpha = 0.58f),
                    Color(0xFF14101E).copy(alpha = 0.46f)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.34f)
                )
            )
        }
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

    val canDrawLiveBackdrop = backdropLayer != null &&
        backdropLayer.size.width > 0 &&
        backdropLayer.size.height > 0

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(66.dp)
            .shadow(
                elevation = if (isNothing) 8.dp else 18.dp,
                shape = outerShape,
                clip = false,
                ambientColor = if (isDark || isNothing) Color.Black else Color.Black.copy(alpha = 0.24f),
                spotColor = if (isDark || isNothing) Color.Black else Color.Black.copy(alpha = 0.28f)
            )
            .onGloballyPositioned { coords ->
                barOriginInRoot = coords.positionInRoot()
            }
            .clip(outerShape)
    ) {
        // 1. Live refracted backdrop layer (Android 12+ RenderEffect Gaussian blur + saturation vibrancy)
        if (canDrawLiveBackdrop && backdropLayer != null) {
            val offsetX = backdropOriginInRoot.x - barOriginInRoot.x
            val offsetY = backdropOriginInRoot.y - barOriginInRoot.y
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (memoizedGlassRenderEffect != null) {
                            renderEffect = memoizedGlassRenderEffect
                        }
                    }
                    .drawBehind {
                        translate(left = offsetX, top = offsetY) {
                            drawLayer(backdropLayer)
                        }
                    }
            )
        }

        // 2. Translucent frosted glass wash + inner top highlight sheen + 3D specular rim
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

        // 3. Interactive Liquid Lens & tab slots with horizontal drag-to-scrub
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
                            onSelectPage(targetTab)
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
                                onSelectPage(hoveredTab)
                            }
                        },
                        onDragEnd = {
                            isScrubbing = false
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
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark || isNothing) 0.16f else 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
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
