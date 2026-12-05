package com.snut.assistant.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.snut.assistant.data.NextHolidayInfo

/**
 * CompositionLocal holding the background LayerBackdrop so every GlassCard
 * across Assignments, Grades, Tools, and Settings gets genuine Kyant0 AndroidLiquidGlass
 * refraction on Android 13+ (and crisp frosted glass fallback on Android 8–12).
 */
val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Soft luminous mesh-style Liquid Glass canvas background.
 * Captures its ambient pastel gradient into LocalGlassBackdrop so all LiquidGlassCards
 * refract the live luminous canvas underneath.
 */
@Composable
fun LiquidGlassCanvasBackground(content: @Composable () -> Unit) {
    val bgBackdrop = rememberLayerBackdrop()
    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1: Luminous ambient gradient canvas captured into bgBackdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(bgBackdrop)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFE0ECFF),
                            Color(0xFFEEF6FF),
                            Color(0xFFF0ECFF)
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x883B82F6), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.10f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.14f, size.height * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x780EA5E9), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.44f),
                        radius = size.width * 0.66f
                    ),
                    radius = size.width * 0.66f,
                    center = Offset(size.width * 0.88f, size.height * 0.44f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x6C8B5CF6), Color.Transparent),
                        center = Offset(size.width * 0.24f, size.height * 0.86f),
                        radius = size.width * 0.68f
                    ),
                    radius = size.width * 0.68f,
                    center = Offset(size.width * 0.24f, size.height * 0.86f)
                )
            }
        }
        // Layer 2: Foreground app content receiving bgBackdrop
        CompositionLocalProvider(LocalGlassBackdrop provides bgBackdrop) {
            content()
        }
    }
}

/**
 * Luminous Kyant0 AndroidLiquidGlass Card used across Homework, Grades, Tools, and Settings.
 * On Android 13+: real-time vibrancy + blur + refractive lens edge with chromatic aberration.
 * On Android 8–12: crisp high-translucency frosted glass with top specular border.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    alpha: Float = 0.46f,
    content: @Composable () -> Unit
) {
    val bgBackdrop = LocalGlassBackdrop.current
    val specularBorder = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFBBD3FA).copy(alpha = 0.58f)
            )
        )
    }
    val cardModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bgBackdrop != null) {
        modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color(0x201E3A8A),
                spotColor = Color(0x181E3A8A)
            )
            .drawBackdrop(
                backdrop = bgBackdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 14.dp.toPx(),
                        refractionAmount = 26.dp.toPx(),
                        chromaticAberration = true
                    )
                },
                onDrawSurface = {
                    drawRect(Color.White.copy(alpha = alpha.coerceIn(0.36f, 0.62f)))
                }
            )
            .border(1.1.dp, specularBorder, shape)
    } else {
        modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color(0x181E3A8A),
                spotColor = Color(0x141E3A8A)
            )
            .clip(shape)
            .background(Color.White.copy(alpha = 0.80f))
            .border(1.dp, specularBorder, shape)
    }
    Box(modifier = cardModifier) {
        content()
    }
}

/**
 * Floating iOS-26 / Kyant0 AndroidLiquidGlass Bottom Navigation Capsule.
 * Uses real-time AGSL vibrancy + blur + refractive lens on Android 13+ (API 33+)
 * and gracefully falls back to translucent frosted glass on Android 8–12.
 */
@Composable
fun RefractiveLiquidBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val items = remember {
        listOf(
            "课表" to Icons.Default.CalendarMonth,
            "作业" to Icons.AutoMirrored.Filled.Assignment,
            "成绩" to Icons.Default.School,
            "工具" to Icons.Default.Build,
            "设置" to Icons.Default.Settings
        )
    }
    val capsuleShape = remember { RoundedCornerShape(28.dp) }
    val borderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFFBBD2F8).copy(alpha = 0.55f)
            )
        )
    }

    val barModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .shadow(18.dp, capsuleShape, ambientColor = Color(0x2E1E3A8A), spotColor = Color(0x2E1E3A8A))
            .drawBackdrop(
                backdrop = backdrop,
                shape = { capsuleShape },
                effects = {
                    vibrancy()
                    blur(2.5.dp.toPx())
                    lens(
                        refractionHeight = 20.dp.toPx(),
                        refractionAmount = 42.dp.toPx(),
                        chromaticAberration = true
                    )
                },
                onDrawSurface = {
                    drawRect(Color.White.copy(alpha = 0.22f))
                }
            )
            .border(1.2.dp, borderBrush, capsuleShape)
    } else {
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .shadow(14.dp, capsuleShape, ambientColor = Color(0x221E40AF), spotColor = Color(0x221E40AF))
            .clip(capsuleShape)
            .background(Color.White.copy(alpha = 0.78f))
            .border(1.2.dp, borderBrush, capsuleShape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = barModifier.padding(horizontal = 6.dp, vertical = 5.dp)
        ) {
            val tabWidth = maxWidth / items.size
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * selectedTab,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "liquidPillSlide"
            )

            // Sliding clear liquid-glass indicator pill
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 3.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color(0xFFBFDBFE).copy(alpha = 0.42f)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(22.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { idx, (label, icon) ->
                    val isSelected = selectedTab == idx
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "tabScale_$idx"
                    )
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
                            tint = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF475569),
                            modifier = Modifier
                                .size(20.dp)
                                .scale(iconScale)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF475569),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact circular ring countdown to the next Chinese statutory holiday.
 */
@Composable
fun HolidayCountdownRing(
    info: NextHolidayInfo,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF0F7FF).copy(alpha = 0.92f))
            .border(0.7.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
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
                    color = Color(0xFFDBEAFE),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color(0xFF2563EB), Color(0xFF0EA5E9), Color(0xFF2563EB))
                    ),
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
                color = Color(0xFF1D4ED8),
                maxLines = 1
            )
        }
        Column {
            Text(
                text = "距${info.name}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E3A8A),
                lineHeight = 11.sp,
                maxLines = 1
            )
            Text(
                text = "${info.daysRemaining}天",
                fontSize = 9.sp,
                color = Color(0xFF3B82F6),
                lineHeight = 10.sp,
                maxLines = 1
            )
        }
    }
}
