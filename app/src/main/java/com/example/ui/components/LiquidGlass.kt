package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppThemeMode
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private fun resolvePrimaryAccent(requested: Color, palette: AppThemePalette): Color = when {
    requested == Color.Unspecified -> palette.primary
    palette.mode != AppThemeMode.LIQUID_OBSIDIAN && requested == NeonCyan -> palette.primary
    palette.mode != AppThemeMode.LIQUID_OBSIDIAN && requested == NeonViolet -> palette.tertiary
    else -> requested
}

private fun resolveSecondaryAccent(requested: Color, palette: AppThemePalette): Color = when {
    requested == Color.Unspecified -> palette.secondary
    palette.mode != AppThemeMode.LIQUID_OBSIDIAN && requested == NeonCrimson -> palette.secondary
    palette.mode != AppThemeMode.LIQUID_OBSIDIAN && requested == NeonCyan -> palette.primary
    palette.mode != AppThemeMode.LIQUID_OBSIDIAN && requested == NeonViolet -> palette.tertiary
    else -> requested
}

/**
 * Interactive real-time liquid plasma background with organic metaball drift,
 * Hacker Terminal coordinate grid (when Hacker theme is active), touch ripple,
 * and Reduced Motion battery-saver mode for faster, cooler UI rendering.
 */
@Composable
fun LiquidPlasmaBackground(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    reducedMotion: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    var timeSec by remember { mutableFloatStateOf(1.2f) }
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var rippleAge by remember { mutableFloatStateOf(10f) }
    val reusableWavePath = remember { Path() }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                    rippleAge += dt
                }
                lastNanos = nanos
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.voidBg)
            .pointerInput(reducedMotion) {
                if (reducedMotion) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touchPoint = down.position
                    rippleAge = 0f
                    do {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull()?.let { change ->
                            if (change.pressed) {
                                touchPoint = change.position
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val t = timeSec

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.bgWashTop, palette.bgWashMid, palette.bgWashBot),
                ),
            )

            // Hacker Terminal cyber matrix grid overlay
            if (palette.isTerminalGrid) {
                val gridStep = 44.dp.toPx()
                val gridColor = palette.primary.copy(alpha = 0.07f)
                var gx = 0f
                while (gx <= w) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += gridStep
                }
                var gy = 0f
                while (gy <= h) {
                    drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += gridStep
                }
                if (!reducedMotion) {
                    val scanY = ((t * 95f) % (h + 120f)) - 60f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.primary.copy(alpha = 0.09f),
                                Color.Transparent,
                            ),
                            startY = scanY - 60f,
                            endY = scanY + 60f,
                        ),
                        topLeft = Offset(0f, (scanY - 60f).coerceAtLeast(0f)),
                        size = Size(w, 120f),
                    )
                }
            }

            // Fluid orbiting metaball plasma blobs (drawn inline with zero per-frame collections where idle)
            drawPlasmaBlob(
                center = Offset(w * (0.22f + 0.14f * sin(t * 0.42f)), h * (0.18f + 0.08f * cos(t * 0.35f))),
                radius = w * 0.62f,
                color = palette.primary.copy(alpha = 0.21f * intensity),
                touchPoint = touchPoint,
                maxWidth = w,
            )
            drawPlasmaBlob(
                center = Offset(w * (0.82f + 0.12f * cos(t * 0.37f)), h * (0.34f + 0.11f * sin(t * 0.49f))),
                radius = w * 0.58f,
                color = palette.secondary.copy(alpha = 0.19f * intensity),
                touchPoint = touchPoint,
                maxWidth = w,
            )
            drawPlasmaBlob(
                center = Offset(w * (0.45f + 0.18f * sin(t * 0.28f + 1.4f)), h * (0.68f + 0.10f * cos(t * 0.31f))),
                radius = w * 0.68f,
                color = palette.tertiary.copy(alpha = 0.18f * intensity),
                touchPoint = touchPoint,
                maxWidth = w,
            )
            drawPlasmaBlob(
                center = Offset(w * (0.18f + 0.10f * cos(t * 0.51f + 0.7f)), h * (0.86f + 0.06f * sin(t * 0.41f))),
                radius = w * 0.45f,
                color = palette.mint.copy(alpha = 0.11f * intensity),
                touchPoint = touchPoint,
                maxWidth = w,
            )

            // Reused wave ribbon Path (zero Path allocation per frame)
            reusableWavePath.reset()
            val baseY = h * 0.52f
            reusableWavePath.moveTo(0f, baseY)
            var x = 0f
            while (x <= w + 40f) {
                val y = baseY +
                    sin(x * 0.006f + t * 0.9f) * 36f +
                    cos(x * 0.011f - t * 0.6f) * 16f
                reusableWavePath.lineTo(x, y)
                x += 40f
            }
            drawPath(
                path = reusableWavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.0f),
                        palette.primary.copy(alpha = 0.16f * intensity),
                        palette.secondary.copy(alpha = 0.14f * intensity),
                        palette.tertiary.copy(alpha = 0.0f),
                    ),
                ),
                style = Stroke(width = 3f, cap = StrokeCap.Round),
            )

            // Interactive fluid ripple on touch
            touchPoint?.let { tp ->
                if (!reducedMotion && rippleAge < 1.3f) {
                    val progress = (rippleAge / 1.3f).coerceIn(0f, 1f)
                    val rippleRadius = 24f + progress * w * 0.45f
                    val alpha = (1f - progress) * 0.35f
                    drawCircle(
                        color = palette.primary.copy(alpha = alpha),
                        radius = rippleRadius,
                        center = tp,
                        style = Stroke(width = (1f - progress) * 6f + 1f),
                    )
                    drawCircle(
                        color = palette.secondary.copy(alpha = alpha * 0.6f),
                        radius = rippleRadius * 0.72f,
                        center = tp,
                        style = Stroke(width = 2f),
                    )
                }
            }
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlasmaBlob(
    center: Offset,
    radius: Float,
    color: Color,
    touchPoint: Offset?,
    maxWidth: Float,
) {
    val repulsedCenter = touchPoint?.let { tp ->
        val dx = center.x - tp.x
        val dy = center.y - tp.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val push = if (dist < maxWidth * 0.48f) (1f - dist / (maxWidth * 0.48f)) * 55f else 0f
        Offset(center.x + (dx / dist) * push, center.y + (dy / dist) * push)
    } ?: center

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = repulsedCenter,
            radius = radius,
        ),
        radius = radius,
        center = repulsedCenter,
    )
}

