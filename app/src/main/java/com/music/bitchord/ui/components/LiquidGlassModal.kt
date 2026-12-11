package com.music.bitchord.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.spotify.SpotifyImportTrack
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi

private val MODAL_SHAPE = RoundedCornerShape(30.dp)
private val PILL_SHAPE = RoundedCornerShape(percent = 50)
private val WELL_SHAPE = RoundedCornerShape(16.dp)

/**
 * Full Liquid Glass modal container matching melali.fm's floating glass bars.
 * Uses [Modifier.liquidGlass] when enabled & supported, gracefully falling back
 * to optimized Haze frost + directional glass rim border otherwise.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun LiquidGlassModalScaffold(
    hazeState: HazeState,
    accentColor: Color,
    dismissEnabled: Boolean = true,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    val glassSurfaceTint = remember(isLight) {
        if (isLight) Color(0xFFF6F8FC).copy(alpha = 0.62f)
        else Color(0xFF14161D).copy(alpha = 0.64f)
    }
    val rimBrush = remember(isLight, accentColor) {
        Brush.linearGradient(
            colors = if (isLight) {
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    accentColor.copy(alpha = 0.25f),
                    Color.White.copy(alpha = 0.45f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    accentColor.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.08f),
                )
            },
        )
    }
    val ambientGlowBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.16f),
                Color.Transparent,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { if (dismissEnabled) onDismiss() },
            )
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 410.dp)
                .then(
                    when {
                        useLiquidGlass && !reduceDynamicBlur ->
                            Modifier.liquidGlass(shape = MODAL_SHAPE, surfaceTint = glassSurfaceTint)
                        !reduceDynamicBlur ->
                            Modifier
                                .clip(MODAL_SHAPE)
                                .optimizedHazeEffect(
                                    state = hazeState,
                                    style = menuFrost(
                                        fill = if (isLight) Color(0xFFF4F6FA) else Color(0xFF161820),
                                        alpha = 0.82f,
                                    ),
                                )
                        else ->
                            Modifier
                                .clip(MODAL_SHAPE)
                                .background(MaterialTheme.colorScheme.surface)
                    },
                )
                .border(width = 1.dp, brush = rimBrush, shape = MODAL_SHAPE)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
        ) {
            // Subtle top ambient color sheen inside the glass slab
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(MODAL_SHAPE)
                    .background(ambientGlowBrush),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                content = content,
            )

            // Floating glass close button
            val closeInteraction = remember { MutableInteractionSource() }
            val closePressed by closeInteraction.collectIsPressedAsState()
            val closeScale by animateFloatAsState(
                targetValue = if (closePressed) 0.86f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "closeScale",
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 14.dp)
                    .size(32.dp)
                    .scale(closeScale)
                    .clip(CircleShape)
                    .background(
                        if (isLight) Color.Black.copy(alpha = 0.08f)
                        else Color.White.copy(alpha = 0.11f),
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                    )
                    .clickable(
                        enabled = dismissEnabled,
                        interactionSource = closeInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dismissEnabled) 0.85f else 0.35f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
internal fun GlassModalHeader(
    title: String,
    subtitle: String,
    badgeGradient: List<Color>,
    badgeContent: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(badgeGradient))
                .border(
                    width = 0.9.dp,
                    color = Color.White.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(15.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            badgeContent()
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 16.5.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun GlassActionChip(
    label: String,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "chipScale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            highlighted -> accentColor.copy(alpha = if (isLight) 0.16f else 0.24f)
            isLight -> Color.Black.copy(alpha = 0.06f)
            else -> Color.White.copy(alpha = 0.09f)
        },
        animationSpec = tween(180),
        label = "chipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            highlighted -> accentColor.copy(alpha = 0.55f)
            isLight -> Color.Black.copy(alpha = 0.08f)
            else -> Color.White.copy(alpha = 0.14f)
        },
        animationSpec = tween(180),
        label = "chipBorder",
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(180),
        label = "chipContent",
    )

    Row(
        modifier = modifier
            .scale(scale)
            .clip(PILL_SHAPE)
            .background(bgColor)
            .border(width = 0.8.dp, color = borderColor, shape = PILL_SHAPE)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                Spacer(Modifier.width(5.dp))
            }
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun GlassPrivacySelector(
    selectedPrivacy: PlaylistPrivacy,
    accentColor: Color,
    enabled: Boolean,
    label: String,
    onSelect: (PlaylistPrivacy) -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 7.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PILL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.07f))
                .border(
                    width = 0.7.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.12f),
                    shape = PILL_SHAPE,
                )
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PlaylistPrivacy.entries.forEach { option ->
                val selected = option == selectedPrivacy
                val pillBg by animateColorAsState(
                    targetValue = if (selected) accentColor else Color.Transparent,
                    animationSpec = tween(200),
                    label = "privacyBg",
                )
                val pillText by animateColorAsState(
                    targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "privacyText",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(PILL_SHAPE)
                        .background(pillBg)
                        .clickable(enabled = enabled) { onSelect(option) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = pillText,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlassMatchingProgressCard(
    statusText: String,
    doneCount: Int,
    totalCount: Int,
    accentColor: Color,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val rawProgress = if (totalCount > 0) (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "matchProgress",
    )
    val pulseTransition = rememberInfiniteTransition(label = "glassPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WELL_SHAPE)
            .background(if (isLight) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f))
            .border(
                width = 0.8.dp,
                color = accentColor.copy(alpha = 0.35f),
                shape = WELL_SHAPE,
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = pulseAlpha)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (totalCount > 0) {
                Text(
                    text = "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    ),
                    color = accentColor,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(PILL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (totalCount > 0) animatedProgress.coerceAtLeast(0.06f) else 0.32f * pulseAlpha + 0.18f)
                    .height(7.dp)
                    .clip(PILL_SHAPE)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accentColor.copy(alpha = 0.78f), accentColor),
                        ),
                    ),
            )
        }
    }
}

@Composable
internal fun GlassUnmatchedList(
    headerText: String,
    tracks: List<SpotifyImportTrack>,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = headerText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(WELL_SHAPE)
                .background(if (isLight) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f))
                .border(
                    width = 0.7.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f),
                    shape = WELL_SHAPE,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            tracks.forEach { track ->
                Text(
                    text = if (track.artist.isBlank()) track.title else "${track.title} · ${track.artist}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun GlassPrimaryButton(
    label: String,
    accentGradient: List<Color>,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "primaryBtnScale",
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.36f,
        animationSpec = tween(180),
        label = "primaryBtnAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(PILL_SHAPE)
            .background(
                Brush.horizontalGradient(accentGradient.map { it.copy(alpha = bgAlpha) }),
            )
            .border(
                width = 0.9.dp,
                color = Color.White.copy(alpha = if (enabled) 0.34f else 0.10f),
                shape = PILL_SHAPE,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 13.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.1.sp,
            ),
            color = Color.White.copy(alpha = if (enabled) 1f else 0.65f),
        )
    }
}

@Composable
internal fun glassWellBackground(): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.075f)
}

@Composable
internal fun glassWellBorder(): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.14f)
}
