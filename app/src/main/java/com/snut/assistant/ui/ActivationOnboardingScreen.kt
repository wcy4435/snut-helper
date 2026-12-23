package com.snut.assistant.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.snut.assistant.data.PermissionGuideHelper
import kotlinx.coroutines.launch

/**
 * Full-screen flagship phone-activation style (OOBE) onboarding flow.
 * Replaces the legacy modal dialog with an airy, ambient-gradient setup wizard
 * emphasizing local-first privacy ("保护你的隐私 · 数据留在本地").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingGuideDialog(
    mandatory: Boolean = true,
    onDismiss: () -> Unit,
    onDeclineExit: (() -> Unit)? = null,
    onOpenPermissionGuide: (() -> Unit)? = null
) {
    val totalSteps = 6
    var agreedTerms by remember(mandatory) { mutableStateOf(!mandatory) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalSteps })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val isDark = LocalSnutColors.current.isDark

    val pageAccents = remember {
        listOf(
            Color(0xFF2563EB), // 1. Welcome
            Color(0xFF0D9488), // 2. Privacy & Local-First
            Color(0xFF4F46E5), // 3. Core Experience
            Color(0xFFE11D48), // 4. Skins & Floating Island Customization
            Color(0xFFD97706), // 5. Permission Guard
            Color(0xFF7C3AED)  // 6. Agreement & Start
        )
    }
    val secondaryOrbs = remember {
        listOf(
            Color(0xFF38BDF8),
            Color(0xFF34D399),
            Color(0xFF818CF8),
            Color(0xFFF59E0B),
            Color(0xFFFBBF24),
            Color(0xFFA78BFA)
        )
    }

    val accent by animateColorAsState(
        targetValue = pageAccents[currentPage],
        animationSpec = tween(420),
        label = "oobeAccent"
    )
    val orb2 by animateColorAsState(
        targetValue = secondaryOrbs[currentPage],
        animationSpec = tween(420),
        label = "oobeOrb2"
    )

    val bgBase = if (isDark) Color(0xFF090E1A) else Color(0xFFF6F8FC)
    val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Dialog(
        onDismissRequest = { if (!mandatory) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !mandatory,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBase)
        ) {
            // Vivid living aurora orbs visibly flowing & breathing behind glass (flagship OOBE aesthetic)
            val infiniteTransition = rememberInfiniteTransition(label = "oobeAmbient")
            val orbitPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 6800, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "orbitPhase"
            )
            val breatheScale by infiniteTransition.animateFloat(
                initialValue = 0.84f,
                targetValue = 1.18f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "breatheScale"
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val dx1 = cos(orbitPhase) * w * 0.22f
                val dy1 = sin(orbitPhase) * h * 0.08f
                val dx2 = sin(orbitPhase * 0.9f) * w * 0.24f
                val dy2 = cos(orbitPhase * 0.9f) * h * 0.10f
                val dx3 = cos(orbitPhase * 0.7f + 1.6f) * w * 0.25f

                val c1 = Offset(w * 0.24f + dx1, h * 0.15f + dy1)
                val r1 = w * 0.88f * breatheScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (isDark) 0.44f else 0.34f), Color.Transparent),
                        center = c1,
                        radius = r1
                    ),
                    radius = r1,
                    center = c1
                )

                val c2 = Offset(w * 0.80f + dx2, h * 0.36f + dy2)
                val r2 = w * 0.78f * (2f - breatheScale)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orb2.copy(alpha = if (isDark) 0.38f else 0.28f), Color.Transparent),
                        center = c2,
                        radius = r2
                    ),
                    radius = r2,
                    center = c2
                )

                val c3 = Offset(w * 0.50f + dx3, h * 0.88f)
                val r3 = w * 0.85f * breatheScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (isDark) 0.30f else 0.22f), Color.Transparent),
                        center = c3,
                        radius = r3
                    ),
                    radius = r3,
                    center = c3
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                // Top minimal bar: step badge + progress capsule dots + optional close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(totalSteps) { idx ->
                            val dotWidth by animateDpAsState(
                                targetValue = if (idx == currentPage) 22.dp else 7.dp,
                                animationSpec = tween(260),
                                label = "oobeDot$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .width(dotWidth)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (idx == currentPage) accent
                                        else if (idx < currentPage) accent.copy(alpha = 0.42f)
                                        else textSecondary.copy(alpha = 0.22f)
                                    )
                            )
                        }
                    }

                    if (!mandatory) {
                        Surface(
                            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.7.dp, if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFE2E8F0)),
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onDismiss() }
                        ) {
                            Text(
                                text = "关闭",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "${currentPage + 1} / $totalSteps",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary.copy(alpha = 0.72f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Swipeable full-screen activation pages with live 3D depth parallax & per-page entrance cascade
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val absOffset = rawOffset.absoluteValue.coerceIn(0f, 1f)
                    val isActivePage = pagerState.currentPage == page
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 1f - 0.10f * absOffset
                                scaleX = s
                                scaleY = s
                                alpha = 1f - 0.55f * absOffset
                                rotationY = rawOffset * -10f
                                cameraDistance = 16f * density
                            }
                    ) {
                        when (page) {
                            0 -> OobeWelcomePage(
                                accent = pageAccents[0],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                            1 -> OobePrivacyLocalPage(
                                accent = pageAccents[1],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                            2 -> OobeExperiencePage(
                                accent = pageAccents[2],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                            3 -> OobePersonalizePage(
                                accent = pageAccents[3],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                            4 -> OobePermissionsPage(
                                accent = pageAccents[4],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                            else -> OobeReadyAgreementPage(
                                accent = pageAccents[5],
                                isDark = isDark,
                                isActive = isActivePage,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                mandatory = mandatory,
                                agreedTerms = agreedTerms,
                                onToggleAgree = { agreedTerms = it }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom OOBE action bar
                val isLastPage = currentPage == totalSteps - 1
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentPage > 0) {
                            Surface(
                                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.82f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(999.dp)).clickable {
                                        scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                ) {
                                    Text(
                                        text = "上一步",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary
                                    )
                                }
                            }
                        }

                        Button(
                            enabled = !isLastPage || !mandatory || agreedTerms,
                            onClick = {
                                if (!isLastPage) {
                                    scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                                } else {
                                    onDismiss()
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color.White,
                                disabledContainerColor = accent.copy(alpha = 0.35f),
                                disabledContentColor = Color.White.copy(alpha = 0.72f)
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Text(
                                text = when {
                                    currentPage == 0 -> "开始设置  →"
                                    isLastPage -> if (mandatory) "同意并开启陕理工助手" else "完成"
                                    else -> "继续  →"
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isLastPage && mandatory && onDeclineExit != null) {
                        TextButton(onClick = onDeclineExit) {
                            Text(
                                text = "不同意并退出应用",
                                fontSize = 12.sp,
                                color = textSecondary.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OobeEmblem(emoji: String, accent: Color, isDark: Boolean, isActive: Boolean = true) {
    val infinite = rememberInfiniteTransition(label = "emblemAnim")
    val floatY by infinite.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblemFloatY"
    )
    val ripple1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "emblemRipple1"
    )
    val ripple2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, delayMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "emblemRipple2"
    )

    val popScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.65f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "emblemPop"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(116.dp)
            .graphicsLayer {
                translationY = floatY
                scaleX = popScale
                scaleY = popScale
            }
    ) {
        // Dual concentric radar pulse rings
        listOf(ripple1, ripple2).forEach { p ->
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        val s = 0.95f + p * 0.72f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - p) * if (isDark) 0.45f else 0.34f
                    }
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = if (isDark) Color(0xFF151F33) else Color.White.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.48f)),
            shadowElevation = 14.dp,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(text = emoji, fontSize = 34.sp)
            }
        }
    }
}

@Composable
private fun OobeStaggeredReveal(
    isActive: Boolean,
    delayMillis: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(isActive) {
        if (isActive) {
            visible = false
            if (delayMillis > 0) delay(delayMillis.toLong())
            visible = true
        } else {
            visible = false
        }
    }
    val alphaAnim by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "staggerAlpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 52f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "staggerOffset"
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "staggerScale"
    )
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = alphaAnim
            translationY = offsetY
            scaleX = scaleAnim
            scaleY = scaleAnim
        }
    ) {
        content()
    }
}

@Composable
private fun OobeGlassFeatureRow(
    icon: String,
    title: String,
    subtitle: String,
    accent: Color,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.80f),
        border = BorderStroke(0.9.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (isDark) 0.22f else 0.12f))
            ) {
                Text(text = icon, fontSize = 20.sp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 17.5.sp,
                    color = textSecondary
                )
            }
        }
    }
}

@Composable
private fun OobeWelcomePage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    val greetings = remember { listOf("你好，", "Hello,", "欢迎使用，") }
    var greetIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActive) {
        while (isActive) {
            delay(2100)
            greetIdx = (greetIdx + 1) % greetings.size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        OobeEmblem(emoji = "🎓", accent = accent, isDark = isDark, isActive = isActive)
        Spacer(modifier = Modifier.height(24.dp))
        OobeStaggeredReveal(isActive = isActive, delayMillis = 60) {
            AnimatedContent(
                targetState = greetings[greetIdx],
                transitionSpec = {
                    (slideInVertically(tween(380)) { it / 2 } + fadeIn(tween(380))) togetherWith
                        (slideOutVertically(tween(280)) { -it / 2 } + fadeOut(tween(240)))
                },
                label = "oobeGreeting"
            ) { word ->
                Text(
                    text = word,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        OobeStaggeredReveal(isActive = isActive, delayMillis = 120) {
            Text(
                text = "陕理工助手",
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                letterSpacing = (-0.5).sp
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        OobeStaggeredReveal(isActive = isActive, delayMillis = 190) {
            Text(
                text = "灵动课表 · TA 课表扫码互传 · 自习连坐空教室 · 上课自动静音。\n轻量、纯净、专为陕西理工大学校园日常而生。",
                fontSize = 13.5.sp,
                lineHeight = 22.sp,
                color = textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(26.dp))
        OobeStaggeredReveal(isActive = isActive, delayMillis = 270) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("💕 TA课表叠加", "📷 扫码传课表", "🔇 上课静音").forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.88f),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = tag,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("🏫 连坐空教室", "🔒 数据留本地", "📱 4款小部件").forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.78f),
                            border = BorderStroke(0.7.dp, accent.copy(alpha = 0.2f))
                        ) {
                            Text(
                                text = tag,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OobePrivacyLocalPage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OobeEmblem(emoji = "🛡️", accent = accent, isDark = isDark, isActive = isActive)
            Spacer(modifier = Modifier.height(18.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 40) {
                Text(
                    text = "保护你的隐私\n数据只留在本地",
                    fontSize = 27.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 90) {
                Text(
                    text = "你的校园数据只属于你自己，不经由任何第三方服务器。",
                    fontSize = 13.sp,
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OobeStaggeredReveal(isActive = isActive, delayMillis = 140) {
                OobeGlassFeatureRow(
                    icon = "⚡",
                    title = "纯本地直连 · 零后端中转",
                    subtitle = "手机直接访问教务系统与超星学习通，没有任何中间服务器经手或留存你的登录态。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 230) {
                OobeGlassFeatureRow(
                    icon = "🔐",
                    title = "AES-256 硬件级加密存储",
                    subtitle = "学号、密码与会话 Cookie 经 Android Keystore 加密存放在本机，卸载即彻底清除。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 320) {
                OobeGlassFeatureRow(
                    icon = "🌿",
                    title = "开源透明 · 绝不上传个人数据",
                    subtitle = "课表、成绩、姓名与考场全部离线保存在本地；无广告无开屏，代码开源可随时审计。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
        }
    }
}

@Composable
private fun OobeExperiencePage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OobeEmblem(emoji = "✨", accent = accent, isDark = isDark, isActive = isActive)
            Spacer(modifier = Modifier.height(18.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 40) {
                Text(
                    text = "一切重要安排\n抬眼即见",
                    fontSize = 27.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 90) {
                Text(
                    text = "从课表到 DDL，再到期末考场，为你省下每一次反复登录。",
                    fontSize = 13.sp,
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OobeStaggeredReveal(isActive = isActive, delayMillis = 140) {
                OobeGlassFeatureRow(
                    icon = "📅",
                    title = "灵动课表 · 实时进度与早八预警",
                    subtitle = "上课中实时进度条与换教室转场提醒、已上完课自动降噪、晚间早八预警、考前 14 天考场座位大字速查卡。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 220) {
                OobeGlassFeatureRow(
                    icon = "💕",
                    title = "TA 课表 · 二维码面对面互传",
                    subtitle = "扫码或相册识图秒导对象/室友课表，首页直看 TA 此刻有没有课，支持同屏叠加与查找今日共同空档。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 300) {
                OobeGlassFeatureRow(
                    icon = "🏫",
                    title = "自习连坐空教室 · 上课自动静音",
                    subtitle = "空教室自动按「可连坐时长」排序不怕被赶；课前 2 分钟自动静音防社死、下课自动恢复响铃。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 380) {
                OobeGlassFeatureRow(
                    icon = "🏝️",
                    title = "实况灵动胶囊 · 快递取件码识别",
                    subtitle = "适配 Android 16+ 原生实况胶囊，顶部一眼看上下课倒计时与待取件数；独立「待办/快递」页本机离线识别近 5 天取件码并同步桌面小部件。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 450) {
                OobeGlassFeatureRow(
                    icon = "📱",
                    title = "学习通红点联动 · 5 款桌面小部件",
                    subtitle = "课程右上角红点直看学习通未交作业；5 款深浅色桌面小部件自动静默刷新，支持一键核销待办与快递。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
        }
    }
}

@Composable
private fun OobePersonalizePage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OobeEmblem(emoji = "🎨", accent = accent, isDark = isDark, isActive = isActive)
            Spacer(modifier = Modifier.height(18.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 40) {
                Text(
                    text = "你的课表风格\n由你自由定义",
                    fontSize = 27.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OobeStaggeredReveal(isActive = isActive, delayMillis = 90) {
                Text(
                    text = "进入「设置」即可随时自由切换皮肤与微调浮岛手势。",
                    fontSize = 13.sp,
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OobeStaggeredReveal(isActive = isActive, delayMillis = 140) {
                OobeGlassFeatureRow(
                    icon = "🌈",
                    title = "6 套精选主题皮肤 × 深浅双模式",
                    subtitle = "冰川蓝、瓷白马卡龙、樱花蜜桃、森系抹茶、奶油莫兰迪、紫罗兰星云，与浅色/暗黑/跟随系统自由叠加。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 230) {
                OobeGlassFeatureRow(
                    icon = "🏝️",
                    title = "液态玻璃浮岛菜单栏自由调节",
                    subtitle = "底部 4+1 折射浮岛支持指尖拖拽切页，设置页可实时微调浮岛宽度、高度与距底浮起高度。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
            OobeStaggeredReveal(isActive = isActive, delayMillis = 320) {
                OobeGlassFeatureRow(
                    icon = "🖼️",
                    title = "自定义课表壁纸与卡片透明度",
                    subtitle = "一键导入相册壁纸，自由滑动调节课块毛玻璃透明度，并支持导出高清 PNG 长图。",
                    accent = accent,
                    isDark = isDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )
            }
        }
    }
}

@Composable
private fun OobePermissionsPage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    val notifGranted = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
    val alarmGranted = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        } else true
    }
    val batteryGranted = remember(refreshTick) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        while (true) {
            delay(800L)
            refreshTick++
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OobeEmblem(emoji = "🔔", accent = accent, isDark = isDark, isActive = isActive)
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "开启系统守护\n提醒准时不漏接",
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "你也可以先跳过，随时在「设置 → 权限与保活引导」中开启。",
                fontSize = 12.5.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OobePermissionItem(
                title = "通知权限",
                subtitle = "用于上课前提醒与学习通作业临期推送",
                granted = notifGranted,
                accent = accent,
                isDark = isDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onAction = {
                    PermissionGuideHelper.openNotificationSettings(context)
                    refreshTick++
                }
            )
            OobePermissionItem(
                title = PermissionGuideHelper.floatingNotificationTitle().removePrefix("2. "),
                subtitle = "确保锁屏和顶部能弹出横幅提醒",
                granted = false,
                accent = accent,
                isDark = isDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onAction = { PermissionGuideHelper.openFloatingNotificationSettings(context) }
            )
            OobePermissionItem(
                title = "精确闹钟",
                subtitle = "保证课前提醒与下课自动刷新桌面小部件准点触发",
                granted = alarmGranted,
                accent = accent,
                isDark = isDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onAction = {
                    PermissionGuideHelper.openExactAlarmSettings(context)
                    refreshTick++
                }
            )
            OobePermissionItem(
                title = "忽略电池优化",
                subtitle = "防止系统息屏清理后台导致小部件与提醒延迟",
                granted = batteryGranted,
                accent = accent,
                isDark = isDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onAction = {
                    PermissionGuideHelper.openBatteryOptimizationSettings(context)
                    refreshTick++
                }
            )
        }
    }
}

@Composable
private fun OobePermissionItem(
    title: String,
    subtitle: String,
    granted: Boolean,
    accent: Color,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.82f),
        border = BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = textSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (granted) Color(0xFF10B981).copy(alpha = 0.16f) else accent.copy(alpha = 0.14f),
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onAction() }
            ) {
                Text(
                    text = if (granted) "✓ 已开启" else "去开启",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (granted) Color(0xFF059669) else accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun OobeReadyAgreementPage(
    accent: Color,
    isDark: Boolean,
    isActive: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    mandatory: Boolean,
    agreedTerms: Boolean,
    onToggleAgree: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OobeEmblem(emoji = "🚀", accent = accent, isDark = isDark, isActive = isActive)
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "准备就绪\n开启你的高效学期",
                fontSize = 27.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "开始前，请花 5 秒确认以下使用须知",
                fontSize = 13.sp,
                color = textSecondary
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.85f),
            border = BorderStroke(0.9.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "使用须知与免责声明",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "1. 本软件为学生个人开源学习作品，未获得陕西理工大学或超星学习通官方授权，仅供个人学习研究使用。\n" +
                        "2. 为保护学校服务器与你的个人账号，软件内置教务（默认 2 次/小时）与学习通（默认 5 次/小时）限流保护，请勿短时间高频刷新。\n" +
                        "3. 所有账号与学习数据均加密保存在本机，不上传任何个人隐私；可选的短信读取权限仅在本机离线识别近 5 天快递取件码，绝不上传短信内容；仅上传匿名随机 ID 与版本号用于统计装机量。",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = textSecondary
                )
            }
        }

        if (mandatory) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (agreedTerms) accent.copy(alpha = if (isDark) 0.22f else 0.10f)
                else if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.78f),
                border = BorderStroke(
                    1.dp,
                    if (agreedTerms) accent.copy(alpha = 0.55f) else textSecondary.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAgree(!agreedTerms) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = agreedTerms,
                        onCheckedChange = onToggleAgree,
                        colors = CheckboxDefaults.colors(checkedColor = accent)
                    )
                    Text(
                        text = "我已阅读并同意以上本地运行与使用须知",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                }
            }
        }
    }
}
