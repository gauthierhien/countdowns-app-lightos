package com.gauthierhien.countdowns

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDateTime
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment

class ListViewModel(val store: CountdownStore) : LightViewModel<String?>()

/** All countdowns. Returns the id of the one tapped, so the detail screen shows it. */
class ListScreen(sealedActivity: SealedLightActivity) :
    LightScreen<String?, ListViewModel>(sealedActivity) {

    override val viewModelClass = ListViewModel::class.java
    override fun createViewModel() = ListViewModel(CountdownStore.get(lightContext.fileShare))

    @Composable
    override fun Content() {
        val stored by viewModel.store.countdowns.collectAsState()
        val now = rememberMinuteClock()
        LaunchedEffect(now) { viewModel.store.sweep(now) }
        val items = stored.asOf(now)
        val upcoming = CountdownOrdering.upcoming(items, now)
        val past = CountdownOrdering.past(items, now).reversed() // oldest first

        CountdownsScaffold {
            LightTopBar(
                center = LightTopBarCenter.Text("Countdowns"),
                rightButton = LightBarButton.LightIcon(
                    icon = LightIcons.ADD,
                    onClick = { navigateTo({ EditScreen(it, null) }) },
                ),
                modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
            )

            // Timeline: past countdowns sit above, out of view, and the list opens with the next
            // one at the top. The upcoming block reports where it was laid out and the view scrolls
            // there once, before anything is shown. When the upcoming block is shorter than the
            // view, space below it lets the next countdown still reach the top.
            val scrollState = rememberScrollState()
            var upcomingTop by remember { mutableStateOf<Int?>(null) }
            var upcomingHeight by remember { mutableIntStateOf(0) }
            var viewportHeight by remember { mutableIntStateOf(0) }
            var placed by remember { mutableStateOf(false) }
            LaunchedEffect(upcomingTop, viewportHeight) {
                val y = upcomingTop ?: return@LaunchedEffect
                if (!placed && viewportHeight > 0) {
                    // The space below the upcoming block is laid out one pass after the sizes are
                    // known: wait until the view can scroll that far, so the jump is not clamped.
                    withTimeoutOrNull(500) { snapshotFlow { scrollState.maxValue }.first { it >= y } }
                    scrollState.scrollTo(y)
                    placed = true
                }
            }
            val density = LocalDensity.current

            CountdownsScrollView(
                modifier = Modifier
                    .weight(1f)
                    .onSizeChanged { viewportHeight = it.height }
                    .graphicsLayer { alpha = if (placed || past.isEmpty()) 1f else 0f },
                scrollState = scrollState,
            ) {
                if (items.isEmpty()) {
                    LightText(text = "No countdowns yet", variant = LightTextVariant.Copy, lighten = true)
                }
                past.forEach { Row(it, now, isPast = true) }
                Column(
                    Modifier
                        .onGloballyPositioned { upcomingTop = it.positionInParent().y.toInt() }
                        .onSizeChanged { upcomingHeight = it.height },
                ) {
                    upcoming.forEach { Row(it, now, isPast = false) }
                }
                if (past.isNotEmpty() && upcoming.isNotEmpty()) {
                    Spacer(Modifier.height(with(density) { (viewportHeight - upcomingHeight).coerceAtLeast(0).toDp() }))
                }
            }
        }
    }

    @Composable
    private fun Row(countdown: Countdown, now: LocalDateTime, isPast: Boolean, modifier: Modifier = Modifier) {
        val units = RemainingFormatter.twoUnits(countdown, now)
        androidx.compose.foundation.layout.Row(
            modifier = modifier
                .fillMaxWidth()
                .lightClickable { goBack(countdown.id) }
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                LightText(text = countdown.title, variant = LightTextVariant.Copy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LightText(text = RemainingFormatter.date(countdown.localDateTime.toLocalDate()), variant = LightTextVariant.Fine, lighten = true)
            }
            if (units.isEmpty()) {
                LightText(text = if (countdown.allDay) "Today" else "Now", variant = LightTextVariant.Copy)
            }
            UnitPairs(units, LIST_VALUE_SP, LightTextVariant.Fine, gap = 1f, lighten = isPast, uniformColumns = true)
        }
    }
}

private const val LIST_VALUE_SP = 56f
