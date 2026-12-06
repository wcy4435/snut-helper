package com.snut.assistant.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.snut.assistant.data.NextHolidayInfo

@Immutable
data class SnutDesignTokens(
    val isDark: Boolean,
    val canvasBg: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val surfaceMuted: Color,
    val surfaceSubtle: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val gridHeaderBg: Color,
    val gridLine: Color
)

val LightSnutTokens = SnutDesignTokens(
    isDark = false,
    canvasBg = Color(0xFFECEFF4),
    cardBg = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFDCE2EC),
    surfaceMuted = Color(0xFFE8EDF5),
    surfaceSubtle = Color(0xFFF6F8FB),
    divider = Color(0xFFE5EAF2),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF6B7280),
    accent = Color(0xFF1677FF),
    accentSoft = Color(0xFFEBF3FF),
    gridHeaderBg = Color(0xFFF6F8FC),
    gridLine = Color(0xFFE9EEF5)
)

val DarkSnutTokens = SnutDesignTokens(
    isDark = true,
    canvasBg = Color(0xFF0A0F1E),
    cardBg = Color(0xFF141D31),
    cardBorder = Color(0x33FFFFFF),
    surfaceMuted = Color(0xFF1B2740),
    surfaceSubtle = Color(0xFF121B2E),
    divider = Color(0x22FFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2E38BDF8),
    gridHeaderBg = Color(0xFF11192C),
    gridLine = Color(0x18FFFFFF)
)

val LocalSnutColors = compositionLocalOf { LightSnutTokens }
val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Unified Theme A (Clean System White) + Theme B (Dark Liquid Glass) canvas background.
 * Zero offscreen backdrop copies so scrolling & HorizontalPager stay locked at 120fps.
 */
@Composable
fun LiquidGlassCanvasBackground(
    isDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = if (isDark) DarkSnutTokens else LightSnutTokens
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            if (isDark) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x3638BDF8), Color.Transparent),
                            center = Offset(size.width * 0.16f, size.height * 0.12f),
                            radius = size.width * 0.68f
                        ),
                        radius = size.width * 0.68f,
                        center = Offset(size.width * 0.16f, size.height * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2E8B5CF6), Color.Transparent),
                            center = Offset(size.width * 0.86f, size.height * 0.78f),
                            radius = size.width * 0.66f
                        ),
                        radius = size.width * 0.66f,
                        center = Offset(size.width * 0.86f, size.height * 0.78f)
                    )
                }
            }
        }
        CompositionLocalProvider(
            LocalSnutColors provides tokens
        ) {
            content()
        }
    }
}

/**
 * 120fps GPU-friendly Unified Card:
 * - Light (Theme A): crisp iOS/HyperOS pure white card with subtle hairline border.
 * - Dark (Theme B): zero-offscreen-pass dark translucent glass gradient with top specular rim.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    alpha: Float = 0.84f,
    content: @Composable () -> Unit
) {
    val tokens = LocalSnutColors.current

    val cardModifier = if (!tokens.isDark) {
        modifier
            .clip(shape)
            .background(tokens.cardBg)
            .border(0.8.dp, tokens.cardBorder, shape)
    } else {
        val darkFill = remember {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xD91A2640),
                    Color(0xCC111B2E)
                )
            )
        }
        val darkSpecular = remember {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        }
        modifier
            .clip(shape)
            .background(darkFill)
            .border(0.9.dp, darkSpecular, shape)
    }

    Box(modifier = cardModifier) {
        CompositionLocalProvider(LocalContentColor provides tokens.textPrimary) {
            content()
        }
    }
}

/**
 * Split iOS-26 / Kyant0 AndroidLiquidGlass Floating Island Navigation:
 * Left pill (课表/作业/成绩/工具, tap + finger scrub) + detached right circular Settings island,
 * with user-customizable width, height, and float height from screen bottom.
 */
