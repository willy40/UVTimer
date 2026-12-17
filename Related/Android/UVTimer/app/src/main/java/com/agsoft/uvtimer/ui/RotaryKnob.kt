package com.agsoft.uvtimer.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.agsoft.uvtimer.R
import com.agsoft.uvtimer.UvTimerViewModel
import com.agsoft.uvtimer.ui.theme.UVTimerTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val DEGREES_PER_STEP = 6f

private const val TICK_COUNT = 60

private fun accelerationFor(degreesPerSecond: Float): Int = when {
    degreesPerSecond < 300f -> 1
    degreesPerSecond < 600f -> 2
    degreesPerSecond < 1000f -> 5
    else -> 10
}

@Composable
fun RotaryKnob(
    seconds: Int,
    onSecondsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxSeconds: Int = UvTimerViewModel.MAX_SECONDS,
    enabled: Boolean = true,
) {
    val tick = rememberTickVibration()
    val currentSeconds by rememberUpdatedState(seconds)
    val currentOnChange by rememberUpdatedState(onSecondsChange)

    val animatedRotation by animateFloatAsState(
        targetValue = seconds * DEGREES_PER_STEP,
        animationSpec = if (enabled) snap() else tween(durationMillis = 1000, easing = LinearEasing),
        label = "knobRotation",
    )

    val faceColor = MaterialTheme.colorScheme.surfaceVariant
    val faceEdgeColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier
            .size(260.dp)
            .pointerInput(maxSeconds, enabled) {
                if (!enabled) return@pointerInput
                var lastAngle = 0f
                var accumulated = 0f
                var speed = 0f
                detectDragGestures(
                    onDragStart = { start ->
                        lastAngle = angleDegrees(start, size.width / 2f, size.height / 2f)
                        accumulated = 0f
                        speed = 0f
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val angle = angleDegrees(change.position, cx, cy)
                        var delta = angle - lastAngle
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        lastAngle = angle

                        val distance = hypot(change.position.x - cx, change.position.y - cy)
                        if (distance < size.width * 0.12f) return@detectDragGestures

                        val dtMs = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1L)
                        val instantSpeed = abs(delta) * 1000f / dtMs
                        speed = speed * 0.7f + instantSpeed * 0.3f

                        accumulated += delta
                        val steps = (accumulated / DEGREES_PER_STEP).toInt()
                        if (steps == 0) return@detectDragGestures
                        accumulated -= steps * DEGREES_PER_STEP

                        val newValue = (currentSeconds + steps * accelerationFor(speed)).coerceIn(0, maxSeconds)
                        if (newValue != currentSeconds) {
                            currentOnChange(newValue)
                            tick()
                        } else {
                            accumulated = 0f
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val trackWidth = 10.dp.toPx()
            val outerRadius = size.minDimension / 2f - trackWidth / 2f

            drawCircle(
                color = trackColor,
                radius = outerRadius,
                center = center,
                style = Stroke(width = trackWidth),
            )
            if (seconds > 0) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * seconds / maxSeconds,
                    useCenter = false,
                    topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                    size = Size(outerRadius * 2, outerRadius * 2),
                    style = Stroke(width = trackWidth, cap = StrokeCap.Round),
                )
            }

            val faceRadius = outerRadius - trackWidth - 8.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(faceColor.copy(alpha = 0.5f), faceColor),
                    center = center,
                    radius = faceRadius,
                ),
                radius = faceRadius,
                center = center,
            )
            drawCircle(
                color = faceEdgeColor,
                radius = faceRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            val rotation = animatedRotation
            for (i in 0 until TICK_COUNT) {
                val major = i % 5 == 0
                val angleRad = ((i * 360f / TICK_COUNT + rotation - 90f) * PI / 180f).toFloat()
                val outer = faceRadius - 6.dp.toPx()
                val inner = outer - if (major) 14.dp.toPx() else 7.dp.toPx()
                drawLine(
                    color = tickColor.copy(alpha = if (major) 0.8f else 0.4f),
                    start = center + Offset(cos(angleRad) * inner, sin(angleRad) * inner),
                    end = center + Offset(cos(angleRad) * outer, sin(angleRad) * outer),
                    strokeWidth = if (major) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            val markerRad = ((rotation - 90f) * PI / 180f).toFloat()
            val markerDistance = faceRadius - 34.dp.toPx()
            drawCircle(
                color = accentColor,
                radius = 7.dp.toPx(),
                center = center + Offset(cos(markerRad) * markerDistance, sin(markerRad) * markerDistance),
            )
        }
        Text(
            text = seconds.toString(),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.seconds_unit),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.offset(y = 48.dp),
        )
    }
}

@Composable
private fun rememberTickVibration(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val effect = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        val tick: () -> Unit = { if (vibrator?.hasVibrator() == true) vibrator.vibrate(effect) }
        tick
    }
}

private fun angleDegrees(point: Offset, cx: Float, cy: Float): Float =
    (atan2(point.y - cy, point.x - cx) * 180f / PI).toFloat()

@Preview(showBackground = true, name = "Knob")
@Composable
private fun RotaryKnobPreview() {
    UVTimerTheme {
        RotaryKnob(seconds = 80, onSecondsChange = {})
    }
}
