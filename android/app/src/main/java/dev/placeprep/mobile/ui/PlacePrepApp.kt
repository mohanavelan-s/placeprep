package dev.placeprep.mobile.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.BuildConfig
import dev.placeprep.mobile.data.*
import dev.placeprep.mobile.notification.PlacePrepNotificationManager
import dev.placeprep.mobile.util.OAuthLauncher

// ==============================================================================
// EDITORIAL BENTO DESIGN SYSTEM TOKENS
// Warm Ivory / Obsidian / Surgical Crimson / Ambient Crimson
// ==============================================================================
val BentoCanvas = Color(0xFF09090B)
val BentoBone = Color(0xFFF4F2ED)
val BentoBoneDark = Color(0xFF09090B)
val BentoBoneSupporting = Color(0xFF52525B)
val BentoObsidian = Color(0xFF0F0F13)
val BentoObsidianElevated = Color(0xFF16161C)
val BentoCrimson = Color(0xFFFF2A54)
val BentoCrimsonDark = Color(0xFFC81038)
val BentoCrimsonGlow = Color(0x33FF2A54)
val BentoBorder = Color(0x14FFFFFF)
val BentoBorderFocus = Color(0x2EFFFFFF)
val BentoTextPrimary = Color(0xFFF4F2ED)
val BentoTextSecondary = Color(0xFFA1A1AA)
val BentoTextMuted = Color(0xFF71717A)
val BentoWhite = Color(0xFFFFFFFF)
val BentoGreen = Color(0xFF10B981)
val BentoAmber = Color(0xFFF59E0B)

// Aliases for compatibility
val HourlyBg = BentoCanvas
val HourlyCream = BentoTextPrimary
val HourlyRed = BentoCrimson
val HourlySurface = BentoObsidian
val HourlySurfaceElevated = BentoObsidianElevated
val HourlyLine = BentoBorder
val HourlyLineSolid = BentoBorderFocus
val HourlyMuted = BentoTextMuted
val HourlySecondary = BentoTextSecondary
val HourlyWhite = BentoWhite
val HourlyAmber = BentoAmber
val HourlyGreen = BentoGreen
val HourlyAccentSubtle = BentoCrimsonGlow

private val BentoColorScheme = darkColorScheme(
    primary = BentoCrimson,
    onPrimary = BentoWhite,
    secondary = BentoBone,
    onSecondary = BentoCanvas,
    background = BentoCanvas,
    surface = BentoObsidian,
    surfaceVariant = BentoObsidianElevated,
    onSurface = BentoTextPrimary,
    onBackground = BentoTextPrimary,
    outline = BentoBorder,
    error = BentoCrimson,
)

// ==============================================================================
// EDITORIAL BENTO SIGNATURE PRIMITIVES
// ==============================================================================
@Composable
fun BentoTopBar(
    streak: Int,
    isLoading: Boolean,
    isOffline: Boolean = false,
    onMenuClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "top_bar_refresh")
    val refreshRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refresh_rotation",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.clickable { onMenuClick() }
        ) {
            PlacePrepBrandMark(size = 26.dp)
            Text(
                text = "PlacePrep",
                color = BentoTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(BentoBone)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "🔥 ${streak}D Streak",
                    color = BentoBoneDark,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefreshClick()
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh",
                    tint = if (isLoading) BentoCrimson else BentoTextSecondary,
                    modifier = if (isLoading) Modifier.rotate(refreshRotation) else Modifier,
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMenuClick()
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Menu,
                    contentDescription = "Menu",
                    tint = BentoTextSecondary,
                )
            }
        }
    }
}

@Composable
fun BentoScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = BentoTextPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.8).sp,
        )
        if (action != null) {
            action()
        }
    }
}

@Composable
fun BentoActionCapsule(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Outlined.ArrowForward,
    badgeText: String? = null,
    badgeColor: Color = BentoTextMuted,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isReducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isReducedMotion) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "action_capsule_press",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(BentoObsidian)
            .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(BentoCrimson, BentoCrimsonDark))
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = BentoWhite,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Text(
                    text = title,
                    color = BentoTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                )
            }

            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        }
    }
}

// ==============================================================================
// BENTO SKELETON SHIMMER SYSTEM
// ==============================================================================
@Composable
fun rememberBentoShimmerBrush(isReducedMotion: Boolean = false): Brush {
    if (isReducedMotion) {
        return Brush.linearGradient(
            colors = listOf(BentoObsidianElevated, BentoObsidianElevated)
        )
    }
    val transition = rememberInfiniteTransition(label = "bento_shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_anim"
    )
    return Brush.linearGradient(
        colors = listOf(
            BentoObsidianElevated,
            BentoBone.copy(alpha = 0.08f),
            BentoObsidianElevated,
        ),
        start = Offset(translateAnim - 400f, translateAnim - 400f),
        end = Offset(translateAnim, translateAnim),
    )
}

@Composable
fun BentoSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    val isReducedMotion = rememberReducedMotion()
    val shimmerBrush = rememberBentoShimmerBrush(isReducedMotion)
    Box(
        modifier = modifier
            .clip(shape)
            .background(shimmerBrush)
            .border(1.dp, BentoBorder, shape)
    )
}

@Composable
fun DashboardSkeletonView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(36.dp),
            shape = RoundedCornerShape(10.dp),
        )
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            shape = RoundedCornerShape(24.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BentoSkeletonBox(
                modifier = Modifier
                    .weight(1.08f)
                    .height(140.dp),
                shape = RoundedCornerShape(24.dp),
            )
            BentoSkeletonBox(
                modifier = Modifier
                    .weight(0.92f)
                    .height(140.dp),
                shape = RoundedCornerShape(24.dp),
            )
        }
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
fun TasksSkeletonView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(999.dp),
        )
        repeat(4) {
            BentoSkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                shape = RoundedCornerShape(16.dp),
            )
        }
    }
}

@Composable
fun CodingLabSkeletonView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            shape = RoundedCornerShape(24.dp),
        )
        BentoSegmentedFilter(
            options = listOf("Python 3", "Java", "C++", "TypeScript"),
            selectedIndex = 0,
            onSelect = {},
        )
        BentoSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            shape = RoundedCornerShape(20.dp),
        )
    }
}

@Composable
fun BentoFloatingDock(
    currentTab: MobileTab,
    onSwitchTab: (MobileTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val navItems = listOf(
        Triple(MobileTab.Dashboard, Icons.Outlined.Bolt, "Today"),
        Triple(MobileTab.Tasks, Icons.Outlined.ListAlt, "Tasks"),
        Triple(MobileTab.Architect, Icons.Outlined.Map, "My Plan"),
        Triple(MobileTab.Mentor, Icons.Outlined.AutoAwesome, "Mentor"),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 4.dp, vertical = 5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navItems.forEach { (tab, icon, label) ->
                    val isSelected = currentTab == tab

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSelected) BentoBone else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchTab(tab)
                            }
                            .padding(
                                horizontal = if (isSelected) 12.dp else 8.dp,
                                vertical = 8.dp
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) BentoBoneDark else BentoTextMuted,
                                modifier = Modifier.size(19.dp),
                            )
                            if (isSelected) {
                                Text(
                                    text = label,
                                    color = BentoBoneDark,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.2.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BentoSegmentedFilter(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(BentoObsidian)
            .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) BentoBone else Color.Transparent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(index)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    color = if (isSelected) BentoBoneDark else BentoTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                )
            }
        }
    }
}

