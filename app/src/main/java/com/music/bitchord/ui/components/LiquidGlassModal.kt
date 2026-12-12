package com.music.bitchord.ui.components

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.spotify.SpotifyImportTrack
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlinx.coroutines.launch

private val SHEET_SHAPE = RoundedCornerShape(34.dp).continuous()
private val WELL_SHAPE = RoundedCornerShape(20.dp).continuous()
private val PILL_SHAPE = RoundedCornerShape(percent = 50)

/**
 * Detached floating Apple iOS 26 Liquid Glass sheet with:
 * - Zero-skip 2-frame pre-warm (`withFrameNanos`) so GPU shader & layout settle before spring t=0
 * - Pure `graphicsLayer` GPU transforms (zero recomposition per animation frame)
 * - Authentic `Modifier.liquidGlass(SHEET_SHAPE)` live backdrop refraction & specular Fresnel rim
 * - Interactive vertical drag-to-dismiss with elastic upward rubber-banding & velocity fling
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun LiquidGlassSheetHost(
    visible: Boolean,
    hazeState: HazeState,
    accentGlow: Color = Color.White,
    dismissEnabled: Boolean = true,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(dragModifier: Modifier) -> Unit,
) {
    var mounted by remember { mutableStateOf(false) }
    if (visible && !mounted) mounted = true
    if (!mounted) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    val appReduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val systemAnimOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = appReduceAnimation || systemAnimOff

    val progress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 104.dp.toPx() }
    val entrySlidePx = with(density) { 140.dp.toPx() }

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetPx.snapTo(0f)
            haptics.play(Haptic.Expand)
            if (progress.value == 0f) {
                // Wait two frames while invisible so layout & Liquid Glass RenderNode warm up
                // before the spring clock starts — eliminates the opening frame jump completely.
                withFrameNanos { }
                withFrameNanos { }
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = if (reduceMotion) {
                    tween(durationMillis = 150, easing = FastOutSlowInEasing)
                } else {
                    spring(
                        dampingRatio = 0.85f,
                        stiffness = 340f,
                    )
                },
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 120 else 230,
                    easing = FastOutSlowInEasing,
                ),
            )
            dragOffsetPx.snapTo(0f)
            mounted = false
        }
    }

    BackHandler(enabled = visible && dismissEnabled) {
        onDismiss()
    }

    val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    // Authentic Liquid Glass opacity (close to GlassNavBar's 0.40f so live refracted colors shine through!)
    val glassSurfaceTint = remember(isLight) {
        if (isLight) Color(0xFFFAFAFC).copy(alpha = 0.56f)
        else Color(0xFF121316).copy(alpha = 0.46f)
    }
    val fallbackRimBrush = remember(isLight) {
        Brush.linearGradient(
            if (isLight) {
                listOf(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.08f))
            } else {
                listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
            },
        )
    }
    val topGlowBrush = remember(accentGlow, isLight) {
        Brush.verticalGradient(
            listOf(
                accentGlow.copy(alpha = if (isLight) 0.07f else 0.09f),
                Color.Transparent,
            ),
        )
    }

    val dragModifier = Modifier.draggable(
        enabled = dismissEnabled && visible,
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta ->
            scope.launch {
                val current = dragOffsetPx.value
                val next = if (current + delta < 0f) {
                    // Elastic rubber-band resistance when pulling upward
                    (current + delta * 0.16f).coerceAtLeast(-38f)
                } else {
                    current + delta
                }
                dragOffsetPx.snapTo(next)
            }
        },
        onDragStopped = { velocity ->
            scope.launch {
                if (dragOffsetPx.value > dismissThresholdPx || velocity > 950f) {
                    haptics.play(Haptic.Tap)
                    onDismiss()
                } else {
                    dragOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 460f,
                        ),
                    )
                }
            }
        },
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Independent scrim: fades cleanly with progress & drag, NEVER scales!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dragFade = (1f - (dragOffsetPx.value / (dismissThresholdPx * 2.8f)).coerceIn(0f, 0.7f))
                    alpha = (progress.value * dragFade).coerceIn(0f, 1f)
                }
                .background(Color.Black.copy(alpha = if (isLight) 0.22f else 0.38f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    enabled = visible && dismissEnabled,
                    onClick = onDismiss,
                ),
        )

        // Detached Floating Liquid Glass Bottom Sheet
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .graphicsLayer {
                    val p = progress.value
                    val dy = dragOffsetPx.value
                    alpha = (p * 2.2f).coerceIn(0f, 1f)
                    if (!reduceMotion) {
                        translationY = lerp(entrySlidePx, 0f, p) + dy
                        val dragScale = 1f - (dy / 3200f).coerceIn(0f, 0.045f)
                        val s = lerp(0.93f, 1f, p) * dragScale
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0.90f)
                    } else {
                        translationY = dy
                    }
                }
                .then(
                    when {
                        useLiquidGlass && !reduceDynamicBlur ->
                            Modifier.liquidGlass(shape = SHEET_SHAPE, surfaceTint = glassSurfaceTint)
                        !reduceDynamicBlur ->
                            Modifier
                                .clip(SHEET_SHAPE)
                                .optimizedHazeEffect(
                                    state = hazeState,
                                    style = menuFrost(
                                        fill = if (isLight) Color(0xFFF6F6F8) else Color(0xFF18191D),
                                        alpha = 0.78f,
                                    ),
                                )
                                .border(0.75.dp, fallbackRimBrush, SHEET_SHAPE)
                        else ->
                            Modifier
                                .clip(SHEET_SHAPE)
                                .background(MaterialTheme.colorScheme.surface)
                                .border(0.75.dp, fallbackRimBrush, SHEET_SHAPE)
                    },
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
        ) {
            // Subtle ambient top glass sheen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(SHEET_SHAPE)
                    .background(topGlowBrush),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 20.dp),
            ) {
                // Interactive drag-handle pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(dragModifier)
                        .padding(bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.5.dp)
                            .clip(PILL_SHAPE)
                            .background(
                                if (isLight) Color.Black.copy(alpha = 0.18f)
                                else Color.White.copy(alpha = 0.28f),
                            ),
                    )
                }

                content(dragModifier)
            }
        }
    }
}

@Composable
internal fun GlassSheetHeader(
    title: String,
    subtitle: String,
    dismissEnabled: Boolean,
    onDismiss: () -> Unit,
    dragModifier: Modifier = Modifier,
    leadingBadge: (@Composable () -> Unit)? = null,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val haptics = rememberHaptics()
    val closeInteraction = remember { MutableInteractionSource() }
    val closePressed by closeInteraction.collectIsPressedAsState()
    val closeScale by animateFloatAsState(
        targetValue = if (closePressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "sheetCloseScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(dragModifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingBadge != null) {
            leadingBadge()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .scale(closeScale)
                .clip(CircleShape)
                .background(if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f))
                .liquidGlassRim(CircleShape)
                .border(
                    width = 0.6.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.16f),
                    shape = CircleShape,
                )
                .clickable(
                    enabled = dismissEnabled,
                    interactionSource = closeInteraction,
                    indication = null,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        onDismiss()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dismissEnabled) 0.85f else 0.30f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun GlassPillChip(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    tintOverride: Color? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glassPillScale",
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            tintOverride != null -> tintOverride.copy(alpha = if (isLight) 0.16f else 0.22f)
            selected -> if (isLight) Color(0xFF141416) else Color.White
            isLight -> Color.Black.copy(alpha = 0.06f)
            else -> Color.White.copy(alpha = 0.10f)
        },
        animationSpec = tween(200),
        label = "glassPillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            tintOverride != null -> tintOverride
            selected -> if (isLight) Color.White else Color(0xFF0C0C0E)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
        },
        animationSpec = tween(200),
        label = "glassPillFg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            tintOverride != null -> tintOverride.copy(alpha = 0.45f)
            selected -> Color.Transparent
            isLight -> Color.Black.copy(alpha = 0.08f)
            else -> Color.White.copy(alpha = 0.15f)
        },
        animationSpec = tween(200),
        label = "glassPillBorder",
    )

    Row(
        modifier = modifier
            .scale(scale)
            .clip(PILL_SHAPE)
            .background(bgColor)
            .border(0.7.dp, borderColor, PILL_SHAPE)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.play(Haptic.Select)
                    onClick()
                },
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            if (label.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
            }
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    letterSpacing = (-0.1).sp,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Authentic iOS sliding-thumb glass segmented control for playlist privacy.
 */