/**
 * Translucent Liquid Glass container with animated neon sweeping edge glow,
 * specular top glass reflection, and spring tactile press physics.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentPrimary: Color = Color.Unspecified,
    accentSecondary: Color = Color.Unspecified,
    borderWidth: Dp = 1.4.dp,
    fillAlpha: Float = 0.56f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    val resolvedPrimary = resolvePrimaryAccent(accentPrimary, palette)
    val resolvedSecondary = resolveSecondaryAccent(accentSecondary, palette)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glass_scale",
    )
    val transition = rememberInfiniteTransition(label = "neon_rim")
    val shimmerShift by transition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_shift",
    )
    val shape = RoundedCornerShape(cornerRadius)

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = resolvedPrimary.copy(alpha = 0.35f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.cardTop.copy(alpha = (fillAlpha + 0.14f).coerceAtMost(0.98f)),
                        palette.cardMid.copy(alpha = fillAlpha.coerceAtMost(0.96f)),
                        palette.cardBot.copy(alpha = (fillAlpha + 0.06f).coerceAtMost(0.98f)),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()
                val cr = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = if (palette.isTerminalGrid) 0.08f else 0.13f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f,
                    ),
                    cornerRadius = CornerRadius(cr, cr),
                )
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        resolvedPrimary.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.28f),
                        resolvedSecondary.copy(alpha = 0.82f),
                        resolvedPrimary.copy(alpha = 0.35f),
                    ),
                    start = Offset(size.width * (shimmerShift - 0.6f), 0f),
                    end = Offset(size.width * (shimmerShift + 0.6f), size.height),
                )
                drawRoundRect(
                    brush = rimBrush,
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = borderWidth.toPx()),
                )
            }
            .then(clickMod),
        content = content,
    )
}

/**
 * Hero circular liquid vessel orb showing real animated sloshing waves,
 * rising micro-bubbles, and pulsing neon caustic ring.
 */