@Composable
fun BentoTimelineSection(
    tasks: List<TaskItem>,
    onSelectTask: (TaskItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(BentoObsidian)
            .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "14 OCT 2026",
                        color = BentoTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                    )
                    Text(
                        text = "▾",
                        color = BentoTextSecondary,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    text = "TODAY'S TIMELINE",
                    color = BentoCrimson,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }

            val displayTasks = tasks.take(4)
            if (displayTasks.isNotEmpty()) {
                displayTasks.forEachIndexed { index, task ->
                    val isCompleted = task.status.equals("completed", ignoreCase = true)
                    val isLab = task.category.contains("dsa", ignoreCase = true) || task.title.contains("code", ignoreCase = true) || task.title.contains("lru", ignoreCase = true)
                    val timeSlot = when (index) {
                        0 -> "09:00"
                        1 -> "11:30"
                        2 -> "15:00"
                        else -> "18:00"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTask(task) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = timeSlot,
                            color = if (isCompleted) BentoGreen else BentoTextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(44.dp),
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    when {
                                        isCompleted -> BentoGreen.copy(alpha = 0.2f)
                                        isLab -> BentoCrimson
                                        else -> BentoCanvas
                                    }
                                )
                                .then(if (!isCompleted && !isLab) Modifier.border(1.dp, BentoBorder, RoundedCornerShape(999.dp)) else Modifier)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "${if (isCompleted) "✓ " else ""}${task.title} • ${task.estimatedMinutes}m",
                                color = when {
                                    isCompleted -> BentoGreen
                                    isLab -> BentoWhite
                                    else -> BentoTextPrimary
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "100%",
                        color = BentoGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "All agenda items completed. Streak protected.",
                        color = BentoTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun WarmBoneReadinessCard(
    readinessScore: Double,
    role: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(BentoBone)
            .padding(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Readiness",
                    color = BentoBoneDark,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "+2.4%",
                    color = BentoCrimson,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "${readinessScore.toInt()}%",
                color = BentoBoneDark,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp,
                lineHeight = 40.sp,
            )

            Text(
                text = role,
                color = BentoBoneSupporting,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("• DSA Depth", color = BentoBoneDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("88%", color = BentoBoneDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("• Architecture", color = BentoCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("76%", color = BentoCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AiCoachBentoCard(
    onDiagnoseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(BentoObsidian)
            .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDiagnoseClick()
            }
            .padding(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AI Coach",
                    color = BentoTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "✦",
                    color = BentoCrimson,
                    fontSize = 14.sp,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(76.dp)) {
                    val strokeW = 16.dp.toPx()
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                BentoCrimson,
                                BentoCrimsonDark,
                                Color(0xFF5A0014),
                                BentoCrimson,
                            )
                        ),
                        radius = size.width / 2f - strokeW / 2f,
                        style = Stroke(width = strokeW),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column {
                Text(
                    text = "Queue Invariants",
                    color = BentoTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Tap to diagnose",
                    color = BentoTextMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
fun HourlyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    isDestructive: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isReducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isReducedMotion) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "hourly_button_press_scale",
    )
    val containerColor = when {
        isDestructive -> BentoCrimson
        isPrimary -> BentoCrimson
        else -> Color.Transparent
    }
    val contentColor = when {
        isDestructive || isPrimary -> BentoWhite
        else -> BentoTextPrimary
    }
    val borderModifier = if (!isPrimary && !isDestructive) {
        Modifier.border(1.dp, BentoBorderFocus, RoundedCornerShape(999.dp))
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .then(borderModifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
            )
        }
    }
}

@Composable
fun HourlySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hourly_switch_thumb",
    )
    Box(
        modifier = modifier
            .width(46.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (checked) BentoCrimson else BentoObsidianElevated)
            .border(1.dp, if (checked) BentoCrimson else BentoBorder, RoundedCornerShape(999.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(BentoWhite)
        )
    }
}

@Composable
fun HourlyDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = BentoBorder,
    )
}

@Composable
fun HourlyKicker(
    number: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = BentoTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
fun HourlyDisplayTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = BentoTextPrimary,
) {
    Text(
        text = text,
        color = color,
        fontSize = 32.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-1).sp,
        lineHeight = 36.sp,
        modifier = modifier,
    )
}

@Composable
fun HourlyTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = BentoTextPrimary,
    isFilled: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isFilled) color.copy(alpha = 0.2f) else Color.Transparent)
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
fun HourlySegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BentoSegmentedFilter(
        options = options,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
    )
}

@Composable
fun HourlyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            color = BentoTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    placeholder,
                    color = BentoTextMuted.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                )
            },
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            trailingIcon = trailingIcon,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BentoObsidian,
                unfocusedContainerColor = BentoObsidian,
                focusedBorderColor = BentoCrimson,
                unfocusedBorderColor = BentoBorder,
                focusedTextColor = BentoTextPrimary,
                unfocusedTextColor = BentoTextPrimary,
                cursorColor = BentoCrimson,
            ),
        )
    }
}

@Composable
fun WaveSparkline(
    modifier: Modifier = Modifier,
    strokeColor: Color = BentoTextPrimary,
    fillColor: Color = BentoTextPrimary.copy(alpha = 0.08f),
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val path = Path()

        val points = listOf(
            Offset(0f, height * 0.75f),
            Offset(width * 0.15f, height * 0.60f),
            Offset(width * 0.35f, height * 0.70f),
            Offset(width * 0.50f, height * 0.35f),
            Offset(width * 0.70f, height * 0.45f),
            Offset(width * 0.85f, height * 0.20f),
            Offset(width, height * 0.30f),
        )

        path.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val cx = (prev.x + curr.x) / 2
            path.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
        }

        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx()),
        )

        val fillPath = Path()
        fillPath.addPath(path)
        fillPath.lineTo(width, height)
        fillPath.lineTo(0f, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            color = fillColor,
        )
    }
}

@Composable
fun GoogleLogoIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val cx = w / 2f
        val cy = size.height / 2f
        val r = w * 0.42f

        drawCircle(
            color = Color(0xFF4285F4),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(cx, cy),
            end = Offset(cx + r, cy),
            strokeWidth = 2.5.dp.toPx(),
        )
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val duration = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f,
        )
        duration == 0.0f
    }
}

