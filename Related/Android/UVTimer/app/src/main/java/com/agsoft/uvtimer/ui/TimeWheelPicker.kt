package com.agsoft.uvtimer.ui

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ITEM_HEIGHT = 56.dp
private const val VISIBLE_ITEMS = 3

// Rozmiary czcionek kół wyboru czasu — zmień te liczby, aby dostroić wygląd.
private val SELECTED_FONT_SIZE = 44.sp   // wyśrodkowana (wybrana) wartość
private val UNSELECTED_FONT_SIZE = 34.sp // wartości powyżej/poniżej

/**
 * Pojedyncze przewijane koło wyboru liczby z zatrzaskiwaniem na wyśrodkowanej pozycji.
 * Wyśrodkowany element (== [androidx.compose.foundation.lazy.LazyListState.firstVisibleItemIndex]
 * przy dopełnieniu o jeden wiersz) jest podświetlony.
 */
@Composable
fun WheelPicker(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val values = remember(range) { range.toList() }
    val initialIndex = (value - range.first).coerceIn(0, values.lastIndex)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Po zatrzymaniu przewijania zgłoś wyśrodkowaną wartość.
    LaunchedEffect(listState, values) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                val v = values.getOrNull(listState.firstVisibleItemIndex) ?: return@collect
                if (v != value) onValueChange(v)
            }
        }
    }

    // Zsynchronizuj zewnętrzną zmianę wartości (np. klampowanie 99:00) z pozycją.
    LaunchedEffect(value) {
        val target = (value - range.first).coerceIn(0, values.lastIndex)
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != target) {
            listState.scrollToItem(target)
        }
    }

    Box(
        modifier = modifier.height(ITEM_HEIGHT * VISIBLE_ITEMS),
        contentAlignment = Alignment.Center,
    ) {
        // Linie wyznaczające pole wyboru (środkowy wiersz).
        Box(modifier = Modifier.height(ITEM_HEIGHT).fillMaxWidth()) {
            HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
            HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
        }
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            userScrollEnabled = enabled,
            // Górny/dolny wiersz dopełnienia pozwalają wyśrodkować pierwszy i ostatni element.
            contentPadding = PaddingValues(vertical = ITEM_HEIGHT),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(values) { index, v ->
                val isSelected = index == listState.firstVisibleItemIndex
                Box(
                    modifier = Modifier.height(ITEM_HEIGHT).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = v.toString().padStart(2, '0'),
                        textAlign = TextAlign.Center,
                        fontSize = if (isSelected) SELECTED_FONT_SIZE else UNSELECTED_FONT_SIZE,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

/** Wybór czasu MM:SS złożony z dwóch kół (minuty 0–99, sekundy 0–59). */
@Composable
fun TimeWheelPicker(
    minutes: Int,
    seconds: Int,
    onMinutesChange: (Int) -> Unit,
    onSecondsChange: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WheelColumn(label = "min") {
            WheelPicker(
                range = 0..99,
                value = minutes,
                onValueChange = onMinutesChange,
                enabled = enabled,
                modifier = Modifier.width(96.dp),
            )
        }
        Text(
            text = ":",
            style = MaterialTheme.typography.displayMedium,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        WheelColumn(label = "sek") {
            WheelPicker(
                range = 0..59,
                value = seconds,
                onValueChange = onSecondsChange,
                enabled = enabled,
                modifier = Modifier.width(96.dp),
            )
        }
    }
}

@Composable
private fun WheelColumn(label: String, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
