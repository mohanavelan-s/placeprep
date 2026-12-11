package dev.placeprep.mobile.ui

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.InvitePreviewResponse
import dev.placeprep.mobile.util.OAuthLauncher
import java.util.Calendar
import java.util.Locale

// ==============================================================================
// WEB-ALIGNED LANDING & AUTH TOKENS (#080809 / #101014 / #F3F0EF / #E11D48)
// ==============================================================================
private val WebCanvas = Color(0xFF080809)
private val WebSurfaceSection = Color(0xFF0B0B0E)
private val WebCard = Color(0xFF101014)
private val WebCardDark = Color(0xFF0D0D11)
private val WebCardElevated = Color(0xFF151519)
private val WebInputBgTop = Color(0xFF0C0C10)
private val WebInputBgBottom = Color(0xFF111116)
private val WebTextPrimary = Color(0xFFF3F0EF)
private val WebTextSecondary = Color(0xFFA3A0A2)
private val WebTextMuted = Color(0xFF777478)
private val WebRose = Color(0xFFFB7185)
private val WebRoseSoft = Color(0xFFFDA4AF)
private val WebCrimsonStart = Color(0xFFE11D48)
private val WebCrimsonEnd = Color(0xFFBE123C)
private val WebBorder = Color(0x17FFFFFF)
private val WebBorderStrong = Color(0x2BFFFFFF)
private val WebSuccess = Color(0xFF34D399)

private enum class HorizonVariant { Hero, Auth, Section }

// ==============================================================================
// SHARED BRANDING & CRIMSON HORIZON GRAPHICS
// ==============================================================================
@Composable
fun PlacePrepBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val cornerRadius = size * 0.28f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF121217))
            .border(1.dp, Color(0x66B8283C), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.68f)) {
            val w = this.size.width
            val h = this.size.height

            // Map 64x64 viewBox SVG coordinates cleanly to canvas bounds
            fun sx(x: Float) = ((x - 16f) / 36f) * w
            fun sy(y: Float) = ((y - 16f) / 32f) * h

            val pShape = Path().apply {
                moveTo(sx(20f), sy(46f))
                lineTo(sx(20f), sy(18f))
                lineTo(sx(36.5f), sy(18f))
                cubicTo(sx(43.5f), sy(18f), sx(48f), sy(21.8f), sx(48f), sy(28.1f))
                cubicTo(sx(48f), sy(34.6f), sx(43.3f), sy(38.6f), sx(36f), sy(38.6f))
                lineTo(sx(28.5f), sy(38.6f))
                lineTo(sx(28.5f), sy(46f))
                close()
            }

            drawPath(
                path = pShape,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFC9303E), Color(0xFFB88D48)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                ),
            )

            val counterHole = Path().apply {
                moveTo(sx(28.5f), sy(32.1f))
                lineTo(sx(35.6f), sy(32.1f))
                cubicTo(sx(38.8f), sy(32.1f), sx(40.5f), sy(30.6f), sx(40.5f), sy(28.1f))
                cubicTo(sx(40.5f), sy(25.5f), sx(38.8f), sy(24.1f), sx(35.6f), sy(24.1f))
                lineTo(sx(28.5f), sy(24.1f))
                close()
            }
            drawPath(
                path = counterHole,
                color = Color(0xD9121217),
            )
        }
    }
}

@Composable
private fun GoogleMultiColorIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val strokeWidth = 3.2.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 215f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.5f, size.height * 0.50f),
            strokeWidth = strokeWidth * 0.85f,
            cap = StrokeCap.Butt,
        )
    }
}

