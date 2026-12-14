package com.example.ui.components

import com.example.ui.theme.LocalIsNoir
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.model.DailyHydrationSummary
import com.example.ui.components.fluid.FluidSimulation
import com.example.ui.components.fluid.FluidSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Circular hydration gauge whose water is a real particle simulation: every particle falls on
 * its own under the phone's gravity and motion, so tilting pours the water around the glass and
 * shaking makes it slosh, splash and break into droplets. Logging a drink pours new water in.
 */
@Composable
fun WaterWaveGauge(
    currentMl: Long,
    goalMl: Long,
    modifier: Modifier = Modifier
) {
    val rawProgress = if (goalMl > 0L) (currentMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedDisplayMl by animateIntAsState(
        targetValue = currentMl.toInt().coerceAtLeast(0),
        animationSpec = tween(durationMillis = 540),
        label = "hydration_counter"
    )

    // Pulse ripple and bounce whenever water is logged
    var lastObservedMl by remember { mutableLongStateOf(currentMl) }
    val pulseRadiusFactor = remember { Animatable(0f) }
    val pulseAlpha = remember { Animatable(0f) }
    val gaugeBounce = remember { Animatable(1f) }

    LaunchedEffect(currentMl) {
        if (currentMl > lastObservedMl) {
            launch {
                gaugeBounce.animateTo(1.026f, tween(95))
                gaugeBounce.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                )
            }
            launch {
                pulseRadiusFactor.snapTo(0f)
                pulseAlpha.snapTo(0.45f)
                launch {
                    pulseRadiusFactor.animateTo(1f, animationSpec = tween(530))
                }
                pulseAlpha.animateTo(0f, animationSpec = tween(530))
            }
        }
        lastObservedMl = currentMl
    }

    val goalColor = MaterialTheme.colorScheme.tertiary
    val goalMet = goalMl > 0L && currentMl >= goalMl
    val ringAccent by animateColorAsState(
        targetValue = if (goalMet) goalColor else MaterialTheme.colorScheme.outline,
        animationSpec = tween(420),
        label = "gauge_ring_color"
    )

    // --- Particle water -------------------------------------------------------------------
    // The glass starts already filled to today's level; later changes pour in / drain out.
    val simulation = remember { FluidSimulation().apply { fillInstantly(rawProgress) } }
    val fluidSurface = remember { FluidSurface() }
    LaunchedEffect(rawProgress) { simulation.setFillLevel(rawProgress) }

    DeviceGravityEffect(simulation)

    // Bumped every frame the water moved; reading it in the Canvas redraws only the draw phase.
    var waterFrame by remember { mutableIntStateOf(0) }
    LaunchedEffect(simulation) {
        var lastNanos = 0L
        var frames = 0
        fluidSurface.update(simulation)
        waterFrame++
        while (true) {
            if (simulation.sleeping) {
                // Still water: stop requesting frames; just check now and then for a nudge.
                delay(SLEEP_POLL_MILLIS)
                if (!simulation.step(0f)) continue
                lastNanos = 0L
            }
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0f else (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                if (simulation.step(dt)) {
                    fluidSurface.update(simulation)
                    if (++frames % VOLUME_CHECK_FRAMES == 0) {
                        simulation.calibrateVolume(fluidSurface.coveredFraction())
                    }
                    waterFrame++
                }
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val noir = LocalIsNoir.current
    val waterFill = if (!noir && com.example.ui.theme.LocalIsDarkTheme.current) com.example.ui.theme.DarkWaterBlue else primaryColor
    val deepWater = if (noir) Color.Gray else Color(
        red = waterFill.red * 0.62f,
        green = waterFill.green * 0.72f,
        blue = (waterFill.blue * 0.95f + 0.05f).coerceAtMost(1f)
    )
    val gaugeTint = MaterialTheme.colorScheme.primaryContainer
    val surfaceColor = MaterialTheme.colorScheme.surface
    val fluidPath = remember { Path() }
    val highlightPath = remember { Path() }
    val pathSink = remember { ContourPathSink(fluidPath, highlightPath) }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val gaugeSize = minOf(maxWidth, 224.dp)
        Box(
            modifier = Modifier
                .size(gaugeSize)
                .graphicsLayer {
                    scaleX = gaugeBounce.value
                    scaleY = gaugeBounce.value
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE") val frame = waterFrame // subscribe to simulation frames
                val radius = size.minDimension / 2f - 8.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)

                if (pulseAlpha.value > 0.01f) {
                    val rippleRadius = radius + pulseRadiusFactor.value * 12.dp.toPx()
                    drawCircle(
                        color = (if (goalMet) goalColor else primaryColor).copy(alpha = pulseAlpha.value),
                        radius = rippleRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                drawCircle(
                    color = gaugeTint,
                    radius = radius,
                    center = center
                )

                val circleClip = Path().apply {
                    addOval(
                        Rect(
                            left = center.x - radius,
                            top = center.y - radius,
                            right = center.x + radius,
                            bottom = center.y + radius
                        )
                    )
                }

                clipPath(circleClip) {
                    if (simulation.count > 0) {
                        pathSink.begin(center.x, center.y, radius)
                        fluidSurface.trace(pathSink)

                        // Shade from the free surface down to the far wall, along gravity.
                        val gLen = sqrt(
                            simulation.gravityX * simulation.gravityX +
                                simulation.gravityY * simulation.gravityY
                        ).coerceAtLeast(1e-4f)
                        val gx = simulation.gravityX / gLen
                        val gy = simulation.gravityY / gLen
                        var shallowest = 1f
                        for (i in 0 until simulation.count) {
                            val depth = simulation.x[i] * gx + simulation.y[i] * gy
                            if (depth < shallowest) shallowest = depth
                        }
                        shallowest = shallowest.coerceAtMost(0.8f)
                        drawPath(
                            path = fluidPath,
                            brush = Brush.linearGradient(
                                colors = listOf(waterFill.copy(alpha = 0.82f), deepWater.copy(alpha = 0.95f)),
                                start = Offset(center.x + gx * shallowest * radius, center.y + gy * shallowest * radius),
                                end = Offset(center.x + gx * radius, center.y + gy * radius)
                            )
                        )

                        // Light catching the free surface (and every droplet's edge).
                        drawPath(
                            path = highlightPath,
                            color = Color.White.copy(alpha = 0.42f),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Foam: fast-moving particles froth up white.
                        val foamRadius = 1.3.dp.toPx()
                        for (i in 0 until simulation.count) {
                            val vx = simulation.vx[i]
                            val vy = simulation.vy[i]
                            val speedSq = vx * vx + vy * vy
                            if (speedSq > FOAM_SPEED * FOAM_SPEED) {
                                val alpha = ((sqrt(speedSq) - FOAM_SPEED) / FOAM_SPEED).coerceIn(0f, 0.45f)
                                drawCircle(
                                    color = Color.White.copy(alpha = alpha),
                                    radius = foamRadius,
                                    center = Offset(
                                        center.x + simulation.x[i] * radius,
                                        center.y + simulation.y[i] * radius
                                    )
                                )
                            }
                        }
                    }
                }

                // Hairline glass border with goal-met mint glow
                drawCircle(
                    color = ringAccent,
                    radius = radius,
                    center = center,
                    style = Stroke(width = if (goalMet) 2.dp.toPx() else 1.25.dp.toPx())
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .background(surfaceColor.copy(alpha = 0.94f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "$animatedDisplayMl",
                    style = if (gaugeSize < 180.dp) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "/ $goalMl ml",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Frames between volume checks (see [FluidSimulation.calibrateVolume]). */
private const val VOLUME_CHECK_FRAMES = 15

/** How often a sleeping (perfectly still) glass checks whether it has been disturbed. */
private const val SLEEP_POLL_MILLIS = 100L

/** Particle speed (container radii/s) above which water starts to froth. */
private const val FOAM_SPEED = 4.5f

private const val STANDARD_GRAVITY = 9.81f

/** How much the phone's own movement is exaggerated, so a shake reads on a small glass. */
private const val MOTION_GAIN = 1.6f

/** Low-pass factor separating steady gravity from quick hand motion (per sensor event). */
private const val GRAVITY_LOW_PASS = 0.08f

/**
 * Minimum in-plane gravity (in g). With the phone lying flat, real gravity points into the
 * screen and the water would float around aimlessly; this keeps it resting at the bottom.
 */
private const val MIN_FLAT_FORCE = 0.08f
private const val MIN_PLANAR_GRAVITY = 0.35f
private const val MAX_EFFECTIVE_GRAVITY = 4f

/**
 * Feeds the accelerometer into [simulation] while the screen is resumed. The accelerometer
 * measures gravity *plus* the phone's own acceleration, which is exactly the force a liquid in
 * the phone feels: tilting changes "down", jerking the phone throws the water the other way.
 */
@Composable
private fun DeviceGravityEffect(simulation: FluidSimulation) {
    val context = LocalContext.current
    val view = LocalView.current
    LifecycleResumeEffect(simulation, context, view) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var gravityX = 0f
        var gravityY = STANDARD_GRAVITY
        var initialized = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // Remap device axes to the current screen orientation (x right, y up).
                val ax = event.values[0]
                val ay = event.values[1]
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                val (sx, sy) = when (rotation) {
                    Surface.ROTATION_90 -> -ay to ax
                    Surface.ROTATION_180 -> -ax to -ay
                    Surface.ROTATION_270 -> ay to -ax
                    else -> ax to ay
                }
                // The liquid feels the opposite of what the accelerometer reports; flip to +y down.
                val fx = -sx
                val fy = sy
                if (!initialized) {
                    gravityX = fx
                    gravityY = fy
                    initialized = true
                }
                gravityX += (fx - gravityX) * GRAVITY_LOW_PASS
                gravityY += (fy - gravityY) * GRAVITY_LOW_PASS
                var ex = (gravityX + (fx - gravityX) * MOTION_GAIN) / STANDARD_GRAVITY
                var ey = (gravityY + (fy - gravityY) * MOTION_GAIN) / STANDARD_GRAVITY

                val planar = sqrt(ex * ex + ey * ey)
                if (planar < MIN_PLANAR_GRAVITY) {
                    // Only bias a nearly flat device. Taper this bias out as tilt takes over.
                    val flatWeight = 1f - planar / MIN_PLANAR_GRAVITY
                    ey += MIN_PLANAR_GRAVITY * flatWeight
                    val effectivePlanar = sqrt(ex * ex + ey * ey)
                    if (effectivePlanar < MIN_FLAT_FORCE) {
                        ey = MIN_FLAT_FORCE
                    }
                }
                val magnitude = sqrt(ex * ex + ey * ey)
                if (magnitude > MAX_EFFECTIVE_GRAVITY) {
                    ex *= MAX_EFFECTIVE_GRAVITY / magnitude
                    ey *= MAX_EFFECTIVE_GRAVITY / magnitude
                }
                simulation.updateGravity(ex, ey)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accelerometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
        onPauseOrDispose {
            sensorManager?.unregisterListener(listener)
        }
    }
}

/** Builds Compose paths from the marching-squares output, mapping container space to pixels. */
private class ContourPathSink(
    private val fill: Path,
    private val highlight: Path
) : FluidSurface.ContourSink {
    private var cx = 0f
    private var cy = 0f
    private var r = 1f

    fun begin(centerX: Float, centerY: Float, radius: Float) {
        cx = centerX
        cy = centerY
        r = radius
        fill.reset()
        highlight.reset()
    }

    override fun rect(left: Float, top: Float, right: Float, bottom: Float) {
        fill.addRect(Rect(cx + left * r, cy + top * r, cx + right * r, cy + bottom * r))
    }

    override fun polygon(xs: FloatArray, ys: FloatArray, size: Int) {
        if (size < 3) return
        fill.moveTo(cx + xs[0] * r, cy + ys[0] * r)
        for (k in 1 until size) fill.lineTo(cx + xs[k] * r, cy + ys[k] * r)
        fill.close()
    }

    override fun surfaceSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        highlight.moveTo(cx + x0 * r, cy + y0 * r)
        highlight.lineTo(cx + x1 * r, cy + y1 * r)
    }
}

@Composable
fun WeeklyHydrationBarChart(
    summaries: List<DailyHydrationSummary>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val mutedBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val goalLineColor = MaterialTheme.colorScheme.outline

    val maxScale = maxOf(
        summaries.maxOfOrNull { maxOf(it.totalMl, it.goalMl) } ?: 2500L,
        1000L
    ).toFloat()

    // Staggered bar animation per day column
    val barMultipliers = List(summaries.size) { index ->
        var started by remember(summaries.size, index) { mutableStateOf(false) }
        LaunchedEffect(summaries.size) {
            delay(index * 55L)
            started = true
        }
        val anim by animateFloatAsState(
            targetValue = if (started) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 170f),
            label = "chart_bar_$index"
        )
        anim
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            if (summaries.isEmpty()) return@Canvas
            val count = summaries.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.55f).coerceAtMost(28.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()

            val goalRatio = (summaries.last().goalMl.toFloat() / maxScale).coerceIn(0f, 1f)
            val goalY = size.height - (chartHeight * goalRatio)
            drawLine(
                color = goalLineColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            summaries.forEachIndexed { index, summary ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                drawRoundRect(
                    color = primaryColor.copy(alpha = if (index == selectedIndex) .17f else .055f),
                    topLeft = Offset(left, size.height - chartHeight),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
                val fillRatio = (summary.totalMl.toFloat() / maxScale).coerceIn(0f, 1f) * barMultipliers[index]
                val barHeight = (chartHeight * fillRatio).coerceAtLeast(if (summary.totalMl > 0) 4.dp.toPx() else 2.dp.toPx())
                val metGoal = summary.totalMl >= summary.goalMl
                val barColor = when {
                    summary.totalMl == 0L -> goalLineColor.copy(alpha = 0.55f)
                    metGoal -> goalColor
                    index == selectedIndex -> primaryColor
                    else -> mutedBarColor
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Row(Modifier.fillMaxWidth()) {
            summaries.forEachIndexed { index, summary ->
                val selected = index == selectedIndex
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier.weight(1f).height(182.dp)
                        .selectable(selected) { onSelect(index) }
                        .semantics { contentDescription = "${summary.dateKey}, ${summary.totalMl} ml" }
                ) {
                    Text(
                        text = summary.shortLabel,
                        modifier = Modifier.background(
                            if (selected) primaryColor else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        ).padding(horizontal = 5.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