@Composable
fun RefractiveLiquidBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop? = null,
    tabProgress: Float = selectedTab.toFloat(),
    pillWidthDp: Int = 228,
    pillHeightDp: Int = 52,
    bottomOffsetDp: Int = 28,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSnutColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val primaryItems = remember {
        listOf(
            "课表" to Icons.Default.CalendarMonth,
            "作业" to Icons.AutoMirrored.Filled.Assignment,
            "考试" to Icons.Default.School,
            "工具" to Icons.Default.Build
        )
    }
    val safeHeight = pillHeightDp.coerceIn(44, 64)
    val safeWidth = pillWidthDp.coerceIn(180, 280)
    val safeBottom = bottomOffsetDp.coerceIn(8, 56)
    val capsuleShape = remember(safeHeight) { RoundedCornerShape((safeHeight / 2f).dp) }
    val glassBg = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(Color(0xE01E293B), Color(0xE60F172A))
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0xE6E9EFF8), Color(0xE0DFE7F3))
            )
        }
    }
    val frostSurfaceBrush = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF1E293B).copy(alpha = 0.56f),
                    Color(0xFF0F172A).copy(alpha = 0.44f),
                    Color(0xFF1E293B).copy(alpha = 0.50f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFEAF0F9).copy(alpha = 0.72f),
                    Color(0xFFDCE5F2).copy(alpha = 0.58f),
                    Color(0xFFE4ECF7).copy(alpha = 0.66f)
                )
            )
        }
    }
    val borderBrush = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFF94A3B8).copy(alpha = 0.45f)
                )
            )
        }
    }

    fun applyGlassSurface(base: Modifier, shape: Shape): Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null) {
            base
                .shadow(
                    elevation = if (tokens.isDark) 18.dp else 14.dp,
                    shape = shape,
                    ambientColor = if (tokens.isDark) Color(0x66000000) else Color(0x660F172A),
                    spotColor = if (tokens.isDark) Color(0x55000000) else Color(0x520F172A)
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(18.dp.toPx())
                        lens(
                            refractionHeight = 10.dp.toPx(),
                            refractionAmount = 20.dp.toPx(),
                            chromaticAberration = true
                        )
                    },
                    onDrawSurface = {
                        drawRect(brush = frostSurfaceBrush)
                    }
                )
                .border(1.2.dp, borderBrush, shape)
        } else {
            base
                .shadow(
                    elevation = if (tokens.isDark) 14.dp else 12.dp,
                    shape = shape,
                    ambientColor = if (tokens.isDark) Color(0x55000000) else Color(0x580F172A),
                    spotColor = if (tokens.isDark) Color(0x44000000) else Color(0x480F172A)
                )
                .clip(shape)
                .background(glassBg)
                .border(1.1.dp, borderBrush, shape)
        }

    val activePillBg = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.12f))
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF8FAFC).copy(alpha = 0.88f))
            )
        }
    }

    var isDraggingPill by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedTab.coerceAtMost(3).toFloat()) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 4.dp, bottom = safeBottom.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: 4-tab Primary Liquid Glass Pill
            BoxWithConstraints(
                modifier = applyGlassSurface(
                    Modifier
                        .width(safeWidth.dp)
                        .height(safeHeight.dp),
                    capsuleShape
                ).padding(horizontal = 5.dp, vertical = 4.dp)
            ) {
                val tabWidth = maxWidth / primaryItems.size
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val activeFraction = (if (isDraggingPill) dragFraction else tabProgress.coerceIn(0f, 3f))
                val pillFade = if (isDraggingPill) 1f else (1f - (tabProgress - 3f).coerceIn(0f, 1f))
                val pillScale by animateFloatAsState(
                    targetValue = if (isDraggingPill) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "pillDragScale"
                )
                val innerRadius = ((safeHeight - 8) / 2f).coerceAtLeast(14f).dp

                if (pillFade > 0.02f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((tabWidthPx * activeFraction).roundToInt(), 0) }
                            .width(tabWidth)
                            .fillMaxHeight()
                            .scale(pillScale)
                            .alpha(pillFade)
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(innerRadius))
                            .background(activePillBg)
                            .border(
                                width = 0.9.dp,
                                color = if (tokens.isDark) Color(0x757DD3FC) else Color.White.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(innerRadius)
                            )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(tabWidthPx) {
                            var currentX = 0f
                            var lastNotifiedIdx = -1
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDraggingPill = true
                                    currentX = startOffset.x.coerceIn(0f, size.width.toFloat())
                                    val frac = ((currentX / tabWidthPx) - 0.5f).coerceIn(0f, (primaryItems.size - 1).toFloat())
                                    dragFraction = frac
                                    val idx = frac.roundToInt().coerceIn(0, primaryItems.size - 1)
                                    lastNotifiedIdx = idx
                                    if (idx != selectedTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(idx)
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    currentX = (currentX + dragAmount).coerceIn(0f, size.width.toFloat())
                                    val frac = ((currentX / tabWidthPx) - 0.5f).coerceIn(0f, (primaryItems.size - 1).toFloat())
                                    dragFraction = frac
                                    val idx = frac.roundToInt().coerceIn(0, primaryItems.size - 1)
                                    if (idx != lastNotifiedIdx) {
                                        lastNotifiedIdx = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(idx)
                                    }
                                },
                                onDragEnd = {
                                    val finalIdx = dragFraction.roundToInt().coerceIn(0, primaryItems.size - 1)
                                    isDraggingPill = false
                                    onSelect(finalIdx)
                                },
                                onDragCancel = {
                                    isDraggingPill = false
                                }
                            )
                        }
                ) {
                    val iconSize = if (safeHeight < 48) 17.dp else 19.dp
                    val labelSize = if (safeHeight < 48) 9.sp else 9.5.sp
                    primaryItems.forEachIndexed { idx, (label, icon) ->
                        val isSelected = selectedTab == idx
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.07f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tabScale_$idx"
                        )
                        val activeTint = if (tokens.isDark) tokens.accent else Color(0xFF111827)
                        val inactiveTint = if (tokens.isDark) Color(0xFFCBD5E1) else Color(0xFF4B5563)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onSelect(idx) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) activeTint else inactiveTint,
                                modifier = Modifier
                                    .size(iconSize)
                                    .scale(iconScale)
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = label,
                                fontSize = labelSize,
                                lineHeight = (labelSize.value + 1f).sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) activeTint else inactiveTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Right: Detached Circular Settings Island
            val isSettingsSelected = selectedTab == 4
            val settingsActiveFrac = if (isDraggingPill) 0f else (tabProgress - 3f).coerceIn(0f, 1f)
            val circleScale by animateFloatAsState(
                targetValue = if (isSettingsSelected) 1.07f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "settingsCircleScale"
            )
            val settingsTint = if (isSettingsSelected) {
                if (tokens.isDark) tokens.accent else Color(0xFF111827)
            } else {
                if (tokens.isDark) Color(0xFFCBD5E1) else Color(0xFF4B5563)
            }

            Box(
                modifier = applyGlassSurface(
                    Modifier
                        .size(safeHeight.dp)
                        .scale(circleScale),
                    CircleShape
                ).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSelect(4) },
                contentAlignment = Alignment.Center
            ) {
                if (settingsActiveFrac > 0.02f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .alpha(settingsActiveFrac)
                            .clip(CircleShape)
                            .background(activePillBg)
                            .border(
                                width = 0.9.dp,
                                color = if (tokens.isDark) Color(0x757DD3FC) else Color.White.copy(alpha = 0.94f),
                                shape = CircleShape
                            )
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = settingsTint,
                        modifier = Modifier.size(if (safeHeight < 48) 17.dp else 19.dp)
                    )
                    if (safeHeight >= 48) {
                        Text(
                            text = "设置",
                            fontSize = 8.5.sp,
                            lineHeight = 9.5.sp,
                            fontWeight = if (isSettingsSelected) FontWeight.Bold else FontWeight.Medium,
                            color = settingsTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Visible proportional vertical scrollbar for any LazyColumn across the app.
 */
@Composable
fun LazyListVerticalScrollbar(
    listState: LazyListState,
    bottomPadding: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSnutColors.current
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(0) }

    val layoutInfo = listState.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    if (visibleItems.isEmpty() || !canScroll) return

    val thumbAlpha by animateFloatAsState(
        targetValue = if (listState.isScrollInProgress) 0.88f else 0.44f,
        label = "lazyScrollAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 10.dp, bottom = bottomPadding, end = 3.dp)
            .width(4.dp)
            .onSizeChanged { trackHeightPx = it.height }
    ) {
        if (trackHeightPx > 0) {
            val totalItems = layoutInfo.totalItemsCount.coerceAtLeast(1)
            val avgItemPx = (visibleItems.sumOf { it.size }.toFloat() / visibleItems.size).coerceAtLeast(1f)
            val spacingPx = layoutInfo.mainAxisItemSpacing.toFloat()
            val viewportPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat().coerceAtLeast(1f)
            val estimatedTotalPx = (avgItemPx * totalItems + spacingPx * (totalItems - 1)).coerceAtLeast(viewportPx + 1f)
            val maxScrollPx = (estimatedTotalPx - viewportPx).coerceAtLeast(1f)
            val currentScrollPx = (listState.firstVisibleItemIndex * (avgItemPx + spacingPx) + listState.firstVisibleItemScrollOffset)
                .coerceIn(0f, maxScrollPx)

            val minThumbPx = with(density) { 28.dp.toPx() }
            val thumbHeightPx = (trackHeightPx * (viewportPx / estimatedTotalPx))
                .coerceIn(minThumbPx, trackHeightPx.toFloat())
            val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
            val thumbOffsetPx = (maxOffsetPx * (currentScrollPx / maxScrollPx)).roundToInt()

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (tokens.isDark) Color.White.copy(alpha = 0.08f)
                        else Color(0xFF94A3B8).copy(alpha = 0.14f)
                    )
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffsetPx) }
                    .width(4.dp)
                    .height(with(density) { thumbHeightPx.toDp() })
                    .alpha(thumbAlpha)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.accent)
            )
        }
    }
}