@Composable
fun LiquidAutomationOrb(
    isActive: Boolean,
    progressFraction: Float,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val transition = rememberInfiniteTransition(label = "orb_physics")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )
    val ringRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isActive) 3400 else 9000, easing = LinearEasing), RepeatMode.Restart),
        label = "ring_rot",
    )
    val liquidLevel by animateFloatAsState(
        targetValue = if (progressFraction > 0f) progressFraction.coerceIn(0.15f, 0.92f)
        else if (isActive) 0.56f else 0.30f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "liquid_level",
    )
    val primaryGlow by animateColorAsState(
        targetValue = if (isActive) palette.mint else palette.primary,
        animationSpec = tween(500),
        label = "orb_glow",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "orb_scale",
    )
    val spherePath = remember { Path() }
    val backWave = remember { Path() }
    val frontWave = remember { Path() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(196.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = primaryGlow.copy(alpha = 0.4f)),
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(radius, radius)
            val innerR = radius - 14f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = if (isActive) 0.35f else 0.22f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )

            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.cardTop, palette.voidBg),
                ),
                radius = innerR,
                center = center,
            )

            spherePath.reset()
            spherePath.addOval(androidx.compose.ui.geometry.Rect(center - Offset(innerR, innerR), Size(innerR * 2, innerR * 2)))
            clipPath(spherePath) {
                val liquidTop = center.y + innerR - (innerR * 2f * liquidLevel)

                backWave.reset()
                backWave.moveTo(0f, size.height)
                var x = 0f
                while (x <= size.width + 10f) {
                    val y = liquidTop - 8f + sin((x / size.width) * 2f * PI + wavePhase + 1.8f).toFloat() * 14f
                    backWave.lineTo(x, y)
                    x += 12f
                }
                backWave.lineTo(size.width, size.height)
                backWave.close()
                drawPath(
                    path = backWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.tertiary.copy(alpha = 0.65f), palette.secondary.copy(alpha = 0.55f)),
                        startY = liquidTop,
                        endY = size.height,
                    ),
                )

                frontWave.reset()
                frontWave.moveTo(0f, size.height)
                x = 0f
                while (x <= size.width + 10f) {
                    val y = liquidTop + sin((x / size.width) * 2f * PI + wavePhase).toFloat() * 12f
                    frontWave.lineTo(x, y)
                    x += 12f
                }
                frontWave.lineTo(size.width, size.height)
                frontWave.close()
                drawPath(
                    path = frontWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.72f), palette.cardBot.copy(alpha = 0.88f)),
                        startY = liquidTop,
                        endY = size.height,
                    ),
                )

                for (i in 0 until 6) {
                    val norm = ((wavePhase / (2f * PI.toFloat())) + i * 0.17f) % 1f
                    val bx = center.x + sin(i * 2.1f + wavePhase) * innerR * 0.45f
                    val by = size.height - norm * innerR * 1.4f
                    if (by > liquidTop) {
                        drawCircle(
                            color = Color.White.copy(alpha = (1f - norm) * 0.42f),
                            radius = 3f + (i % 3) * 2f,
                            center = Offset(bx, by),
                        )
                    }
                }
            }

            drawArc(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.48f), Color.Transparent)),
                startAngle = 205f,
                sweepAngle = 125f,
                useCenter = false,
                topLeft = Offset(center.x - innerR + 12f, center.y - innerR + 12f),
                size = Size((innerR - 12f) * 2, (innerR - 12f) * 2),
                style = Stroke(width = 6f, cap = StrokeCap.Round),
            )

            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(primaryGlow, palette.secondary, palette.tertiary, primaryGlow),
                    center = center,
                ),
                startAngle = ringRotation,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(center.x - innerR - 4f, center.y - innerR - 4f),
                size = Size((innerR + 4f) * 2, (innerR + 4f) * 2),
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )
            drawArc(
                color = primaryGlow.copy(alpha = 0.35f),
                startAngle = ringRotation + 225f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - innerR - 4f, center.y - innerR - 4f),
                size = Size((innerR + 4f) * 2, (innerR + 4f) * 2),
                style = Stroke(width = 3f, cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) palette.mint else palette.primary,
            )
        }
    }
}

