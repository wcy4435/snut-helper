package com.snut.assistant.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.ui.draw.drawWithCache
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
data class AppSkinMeta(
    val id: Int,
    val name: String,
    val subtitle: String,
    val accent: Color,
    val previewBg: Color,
    val swatchDots: List<Color>
)

val AppSkins = listOf(
    AppSkinMeta(
        id = 0,
        name = "冰川蓝",
        subtitle = "经典通透",
        accent = Color(0xFF1677FF),
        previewBg = Color(0xFFECEFF4),
        swatchDots = listOf(Color(0xFF1677FF), Color(0xFF0F766E), Color(0xFF6D28D9))
    ),
    AppSkinMeta(
        id = 1,
        name = "瓷白马卡龙",
        subtitle = "柔雾粉彩",
        accent = Color(0xFF2555E8),
        previewBg = Color(0xFFF5F7FA),
        swatchDots = listOf(Color(0xFFF6F0D2), Color(0xFFDCEBF9), Color(0xFFF8DFE4))
    ),
    AppSkinMeta(
        id = 2,
        name = "樱花蜜桃",
        subtitle = "温柔甜粉",
        accent = Color(0xFFE11D48),
        previewBg = Color(0xFFFDF5F7),
        swatchDots = listOf(Color(0xFFFCE7F3), Color(0xFFFFEDD5), Color(0xFFF3E8FF))
    ),
    AppSkinMeta(
        id = 3,
        name = "森系抹茶",
        subtitle = "清新护眼",
        accent = Color(0xFF059669),
        previewBg = Color(0xFFF2F8F5),
        swatchDots = listOf(Color(0xFFD1FAE5), Color(0xFFECFCCB), Color(0xFFE0F2FE))
    ),
    AppSkinMeta(
        id = 4,
        name = "奶油莫兰迪",
        subtitle = "暖纸质感",
        accent = Color(0xFFD97706),
        previewBg = Color(0xFFF8F5F0),
        swatchDots = listOf(Color(0xFFF5EBD8), Color(0xFFE8DFD5), Color(0xFFDFEAE6))
    ),
    AppSkinMeta(
        id = 5,
        name = "紫罗兰星云",
        subtitle = "梦幻靛紫",
        accent = Color(0xFF7C3AED),
        previewBg = Color(0xFFF6F4FC),
        swatchDots = listOf(Color(0xFFEDE9FE), Color(0xFFE0E7FF), Color(0xFFFCE7F3))
    )
)

@Immutable
data class SnutDesignTokens(
    val isDark: Boolean,
    val skinId: Int = 0,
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
    val gridLine: Color,
    val softBorderlessCards: Boolean = false,
    val courseAccentPalette: List<Color> = DefaultLightCourseAccents,
    val courseBgPalette: List<Color> = DefaultLightCourseBgs
)

private val DefaultLightCourseAccents = listOf(
    Color(0xFF1D4ED8), Color(0xFF0F766E), Color(0xFF6D28D9), Color(0xFFB45309),
    Color(0xFFBE185D), Color(0xFF0369A1), Color(0xFF15803D)
)
private val DefaultLightCourseBgs = listOf(
    Color(0xFFEAF2FF), Color(0xFFE6F7F5), Color(0xFFF3EEFF), Color(0xFFFEF3E2),
    Color(0xFFFCEBF3), Color(0xFFE6F4FE), Color(0xFFE9F8EE)
)
private val DefaultDarkCourseAccents = listOf(
    Color(0xFF7DD3FC), Color(0xFF5EEAD4), Color(0xFFC4B5FD), Color(0xFFFCD34D),
    Color(0xFFF9A8D4), Color(0xFF93C5FD), Color(0xFF86EFAC)
)
private val DefaultDarkCourseBgs = listOf(
    Color(0x2E38BDF8), Color(0x2E2DD4BF), Color(0x2EA78BFA), Color(0x2EFBBF24),
    Color(0x2EF472B6), Color(0x2E60A5FA), Color(0x2E4ADE80)
)

val LightSnutTokens = SnutDesignTokens(
    isDark = false,
    skinId = 0,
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
    skinId = 0,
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
    gridLine = Color(0x18FFFFFF),
    courseAccentPalette = DefaultDarkCourseAccents,
    courseBgPalette = DefaultDarkCourseBgs
)