@Composable
private fun CrimsonHorizonBackdrop(
    variant: HorizonVariant,
    modifier: Modifier = Modifier,
) {
    val isReducedMotion = rememberReducedMotion()
    val pulseTransition = rememberInfiniteTransition(label = "crimson_horizon")
    val driftY by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isReducedMotion) 0f else -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "horizon_drift",
    )
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = if (isReducedMotion) 0.85f else 0.72f,
        targetValue = if (isReducedMotion) 0.85f else 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "horizon_alpha",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (variant) {
            HorizonVariant.Hero -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x44E11D48).copy(alpha = 0.28f * glowAlpha),
                            Color(0x1EBE183A).copy(alpha = 0.12f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.68f, h * 0.52f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.68f, h * 0.52f),
                )

                val arcY = h * 0.96f + driftY
                val peakY = h * 0.52f + driftY

                val fillPath = Path().apply {
                    moveTo(-w * 0.12f, h)
                    quadraticTo(w * 0.52f, peakY, w * 1.12f, arcY)
                    lineTo(w * 1.12f, h + 40f)
                    lineTo(-w * 0.12f, h + 40f)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x55F43F5E).copy(alpha = 0.34f * glowAlpha),
                            Color(0x28BE183A).copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.55f, h),
                        radius = w * 0.82f,
                    ),
                )

                val rimPath = Path().apply {
                    moveTo(-w * 0.12f, h)
                    quadraticTo(w * 0.52f, peakY, w * 1.12f, arcY)
                }
                val rimBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        WebCrimsonStart.copy(alpha = 0.45f),
                        WebRoseSoft.copy(alpha = 0.92f),
                        WebRose.copy(alpha = 0.85f),
                        Color.Transparent,
                    ),
                )
                drawPath(
                    path = rimPath,
                    brush = rimBrush,
                    style = Stroke(width = 12.dp.toPx()),
                    alpha = 0.24f * glowAlpha,
                )
                drawPath(
                    path = rimPath,
                    brush = rimBrush,
                    style = Stroke(width = 2.dp.toPx()),
                    alpha = 0.85f,
                )
            }

            HorizonVariant.Auth -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x3BE11D48).copy(alpha = 0.22f * glowAlpha),
                            Color(0x18A0122E).copy(alpha = 0.10f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.50f, h * 0.74f),
                        radius = w * 0.92f,
                    ),
                    radius = w * 0.92f,
                    center = Offset(w * 0.50f, h * 0.74f),
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x1AE11D48),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.50f, h * 0.18f),
                        radius = w * 0.65f,
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.50f, h * 0.18f),
                )

                val peakY = h * 0.66f + driftY
                val fillPath = Path().apply {
                    moveTo(-w * 0.15f, h)
                    quadraticTo(w * 0.50f, peakY, w * 1.15f, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x52F43F5E).copy(alpha = 0.30f * glowAlpha),
                            Color(0x22A51430),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.50f, h),
                        radius = w * 0.76f,
                    ),
                )

                val rimPath = Path().apply {
                    moveTo(-w * 0.15f, h)
                    quadraticTo(w * 0.50f, peakY, w * 1.15f, h)
                }
                val rimBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        WebCrimsonStart.copy(alpha = 0.42f),
                        WebRoseSoft.copy(alpha = 0.90f),
                        WebCrimsonStart.copy(alpha = 0.42f),
                        Color.Transparent,
                    ),
                )
                drawPath(
                    path = rimPath,
                    brush = rimBrush,
                    style = Stroke(width = 10.dp.toPx()),
                    alpha = 0.24f * glowAlpha,
                )
                drawPath(
                    path = rimPath,
                    brush = rimBrush,
                    style = Stroke(width = 1.8.dp.toPx()),
                    alpha = 0.85f,
                )
            }

            HorizonVariant.Section -> {
                val peakY = h * 0.22f
                val fillPath = Path().apply {
                    moveTo(-w * 0.12f, h)
                    quadraticTo(w * 0.50f, peakY, w * 1.12f, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x33F43F5E).copy(alpha = 0.22f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.50f, h),
                        radius = w * 0.75f,
                    ),
                )
                val rimPath = Path().apply {
                    moveTo(-w * 0.12f, h)
                    quadraticTo(w * 0.50f, peakY, w * 1.12f, h)
                }
                drawPath(
                    path = rimPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            WebRose.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                    ),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }
}

// ==============================================================================
// TACTILE CONTROLS MATCHING WEB AUTH PANEL
// ==============================================================================
@Composable
private fun TactilePrimaryActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    showBadgeArrow: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isReducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isReducedMotion) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "primary_pill_scale",
    )

    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.58f
            }
            .shadow(
                elevation = if (enabled) 14.dp else 0.dp,
                shape = shape,
                ambientColor = WebCrimsonStart.copy(alpha = 0.45f),
                spotColor = WebCrimsonStart.copy(alpha = 0.45f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(WebCrimsonStart, WebCrimsonEnd),
                )
            )
            .border(1.dp, Color(0x73FB7185), shape)
            .clickable(
                enabled = enabled && !isLoading,
                role = Role.Button,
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
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (showBadgeArrow) Arrangement.SpaceBetween else Arrangement.Center,
        ) {
            Text(
                text = text,
                color = WebTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            )

            if (showBadgeArrow) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TactileSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: @Composable (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isReducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isReducedMotion) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "secondary_pill_scale",
    )

    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.6f
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1D1D23), Color(0xFF131318)),
                )
            )
            .border(1.dp, WebBorderStrong, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = text,
                color = WebTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TactileSegmentedCapsule(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val trayShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trayShape)
            .background(Color(0xFF0A0A0E))
            .border(1.dp, Color(0xFF282832), trayShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(trayShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF272730), Color(0xFF1A1A22)),
                                    )
                                )
                                .border(1.dp, Color(0xFF3A3A47), trayShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(role = Role.Tab) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(index)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    color = if (selected) WebTextPrimary else WebTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TactileCushionField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingGlyph: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: @Composable (() -> Unit)? = null,
    readOnly: Boolean = false,
    onReadOnlyClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(999.dp)
    val borderColor = if (isFocused) WebCrimsonStart.copy(alpha = 0.85f) else Color(0xFF282832)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(
                if (isFocused) {
                    Modifier.border(3.dp, WebCrimsonStart.copy(alpha = 0.16f), shape)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(WebInputBgTop, WebInputBgBottom),
                )
            )
            .border(1.dp, borderColor, shape)
            .then(
                if (readOnly && onReadOnlyClick != null) {
                    Modifier.clickable(onClick = onReadOnlyClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isFocused) WebRose else WebTextMuted,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
            } else if (!leadingGlyph.isNullOrBlank()) {
                Text(
                    text = leadingGlyph,
                    color = if (isFocused) WebRose else WebTextMuted,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = WebTextMuted.copy(alpha = 0.8f),
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (!readOnly) onValueChange(it) },
                    singleLine = true,
                    readOnly = readOnly,
                    enabled = !readOnly,
                    textStyle = TextStyle(
                        color = WebTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    cursorBrush = SolidColor(WebCrimsonStart),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    interactionSource = interactionSource,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(6.dp))
                trailingContent()
            }
        }
    }
}