/**
 * Tactile neon-edged liquid glass capsule button with >= 48.dp touch target.
 */
@Composable
fun LiquidNeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentStart: Color = Color.Unspecified,
    accentEnd: Color = Color.Unspecified,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val palette = LocalAppPalette.current
    val resolvedStart = resolvePrimaryAccent(accentStart, palette)
    val resolvedEnd = resolveSecondaryAccent(accentEnd, palette)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "btn_scale",
    )
    val shape = RoundedCornerShape(18.dp)
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(tagMod)
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(resolvedStart.copy(alpha = 0.24f), resolvedEnd.copy(alpha = 0.24f)),
                ),
            )
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(colors = listOf(resolvedStart, resolvedEnd)),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = resolvedStart.copy(alpha = 0.45f)),
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Animated liquid neon progress indicator with shimmering flow front.
 */
@Composable
fun LiquidProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    startColor: Color = Color.Unspecified,
    endColor: Color = Color.Unspecified,
) {
    val palette = LocalAppPalette.current
    val resolvedStart = resolvePrimaryAccent(startColor, palette)
    val resolvedEnd = resolveSecondaryAccent(endColor, palette)

    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "liquid_progress",
    )
    val transition = rememberInfiniteTransition(label = "liquid_flow")
    val flow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "flow_offset",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        val fillW = size.width * animProgress
        if (fillW > 2f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(resolvedStart, resolvedEnd, resolvedStart),
                    startX = -size.width * flow,
                    endX = size.width * (2f - flow),
                ),
                size = Size(fillW, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = size.height * 0.42f,
                center = Offset(fillW - size.height * 0.3f, size.height / 2f),
            )
        }
    }
}

data class LiquidNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val testTag: String,
)

/**
 * Floating gooey liquid glass bottom bar with spring-physics neon capsule pill
 * and full WindowInsets.navigationBars padding.
 */
@Composable
fun LiquidBottomBar(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        LiquidGlassCard(
            cornerRadius = 28.dp,
            borderWidth = 1.2.dp,
            fillAlpha = 0.78f,
            accentPrimary = palette.primary,
            accentSecondary = palette.secondary,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                val tabWidth = maxWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * safeIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "liquid_tab_pill",
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .height(52.dp)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.primary.copy(alpha = 0.22f), palette.secondary.copy(alpha = 0.18f)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(listOf(palette.primary.copy(alpha = 0.78f), palette.secondary.copy(alpha = 0.65f))),
                            shape = RoundedCornerShape(22.dp),
                        ),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { idx, item ->
                        val active = idx == safeIndex
                        val tint by animateColorAsState(
                            targetValue = if (active) palette.primary else palette.textMuted,
                            animationSpec = tween(220),
                            label = "nav_tint",
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .testTag(item.testTag)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, radius = 32.dp, color = palette.primary.copy(alpha = 0.35f)),
                                    onClick = { onSelect(idx) },
                                ),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (active) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) palette.textPrimary else palette.textMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact selectable glass pill with guaranteed 48.dp interactive touch target.
 */
@Composable
fun LiquidChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = Color.Unspecified,
    testTag: String? = null,
) {
    val palette = LocalAppPalette.current
    val resolvedAccent = resolvePrimaryAccent(accent, palette)
    val shape = RoundedCornerShape(50)
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifierMinChip(selected, resolvedAccent, shape, tagMod, onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.textPrimary else palette.textMuted,
            modifier = Modifier.padding(horizontal = 14.dp),
            maxLines = 1,
        )
    }
}

private fun modifierMinChip(
    selected: Boolean,
    accent: Color,
    shape: RoundedCornerShape,
    tagMod: Modifier,
    onClick: () -> Unit,
): Modifier = Modifier
    .then(tagMod)
    .minimumInteractiveComponentSize()
    .height(36.dp)
    .clip(shape)
    .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
    .border(
        width = 1.dp,
        color = if (selected) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
        shape = shape,
    )
    .drawBehind {
        if (selected) {
            drawRect(accent.copy(alpha = 0.08f))
        }
    }
    .clickable(onClick = onClick)