fun snutDesignTokens(isDark: Boolean, skinId: Int): SnutDesignTokens {
    val safe = skinId.coerceIn(0, 5)
    if (isDark) {
        return when (safe) {
            1 -> DarkSnutTokens.copy(
                skinId = 1,
                canvasBg = Color(0xFF0C111D),
                accent = Color(0xFF60A5FA),
                accentSoft = Color(0x2E60A5FA),
                softBorderlessCards = true
            )
            2 -> DarkSnutTokens.copy(
                skinId = 2,
                canvasBg = Color(0xFF160D14),
                cardBg = Color(0xFF21141E),
                surfaceMuted = Color(0xFF2B1A27),
                accent = Color(0xFFFB7185),
                accentSoft = Color(0x2EFB7185),
                gridHeaderBg = Color(0xFF1B1019),
                softBorderlessCards = true
            )
            3 -> DarkSnutTokens.copy(
                skinId = 3,
                canvasBg = Color(0xFF0B1612),
                cardBg = Color(0xFF13241D),
                surfaceMuted = Color(0xFF1A3027),
                accent = Color(0xFF34D399),
                accentSoft = Color(0x2E34D399),
                gridHeaderBg = Color(0xFF0F1D17),
                softBorderlessCards = true
            )
            4 -> DarkSnutTokens.copy(
                skinId = 4,
                canvasBg = Color(0xFF15120E),
                cardBg = Color(0xFF211C16),
                surfaceMuted = Color(0xFF2C251D),
                accent = Color(0xFFFBBF24),
                accentSoft = Color(0x2EFBBF24),
                gridHeaderBg = Color(0xFF1A1611),
                softBorderlessCards = true
            )
            5 -> DarkSnutTokens.copy(
                skinId = 5,
                canvasBg = Color(0xFF110D1D),
                cardBg = Color(0xFF1B152E),
                surfaceMuted = Color(0xFF241D3D),
                accent = Color(0xFFA78BFA),
                accentSoft = Color(0x2EA78BFA),
                gridHeaderBg = Color(0xFF161126),
                softBorderlessCards = true
            )
            else -> DarkSnutTokens
        }
    }

    return when (safe) {
        // 1: Porcelain Macaron (inspired by ultra-clean borderless pastel schedule aesthetics)
        1 -> LightSnutTokens.copy(
            skinId = 1,
            canvasBg = Color(0xFFF5F7FA),
            cardBg = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFEAECEF),
            surfaceMuted = Color(0xFFEDF1F7),
            surfaceSubtle = Color(0xFFF8FAFC),
            divider = Color(0xFFEDEFF3),
            accent = Color(0xFF2555E8),
            accentSoft = Color(0xFFE8EEFF),
            gridHeaderBg = Color(0xFFFFFFFF),
            gridLine = Color(0xFFF0F2F5),
            softBorderlessCards = true,
            courseBgPalette = listOf(
                Color(0xFFF6F0D2), Color(0xFFDCEBF9), Color(0xFFF8E7D8), Color(0xFFF8DFE4),
                Color(0xFFDDF5E2), Color(0xFFECE4FA), Color(0xFFE1F3F5)
            ),
            courseAccentPalette = listOf(
                Color(0xFF6B5314), Color(0xFF1B4D7E), Color(0xFF7A3E1D), Color(0xFF7F293B),
                Color(0xFF1B5E38), Color(0xFF4A2E7E), Color(0xFF145B63)
            )
        )
        // 2: Sakura Peach
        2 -> LightSnutTokens.copy(
            skinId = 2,
            canvasBg = Color(0xFFFDF5F7),
            cardBg = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFF5DFE6),
            surfaceMuted = Color(0xFFFCEAF0),
            surfaceSubtle = Color(0xFFFFF8FA),
            divider = Color(0xFFF7E5EB),
            accent = Color(0xFFE11D48),
            accentSoft = Color(0xFFFFE4EC),
            gridHeaderBg = Color(0xFFFFFAFB),
            gridLine = Color(0xFFF8EAF0),
            softBorderlessCards = true,
            courseBgPalette = listOf(
                Color(0xFFFCE7F3), Color(0xFFFFEDD5), Color(0xFFF3E8FF), Color(0xFFFFE4E6),
                Color(0xFFFEF3C7), Color(0xFFE0F2FE), Color(0xFFDCFCE7)
            ),
            courseAccentPalette = listOf(
                Color(0xFF9D174D), Color(0xFF9A3412), Color(0xFF6B21A8), Color(0xFF9F1239),
                Color(0xFF92400E), Color(0xFF075985), Color(0xFF166534)
            )
        )
        // 3: Matcha Forest
        3 -> LightSnutTokens.copy(
            skinId = 3,
            canvasBg = Color(0xFFF2F8F5),
            cardBg = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFDAEBE2),
            surfaceMuted = Color(0xFFE5F3EC),
            surfaceSubtle = Color(0xFFF6FBF8),
            divider = Color(0xFFE2F0E9),
            accent = Color(0xFF059669),
            accentSoft = Color(0xFFD1FAE5),
            gridHeaderBg = Color(0xFFF7FCF9),
            gridLine = Color(0xFFE6F2EC),
            softBorderlessCards = true,
            courseBgPalette = listOf(
                Color(0xFFD1FAE5), Color(0xFFECFCCB), Color(0xFFE0F2FE), Color(0xFFFEF3C7),
                Color(0xFFCCFBF1), Color(0xFFE0E7FF), Color(0xFFFCE7F3)
            ),
            courseAccentPalette = listOf(
                Color(0xFF065F46), Color(0xFF3F6212), Color(0xFF075985), Color(0xFF92400E),
                Color(0xFF115E59), Color(0xFF3730A3), Color(0xFF9D174D)
            )
        )
        // 4: Warm Morandi Cream
        4 -> LightSnutTokens.copy(
            skinId = 4,
            canvasBg = Color(0xFFF8F5F0),
            cardBg = Color(0xFFFFFDF9),
            cardBorder = Color(0xFFEAE2D6),
            surfaceMuted = Color(0xFFF1EAE0),
            surfaceSubtle = Color(0xFFFAF7F2),
            divider = Color(0xFFEDE6DC),
            accent = Color(0xFFD97706),
            accentSoft = Color(0xFFFEF3C7),
            gridHeaderBg = Color(0xFFFFFDFA),
            gridLine = Color(0xFFF0EAE0),
            softBorderlessCards = true,
            courseBgPalette = listOf(
                Color(0xFFF5EBD8), Color(0xFFE4ECE8), Color(0xFFF2E2DC), Color(0xFFE5EAF2),
                Color(0xFFEDE6F2), Color(0xFFF5E8CE), Color(0xFFE2ECEF)
            ),
            courseAccentPalette = listOf(
                Color(0xFF6B4E1B), Color(0xFF2F5446), Color(0xFF733C2B), Color(0xFF2D4363),
                Color(0xFF4F3866), Color(0xFF704C15), Color(0xFF254E5A)
            )
        )
        // 5: Violet Nebula
        5 -> LightSnutTokens.copy(
            skinId = 5,
            canvasBg = Color(0xFFF6F4FC),
            cardBg = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFE5DFF6),
            surfaceMuted = Color(0xFFEDE9FA),
            surfaceSubtle = Color(0xFFFAF8FF),
            divider = Color(0xFFEBE6F8),
            accent = Color(0xFF7C3AED),
            accentSoft = Color(0xFFEDE9FE),
            gridHeaderBg = Color(0xFFFBFAFF),
            gridLine = Color(0xFFEEEAF9),
            softBorderlessCards = true,
            courseBgPalette = listOf(
                Color(0xFFEDE9FE), Color(0xFFE0E7FF), Color(0xFFFCE7F3), Color(0xFFE0F2FE),
                Color(0xFFFAE8FF), Color(0xFFD1FAE5), Color(0xFFFEF3C7)
            ),
            courseAccentPalette = listOf(
                Color(0xFF5B21B6), Color(0xFF3730A3), Color(0xFF9D174D), Color(0xFF075985),
                Color(0xFF86198F), Color(0xFF065F46), Color(0xFF92400E)
            )
        )
        else -> LightSnutTokens
    }
}

