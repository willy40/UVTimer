package com.agsoft.uvtimer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Formatuje sekundy jako "MM:SS". */
fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

/**
 * Kolisty wskaźnik odliczania. Łuk startuje u góry i kurczy się przeciwnie do
 * wskazówek zegara (sweep ujemny), a kolor przechodzi zielony → żółty → czerwony
 * w miarę malenia czasu. W środku wyświetlana jest liczba całkowita [remainingSeconds]
 * (źródło prawdy = powiadomienia STATUS).
 *
 * Ruch pierścienia interpolujemy lokalnie: w ciągu sekundy, w której pozostaje
 * `remainingSeconds`, łuk płynnie schodzi z `remainingSeconds/total` do
 * `(remainingSeconds-1)/total`. Każde nowe STATUS synchronizuje/koryguje pozycję
 * (snapTo), więc animacja nigdy nie „ucieka" od rzeczywistego stanu urządzenia.
 */
@Composable
fun CountdownRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progress = remember { Animatable(1f) }

    LaunchedEffect(remainingSeconds, totalSeconds) {
        if (totalSeconds <= 0 || remainingSeconds <= 0) {
            progress.animateTo(0f, tween(durationMillis = 300, easing = LinearEasing))
            return@LaunchedEffect
        }
        val startFraction = (remainingSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f)
        val endFraction = ((remainingSeconds - 1).toFloat() / totalSeconds).coerceIn(0f, 1f)
        // Korekta: zrównaj się z rzeczywistą wartością STATUS, potem płynnie zjedź
        // do następnej przez ~1 s (tempo powiadomień), dając ciągły ruch.
        progress.snapTo(startFraction)
        progress.animateTo(endFraction, tween(durationMillis = 1000, easing = LinearEasing))
    }

    val liveProgress = progress.value
    val ringColor = colorForProgress(liveProgress)

    Box(
        modifier = modifier.size(260.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 22.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = -360f * liveProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Text(
            text = formatMmSs(remainingSeconds),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Zielony przy pełnym czasie → żółty w połowie → czerwony przy końcu. */
private fun colorForProgress(progress: Float): Color {
    val red = Color(0xFFD32F2F)
    val yellow = Color(0xFFFBC02D)
    val green = Color(0xFF43A047)
    return if (progress >= 0.5f) {
        lerp(yellow, green, (progress - 0.5f) / 0.5f)
    } else {
        lerp(red, yellow, progress / 0.5f)
    }
}