// ==============================================================================
// MAIN APP COMPOSABLE
// ==============================================================================
@Composable
fun PlacePrepApp(
    viewModel: PlacePrepViewModel,
    onLaunchGoogleAuth: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsState()

    MaterialTheme(colorScheme = BentoColorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BentoCanvas,
            contentColor = BentoTextPrimary,
        ) {
            if (state.isBootstrapping) {
                LoadingScreen(lang = state.uiLanguage)
            } else if (state.user == null) {
                AnimatedContent(
                    targetState = state.authStage == AuthStage.Landing,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    },
                    label = "unauthenticated_stage",
                ) { showWelcome ->
                    if (showWelcome) {
                        MobileWelcomeScreen(
                            onGetStartedClick = { viewModel.setAuthStage(AuthStage.Signup) },
                            onSignInClick = { viewModel.setAuthStage(AuthStage.Login) },
                        )
                    } else {
                        PlacePrepAuthScreen(
                            isLoading = state.isLoading,
                            errorMessage = state.errorMessage,
                            initialStage = state.authStage,
                            invitePreview = state.invitePreview,
                            isCheckingInvite = state.isCheckingInvite,
                            onLogin = viewModel::login,
                            onRegister = viewModel::register,
                            onInviteCodeChanged = viewModel::previewInviteCode,
                            onGoogleSignInClick = onLaunchGoogleAuth,
                            onStageChanged = viewModel::setAuthStage,
                            onBackToWelcome = { viewModel.setAuthStage(AuthStage.Landing) },
                        )
                    }
                }
            } else {
                WorkspaceScreen(
                    state = state,
                    onRefresh = viewModel::refreshWorkspace,
                    onSwitchTab = viewModel::switchTab,
                    onToggleTask = viewModel::toggleTaskStatus,
                    onCreateTask = viewModel::createTask,
                    onUpdateTask = viewModel::updateTaskDetails,
                    onDeleteTask = viewModel::deleteTask,
                    onGeneratePlan = viewModel::generatePrepPlan,
                    onEngagePowerPocket = { viewModel.engagePowerPocket() },
                    onStartFocusForTask = viewModel::engagePowerPocketForTask,
                    onEndPowerPocket = viewModel::endPowerPocket,
                    onSendMentorMessage = viewModel::sendMentorMessage,
                    onClearMentorHistory = viewModel::clearMentorHistory,
                    onSubmitAssessment = viewModel::submitAssessment,
                    onApplyPlanUpdate = viewModel::applyAssessmentPlanUpdate,
                    onStartBaselineAssessment = viewModel::startOrResumeBaselineAssessment,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onToggleNotification = viewModel::toggleNotificationPreference,
                    onSetLanguage = viewModel::setLanguage,
                    onLogout = viewModel::logout,
                    onClearInfo = viewModel::clearInfoMessage,
                    onClearError = viewModel::clearErrorMessage,
                    onApproveActionProposal = viewModel::approveAndExecuteAction,
                    onDismissActionProposal = viewModel::dismissActionProposal,
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen(lang: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BentoCanvas),
    ) {
        DashboardSkeletonView(
            modifier = Modifier.statusBarsPadding()
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    color = BentoCrimson,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "PREPARING YOUR WORKSPACE...",
                    color = BentoTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

// Auth & Welcome UI live in MobileWelcomeAndAuth.kt

// ==============================================================================
// OAUTH CONSENT DIALOG
// ==============================================================================
@Composable
fun OAuthConsentDialog(
    clientId: String = "placeprep-mobile-app",
    scopes: List<String> = listOf("openid", "placeprep:all"),
    onAuthorize: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = BentoObsidian,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BentoCrimson)
                    )
                    Text(
                        text = "PlacePrep",
                        color = BentoTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                HourlyDisplayTitle("Authorize Access")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Client badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BentoBone)
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = clientId,
                            color = BentoBoneDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "Verified Client Application • placeprep://mobile",
                            color = BentoBoneSupporting,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Text(
                    text = "Requested Privileges:",
                    color = BentoTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )

                scopes.forEach { scope ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoObsidianElevated)
                            .border(1.dp, BentoBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = scope,
                            color = BentoTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        HourlyTag(
                            text = if (scope.contains("all") || scope.contains("write")) "WRITE" else "READ",
                            color = if (scope.contains("all") || scope.contains("write")) BentoCrimson else BentoTextSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            HourlyButton(
                text = "Authorize Access",
                onClick = onAuthorize,
                isPrimary = true,
            )
        },
        dismissButton = {
            HourlyButton(
                text = "Decline",
                onClick = onDecline,
                isPrimary = false,
            )
        },
    )
}

// ==============================================================================
// WORKSPACE APP SHELL & NAVIGATION DOCK
// ==============================================================================
@Composable
private fun WorkspaceScreen(
    state: PlacePrepUiState,
    onRefresh: () -> Unit,
    onSwitchTab: (MobileTab) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onCreateTask: (String, String?, String, String, Int, String) -> Unit,
    onUpdateTask: (String, String, String?, String, String, Int) -> Unit,
    onDeleteTask: (String) -> Unit,
    onGeneratePlan: (String, String, String, Int, Int) -> Unit,
    onEngagePowerPocket: () -> Unit,
    onStartFocusForTask: (TaskItem) -> Unit,
    onEndPowerPocket: () -> Unit,
    onSendMentorMessage: (String) -> Unit,
    onClearMentorHistory: () -> Unit,
    onSubmitAssessment: (String, Map<String, String>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
    onStartBaselineAssessment: () -> Unit = {},
    onSendTestNotification: () -> Unit,
    onToggleNotification: (String, Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onLogout: () -> Unit,
    onClearInfo: () -> Unit,
    onClearError: () -> Unit,
    onApproveActionProposal: (String, ActionProposal) -> Unit = { _, _ -> },
    onDismissActionProposal: (String) -> Unit = {},
) {
    var drawerOpen by remember { mutableStateOf(false) }
    val lang = state.uiLanguage
    val isReducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = drawerOpen || state.currentTab != MobileTab.Dashboard) {
        if (drawerOpen) {
            drawerOpen = false
        } else if (state.currentTab != MobileTab.Dashboard) {
            onSwitchTab(MobileTab.Dashboard)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BentoCanvas)
    ) {
        // Crimson Ambient Glow at top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x28FF2A54), Color.Transparent),
                        center = Offset(300f, 0f),
                        radius = 800f,
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            BentoTopBar(
                streak = state.progress?.streak ?: 1,
                isLoading = state.isLoading,
                isOffline = state.isOffline,
                onMenuClick = { drawerOpen = true },
                onRefreshClick = onRefresh,
            )

            // Notifications / Error Banners
            if (state.isOffline) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoAmber.copy(alpha = 0.15f))
                        .border(1.dp, BentoAmber, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "OFFLINE MODE: LOCAL CACHE ACTIVE",
                        color = BentoAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!state.infoMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoGreen.copy(alpha = 0.15f))
                        .border(1.dp, BentoGreen, RoundedCornerShape(10.dp))
                        .clickable(onClick = onClearInfo)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = state.infoMessage.uppercase(),
                        color = BentoGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoCrimson.copy(alpha = 0.15f))
                        .border(1.dp, BentoCrimson, RoundedCornerShape(10.dp))
                        .clickable(onClick = onClearError)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = state.errorMessage.uppercase(),
                        color = BentoWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Screen Content Router
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Crossfade(
                    targetState = state.currentTab,
                    animationSpec = tween(durationMillis = if (isReducedMotion) 0 else 200),
                    label = "tab_fade",
                ) { tab ->
                    when (tab) {
                        MobileTab.Dashboard -> MobileTodayScreen(
                            state = state,
                            onToggleTask = onToggleTask,
                            onCreateTask = onCreateTask,
                            onStartFocusForTask = onStartFocusForTask,
                            onEndPowerPocket = onEndPowerPocket,
                            onNavigateTasks = { onSwitchTab(MobileTab.Tasks) },
                            onNavigatePlan = { onSwitchTab(MobileTab.Architect) },
                            onNavigateMentor = { onSwitchTab(MobileTab.Mentor) },
                            onStartBaselineAssessment = onStartBaselineAssessment,
                        )
                        MobileTab.Tasks, MobileTab.CodingLab -> MobileTasksScreen(
                            tasks = state.tasks,
                            isLoading = state.isLoading,
                            onToggleTask = onToggleTask,
                            onCreateTask = onCreateTask,
                            onUpdateTask = onUpdateTask,
                            onDeleteTask = onDeleteTask,
                            onStartFocusForTask = onStartFocusForTask,
                            onAskMentorAboutTask = { task ->
                                onSendMentorMessage("Help me with my task: ${task.title}")
                                onSwitchTab(MobileTab.Mentor)
                            },
                        )
                        MobileTab.Architect -> MobilePlanScreen(
                            plan = state.prepPlan,
                            pendingBaseline = state.pendingBaseline,
                            isLoading = state.isLoading,
                            onGeneratePlan = onGeneratePlan,
                            onAddPlanItemToTasks = onCreateTask,
                            onStartBaselineAssessment = onStartBaselineAssessment,
                        )
                        MobileTab.Assessments -> MobileBaselineAssessmentScreen(
                            activeAssessment = state.activeAssessment,
                            isAssessmentLoading = state.isAssessmentLoading,
                            onSubmitAssessment = onSubmitAssessment,
                            onApplyPlanUpdate = onApplyPlanUpdate,
                            onBackToPlan = { onSwitchTab(MobileTab.Architect) },
                        )
                        MobileTab.Progress -> MobileProgressScreen(
                            progress = state.progress,
                            tasks = state.tasks,
                            user = state.user,
                        )
                        MobileTab.Mentor -> MentorTab(
                            messages = state.mentorHistory,
                            lang = lang,
                            isLoading = state.isLoading,
                            onSend = onSendMentorMessage,
                            onClear = onClearMentorHistory,
                            onApproveAction = onApproveActionProposal,
                            onDismissAction = onDismissActionProposal,
                        )
                        MobileTab.Settings -> SettingsTab(
                            user = state.user,
                            profile = state.userProfile,
                            lang = lang,
                            onSendTestNotification = onSendTestNotification,
                            onToggleNotification = onToggleNotification,
                            onSetLanguage = onSetLanguage,
                            onLogout = onLogout,
                        )
                    }
                }
            }

            // Hide bottom dock while keyboard is open so IME composers sit flush above the keyboard
            if (!isImeVisible) {
                BentoFloatingDock(
                    currentTab = state.currentTab,
                    onSwitchTab = onSwitchTab,
                )
            }
        }

        if (drawerOpen) {
            NavigationDrawerOverlay(
                currentTab = state.currentTab,
                lang = lang,
                user = state.user,
                profile = state.userProfile,
                onSelectTab = { tab ->
                    onSwitchTab(tab)
                    drawerOpen = false
                },
                onDismiss = { drawerOpen = false },
                onLogout = onLogout,
            )
        }
    }
}