// ==============================================================================
// MOBILE-OPTIMIZED WELCOME / LANDING SCREEN
// ==============================================================================
private data class ShowcaseStageItem(
    val step: String,
    val title: String,
    val detail: String,
    val tag: String,
    val icon: ImageVector,
)

private data class CapabilitySummary(
    val name: String,
    val description: String,
    val icon: ImageVector,
)

private data class WalkthroughStage(
    val label: String,
    val eyebrow: String,
    val title: String,
    val summary: String,
    val highlights: List<String>,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MobileWelcomeScreen(
    onGetStartedClick: () -> Unit,
    onSignInClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isReducedMotion = rememberReducedMotion()
    var heroEntered by remember { mutableStateOf(isReducedMotion) }
    var activeShowcaseTab by remember { mutableIntStateOf(0) }
    var activeWalkthroughIndex by remember { mutableIntStateOf(0) }
    var howItWorksSheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        heroEntered = true
    }

    val routineStages = remember {
        listOf(
            ShowcaseStageItem("01", "Personalized Roadmap", "Weekly study targets matched to your role and weak spots", "Roadmap", Icons.Outlined.Map),
            ShowcaseStageItem("02", "Daily Tasks & Sprints", "Clear daily checklist paired with 30-minute focus sessions", "Execution", Icons.Outlined.Timer),
            ShowcaseStageItem("03", "Coding, SQL & Mock Tests", "Solve curated problems, run SQL queries, and sit timed checks", "Practice", Icons.Outlined.Code),
            ShowcaseStageItem("04", "Direct Mentor Guidance", "Step-by-step hints and explanations when you get stuck", "Guidance", Icons.Outlined.Forum),
        )
    }

    val practiceModes = remember {
        listOf(
            ShowcaseStageItem("DSA", "DSA Problem Lookup", "Open LeetCode problems by number, name, or URL.", "Problems", Icons.Outlined.Code),
            ShowcaseStageItem("SQL", "SQL Query Practice", "Switch between MySQL and PostgreSQL drills.", "Queries", Icons.Outlined.Layers),
            ShowcaseStageItem("MCQ", "Timed Assessments", "Spot topic gaps and update your plan automatically.", "Timed", Icons.Outlined.FactCheck),
            ShowcaseStageItem("ATS", "Resume Review", "Check keyword gaps and target-role fit.", "Resume", Icons.Outlined.Shield),
        )
    }

    val coreCapabilities = remember {
        listOf(
            CapabilitySummary("Prep Architect", "A structured weekly roadmap built around your target role and weak spots.", Icons.Outlined.Layers),
            CapabilitySummary("Nocturne Mentor", "Clear hints and direct explanations whenever a topic stalls you.", Icons.Outlined.Forum),
            CapabilitySummary("Power Pocket", "Turn spare minutes between classes into steady daily progress.", Icons.Outlined.Timer),
            CapabilitySummary("Progress Tracking", "Measure streaks, consistency, and readiness every single day.", Icons.Outlined.LocalFireDepartment),
        )
    }

    val walkthroughStages = remember {
        listOf(
            WalkthroughStage(
                label = "1. Plan",
                eyebrow = "Prep Architect",
                title = "Turn broad goals into a clear weekly route.",
                summary = "Pick your target company track, daily study budget, and timeline. PlacePrep builds a week-by-week plan grounded in interview expectations and adapts it after a baseline check.",
                highlights = listOf(
                    "Role-focused roadmaps tailored to target companies",
                    "Baseline check prioritizes weak topics early",
                    "Syncs directly with your Android daily checklist",
                ),
            ),
            WalkthroughStage(
                label = "2. Practice",
                eyebrow = "Coding Lab & Assessments",
                title = "Drill DSA problems, SQL queries, and timed tests.",
                summary = "Look up LeetCode problems by number, name, or URL, write solutions across major languages or SQL, and test yourself under real timed conditions.",
                highlights = listOf(
                    "Run and verify solutions across major languages",
                    "Focused MySQL and PostgreSQL database drills",
                    "Timed quizzes with weak-area diagnostic updates",
                ),
            ),
            WalkthroughStage(
                label = "3. Unblock",
                eyebrow = "Nocturne Mentor",
                title = "Get guidance tied to what you are studying.",
                summary = "Nocturne Mentor already knows your active plan, today's tasks, and recent assessment scores—so you get specific hints instead of generic advice.",
                highlights = listOf(
                    "Step-by-step hints instead of spoilers",
                    "Turn mentor suggestions directly into daily tasks",
                    "Always accessible from the mobile bottom dock",
                ),
            ),
            WalkthroughStage(
                label = "4. Measure",
                eyebrow = "Power Pocket & Readiness",
                title = "Track consistency that prepares you for interviews.",
                summary = "Log short Power Pocket study sprints, monitor streaks, and follow steady readiness metrics built directly from completed preparation work.",
                highlights = listOf(
                    "Readiness reflects completed tasks and study hours",
                    "Push reminders keep daily streaks on track",
                    "Full continuity between web and Android",
                ),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WebCanvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            // Sticky-style clean mobile header
            Surface(
                color = WebCanvas.copy(alpha = 0.96f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PlacePrepBrandMark(size = 34.dp)
                            Text(
                                text = "PlacePrep",
                                color = WebTextPrimary,
                                fontSize = 16.sp,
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
                                    .border(1.dp, WebBorderStrong, RoundedCornerShape(999.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSignInClick()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Sign in",
                                    color = WebTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.verticalGradient(listOf(WebCrimsonStart, WebCrimsonEnd))
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onGetStartedClick()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Get Started",
                                    color = WebTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = WebBorder)
                }
            }

            // HERO SECTION WITH CRIMSON HORIZON GLOW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WebCanvas)
            ) {
                CrimsonHorizonBackdrop(
                    variant = HorizonVariant.Hero,
                    modifier = Modifier.matchParentSize(),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    AnimatedVisibility(
                        visible = heroEntered,
                        enter = fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 6 },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = buildAnnotatedString {
                                    append("The placement prep platform that ")
                                    withStyle(SpanStyle(color = WebRose)) {
                                        append("actually works.")
                                    }
                                },
                                color = WebTextPrimary,
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.8).sp,
                            )

                            Text(
                                text = "A focused command center for your placement journey — plan your roadmap, practice coding and SQL, check your readiness, and track every day in one place.",
                                color = WebTextSecondary,
                                fontSize = 14.5.sp,
                                lineHeight = 22.sp,
                            )

                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TactilePrimaryActionPill(
                                    text = "Get Started Free",
                                    onClick = onGetStartedClick,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TactileSecondaryPillButton(
                                        text = "Sign in",
                                        onClick = onSignInClick,
                                        modifier = Modifier.weight(1f),
                                        leadingContent = {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null,
                                                tint = WebRose,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        },
                                    )
                                    TactileSecondaryPillButton(
                                        text = "How it works",
                                        onClick = { howItWorksSheetOpen = true },
                                        modifier = Modifier.weight(1f),
                                        leadingContent = {
                                            Icon(
                                                imageVector = Icons.Outlined.PlayArrow,
                                                contentDescription = null,
                                                tint = WebRose,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    Icons.Outlined.Shield to "Private by default",
                                    Icons.Outlined.Explore to "Structured roadmap",
                                    Icons.Outlined.School to "Built for students",
                                ).forEach { (icon, label) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = WebTextSecondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = label,
                                            color = WebTextSecondary,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Mobile-first Interactive System Showcase Card (matching HeroSystemShowcase)
                    Surface(
                        color = Color(0xF20E0E12),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0x1FFFFFFF)),
                        shadowElevation = 18.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            // Top subtle highlight line
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, Color.White.copy(alpha = 0.25f), Color.Transparent)
                                        )
                                    )
                            )

                            // Window bar + Tabs
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF09090C))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xCCD9534F)))
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xB3E6A23C)))
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xB33FB950)))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "PlacePrep Workspace",
                                        color = WebTextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                val tabs = listOf("Daily Flow", "Practice", "Sync")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFF121217))
                                        .border(1.dp, WebBorder, RoundedCornerShape(999.dp))
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    tabs.forEachIndexed { idx, label ->
                                        val selected = activeShowcaseTab == idx
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (selected) WebCrimsonStart.copy(alpha = 0.22f) else Color.Transparent
                                                )
                                                .then(
                                                    if (selected) {
                                                        Modifier.border(1.dp, WebRose.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    activeShowcaseTab = idx
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) WebTextPrimary else WebTextMuted,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = WebBorder)

                            AnimatedContent(
                                targetState = activeShowcaseTab,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "showcase_tab_content",
                            ) { tab ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    when (tab) {
                                        0 -> {
                                            Text(
                                                text = "PREPARATION CYCLE",
                                                color = WebTextMuted,
                                                fontSize = 10.sp,
                                                letterSpacing = 1.6.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "A clear system from day one to interview day",
                                                color = WebTextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            routineStages.forEach { stage ->
                                                ShowcaseRowCard(stage)
                                            }
                                        }

                                        1 -> {
                                            Text(
                                                text = "FOCUSED STUDY TOOLS",
                                                color = WebTextMuted,
                                                fontSize = 10.sp,
                                                letterSpacing = 1.6.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Everything built for real placement rounds",
                                                color = WebTextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            practiceModes.forEach { stage ->
                                                ShowcaseRowCard(stage)
                                            }
                                        }

                                        else -> {
                                            Text(
                                                text = "ANYWHERE YOU STUDY",
                                                color = WebTextMuted,
                                                fontSize = 10.sp,
                                                letterSpacing = 1.6.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "One account across Android and Web",
                                                color = WebTextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            ShowcaseRowCard(
                                                ShowcaseStageItem(
                                                    step = "APP",
                                                    title = "Android Companion",
                                                    detail = "Daily task agenda, study sprints, mentor guidance, and push reminders.",
                                                    tag = "Mobile",
                                                    icon = Icons.Outlined.PhoneAndroid,
                                                )
                                            )
                                            ShowcaseRowCard(
                                                ShowcaseStageItem(
                                                    step = "WEB",
                                                    title = "Web Workspace",
                                                    detail = "Full curriculum architect, coding & SQL lab, timed tests, and resume scoring.",
                                                    tag = "Desktop",
                                                    icon = Icons.Outlined.Public,
                                                )
                                            )
                                            ShowcaseRowCard(
                                                ShowcaseStageItem(
                                                    step = "MCP",
                                                    title = "OAuth 2.1 Connected Tools",
                                                    detail = "Secure PKCE account link and optional external AI tool access.",
                                                    tag = "Secure",
                                                    icon = Icons.Outlined.AutoAwesome,
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CORE CAPABILITIES STRIP
            HorizontalDivider(thickness = 1.dp, color = WebBorder)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WebCanvas)
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "BUILT FOR PLACEMENTS",
                        color = WebTextSecondary,
                        fontSize = 10.5.sp,
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = buildAnnotatedString {
                            append("Everything you need, in ")
                            withStyle(SpanStyle(color = WebRose)) {
                                append("one product.")
                            }
                        },
                        color = WebTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WebCard)
                        .border(1.dp, WebBorder, RoundedCornerShape(18.dp)),
                ) {
                    coreCapabilities.forEachIndexed { index, cap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WebCrimsonStart.copy(alpha = 0.14f))
                                    .border(1.dp, WebRose.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = cap.icon,
                                    contentDescription = null,
                                    tint = WebRose,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = cap.name,
                                    color = WebTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = cap.description,
                                    color = WebTextSecondary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                        if (index < coreCapabilities.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = WebBorder,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }

            // INTERACTIVE WORKFLOW WALKTHROUGH
            HorizontalDivider(thickness = 1.dp, color = WebBorder)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WebSurfaceSection)
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "HOW IT WORKS TOGETHER",
                        color = WebTextSecondary,
                        fontSize = 10.5.sp,
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Plan, practice, unblock, and track in one place.",
                        color = WebTextPrimary,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    walkthroughStages.forEachIndexed { idx, step ->
                        val selected = idx == activeWalkthroughIndex
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) WebCrimsonStart else WebCard)
                                .border(
                                    1.dp,
                                    if (selected) WebRose.copy(alpha = 0.5f) else WebBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeWalkthroughIndex = idx
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = step.label,
                                color = if (selected) WebTextPrimary else WebTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                val currentStep = walkthroughStages[activeWalkthroughIndex]
                Surface(
                    color = WebCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, WebBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "walkthrough_step",
                    ) { stage ->
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stage.eyebrow.uppercase(Locale.ROOT),
                                color = WebRose,
                                fontSize = 10.5.sp,
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stage.title,
                                color = WebTextPrimary,
                                fontSize = 19.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stage.summary,
                                color = WebTextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            )
                            HorizontalDivider(thickness = 1.dp, color = WebBorder)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                stage.highlights.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(WebRose)
                                        )
                                        Text(
                                            text = bullet,
                                            color = WebTextPrimary.copy(alpha = 0.9f),
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CLOSING CTA SECTION + HORIZON GLOW
            HorizontalDivider(thickness = 1.dp, color = WebBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WebSurfaceSection)
            ) {
                CrimsonHorizonBackdrop(
                    variant = HorizonVariant.Section,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(210.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Surface(
                        color = WebCard.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, WebBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "START YOUR PREPARATION SYSTEM",
                                color = WebTextSecondary,
                                fontSize = 10.sp,
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Your next opportunity deserves disciplined preparation.",
                                color = WebTextPrimary,
                                fontSize = 23.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Sign in to sync your roadmap and tasks, or create a workspace in seconds.",
                                color = WebTextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            TactilePrimaryActionPill(
                                text = "Get Started Free",
                                onClick = onGetStartedClick,
                            )
                            TactileSecondaryPillButton(
                                text = "Sign in",
                                onClick = onSignInClick,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Minimal Footer
                    HorizontalDivider(thickness = 1.dp, color = WebBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlacePrepBrandMark(size = 24.dp)
                            Text(
                                text = "PlacePrep",
                                color = WebTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "Web & Android Sync",
                            color = WebTextMuted,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
        }
    }

    if (howItWorksSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { howItWorksSheetOpen = false },
            sheetState = sheetState,
            containerColor = WebCard,
            contentColor = WebTextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "HOW PLACEPREP WORKS",
                    color = WebRose,
                    fontSize = 10.5.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Four connected steps from planning to offer day.",
                    color = WebTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                walkthroughStages.forEach { step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WebCardElevated)
                                .border(1.dp, WebBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = step.label,
                                color = WebRose,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = step.eyebrow,
                                color = WebTextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = step.summary,
                                color = WebTextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TactilePrimaryActionPill(
                    text = "Get Started Free",
                    onClick = {
                        howItWorksSheetOpen = false
                        onGetStartedClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun ShowcaseRowCard(item: ShowcaseStageItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE6141419))
            .border(1.dp, WebBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(WebCrimsonStart.copy(alpha = 0.16f))
                .border(1.dp, WebRose.copy(alpha = 0.28f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = WebRose,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.step,
                    color = WebRose,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = item.title,
                    color = WebTextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.detail,
                color = WebTextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.5.sp,
            )
        }
    }
}

// ==============================================================================
// AUTHENTICATION SCREEN MATCHING WEB AuthPage.tsx + AuthPanel.tsx
// ==============================================================================
@Composable
fun PlacePrepAuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    initialStage: AuthStage,
    invitePreview: InvitePreviewResponse?,
    isCheckingInvite: Boolean,
    onLogin: (identifier: String, password: String, rememberMe: Boolean) -> Unit,
    onRegister: (
        name: String,
        username: String,
        email: String,
        password: String,
        inviteCode: String,
        targetRole: String,
        placementDate: String,
    ) -> Unit,
    onInviteCodeChanged: (String) -> Unit,
    onGoogleSignInClick: (() -> Unit)? = null,
    onStageChanged: (AuthStage) -> Unit,
    onBackToWelcome: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    var isSignUp by remember(initialStage) { mutableStateOf(initialStage == AuthStage.Signup) }

    // Login form state
    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    // Register form state (matching AuthPanel.tsx)
    var regName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regUsername by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var showRegisterPassword by remember { mutableStateOf(false) }
    var regTargetRole by remember { mutableStateOf("Backend Engineer") }
    var regPlacementDate by remember { mutableStateOf("") }
    var regInviteCode by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBackToWelcome)

    fun openPlacementDatePicker() {
        val calendar = Calendar.getInstance()
        val parts = regPlacementDate.split("-")
        if (parts.size == 3) {
            parts[0].toIntOrNull()?.let { calendar.set(Calendar.YEAR, it) }
            parts[1].toIntOrNull()?.let { calendar.set(Calendar.MONTH, (it - 1).coerceIn(0, 11)) }
            parts[2].toIntOrNull()?.let { calendar.set(Calendar.DAY_OF_MONTH, it) }
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                regPlacementDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    fun submitLogin() {
        focusManager.clearFocus()
        if (loginIdentifier.isBlank() || loginPassword.isBlank()) {
            localValidationError = "Enter your email or username and password."
            return
        }
        localValidationError = null
        onLogin(loginIdentifier.trim(), loginPassword, rememberMe)
    }

    fun submitRegister() {
        focusManager.clearFocus()
        when {
            regName.trim().length < 2 -> {
                localValidationError = "Full name must be at least 2 characters."
                return
            }
            regEmail.trim().isEmpty() || !regEmail.contains("@") -> {
                localValidationError = "Enter a valid email address."
                return
            }
            regPassword.length < 8 -> {
                localValidationError = "Password must be at least 8 characters long."
                return
            }
            regInviteCode.trim().isNotEmpty() && invitePreview != null && !invitePreview.valid -> {
                localValidationError = invitePreview.message.ifBlank { "Invite code is invalid." }
                return
            }
        }
        localValidationError = null
        onRegister(
            regName.trim(),
            regUsername.trim(),
            regEmail.trim(),
            regPassword,
            regInviteCode.trim(),
            regTargetRole.trim(),
            regPlacementDate.trim(),
        )
    }

    val inviteTrimmed = regInviteCode.trim()
    val registerDisabled = isLoading ||
        isCheckingInvite ||
        (inviteTrimmed.isNotEmpty() && invitePreview != null && !invitePreview.valid)

    val displayError = localValidationError ?: errorMessage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WebCanvas)
    ) {
        // Matching Web CrimsonHorizonGlow(variant="auth")
        CrimsonHorizonBackdrop(
            variant = HorizonVariant.Auth,
            modifier = Modifier.matchParentSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            // Top bar matching AuthPage.tsx (Logo left + Back pill right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlacePrepBrandMark(size = 38.dp)

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.03f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackToWelcome()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "BACK",
                        color = Color(0xFF9A9A9A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.4.sp,
                    )
                }
            }

            // Centered Editorial Card (tactile-card-editorial)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color(0xCC2E2E38)),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF17171D), Color(0xFF0E0E12)),
                            )
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top specular hairline matching .tactile-card-editorial::before
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 44.dp)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent)
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Centered Emblem in layered squircle (matching AuthPanel.tsx lines 283-288)
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                                        )
                                    )
                                    .border(1.dp, WebCrimsonStart.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlacePrepBrandMark(size = 52.dp)
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = if (isSignUp) "Create Workspace" else "Welcome Back",
                                color = WebTextPrimary,
                                fontSize = 30.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.4).sp,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (isSignUp) {
                                    "Deploy your personalized placement roadmap"
                                } else {
                                    "Sign in to continue your preparation streak"
                                },
                                color = WebTextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            // Segmented Mode Capsule
                            TactileSegmentedCapsule(
                                options = listOf("Sign in", "Register"),
                                selectedIndex = if (isSignUp) 1 else 0,
                                onSelect = { index ->
                                    localValidationError = null
                                    val nextSignUp = index == 1
                                    isSignUp = nextSignUp
                                    onStageChanged(if (nextSignUp) AuthStage.Signup else AuthStage.Login)
                                },
                                modifier = Modifier.widthIn(max = 280.dp),
                            )

                            if (!displayError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(WebCrimsonStart.copy(alpha = 0.14f))
                                        .border(1.dp, WebCrimsonStart.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = displayError,
                                        color = WebTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            AnimatedContent(
                                targetState = isSignUp,
                                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                                label = "auth_mode_form",
                            ) { signUpMode ->
                                if (!signUpMode) {
                                    // SIGN IN FORM
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        TactileCushionField(
                                            value = loginIdentifier,
                                            onValueChange = {
                                                loginIdentifier = it
                                                localValidationError = null
                                            },
                                            placeholder = "Username or Email",
                                            leadingIcon = Icons.Outlined.Email,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Next,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                        )

                                        TactileCushionField(
                                            value = loginPassword,
                                            onValueChange = {
                                                loginPassword = it
                                                localValidationError = null
                                            },
                                            placeholder = "Password",
                                            leadingIcon = Icons.Outlined.Lock,
                                            visualTransformation = if (showLoginPassword) {
                                                VisualTransformation.None
                                            } else {
                                                PasswordVisualTransformation()
                                            },
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Done,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = { submitLogin() }
                                            ),
                                            trailingContent = {
                                                IconButton(
                                                    onClick = { showLoginPassword = !showLoginPassword },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (showLoginPassword) {
                                                            Icons.Outlined.VisibilityOff
                                                        } else {
                                                            Icons.Outlined.Visibility
                                                        },
                                                        contentDescription = if (showLoginPassword) "Hide password" else "Show password",
                                                        tint = WebTextMuted,
                                                        modifier = Modifier.size(17.dp),
                                                    )
                                                }
                                            },
                                        )

                                        // Remember Me checkbox matching AuthPanel.tsx
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(role = Role.Checkbox) {
                                                    rememberMe = !rememberMe
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(if (rememberMe) WebCrimsonStart else Color.Transparent)
                                                    .border(
                                                        1.dp,
                                                        if (rememberMe) WebCrimsonStart else WebBorderStrong,
                                                        RoundedCornerShape(4.dp),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (rememberMe) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Remember Me",
                                                color = WebTextSecondary,
                                                fontSize = 12.sp,
                                            )
                                        }

                                        TactilePrimaryActionPill(
                                            text = if (isLoading) "Signing in..." else "Login to Workspace",
                                            onClick = { submitLogin() },
                                            enabled = !isLoading,
                                            isLoading = isLoading,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                } else {
                                    // REGISTER FORM
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(11.dp),
                                    ) {
                                        TactileCushionField(
                                            value = regName,
                                            onValueChange = {
                                                regName = it
                                                localValidationError = null
                                            },
                                            placeholder = "Full Name",
                                            leadingIcon = Icons.Outlined.Person,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                        )

                                        TactileCushionField(
                                            value = regEmail,
                                            onValueChange = {
                                                regEmail = it
                                                localValidationError = null
                                            },
                                            placeholder = "Email Address",
                                            leadingIcon = Icons.Outlined.Email,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Next,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                        )

                                        TactileCushionField(
                                            value = regUsername,
                                            onValueChange = {
                                                regUsername = it
                                                localValidationError = null
                                            },
                                            placeholder = "handle (optional)",
                                            leadingGlyph = "@",
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                        )

                                        TactileCushionField(
                                            value = regPassword,
                                            onValueChange = {
                                                regPassword = it
                                                localValidationError = null
                                            },
                                            placeholder = "Password (min 8 characters)",
                                            leadingIcon = Icons.Outlined.Lock,
                                            visualTransformation = if (showRegisterPassword) {
                                                VisualTransformation.None
                                            } else {
                                                PasswordVisualTransformation()
                                            },
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Next,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                            trailingContent = {
                                                IconButton(
                                                    onClick = { showRegisterPassword = !showRegisterPassword },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (showRegisterPassword) {
                                                            Icons.Outlined.VisibilityOff
                                                        } else {
                                                            Icons.Outlined.Visibility
                                                        },
                                                        contentDescription = if (showRegisterPassword) "Hide password" else "Show password",
                                                        tint = WebTextMuted,
                                                        modifier = Modifier.size(17.dp),
                                                    )
                                                }
                                            },
                                        )

                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            val twoCols = maxWidth >= 310.dp
                                            if (twoCols) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    TactileCushionField(
                                                        value = regTargetRole,
                                                        onValueChange = { regTargetRole = it },
                                                        placeholder = "Target Role (SDE-1)",
                                                        leadingIcon = Icons.Outlined.WorkOutline,
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                                        keyboardActions = KeyboardActions(
                                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                                        ),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TactileCushionField(
                                                        value = regPlacementDate,
                                                        onValueChange = {},
                                                        placeholder = "Target Date",
                                                        leadingIcon = Icons.Outlined.CalendarToday,
                                                        readOnly = true,
                                                        onReadOnlyClick = { openPlacementDatePicker() },
                                                        trailingContent = if (regPlacementDate.isNotEmpty()) {
                                                            {
                                                                IconButton(
                                                                    onClick = { regPlacementDate = "" },
                                                                    modifier = Modifier.size(28.dp),
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Outlined.Close,
                                                                        contentDescription = "Clear date",
                                                                        tint = WebTextMuted,
                                                                        modifier = Modifier.size(14.dp),
                                                                    )
                                                                }
                                                            }
                                                        } else null,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                                                    TactileCushionField(
                                                        value = regTargetRole,
                                                        onValueChange = { regTargetRole = it },
                                                        placeholder = "Target Role (e.g. SDE-1)",
                                                        leadingIcon = Icons.Outlined.WorkOutline,
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                                    )
                                                    TactileCushionField(
                                                        value = regPlacementDate,
                                                        onValueChange = {},
                                                        placeholder = "Placement Date (optional)",
                                                        leadingIcon = Icons.Outlined.CalendarToday,
                                                        readOnly = true,
                                                        onReadOnlyClick = { openPlacementDatePicker() },
                                                    )
                                                }
                                            }
                                        }

                                        TactileCushionField(
                                            value = regInviteCode,
                                            onValueChange = {
                                                regInviteCode = it
                                                localValidationError = null
                                                onInviteCodeChanged(it)
                                            },
                                            placeholder = "College / Invite code (optional)",
                                            leadingIcon = Icons.Outlined.VpnKey,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(
                                                onDone = { if (!registerDisabled) submitRegister() }
                                            ),
                                            trailingContent = if (isCheckingInvite) {
                                                {
                                                    CircularProgressIndicator(
                                                        color = WebRose,
                                                        strokeWidth = 1.8.dp,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            } else null,
                                        )

                                        if (inviteTrimmed.isNotEmpty() && invitePreview != null) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0x66000000))
                                                    .border(
                                                        1.dp,
                                                        if (invitePreview.valid) WebSuccess.copy(alpha = 0.4f) else WebCrimsonStart.copy(alpha = 0.5f),
                                                        RoundedCornerShape(14.dp),
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = invitePreview.message,
                                                        color = if (invitePreview.valid) WebTextPrimary else WebRose,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                    if (invitePreview.valid && !invitePreview.role.isNullOrBlank()) {
                                                        val formattedRole = invitePreview.role.replaceFirstChar {
                                                            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                                                        }
                                                        Text(
                                                            text = "Role: $formattedRole",
                                                            color = WebTextSecondary,
                                                            fontSize = 11.sp,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        TactilePrimaryActionPill(
                                            text = if (isLoading) "Deploying..." else "Create Account",
                                            onClick = { submitRegister() },
                                            enabled = !registerDisabled,
                                            isLoading = isLoading,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                            }

                            // Divider ("OR CONTINUE WITH")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = WebBorder)
                                Text(
                                    text = "OR CONTINUE WITH",
                                    color = WebTextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 2.2.sp,
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = WebBorder)
                            }

                            // Google Account OAuth button
                            TactileSecondaryPillButton(
                                text = "Google Account",
                                onClick = {
                                    if (onGoogleSignInClick != null) {
                                        onGoogleSignInClick()
                                    } else {
                                        OAuthLauncher.launch(context)
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier.fillMaxWidth(),
                                leadingContent = { GoogleMultiColorIcon() },
                            )

                            // Footer Metadata
                            Spacer(modifier = Modifier.height(22.dp))
                            HorizontalDivider(thickness = 1.dp, color = Color(0x662E2E38))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "CALIBRATE • EXECUTE • PLACE • GROW TOGETHER",
                                color = WebTextMuted,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.8.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