/**
 * Visible proportional vertical scrollbar for ScrollState containers (e.g., zoomed timetable grid).
 */
@Composable
fun VerticalScrollStateBar(
    scrollState: ScrollState,
    bottomPadding: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    if (scrollState.maxValue <= 0) return
    val tokens = LocalSnutColors.current
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(0) }
    val thumbAlpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 0.88f else 0.44f,
        label = "scrollStateAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 6.dp, bottom = bottomPadding, end = 3.dp)
            .width(3.5.dp)
            .onSizeChanged { trackHeightPx = it.height }
    ) {
        if (trackHeightPx > 0) {
            val totalPx = (trackHeightPx + scrollState.maxValue).toFloat().coerceAtLeast(1f)
            val minThumbPx = with(density) { 26.dp.toPx() }
            val thumbHeightPx = (trackHeightPx * (trackHeightPx / totalPx)).coerceIn(minThumbPx, trackHeightPx.toFloat())
            val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
            val thumbOffsetPx = (maxOffsetPx * (scrollState.value.toFloat() / scrollState.maxValue)).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffsetPx) }
                    .width(3.5.dp)
                    .height(with(density) { thumbHeightPx.toDp() })
                    .alpha(thumbAlpha)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.accent)
            )
        }
    }
}

/**
 * Compact circular ring countdown adapting cleanly to both Theme A (Light) and Theme B (Dark).
 */
@Composable
fun HolidayCountdownRing(
    info: NextHolidayInfo,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalSnutColors.current
    val bgColor = if (tokens.isDark) Color(0xFF172238) else Color.White
    val borderColor = if (tokens.isDark) Color(0x3838BDF8) else Color(0xFFE2E8F0)
    val trackColor = if (tokens.isDark) Color(0x28FFFFFF) else Color(0xFFE2E8F0)
    val ringColor = tokens.accent

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                val pad = 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * info.progress,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = stroke
                )
            }
            Text(
                text = "${info.daysRemaining}",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ringColor,
                maxLines = 1
            )
        }
        Column {
            Text(
                text = "距${info.name}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary,
                lineHeight = 11.sp,
                maxLines = 1
            )
            Text(
                text = "${info.daysRemaining}天",
                fontSize = 9.sp,
                color = ringColor,
                lineHeight = 10.sp,
                maxLines = 1
            )
        }
    }
}