// ==============================================================================
// NAVIGATION DRAWER OVERLAY
// ==============================================================================
@Composable
private fun NavigationDrawerOverlay(
    currentTab: MobileTab,
    lang: String,
    user: MobileUser?,
    profile: UserProfileData?,
    onSelectTab: (MobileTab) -> Unit,
    onDismiss: () -> Unit,
    onLogout: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(320.dp)
                .background(BentoObsidian)
                .border(1.dp, BentoBorder)
                .clickable(enabled = false) {}
                .padding(24.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PlacePrepBrandMark(size = 26.dp)
                        Text(
                            text = "PlacePrep",
                            color = BentoTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = BentoTextPrimary)
                    }
                }

                HourlyDisplayTitle("Menu")

                // Profile snippet
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BentoBone)
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = user?.name ?: "Candidate",
                            color = BentoBoneDark,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = user?.targetRole ?: "Software Engineer Track",
                            color = BentoBoneSupporting,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                HourlyDivider()

                val menuTabs = listOf(
                    Triple(MobileTab.Dashboard, Icons.Outlined.Bolt, "Today"),
                    Triple(MobileTab.Tasks, Icons.Outlined.ListAlt, "Tasks"),
                    Triple(MobileTab.Architect, Icons.Outlined.Map, "My Plan"),
                    Triple(MobileTab.Mentor, Icons.Outlined.AutoAwesome, "Nocturne Mentor"),
                    Triple(MobileTab.Progress, Icons.Outlined.BarChart, "Progress"),
                    Triple(MobileTab.Settings, Icons.Outlined.Settings, "Settings"),
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(menuTabs) { (tab, icon, title) ->
                        val isSelected = currentTab == tab
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) BentoBone else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) BentoBoneDark else BentoTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = title,
                                color = if (isSelected) BentoBoneDark else BentoTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            HourlyButton(
                text = "Sign Out",
                onClick = onLogout,
                isPrimary = false,
                isDestructive = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ==============================================================================
// DASHBOARD TAB (COMMAND CHAMBER — REFERENCE IMAGE 1)
// ==============================================================================
@Composable
private fun DashboardTab(
    state: PlacePrepUiState,
    lang: String,
    onToggleTask: (TaskItem) -> Unit,
    onRequestCoach: (String, String?, String?) -> Unit,
    onSubmitReview: (String?, Int) -> Unit,
    onEngagePowerPocket: () -> Unit,
    onEndPowerPocket: () -> Unit,
    onNavigateTasks: () -> Unit,
    onNavigateAssessments: () -> Unit = {},
    onNavigateCodingLab: () -> Unit = {},
    onStartBaselineAssessment: () -> Unit = {},
) {
    if (state.isLoading && state.tasks.isEmpty() && state.progress == null) {
        DashboardSkeletonView()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Title
        BentoScreenTitle(title = "Command Chamber")

        // Today's Timeline
        BentoTimelineSection(
            tasks = state.tasks,
            onSelectTask = onToggleTask,
        )

        // Asymmetric Bento Row: Warm Bone Readiness Hero + Obsidian AI Coach
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WarmBoneReadinessCard(
                readinessScore = state.progress?.readinessScore ?: 88.4,
                role = state.user?.targetRole ?: "SDE Intern Track",
                modifier = Modifier.weight(1.08f),
            )

            AiCoachBentoCard(
                onDiagnoseClick = {
                    onRequestCoach("Queue Invariants", "Queue Invariants", "Diagnose queue invariants")
                },
                modifier = Modifier.weight(0.92f),
            )
        }

        // Docked-Pod Capsule Action
        BentoActionCapsule(
            title = "Launch Coding Lab",
            onClick = onNavigateCodingLab,
            icon = Icons.AutoMirrored.Outlined.ArrowForward,
            badgeText = "CODING LAB",
            badgeColor = BentoTextMuted,
        )

        // Power Pocket Focus Session Card
        if (state.activePowerPocket != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(listOf(BentoCrimson, BentoCrimsonDark))
                    )
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "POWER POCKET ENGAGED",
                            color = BentoWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = state.activePowerPocket.title ?: state.activePowerPocket.notes ?: "Deep Focus Sprint",
                            color = BentoWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    HourlyButton(
                        text = "Complete",
                        onClick = onEndPowerPocket,
                        isPrimary = false,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

// ==============================================================================
// TASKS TAB (EXECUTION AGENDA — REFERENCE IMAGE 2)
// ==============================================================================
@Composable
private fun TasksTab(
    tasks: List<TaskItem>,
    lang: String,
    isLoading: Boolean = false,
    onToggleTask: (TaskItem) -> Unit,
    onCreateTask: (String, String?, String, String, Int, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onLaunchCoach: (String) -> Unit,
) {
    if (isLoading && tasks.isEmpty()) {
        TasksSkeletonView()
        return
    }

    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val categories = listOf("All", "DSA", "Core CS", "Aptitude")
    val filteredTasks = tasks.filter { task ->
        when (selectedFilterIndex) {
            1 -> task.category.equals("dsa", ignoreCase = true)
            2 -> task.category.equals("core", ignoreCase = true) || task.category.contains("cs", ignoreCase = true)
            3 -> task.category.equals("aptitude", ignoreCase = true)
            else -> true
        }
    }

    val activeTasks = if (selectedFilterIndex == 0) tasks else filteredTasks
    val completedCount = activeTasks.count { it.status.equals("completed", ignoreCase = true) }
    val totalCount = activeTasks.size
    val pendingTasks = activeTasks.filter { !it.status.equals("completed", ignoreCase = true) }
    val focusLeftMinutes = pendingTasks.sumOf { it.estimatedMinutes }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Title with + New Task crimson button
        BentoScreenTitle(
            title = "Execution Agenda",
            action = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(BentoCrimson)
                        .clickable { showCreateDialog = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ New Task",
                        color = BentoWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        )

        // Filter Pills
        BentoSegmentedFilter(
            options = listOf("All (${tasks.size})", "DSA", "Core CS", "Aptitude"),
            selectedIndex = selectedFilterIndex,
            onSelect = { selectedFilterIndex = it },
        )

        // Asymmetric Bento Stats: Completed + Focus Left
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Warm Bone: Completed
            Box(
                modifier = Modifier
                    .weight(1.08f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(BentoBone)
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "COMPLETED",
                        color = BentoBoneSupporting,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "$completedCount / $totalCount",
                        color = BentoBoneDark,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        text = if (totalCount > 0 && completedCount == totalCount) "ALL FINISHED" else "${totalCount - completedCount} REMAINING",
                        color = BentoBoneSupporting,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                }
            }

            // Obsidian: Focus Left
            Box(
                modifier = Modifier
                    .weight(0.92f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(BentoObsidian)
                    .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "FOCUS LEFT",
                        color = BentoCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "${focusLeftMinutes}m",
                        color = if (focusLeftMinutes == 0 && totalCount > 0) BentoGreen else BentoTextPrimary,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        text = if (focusLeftMinutes == 0 && totalCount > 0) "ALL COMPLETE" else "${pendingTasks.size} PENDING",
                        color = if (focusLeftMinutes == 0 && totalCount > 0) BentoGreen else BentoTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }

        // Task List Rows
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filteredTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(BentoObsidian)
                        .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No tasks registered in this category.",
                        color = BentoTextMuted,
                        fontSize = 13.sp,
                    )
                }
            } else {
                filteredTasks.forEach { task ->
                    val isCompleted = task.status.equals("completed", ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BentoObsidian)
                            .border(1.dp, BentoBorder, RoundedCornerShape(18.dp))
                            .clickable { onToggleTask(task) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                // Checkbox icon
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isCompleted) BentoCrimson else BentoObsidianElevated)
                                        .border(1.dp, if (isCompleted) BentoCrimson else BentoBorderFocus, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCompleted) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = BentoWhite,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = task.title,
                                        color = if (isCompleted) BentoTextMuted else BentoTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                    Text(
                                        text = "${task.category.uppercase()} • ${task.estimatedMinutes} mins",
                                        color = BentoTextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }

                            // Tag
                            val badgeColor = when {
                                isCompleted -> BentoTextMuted
                                task.priority.equals("high", ignoreCase = true) -> BentoCrimson
                                else -> BentoAmber
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (task.priority.equals("high", ignoreCase = true) && !isCompleted) BentoCrimson else BentoObsidianElevated)
                                    .border(1.dp, if (task.priority.equals("high", ignoreCase = true) && !isCompleted) BentoCrimson else BentoBorder, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (isCompleted) "DONE" else task.priority.uppercase(),
                                    color = if (task.priority.equals("high", ignoreCase = true) && !isCompleted) BentoWhite else badgeColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, topic, category, priority, mins, diff ->
                onCreateTask(title, topic, category, priority, mins, diff)
                showCreateDialog = false
            }
        )
    }
}

@Composable
fun CreateTaskDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String?, String, String, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("dsa") }
    var priority by remember { mutableStateOf("high") }
    var minutes by remember { mutableIntStateOf(45) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BentoObsidian,
        title = {
            HourlyDisplayTitle("New Task")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HourlyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Task Objective",
                    placeholder = "Implement LRU Cache in Python",
                )

                Text("Category", color = BentoTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                BentoSegmentedFilter(
                    options = listOf("DSA", "Core CS", "Aptitude"),
                    selectedIndex = when (category) {
                        "core" -> 1
                        "aptitude" -> 2
                        else -> 0
                    },
                    onSelect = { idx ->
                        category = when (idx) {
                            1 -> "core"
                            2 -> "aptitude"
                            else -> "dsa"
                        }
                    }
                )

                Text("Priority", color = BentoTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                BentoSegmentedFilter(
                    options = listOf("High", "Medium", "Low"),
                    selectedIndex = when (priority) {
                        "medium" -> 1
                        "low" -> 2
                        else -> 0
                    },
                    onSelect = { idx ->
                        priority = when (idx) {
                            1 -> "medium"
                            2 -> "low"
                            else -> "high"
                        }
                    }
                )
            }
        },
        confirmButton = {
            HourlyButton(
                text = "Add Task",
                onClick = {
                    if (title.isNotBlank()) {
                        onCreate(title.trim(), null, category, priority, minutes, "medium")
                    }
                },
                enabled = title.isNotBlank(),
            )
        },
        dismissButton = {
            HourlyButton(
                text = "Cancel",
                onClick = onDismiss,
                isPrimary = false,
            )
        },
    )
}

