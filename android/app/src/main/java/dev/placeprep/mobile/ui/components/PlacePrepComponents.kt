package dev.placeprep.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.ui.MobileStrings
import dev.placeprep.mobile.ui.MobileTab
import dev.placeprep.mobile.ui.theme.PlacePrepColors
import dev.placeprep.mobile.ui.theme.rememberReducedMotion

@Composable
fun TactileSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = 400f, dampingRatio = 0.85f),
        label = "cardScale",
    )

    val bg = if (highlighted) PlacePrepColors.SurfaceElevated else PlacePrepColors.Surface
    val borderColor = if (highlighted) PlacePrepColors.AccentBorder else PlacePrepColors.BorderSubtle

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(RoundedCornerShape(18.dp))
        .background(bg)
        .border(1.dp, borderColor, RoundedCornerShape(18.dp))

    val finalModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        baseModifier
    }

    Column(
        modifier = finalModifier.padding(16.dp),
        content = content,
    )
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && enabled && !loading && pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 400f, dampingRatio = 0.8f),
        label = "btnScale",
    )

    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PlacePrepColors.Accent,
            contentColor = PlacePrepColors.TextPrimary,
            disabledContainerColor = PlacePrepColors.SurfaceInteractive,
            disabledContentColor = PlacePrepColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = PlacePrepColors.TextPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SecondaryOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PlacePrepColors.BorderProminent),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = PlacePrepColors.SurfaceInteractive,
            contentColor = PlacePrepColors.TextPrimary,
            disabledContentColor = PlacePrepColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier.defaultMinSize(minHeight = 46.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionKicker(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp,
            color = PlacePrepColors.TextMuted,
            fontFamily = FontFamily.Monospace,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                fontSize = 12.sp,
                color = PlacePrepColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ConfidenceBadge(
    confidenceLevel: String,
    modifier: Modifier = Modifier,
) {
    val (label, fg, bg) = when (confidenceLevel.lowercase()) {
        "high" -> Triple("High confidence", PlacePrepColors.Success, PlacePrepColors.SuccessSubtle)
        "moderate" -> Triple("Moderate confidence", PlacePrepColors.Success, PlacePrepColors.SuccessSubtle)
        "low" -> Triple("Low confidence", PlacePrepColors.Warning, PlacePrepColors.WarningSubtle)
        else -> Triple("Needs baseline", PlacePrepColors.TextSecondary, PlacePrepColors.SurfaceInteractive)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
fun StatusNoticeBanner(
    message: String,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val fg = if (isError) PlacePrepColors.Danger else PlacePrepColors.Warning
    val bg = if (isError) PlacePrepColors.DangerSubtle else PlacePrepColors.WarningSubtle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.WifiOff,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = message,
            color = PlacePrepColors.TextPrimary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(actionLabel, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = PlacePrepColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun PlacePrepTopHeader(
    title: String,
    isOffline: Boolean,
    isRefreshing: Boolean,
    unreadCount: Int,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PlacePrepColors.Canvas)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PlacePrepColors.Surface)
                    .border(1.dp, PlacePrepColors.BorderSubtle, RoundedCornerShape(12.dp)),
            ) {
                Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = PlacePrepColors.TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = PlacePrepColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isOffline) {
                    Text(
                        text = "Offline — showing cached state",
                        color = PlacePrepColors.Warning,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PlacePrepColors.Surface)
                    .border(1.dp, PlacePrepColors.BorderSubtle, RoundedCornerShape(12.dp)),
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(containerColor = PlacePrepColors.Accent) {
                                Text(if (unreadCount > 9) "9+" else "$unreadCount", fontSize = 9.sp, color = Color.White)
                            }
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = PlacePrepColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PlacePrepColors.Surface)
                    .border(1.dp, PlacePrepColors.BorderSubtle, RoundedCornerShape(12.dp)),
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PlacePrepColors.AccentSoft,
                    )
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = PlacePrepColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun PlacePrepBottomDock(
    currentTab: MobileTab,
    lang: String,
    onSelectTab: (MobileTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple(MobileTab.Dashboard, Icons.Outlined.Home, MobileStrings.get("today", lang)),
        Triple(MobileTab.Architect, Icons.Outlined.Map, MobileStrings.get("plan", lang)),
        Triple(MobileTab.Practice, Icons.Outlined.Code, MobileStrings.get("practice", lang)),
        Triple(MobileTab.Tasks, Icons.Outlined.CheckCircle, MobileStrings.get("tasks", lang)),
        Triple(MobileTab.Mentor, Icons.Outlined.AutoAwesome, MobileStrings.get("mentor", lang)),
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(22.dp),
        color = PlacePrepColors.Surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, PlacePrepColors.BorderProminent),
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = currentTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) PlacePrepColors.AccentSubtle else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) PlacePrepColors.AccentSoft else PlacePrepColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) PlacePrepColors.TextPrimary else PlacePrepColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun PlacePrepDrawerSheet(
    currentTab: MobileTab,
    userName: String,
    targetRole: String,
    lang: String,
    onSelectTab: (MobileTab) -> Unit,
    onDismiss: () -> Unit,
    onLogout: () -> Unit,
) {
    val entries = listOf(
        Triple(MobileTab.Dashboard, Icons.Outlined.Home, MobileStrings.get("today", lang)),
        Triple(MobileTab.Architect, Icons.Outlined.Map, MobileStrings.get("architect", lang)),
        Triple(MobileTab.Practice, Icons.Outlined.Code, MobileStrings.get("practice", lang)),
        Triple(MobileTab.Tasks, Icons.Outlined.CheckCircle, MobileStrings.get("tasks", lang)),
        Triple(MobileTab.Mentor, Icons.Outlined.AutoAwesome, MobileStrings.get("mentor", lang)),
        Triple(MobileTab.Launchpad, Icons.Outlined.WorkOutline, MobileStrings.get("launchpad", lang)),
        Triple(MobileTab.Interview, Icons.Outlined.RecordVoiceOver, MobileStrings.get("interview_studio", lang)),
        Triple(MobileTab.Progress, Icons.Outlined.Insights, MobileStrings.get("intelligence", lang)),
        Triple(MobileTab.Settings, Icons.Outlined.Settings, MobileStrings.get("settings", lang)),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 300.dp)
                .fillMaxWidth(0.82f)
                .background(PlacePrepColors.Surface)
                .border(1.dp, PlacePrepColors.BorderSubtle)
                // Consume clicks inside the drawer panel so whitespace taps never leak to scrim
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(userName, color = PlacePrepColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(targetRole, color = PlacePrepColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = PlacePrepColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = PlacePrepColors.BorderSubtle)
                Spacer(modifier = Modifier.height(6.dp))

                entries.forEach { (tab, icon, label) ->
                    val selected = currentTab == tab
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) PlacePrepColors.AccentSubtle else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) PlacePrepColors.AccentBorder else Color.Transparent,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                onSelectTab(tab)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) PlacePrepColors.AccentSoft else PlacePrepColors.TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = label,
                            color = if (selected) PlacePrepColors.TextPrimary else PlacePrepColors.TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            SecondaryOutlineButton(
                text = MobileStrings.get("sign_out", lang),
                onClick = {
                    onDismiss()
                    onLogout()
                },
                icon = Icons.Outlined.Logout,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