@Composable
internal fun GlassSlidingPrivacyControl(
    selectedPrivacy: PlaylistPrivacy,
    enabled: Boolean,
    label: String,
    onSelect: (PlaylistPrivacy) -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val haptics = rememberHaptics()
    val entries = PlaylistPrivacy.entries
    val selectedIndex = entries.indexOf(selectedPrivacy).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
            modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(PILL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f))
                .border(
                    width = 0.65.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.12f),
                    shape = PILL_SHAPE,
                )
                .padding(3.dp),
        ) {
            val segmentWidth = maxWidth / entries.size
            val thumbOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 440f,
                ),
                label = "privacyThumbOffset",
            )

            // Smoothly gliding glass capsule thumb
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(PILL_SHAPE)
                    .background(if (isLight) Color.White else Color.White.copy(alpha = 0.18f))
                    .border(
                        width = 0.7.dp,
                        color = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.22f),
                        shape = PILL_SHAPE,
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                entries.forEach { option ->
                    val selected = option == selectedPrivacy
                    val textColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
                        },
                        animationSpec = tween(180),
                        label = "segTextColor",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(PILL_SHAPE)
                            .clickable(
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (!selected) {
                                        haptics.play(Haptic.Select)
                                        onSelect(option)
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = textColor,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Refined Apple-style animated progress view shown while matching tracks on YouTube Music.
 */
@Composable
internal fun GlassMatchingProgressView(
    statusText: String,
    doneCount: Int,
    totalCount: Int,
    accentColor: Color,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val targetFraction = if (totalCount > 0) (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "glassMatchProgress",
    )
    val infinite = rememberInfiniteTransition(label = "ringOrbit")
    val orbitDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitDeg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WELL_SHAPE)
            .background(if (isLight) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.07f))
            .border(
                width = 0.7.dp,
                color = if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.14f),
                shape = WELL_SHAPE,
            )
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center,
        ) {
            val trackColor = if (isLight) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.12f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 5.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (totalCount > 0) {
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = (animatedFraction * 360f).coerceAtLeast(18f),
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                } else {
                    drawArc(
                        color = accentColor,
                        startAngle = orbitDeg,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = if (totalCount > 0) "${(animatedFraction * 100).toInt()}%" else "•••",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(PILL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (totalCount > 0) animatedFraction.coerceAtLeast(0.04f) else 0.35f)
                    .height(5.dp)
                    .clip(PILL_SHAPE)
                    .background(accentColor),
            )
        }
    }
}

