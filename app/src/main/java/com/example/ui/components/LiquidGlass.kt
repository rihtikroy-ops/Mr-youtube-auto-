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
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive real-time liquid plasma background with organic metaball drift
 * and touch ripple fluid response.
 */
@Composable
fun LiquidPlasmaBackground(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var rippleAge by remember { mutableFloatStateOf(10f) }

    LaunchedEffect(Unit) {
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
            .background(VoidBlack)
            .pointerInput(Unit) {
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

            // Deep base obsidian atmospheric wash
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF04060F), Color(0xFF080B18), Color(0xFF05040E)),
                ),
            )

            // Fluid orbiting metaball plasma blobs
            val blobs = listOf(
                Triple(
                    Offset(
                        w * (0.22f + 0.14f * sin(t * 0.42f)),
                        h * (0.18f + 0.08f * cos(t * 0.35f)),
                    ),
                    w * 0.62f,
                    NeonCyan.copy(alpha = 0.22f * intensity),
                ),
                Triple(
                    Offset(
                        w * (0.82f + 0.12f * cos(t * 0.37f)),
                        h * (0.34f + 0.11f * sin(t * 0.49f)),
                    ),
                    w * 0.58f,
                    NeonCrimson.copy(alpha = 0.20f * intensity),
                ),
                Triple(
                    Offset(
                        w * (0.45f + 0.18f * sin(t * 0.28f + 1.4f)),
                        h * (0.68f + 0.10f * cos(t * 0.31f)),
                    ),
                    w * 0.68f,
                    NeonViolet.copy(alpha = 0.21f * intensity),
                ),
                Triple(
                    Offset(
                        w * (0.18f + 0.10f * cos(t * 0.51f + 0.7f)),
                        h * (0.86f + 0.06f * sin(t * 0.41f)),
                    ),
                    w * 0.45f,
                    NeonMint.copy(alpha = 0.11f * intensity),
                ),
            )

            blobs.forEach { (center, radius, color) ->
                val repulsedCenter = touchPoint?.let { tp ->
                    val dx = center.x - tp.x
                    val dy = center.y - tp.y
                    val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
                    val push = if (dist < w * 0.48f) (1f - dist / (w * 0.48f)) * 55f else 0f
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

            // Subtle flowing neon caustic wave ribbons across the glass substrate
            val wavePath = Path().apply {
                val baseY = h * 0.52f
                moveTo(0f, baseY)
                var x = 0f
                while (x <= w + 40f) {
                    val y = baseY +
                        sin(x * 0.006f + t * 0.9f) * 38f +
                        cos(x * 0.011f - t * 0.6f) * 18f
                    lineTo(x, y)
                    x += 40f
                }
            }
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.0f),
                        NeonCyan.copy(alpha = 0.16f * intensity),
                        NeonCrimson.copy(alpha = 0.15f * intensity),
                        NeonViolet.copy(alpha = 0.0f),
                    ),
                ),
                style = Stroke(width = 3f, cap = StrokeCap.Round),
            )

            // Interactive fluid ripple on touch
            touchPoint?.let { tp ->
                if (rippleAge < 1.3f) {
                    val progress = (rippleAge / 1.3f).coerceIn(0f, 1f)
                    val rippleRadius = 24f + progress * w * 0.45f
                    val alpha = (1f - progress) * 0.35f
                    drawCircle(
                        color = NeonCyan.copy(alpha = alpha),
                        radius = rippleRadius,
                        center = tp,
                        style = Stroke(width = (1f - progress) * 6f + 1f),
                    )
                    drawCircle(
                        color = NeonCrimson.copy(alpha = alpha * 0.6f),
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

/**
 * Translucent Liquid Glass container with animated neon sweeping edge glow,
 * specular top glass reflection, and spring tactile press physics.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentPrimary: Color = NeonCyan,
    accentSecondary: Color = NeonCrimson,
    borderWidth: Dp = 1.4.dp,
    fillAlpha: Float = 0.56f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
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
            indication = ripple(color = accentPrimary.copy(alpha = 0.35f)),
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
                        Color(0xFF0E162B).copy(alpha = fillAlpha + 0.14f),
                        Color(0xFF090E1D).copy(alpha = fillAlpha),
                        Color(0xFF140D22).copy(alpha = fillAlpha + 0.06f),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()
                val cr = cornerRadius.toPx()
                // Specular top curved glass sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f,
                    ),
                    cornerRadius = CornerRadius(cr, cr),
                )
                // Moving liquid neon edge rim
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        accentPrimary.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.32f),
                        accentSecondary.copy(alpha = 0.82f),
                        accentPrimary.copy(alpha = 0.35f),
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
        targetValue = if (isActive) NeonMint else NeonCyan,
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

            // Outer ambient neon halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = if (isActive) 0.35f else 0.22f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )

            // Inner obsidian glass body
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF101933), Color(0xFF060914)),
                ),
                radius = innerR,
                center = center,
            )

            // Clip to sphere and render sloshing dual liquid waves
            val spherePath = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center - Offset(innerR, innerR), Size(innerR * 2, innerR * 2)))
            }
            clipPath(spherePath) {
                val liquidTop = center.y + innerR - (innerR * 2f * liquidLevel)

                // Back darker wave
                val backWave = Path().apply {
                    moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width + 10f) {
                        val y = liquidTop - 8f + sin((x / size.width) * 2f * PI + wavePhase + 1.8f).toFloat() * 14f
                        lineTo(x, y)
                        x += 12f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = backWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(NeonViolet.copy(alpha = 0.65f), NeonCrimson.copy(alpha = 0.55f)),
                        startY = liquidTop,
                        endY = size.height,
                    ),
                )

                // Front bright neon wave
                val frontWave = Path().apply {
                    moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width + 10f) {
                        val y = liquidTop + sin((x / size.width) * 2f * PI + wavePhase).toFloat() * 12f
                        lineTo(x, y)
                        x += 12f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = frontWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.72f), Color(0xFF093A5C).copy(alpha = 0.85f)),
                        startY = liquidTop,
                        endY = size.height,
                    ),
                )

                // Rising liquid micro-bubbles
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

            // Glass specular crescent highlight
            drawArc(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.48f), Color.Transparent)),
                startAngle = 205f,
                sweepAngle = 125f,
                useCenter = false,
                topLeft = Offset(center.x - innerR + 12f, center.y - innerR + 12f),
                size = Size((innerR - 12f) * 2, (innerR - 12f) * 2),
                style = Stroke(width = 6f, cap = StrokeCap.Round),
            )

            // Rotating neon energy rim arcs
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(primaryGlow, NeonCrimson, NeonViolet, primaryGlow),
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
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) NeonMint else NeonCyan,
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
    accentStart: Color = NeonCyan,
    accentEnd: Color = NeonCrimson,
    enabled: Boolean = true,
    testTag: String? = null,
) {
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
                    colors = listOf(accentStart.copy(alpha = 0.24f), accentEnd.copy(alpha = 0.24f)),
                ),
            )
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(colors = listOf(accentStart, accentEnd)),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = accentStart.copy(alpha = 0.45f)),
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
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
    startColor: Color = NeonCyan,
    endColor: Color = NeonCrimson,
) {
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
                    colors = listOf(startColor, endColor, startColor),
                    startX = -size.width * flow,
                    endX = size.width * (2f - flow),
                ),
                size = Size(fillW, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            // Glowing liquid tip droplet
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        LiquidGlassCard(
            cornerRadius = 28.dp,
            borderWidth = 1.2.dp,
            fillAlpha = 0.72f,
            accentPrimary = NeonCyan,
            accentSecondary = NeonCrimson,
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
                val tabWidth = maxWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "liquid_tab_pill",
                )

                // Sliding liquid neon capsule indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .height(52.dp)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(NeonCyan.copy(alpha = 0.22f), NeonCrimson.copy(alpha = 0.18f)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.75f), NeonCrimson.copy(alpha = 0.65f))),
                            shape = RoundedCornerShape(22.dp),
                        ),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { idx, item ->
                        val active = idx == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (active) NeonCyan else TextMuted,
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
                                    indication = ripple(bounded = false, radius = 32.dp, color = NeonCyan.copy(alpha = 0.35f)),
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
                                    color = if (active) TextPrimary else TextMuted,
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
    accent: Color = NeonCyan,
    testTag: String? = null,
) {
    val shape = RoundedCornerShape(50)
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifierMinChip(selected, accent, shape, tagMod, onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextMuted,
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
