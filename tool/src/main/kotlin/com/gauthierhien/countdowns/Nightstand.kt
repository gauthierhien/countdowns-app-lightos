package com.gauthierhien.countdowns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LightThemeTokens.colors.background),
        contentAlignment = Alignment.Center,
    ) {
        Box {
            if (next != null) {
                val units = RemainingFormatter.twoUnits(next, now)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
                    modifier = Modifier.padding(1f.gridUnitsAsDp()),
                ) {
                    LightText(text = next.title, variant = LightTextVariant.Heading, align = TextAlign.Center, maxLines = 1)
                    if (units.isEmpty()) {
                        BigNumber(if (next.allDay) "Today" else "Now", NIGHTSTAND_SP)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(2f.gridUnitsAsDp())) {
                            units.forEach { (value, unit) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    BigNumber(value, NIGHTSTAND_SP)
                                    LightText(text = unit, variant = LightTextVariant.Subheading, align = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val NIGHTSTAND_SP = 170f
