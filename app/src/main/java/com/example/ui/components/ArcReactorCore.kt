package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.ReactorState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.ArcBlue
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepReactorBlue
import com.example.ui.theme.IceCore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCore(
    state: ReactorState,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")

    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_rot",
    )

    val fastRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "inner_rot",
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == ReactorState.IDLE) 2400 else 750,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val smoothedRms by animateFloatAsState(
        targetValue = if (state == ReactorState.LISTENING) rmsLevel.coerceIn(0.08f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "rms_smooth",
    )

    val accentColor = when (state) {
        ReactorState.ERROR -> AlertAmber
        ReactorState.THINKING -> IceCore
        ReactorState.LISTENING -> ArcCyan
        ReactorState.SPEAKING -> ArcCyan
        ReactorState.IDLE -> ArcBlue
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = minDim * 0.44f

            val dynamicBoost = when (state) {
                ReactorState.LISTENING -> 1f + (smoothedRms * 0.20f)
                ReactorState.SPEAKING -> pulse
                ReactorState.THINKING -> 0.96f + (pulse - 0.9f) * 0.6f
                else -> 0.97f + (pulse - 0.9f) * 0.3f
            }

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (state == ReactorState.IDLE) 0.22f else 0.42f),
                        DeepReactorBlue.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * 1.38f * dynamicBoost,
                ),
                radius = baseRadius * 1.38f * dynamicBoost,
                center = center,
            )

            // Outer static precision hairline ring
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = baseRadius * 1.02f,
                center = center,
                style = Stroke(width = minDim * 0.008f),
            )

            // Outer rotating segmented arc ring
            val outerSpeedAngle = when (state) {
                ReactorState.THINKING -> slowRotation * 2.2f
                ReactorState.LISTENING -> slowRotation * 1.4f
                else -> slowRotation
            }
            rotate(degrees = outerSpeedAngle, pivot = center) {
                val arcDiameter = baseRadius * 1.84f
                val arcTopLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f)
                val arcSize = Size(arcDiameter, arcDiameter)
                val segments = listOf(0f to 58f, 84f to 42f, 152f to 68f, 246f to 54f, 322f to 22f)
                segments.forEach { (start, sweep) ->
                    drawArc(
                        color = ArcCyan.copy(alpha = 0.72f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = minDim * 0.018f, cap = StrokeCap.Round),
                    )
                }
            }

            // Radial HUD tick marks
            val tickCount = 36
            val tickInner = baseRadius * 0.78f
            val tickOuter = baseRadius * 0.85f
            for (i in 0 until tickCount) {
                val angleRad = (i * (360f / tickCount) + fastRotation * 0.2f) * (PI / 180.0)
                val major = i % 3 == 0
                val audioWave = if (state == ReactorState.LISTENING || state == ReactorState.SPEAKING) {
                    val waveAmp = if (state == ReactorState.LISTENING) smoothedRms else (pulse - 0.88f) * 3.5f
                    (kotlin.math.abs(sin(angleRad * 5.0 + fastRotation * 0.08)).toFloat() * waveAmp * baseRadius * 0.14f)
                } else {
                    0f
                }
                val innerR = tickInner
                val outerR = (if (major) tickOuter * 1.04f else tickOuter * 0.96f) + audioWave
                drawLine(
                    color = accentColor.copy(alpha = if (major) 0.85f else 0.35f),
                    start = Offset(
                        x = center.x + (cos(angleRad) * innerR).toFloat(),
                        y = center.y + (sin(angleRad) * innerR).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (cos(angleRad) * outerR).toFloat(),
                        y = center.y + (sin(angleRad) * outerR).toFloat(),
                    ),
                    strokeWidth = minDim * if (major) 0.011f else 0.006f,
                    cap = StrokeCap.Round,
                )
            }

            // Inner counter-rotating arc ring
            val innerAngle = when (state) {
                ReactorState.THINKING -> fastRotation * 1.8f
                ReactorState.SPEAKING -> fastRotation * 1.2f
                else -> fastRotation
            }
            rotate(degrees = innerAngle, pivot = center) {
                val d = baseRadius * 1.32f
                val tl = Offset(center.x - d / 2f, center.y - d / 2f)
                val sz = Size(d, d)
                listOf(10f to 95f, 130f to 95f, 250f to 95f).forEach { (start, sweep) ->
                    drawArc(
                        color = IceCore.copy(alpha = 0.65f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = tl,
                        size = sz,
                        style = Stroke(width = minDim * 0.022f, cap = StrokeCap.Round),
                    )
                }
            }

            // Glowing inner energy ring
            val coreRadius = baseRadius * 0.48f * (if (state == ReactorState.IDLE) 1f else (0.94f + dynamicBoost * 0.08f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        IceCore.copy(alpha = 0.95f),
                        accentColor.copy(alpha = 0.72f),
                        DeepReactorBlue.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = coreRadius * 1.35f,
                ),
                radius = coreRadius * 1.35f,
                center = center,
            )

            // Crisp Iron Man triangular crystalline core motif
            val triRadius = coreRadius * 0.76f
            val trianglePath = Path().apply {
                for (i in 0..2) {
                    val a = ((i * 120.0) + 90.0) * (PI / 180.0) // Downward-pointing arc triangle
                    val px = center.x + (cos(a) * triRadius).toFloat()
                    val py = center.y + (sin(a) * triRadius).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(
                path = trianglePath,
                color = IceCore.copy(alpha = 0.92f),
                style = Stroke(width = minDim * 0.017f),
            )

            // Inner glowing dot
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = coreRadius * 0.22f,
                center = Offset(center.x, center.y + triRadius * 0.02f),
            )
        }
    }
}