val LocalSnutColors = compositionLocalOf { LightSnutTokens }
val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Unified multi-skin + Light/Dark canvas background.
 * Zero offscreen backdrop copies so scrolling & HorizontalPager stay locked at 120fps.
 */
@Composable
fun LiquidGlassCanvasBackground(
    isDark: Boolean = false,
    skinId: Int = 0,
    content: @Composable () -> Unit
) {
    val tokens = remember(isDark, skinId) { snutDesignTokens(isDark, skinId) }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            if (isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val topCenter = Offset(size.width * 0.16f, size.height * 0.12f)
                            val topRadius = size.width * 0.68f
                            val topBrush = Brush.radialGradient(
                                colors = listOf(tokens.accent.copy(alpha = 0.22f), Color.Transparent),
                                center = topCenter,
                                radius = topRadius
                            )
                            val botCenter = Offset(size.width * 0.86f, size.height * 0.78f)
                            val botRadius = size.width * 0.66f
                            val botBrush = Brush.radialGradient(
                                colors = listOf(Color(0x2E8B5CF6), Color.Transparent),
                                center = botCenter,
                                radius = botRadius
                            )
                            onDrawBehind {
                                drawCircle(brush = topBrush, radius = topRadius, center = topCenter)
                                drawCircle(brush = botBrush, radius = botRadius, center = botCenter)
                            }
                        }
                )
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
            "待办/快递" to Icons.Default.Checklist,
            "考试" to Icons.Default.School,
            "工具" to Icons.Default.Build
        )
    }
    val maxPrimaryIdx = primaryItems.lastIndex
    val settingsTabIdx = primaryItems.size
    val safeHeight = pillHeightDp.coerceIn(44, 64)
    val safeWidth = pillWidthDp.coerceIn(252, 296)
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
                    Color(0xFF334155).copy(alpha = 0.34f),
                    Color(0xFF0F172A).copy(alpha = 0.16f),
                    Color(0xFF1E293B).copy(alpha = 0.26f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.36f),
                    Color(0xFFE2E8F0).copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.24f)
                )
            )
        }
    }
    val borderBrush = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.62f),
                    Color(0xFF93C5FD).copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.32f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 1.0f),
                    Color(0xFFCBD5E1).copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.82f)
                )
            )
        }
    }

    fun applyGlassSurface(base: Modifier, shape: Shape): Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null) {
            base
                .shadow(
                    elevation = if (tokens.isDark) 22.dp else 18.dp,
                    shape = shape,
                    ambientColor = if (tokens.isDark) Color(0x77000000) else Color(0x550F172A),
                    spotColor = if (tokens.isDark) Color(0x66000000) else Color(0x480F172A)
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(5.dp.toPx())
                        lens(
                            refractionHeight = 16.dp.toPx(),
                            refractionAmount = 34.dp.toPx(),
                            chromaticAberration = false
                        )
                    },
                    onDrawSurface = {
                        drawRect(brush = frostSurfaceBrush)
                    }
                )
                .border(1.35.dp, borderBrush, shape)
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
                .border(1.2.dp, borderBrush, shape)
        }

    val activePillBg = remember(tokens.isDark) {
        if (tokens.isDark) {
            Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.12f))
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.72f), Color(0xFFF1F5F9).copy(alpha = 0.44f))
            )
        }
    }

    var isDraggingPill by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedTab.coerceAtMost(maxPrimaryIdx).toFloat()) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 4.dp, bottom = safeBottom.dp),
        contentAlignment = Alignment.Center
    ) {
        val pillWidth = minOf(safeWidth.dp, (maxWidth - safeHeight.dp - 20.dp).coerceAtLeast(1.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: 5-tab Primary Liquid Glass Pill
            BoxWithConstraints(
                modifier = applyGlassSurface(
                    Modifier
                        .width(pillWidth)
                        .height(safeHeight.dp),
                    capsuleShape
                ).padding(horizontal = 5.dp, vertical = 4.dp)
            ) {
                val tabWidth = maxWidth / primaryItems.size
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val activeFraction = (if (isDraggingPill) dragFraction else tabProgress.coerceIn(0f, maxPrimaryIdx.toFloat()))
                val pillFade = if (isDraggingPill) 1f else (1f - (tabProgress - maxPrimaryIdx.toFloat()).coerceIn(0f, 1f))
                val pillScale by animateFloatAsState(
                    targetValue = if (isDraggingPill) 1.035f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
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
                            targetValue = if (isSelected) 1.05f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tabScale_$idx"
                        )
                        val activeTint = tokens.accent
                        val inactiveTint = tokens.textSecondary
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
                            val effectiveLabelSize = if (label.length >= 4)
                                minOf(9f, (tabWidth.value - 2f) / (4.65f * density.fontScale)).sp
                            else labelSize
                            Text(
                                text = label,
                                fontSize = effectiveLabelSize,
                                lineHeight = (effectiveLabelSize.value + 1f).sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) activeTint else inactiveTint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Right: Detached Circular Settings Island
            val isSettingsSelected = selectedTab == settingsTabIdx
            val settingsActiveFrac = if (isDraggingPill) 0f else (tabProgress - maxPrimaryIdx.toFloat()).coerceIn(0f, 1f)
            val circleScale by animateFloatAsState(
                targetValue = if (isSettingsSelected) 1.04f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "settingsCircleScale"
            )
            val settingsTint = if (isSettingsSelected) {
                tokens.accent
            } else {
                tokens.textSecondary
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
                ) { onSelect(settingsTabIdx) },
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
                            fontSize = 9.5.sp,
                            lineHeight = 10.5.sp,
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

/**
 * Unified Flagship Bottom-Sheet Modal used across all secondary menus
 * (TA Schedule, Widgets, Lunch Picker, Coin Flip, Permissions, Reminders, Appearance, Share/Export).
 * Provides iOS/HyperOS-grade 28dp rounded sheet, squircle icon header, specular dark rim,
 * generous breathing room, and consistent theme/skin tokens.
 */
@Composable
fun SnutSheetDialog(
    title: String,
    subtitle: String? = null,
    iconEmoji: String = "✨",
    iconTint: Color? = null,
    maxHeightFraction: Float = 0.88f,
    scrollable: Boolean = true,
    onDismiss: () -> Unit,
    headerAction: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val snut = LocalSnutColors.current
    val badgeAccent = iconTint ?: snut.accent
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetBorder = if (snut.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f))
        )
    } else {
        Brush.verticalGradient(
            listOf(snut.cardBorder, snut.cardBorder.copy(alpha = 0.4f))
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = snut.cardBg,
                shape = sheetShape,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .then(if (!scrollable) Modifier.fillMaxHeight(maxHeightFraction) else Modifier)
                    .border(0.8.dp, sheetBorder, sheetShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Drag handle pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(snut.divider)
                    )

                    // Flagship Header with Squircle Badge + Title + Circular Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(badgeAccent.copy(alpha = if (snut.isDark) 0.22f else 0.13f))
                                .border(0.7.dp, badgeAccent.copy(alpha = 0.3f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = iconEmoji, fontSize = 19.sp)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = 18.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = snut.textPrimary,
                                maxLines = 2
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    color = snut.textSecondary,
                                    lineHeight = 17.sp,
                                    maxLines = 2
                                )
                            }
                        }
                        if (headerAction != null) {
                            headerAction()
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(snut.surfaceMuted)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭",
                                tint = snut.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Body
                    if (scrollable) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            content = content
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content
                        )
                    }

                    if (footer != null) {
                        footer()
                    }
                }
            }
        }
    }
}

/**
 * Clean inset grouped section container inside a SnutSheetDialog.
 */
@Composable
fun SnutSheetGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val snut = LocalSnutColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = snut.textSecondary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        Surface(
            color = snut.surfaceSubtle,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.6.dp, snut.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
fun SnutPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null
) {
    val snut = LocalSnutColors.current
    val bg = containerColor ?: snut.accent
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = if (snut.isDark && containerColor == null) Color(0xFF082F49) else Color.White
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SnutSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val snut = LocalSnutColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, snut.cardBorder),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) snut.textPrimary else snut.textSecondary)
    }
}