@Composable
internal fun GlassUnmatchedSection(
    headerText: String,
    tracks: List<SpotifyImportTrack>,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = headerText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(WELL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.07f))
                .border(
                    width = 0.65.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.12f),
                    shape = WELL_SHAPE,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tracks.forEach { track ->
                Text(
                    text = if (track.artist.isBlank()) track.title else "${track.title} — ${track.artist}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * High-contrast Apple-native primary pill CTA matching melali.fm's signature aesthetic.
 */
@Composable
internal fun GlassPrimaryPillButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ctaScale",
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.24f,
        animationSpec = tween(200),
        label = "ctaAlpha",
    )
    val baseFill = if (isLight) Color(0xFF101013) else Color.White
    val textFill = if (isLight) Color.White else Color(0xFF0A0A0D)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(PILL_SHAPE)
            .background(baseFill.copy(alpha = bgAlpha))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.play(Haptic.Tap)
                    onClick()
                },
            )
            .padding(vertical = 14.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            ),
            color = textFill.copy(alpha = if (enabled) 1f else 0.55f),
        )
    }
}

@Composable
internal fun glassWellFill(): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) Color.Black.copy(alpha = 0.048f) else Color.White.copy(alpha = 0.075f)
}

@Composable
internal fun glassWellStroke(): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.13f)
}

