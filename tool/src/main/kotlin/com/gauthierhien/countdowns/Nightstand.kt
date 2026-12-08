package com.gauthierhien.countdowns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** True when the system has turned the screen to landscape: the phone lies on its side. */
@Composable
fun isSideways(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp > configuration.screenHeightDp
}

/** Nightstand mode: only the next countdown, big, turned to read on its side. No controls. */
@Composable
fun Nightstand() {
    val store = CountdownStore.current()
    val items by (store?.countdowns ?: return Box(Modifier.fillMaxSize().background(LightThemeTokens.colors.background))).collectAsState()
    val now = rememberMinuteClock()
    val next = CountdownOrdering.next(items, now)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LightThemeTokens.colors.background),
        contentAlignment = Alignment.Center,
    ) {
        if (next == null) return@BoxWithConstraints
        val units = RemainingFormatter.twoUnits(next, now)
        val size = NightstandSize.figures(
            widthDp = maxWidth.value,
            heightDp = maxHeight.value,
            characters = if (units.isEmpty()) 5 else units.size * 2,
            columns = maxOf(units.size, 1),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BigNumber(next.title, size * TITLE_RATIO)
            if (units.isEmpty()) {
                BigNumber(if (next.allDay) "Today" else "Now", size)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy((size * GAP_RATIO).dp)) {
                    units.forEach { (value, unit) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BigNumber(value, size)
                            BigNumber(unit, size * UNIT_RATIO)
                        }
                    }
                }
            }
        }
    }
}

/** Figure size that fills the landscape screen without overflowing, kept pure for tests. */
object NightstandSize {
    private const val DIGIT_WIDTH_EM = 0.56f // light figures, tabular
    private const val HEIGHT_SHARE = 0.72f // figures; title and units take the rest

    fun figures(widthDp: Float, heightDp: Float, characters: Int, columns: Int): Float {
        val byWidth = widthDp * 0.92f / (characters * DIGIT_WIDTH_EM + (columns - 1) * GAP_RATIO)
        val byHeight = heightDp * HEIGHT_SHARE / 1.1f
        return minOf(byWidth, byHeight)
    }
}

private const val TITLE_RATIO = 0.22f
private const val UNIT_RATIO = 0.2f
private const val GAP_RATIO = 0.3f