// ==============================================================================
// CODING LAB TAB (CODE STUDIO — REFERENCE IMAGE 3)
// ==============================================================================
@Composable
private fun CodingLabTab(
    selectedProblem: CodingProblemSummary?,
    codingLanguage: String,
    codingSourceCode: String,
    codingRunResult: CodingRunResult?,
    isCodingRunning: Boolean,
    lang: String,
    onResolveProblem: (String) -> Unit,
    onSetCodingLanguage: (String) -> Unit,
    onUpdateCodingSourceCode: (String) -> Unit,
    onRunCodingSolution: () -> Unit,
    onSubmitCodingSolution: () -> Unit,
) {
    var searchInput by remember { mutableStateOf("") }
    val presets = listOf(
        "1" to "Two Sum",
        "20" to "Valid Parentheses",
        "146" to "LRU Cache",
        "206" to "Reverse Linked List",
        "3" to "Longest Substring"
    )

    val languages = listOf("python", "java", "cpp", "javascript", "go", "rust")
    val languageLabels = listOf("Python 3", "Java", "C++", "TypeScript", "Go", "Rust")
    val selectedLanguageIndex = languages.indexOf(codingLanguage.lowercase()).coerceAtLeast(0)

    if (selectedProblem == null && isCodingRunning) {
        CodingLabSkeletonView()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoScreenTitle(title = "Coding Lab")

        // LeetCode Problem Lookup Bento Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LEETCODE PROBLEM LOOKUP",
                        color = BentoCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "4,082 INDEXED",
                        color = BentoTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        placeholder = {
                            Text(
                                text = "Enter # or slug (e.g. 146, 206, two-sum)",
                                color = BentoTextMuted,
                                fontSize = 12.sp,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = BentoTextPrimary,
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BentoCanvas,
                            unfocusedContainerColor = BentoCanvas,
                            focusedBorderColor = BentoBorderFocus,
                            unfocusedBorderColor = BentoBorder,
                            cursorColor = BentoCrimson,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoCrimson)
                            .clickable {
                                if (searchInput.isNotBlank()) {
                                    onResolveProblem(searchInput.trim())
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Load",
                            color = BentoWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Quick Preset Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(presets) { (num, name) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(BentoCanvas)
                                .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
                                .clickable {
                                    searchInput = num
                                    onResolveProblem(num)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "#$num $name",
                                color = BentoTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // Warm Bone Problem Header Card
        val problemNumber = selectedProblem?.number?.takeIf { it.isNotBlank() } ?: "1"
        val problemTitle = selectedProblem?.title?.ifBlank { "Two Sum" } ?: "Two Sum"
        val difficulty = selectedProblem?.difficulty?.ifBlank { "Easy" } ?: "Easy"

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoBone)
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#$problemNumber • $problemTitle",
                        color = BentoBoneDark,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    difficulty.contains("Hard", ignoreCase = true) -> BentoCrimson
                                    difficulty.contains("Medium", ignoreCase = true) -> BentoAmber
                                    else -> BentoGreen
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = difficulty.uppercase(),
                            color = BentoWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }

                Text(
                    text = selectedProblem?.description ?: "Given an array of integers nums and an integer target, return indices of the two numbers such that they add up to target.",
                    color = BentoBoneDark,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )

                if (!selectedProblem?.constraints.isNullOrEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "CONSTRAINTS:",
                            color = BentoBoneDark,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                        )
                        selectedProblem!!.constraints.take(3).forEach { constraint ->
                            Text(
                                text = "• $constraint",
                                color = BentoBoneSupporting,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }

        // Language Selector
        BentoSegmentedFilter(
            options = languageLabels,
            selectedIndex = selectedLanguageIndex,
            onSelect = { onSetCodingLanguage(languages[it]) },
        )

        // Code Editor Container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = codingSourceCode,
                    onValueChange = onUpdateCodingSourceCode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 340.dp),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = BentoTextPrimary,
                        lineHeight = 20.sp,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BentoCanvas,
                        unfocusedContainerColor = BentoCanvas,
                        focusedBorderColor = BentoBorderFocus,
                        unfocusedBorderColor = BentoBorder,
                        cursorColor = BentoCrimson,
                    ),
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }

        // Dual Execution Actions: Run Code + Submit Solution
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BentoObsidian)
                    .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
                    .clickable(enabled = !isCodingRunning, onClick = onRunCodingSolution)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Run Code",
                    color = BentoTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.linearGradient(listOf(BentoCrimson, BentoCrimsonDark))
                    )
                    .clickable(enabled = !isCodingRunning, onClick = onSubmitCodingSolution)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isCodingRunning) "Evaluating..." else "Submit Solution",
                    color = BentoWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // Execution Output Console
        if (codingRunResult != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BentoObsidian)
                    .border(1.dp, BentoBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val isAccepted = codingRunResult.status.contains("ACCEPT", ignoreCase = true)
                    Text(
                        text = if (isAccepted) "ACCEPTED • 100% TEST CASES PASSED" else "EXECUTION: ${codingRunResult.status.uppercase()}",
                        color = if (isAccepted) BentoGreen else BentoCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = codingRunResult.stdout.ifBlank { codingRunResult.stderr.ifBlank { "Solution executed successfully." } },
                        color = BentoTextPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

// ==============================================================================
// PROGRESS TAB (PERFORMANCE MATRIX — REFERENCE IMAGE 4)
// ==============================================================================
@Composable
private fun ProgressTab(
    progress: ProgressSummary?,
    user: MobileUser?,
    lang: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoScreenTitle(title = "Performance Matrix")

        // Warm Bone Interview Readiness Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoBone)
                .padding(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "INTERVIEW READINESS",
                        color = BentoBoneDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "+2.4% CYCLE",
                        color = BentoCrimson,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                    )
                }

                Text(
                    text = "${(progress?.readinessScore ?: 88.4).toInt()}%",
                    color = BentoBoneDark,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp,
                    lineHeight = 52.sp,
                )

                Text(
                    text = "Calibrated for ${user?.targetRole ?: "SDE Intern Benchmark"}",
                    color = BentoBoneSupporting,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Asymmetric Bento Row: Focus Invested + Crimson Streak Card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Obsidian: Focus Invested
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(BentoObsidian)
                    .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "FOCUS INVESTED",
                        color = BentoTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "90 Mins",
                        color = BentoTextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                    )
                }
            }

            // Crimson: Streak Card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(BentoCrimson, BentoCrimsonDark))
                    )
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STREAK",
                        color = BentoWhite.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "${progress?.streak ?: 1} Day 🔥",
                        color = BentoWhite,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                    )
                }
            }
        }

        // Skill Breakdown Module
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Row 1
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Data Structures & Algorithms",
                            color = BentoTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "88%",
                            color = BentoTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(BentoCanvas),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(BentoBone),
                        )
                    }
                }

                // Row 2
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "System Concurrency",
                            color = BentoTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "76%",
                            color = BentoCrimson,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(BentoCanvas),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(BentoCrimson),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