/**
 * Drop-in Floating Apple iOS 26 Liquid Glass sheet frame used by [AlertScaffold]
 * and every legacy dialog (Language, Channels, Lyrics Sources, Translation, Update,
 * Account alerts) so 100% of popups share the exact same Liquid Glass refraction,
 * zero-skip 2-frame pre-warm spring entrance, animated exit, and swipe-down gesture.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun LiquidGlassAlertSheet(
    hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    frosted: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    val appReduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val systemAnimOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = appReduceAnimation || systemAnimOff

    val progress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val entrySlidePx = with(density) { 128.dp.toPx() }

    LaunchedEffect(Unit) {
        haptics.play(Haptic.Expand)
        withFrameNanos { }
        withFrameNanos { }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = if (reduceMotion) {
                tween(durationMillis = 140, easing = FastOutSlowInEasing)
            } else {
                spring(dampingRatio = 0.85f, stiffness = 350f)
            },
        )
    }

    fun animateAndDismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 100 else 190,
                    easing = FastOutSlowInEasing,
                ),
            )
            onDismiss()
        }
    }

    val useLiquidGlass = frosted && LocalLiquidGlassEnabled.current && isGlassSupported()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    val glassSurfaceTint = remember(isLight) {
        if (isLight) Color(0xFFFAFAFC).copy(alpha = 0.56f)
        else Color(0xFF121316).copy(alpha = 0.46f)
    }
    val fallbackRimBrush = remember(isLight) {
        Brush.linearGradient(
            if (isLight) {
                listOf(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.08f))
            } else {
                listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
            },
        )
    }

    val dragModifier = Modifier.draggable(
        enabled = !dismissing,
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta ->
            scope.launch {
                val cur = dragOffsetPx.value
                val next = if (cur + delta < 0f) (cur + delta * 0.16f).coerceAtLeast(-34f) else cur + delta
                dragOffsetPx.snapTo(next)
            }
        },
        onDragStopped = { velocity ->
            scope.launch {
                if (dragOffsetPx.value > dismissThresholdPx || velocity > 900f) {
                    haptics.play(Haptic.Tap)
                    animateAndDismiss()
                } else {
                    dragOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                    )
                }
            }
        },
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dragFade = 1f - (dragOffsetPx.value / (dismissThresholdPx * 2.8f)).coerceIn(0f, 0.7f)
                    alpha = (progress.value * dragFade).coerceIn(0f, 1f)
                }
                .background(Color.Black.copy(alpha = if (isLight) 0.22f else 0.36f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    enabled = !dismissing,
                    onClick = { animateAndDismiss() },
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .graphicsLayer {
                    val p = progress.value
                    val dy = dragOffsetPx.value
                    alpha = (p * 2.2f).coerceIn(0f, 1f)
                    if (!reduceMotion) {
                        translationY = lerp(entrySlidePx, 0f, p) + dy
                        val dragScale = 1f - (dy / 3200f).coerceIn(0f, 0.04f)
                        val s = lerp(0.93f, 1f, p) * dragScale
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0.90f)
                    } else {
                        translationY = dy
                    }
                }
                .then(
                    when {
                        useLiquidGlass && !reduceDynamicBlur ->
                            Modifier.liquidGlass(shape = SHEET_SHAPE, surfaceTint = glassSurfaceTint)
                        frosted && !reduceDynamicBlur ->
                            Modifier
                                .clip(SHEET_SHAPE)
                                .optimizedHazeEffect(
                                    state = hazeState,
                                    style = menuFrost(
                                        fill = if (isLight) Color(0xFFF6F6F8) else Color(0xFF18191D),
                                        alpha = 0.78f,
                                    ),
                                )
                                .border(0.75.dp, fallbackRimBrush, SHEET_SHAPE)
                        else ->
                            Modifier
                                .clip(SHEET_SHAPE)
                                .background(MaterialTheme.colorScheme.surface)
                                .border(0.75.dp, fallbackRimBrush, SHEET_SHAPE)
                    },
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(dragModifier)
                        .padding(bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.5.dp)
                            .clip(PILL_SHAPE)
                            .background(
                                if (isLight) Color.Black.copy(alpha = 0.18f)
                                else Color.White.copy(alpha = 0.28f),
                            ),
                    )
                }
                content()
            }
        }
    }
}