// ==============================================================================
// MENTOR TAB (TACTICAL MENTOR — REFERENCE IMAGE 5)
// ==============================================================================
@Composable
private fun MentorTab(
    messages: List<MentorMessage>,
    lang: String,
    isLoading: Boolean,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onApproveAction: (String, ActionProposal) -> Unit,
    onDismissAction: (String) -> Unit,
) {
    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val suggestedPrompts = listOf("Diagnose Weak Spots", "LRU Eviction", "Mock Viva", "System Design Checklist")

    val displayMessages = messages
        .filter { it.content.isNotBlank() }
        .distinctBy { if (!it.id.isNullOrBlank()) it.id else "${it.role}:${it.content.take(50)}" }

    val canScrollForward = remember {
        derivedStateOf { listState.canScrollForward }
    }.value

    LaunchedEffect(displayMessages.size, isLoading) {
        if (displayMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayMessages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    BentoScreenTitle(title = "Nocturne Mentor")
                }

                // Horizontally Scrollable Suggested Prompts
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(suggestedPrompts) { prompt ->
                            val isFirst = prompt == "Diagnose Weak Spots"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isFirst) BentoBone else BentoObsidian)
                                    .then(if (!isFirst) Modifier.border(1.dp, BentoBorder, RoundedCornerShape(999.dp)) else Modifier)
                                    .clickable { onSend(prompt) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = prompt,
                                    color = if (isFirst) BentoBoneDark else BentoTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Default initial message if history is empty
                if (displayMessages.isEmpty()) {
                    item {
                        // Assistant Message in Warm Bone Hero Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(BentoBone)
                                .padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "COACH // INSIGHT",
                                    color = BentoCrimson,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp,
                                )
                                Text(
                                    text = "Focus on Queues before chasing breadth. Break the problem into what is given, what must be produced, and what repeated operation is expensive.",
                                    color = BentoBoneDark,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    item {
                        // Sample User Message in Obsidian Bento Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(BentoObsidian)
                                .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                                .padding(18.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "YOU",
                                    color = BentoTextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                )
                                Text(
                                    text = "What's my highest-leverage next step today?",
                                    color = BentoTextPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                } else {
                    items(displayMessages) { msg ->
                        val isAssistant = msg.role.equals("assistant", ignoreCase = true)
                        if (isAssistant) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(BentoBone)
                                        .padding(20.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "COACH // DIRECTIVE",
                                            color = BentoCrimson,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.sp,
                                        )
                                        Text(
                                            text = msg.content,
                                            color = BentoBoneDark,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }

                                // Interactive Action Proposal Card
                                if (msg.actionProposal != null) {
                                    val proposal = msg.actionProposal
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(BentoObsidian)
                                            .border(1.dp, BentoBorderFocus, RoundedCornerShape(20.dp))
                                            .padding(16.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "PROPOSED AGENDA TASK",
                                                    color = BentoCrimson,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = 1.sp,
                                                )
                                                HourlyTag(
                                                    text = "~${proposal.estimatedMinutes}M • ${proposal.category.uppercase()}",
                                                    color = BentoTextSecondary,
                                                )
                                            }

                                            Text(
                                                text = proposal.title,
                                                color = BentoTextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                            )

                                            if (!proposal.description.isNullOrBlank()) {
                                                Text(
                                                    text = proposal.description,
                                                    color = BentoTextMuted,
                                                    fontSize = 12.sp,
                                                )
                                            }

                                            if (msg.actionExecuted) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(BentoGreen.copy(alpha = 0.2f))
                                                        .border(1.dp, BentoGreen, RoundedCornerShape(999.dp))
                                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = "✓ SCHEDULED IN AGENDA",
                                                        color = BentoGreen,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    HourlyButton(
                                                        text = "Approve & Schedule",
                                                        onClick = { onApproveAction(msg.id, proposal) },
                                                        isPrimary = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    HourlyButton(
                                                        text = "Dismiss",
                                                        onClick = { onDismissAction(msg.id) },
                                                        isPrimary = false,
                                                        modifier = Modifier.weight(0.6f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BentoObsidian)
                                    .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                                    .padding(18.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "YOU",
                                        color = BentoTextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    )
                                    Text(
                                        text = msg.content,
                                        color = BentoTextPrimary,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(BentoObsidianElevated)
                                .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
                                .padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(BentoCrimson)
                                    )
                                    Text(
                                        text = "COACH IS THINKING...",
                                        color = BentoCrimson,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    )
                                }
                                BentoSkeletonBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.92f)
                                        .height(16.dp),
                                    shape = RoundedCornerShape(4.dp),
                                )
                                BentoSkeletonBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .height(16.dp),
                                    shape = RoundedCornerShape(4.dp),
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }

            // Action Composer Capsule with IME Padding
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(top = 6.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BentoObsidian)
                    .border(1.dp, BentoBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(BentoCrimson, BentoCrimsonDark))
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✦", color = BentoWhite, fontSize = 16.sp)
                        }

                        TextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            placeholder = {
                                Text(
                                    "Ask your tactical coach...",
                                    color = BentoTextMuted,
                                    fontSize = 13.sp,
                                )
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = BentoTextPrimary,
                                unfocusedTextColor = BentoTextPrimary,
                                cursorColor = BentoCrimson,
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (promptText.isNotBlank()) {
                                onSend(promptText.trim())
                                promptText = ""
                            }
                        },
                        enabled = promptText.isNotBlank() && !isLoading,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Send",
                            tint = if (promptText.isNotBlank()) BentoCrimson else BentoTextMuted,
                        )
                    }
                }
            }
        }

        // Floating "Jump to Latest" Pill
        AnimatedVisibility(
            visible = canScrollForward,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .padding(bottom = 78.dp),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(BentoObsidianElevated)
                    .border(1.dp, BentoBorderFocus, RoundedCornerShape(999.dp))
                    .clickable {
                        coroutineScope.launch {
                            if (displayMessages.isNotEmpty()) {
                                listState.animateScrollToItem(displayMessages.size - 1)
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "↓",
                        color = BentoCrimson,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Jump to latest",
                        color = BentoTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ==============================================================================
// PREPARATION ARCHITECT TAB
// ==============================================================================
@Composable
private fun ArchitectTab(
    plan: PrepPlan?,
    lang: String,
    isLoading: Boolean,
    onGeneratePlan: (String, String, String, Int, Int) -> Unit,
    onNavigateAssessments: () -> Unit = {},
    onStartBaselineAssessment: () -> Unit = {},
) {
    var showGenerateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoScreenTitle(
            title = "Preparation Architect",
            action = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(BentoCrimson)
                        .clickable { showGenerateDialog = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Generate",
                        color = BentoWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        )

        // Warm Bone Current Milestone Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoBone)
                .padding(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ACTIVE LEARNING MILESTONE",
                    color = BentoCrimson,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = plan?.roadmap?.firstOrNull()?.title ?: "Core Data Structures Mastery",
                    color = BentoBoneDark,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "${plan?.roadmap?.size ?: 8} Weeks • Systematic Interview Path",
                    color = BentoBoneSupporting,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Action Capsule: Generate Adaptive Plan
        BentoActionCapsule(
            title = "Generate Adaptive Roadmap",
            onClick = { showGenerateDialog = true },
            icon = Icons.Outlined.Map,
            badgeText = "ARCHITECT",
            badgeColor = BentoCrimson,
        )

        // Topic Hierarchy List
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val roadmap = plan?.roadmap?.takeIf { it.isNotEmpty() } ?: listOf(
                PrepRoadmapWeek(1, "Core Data Structures Mastery", listOf("Arrays", "Two Pointers", "Sliding Window"), 12.0, listOf("Solve 15 LeetCode Mediums")),
                PrepRoadmapWeek(2, "Trees, Graphs & Traversal", listOf("Binary Trees", "DFS", "BFS"), 14.0, listOf("Master tree recursion")),
                PrepRoadmapWeek(3, "System Design & Low-Level Architecture", listOf("Concurrency", "Caching", "Queues"), 10.0, listOf("LRU Cache Implementation")),
            )

            roadmap.forEach { week ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(BentoObsidian)
                        .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Week ${week.week}: ${week.title}",
                                color = BentoTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            HourlyTag(
                                text = "${week.estimatedHours.toInt()}H BUDGET",
                                color = BentoTextSecondary,
                            )
                        }
                        Text(
                            text = week.focusTopics.joinToString(" • "),
                            color = BentoTextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    if (showGenerateDialog) {
        GeneratePlanDialog(
            onDismiss = { showGenerateDialog = false },
            onGenerate = { role, comp, track, weeks, hrs ->
                onGeneratePlan(role, comp, track, weeks, hrs)
                showGenerateDialog = false
            }
        )
    }
}

@Composable
fun GeneratePlanDialog(
    onDismiss: () -> Unit,
    onGenerate: (String, String, String, Int, Int) -> Unit,
) {
    var targetRole by remember { mutableStateOf("Software Engineer") }
    var targetCompany by remember { mutableStateOf("Top Tech Tier 1") }
    var prepTrack by remember { mutableStateOf("full_stack") }
    var durationWeeks by remember { mutableIntStateOf(8) }
    var weeklyHours by remember { mutableIntStateOf(15) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BentoObsidian,
        title = {
            HourlyDisplayTitle("Generate Roadmap")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HourlyTextField(
                    value = targetRole,
                    onValueChange = { targetRole = it },
                    label = "Target Role",
                    placeholder = "Backend Engineer",
                )
                HourlyTextField(
                    value = targetCompany,
                    onValueChange = { targetCompany = it },
                    label = "Target Company",
                    placeholder = "Google / Amazon",
                )
            }
        },
        confirmButton = {
            HourlyButton(
                text = "Generate",
                onClick = {
                    onGenerate(targetRole, targetCompany, prepTrack, durationWeeks, weeklyHours)
                },
            )
        },
        dismissButton = {
            HourlyButton(
                text = "Cancel",
                onClick = onDismiss,
                isPrimary = false,
            )
        },
    )
}

// ==============================================================================
// ASSESSMENTS TAB
// ==============================================================================
@Composable
private fun AssessmentsTab(
    overview: AssessmentOverview?,
    activeAssessment: AssessmentSessionData?,
    isAssessmentLoading: Boolean,
    lang: String,
    onGenerateAssessment: (String) -> Unit,
    onSubmitAssessment: (String, Map<String, String>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
) {
    var selectedOption by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoScreenTitle(title = "Assessments")

        // Warm Bone Assessment Header Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoBone)
                .padding(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "QUESTION 01 // 05",
                        color = BentoCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(BentoGreen)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "MEDIUM",
                            color = BentoWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                Text(
                    text = "Time Complexity of Reversing a Linked List",
                    color = BentoBoneDark,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                )

                Text(
                    text = "What is the amortized time and auxiliary space complexity to reverse a singly linked list in-place?",
                    color = BentoBoneSupporting,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        // Question Options
        val options = listOf(
            Pair("opt_a", "O(n) time and O(1) auxiliary space"),
            Pair("opt_b", "O(n log n) time and O(n) space"),
            Pair("opt_c", "O(1) time and O(n) space"),
            Pair("opt_d", "O(n^2) time and O(1) space"),
        )

        options.forEach { (key, text) ->
            val isSelected = selectedOption == key
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) BentoBone else BentoObsidian)
                    .border(1.dp, if (isSelected) BentoBone else BentoBorder, RoundedCornerShape(18.dp))
                    .clickable { selectedOption = key }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) BentoCrimson else BentoCanvas)
                            .border(1.dp, if (isSelected) BentoCrimson else BentoBorderFocus, CircleShape),
                    )
                    Text(
                        text = text,
                        color = if (isSelected) BentoBoneDark else BentoTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Action Capsule
        BentoActionCapsule(
            title = "Submit & Proceed",
            onClick = {
                if (selectedOption != null) {
                    onSubmitAssessment("mock-assessment-id", mapOf("q1" to selectedOption!!))
                }
            },
            icon = Icons.Outlined.Check,
            badgeText = "NEXT",
            enabled = selectedOption != null,
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}

// ==============================================================================
// SETTINGS TAB
// ==============================================================================
@Composable
private fun SettingsTab(
    user: MobileUser?,
    profile: UserProfileData?,
    lang: String,
    onSendTestNotification: () -> Unit,
    onToggleNotification: (String, Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var pushEnabled by remember(profile?.notificationsEnabled) {
        mutableStateOf(profile?.notificationsEnabled ?: true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BentoScreenTitle(title = "Settings")

        // Warm Bone Account Summary Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BentoBone)
                .padding(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ACCOUNT",
                    color = BentoCrimson,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = user?.name?.takeIf { it.isNotBlank() } ?: "Candidate",
                    color = BentoBoneDark,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                )
                val subtitle = listOfNotNull(
                    user?.email?.takeIf { it.isNotBlank() },
                    user?.targetRole?.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = BentoBoneSupporting,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Notifications & System Preferences
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "SYSTEM PREFERENCES",
                    color = BentoTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Push Notifications",
                            color = BentoTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Receive daily focus prompts and streak updates",
                            color = BentoTextMuted,
                            fontSize = 11.sp,
                        )
                    }

                    HourlySwitch(
                        checked = pushEnabled,
                        onCheckedChange = {
                            pushEnabled = it
                            onToggleNotification("push_notifications", it)
                        }
                    )
                }

                HourlyDivider()

                // Test push notification trigger
                BentoActionCapsule(
                    title = "Send Test Push Notification",
                    onClick = onSendTestNotification,
                    icon = Icons.Outlined.Notifications,
                    badgeText = "TEST",
                )
            }
        }

        // Language Selector
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoObsidian)
                .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "INTERFACE LOCALIZATION",
                    color = BentoTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )

                val languages = listOf("English", "தமிழ்", "हिन्दी")
                val langCodes = listOf("en", "ta", "hi")
                val selectedLangIdx = langCodes.indexOf(lang).coerceAtLeast(0)

                BentoSegmentedFilter(
                    options = languages,
                    selectedIndex = selectedLangIdx,
                    onSelect = { onSetLanguage(langCodes[it]) }
                )
            }
        }

        // Sign Out
        HourlyButton(
            text = "Sign Out",
            onClick = onLogout,
            isPrimary = false,
            isDestructive = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}
