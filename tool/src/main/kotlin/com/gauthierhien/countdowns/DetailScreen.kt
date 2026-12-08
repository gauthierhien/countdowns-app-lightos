package com.gauthierhien.countdowns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.LocalDateTime
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DetailViewModel(val store: CountdownStore) : LightViewModel<Unit>() {
    private val _selectedId = MutableStateFlow(CountdownOrdering.next(store.countdowns.value, LocalDateTime.now())?.id)
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    fun select(id: String?) {
        _selectedId.value = id
    }

    /** The countdown on screen: the selected one, or the next one if it was deleted. */
    fun current(items: List<Countdown>, now: LocalDateTime): Countdown? =
        items.firstOrNull { it.id == _selectedId.value } ?: CountdownOrdering.next(items, now)

    fun neighbour(items: List<Countdown>, current: Countdown, step: Int): Countdown? {
        val sorted = CountdownOrdering.chronological(items)
        return sorted.getOrNull(sorted.indexOfFirst { it.id == current.id } + step)
    }
}

/** The current local time, refreshed on each new minute. */
@Composable
fun rememberMinuteClock(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = LocalDateTime.now()
        }
    }
    return now
}

@Composable
fun DrippinScaffold(content: @Composable ColumnScope.() -> Unit) {
    val themeColors by LightThemeController.colors.collectAsState()
    LightTheme(colors = themeColors) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LightThemeTokens.colors.background),
            content = content,
        )
    }
}

@InitialScreen
class DetailScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, DetailViewModel>(sealedActivity) {

    override val viewModelClass = DetailViewModel::class.java
    override fun createViewModel() = DetailViewModel(CountdownStore.get(lightContext.fileShare))

    private fun openList() = navigateTo(::ListScreen) { id -> viewModel.select(id) }

    private fun openEditor(id: String?) =
        navigateTo({ EditScreen(it, id) }) { savedId -> if (savedId != null) viewModel.select(savedId) }

    @Composable
    override fun Content() {
        val items by viewModel.store.countdowns.collectAsState()
        viewModel.selectedId.collectAsState().value
        val now = rememberMinuteClock()
        val current = viewModel.current(items, now)

        DrippinScaffold {
            LightTopBar(
                leftButton = if (items.isEmpty()) null else LightBarButton.LightIcon(icon = LightIcons.LIST, onClick = ::openList),
                center = null,
                rightButton = current?.let {
                    LightBarButton.LightIcon(icon = LightIcons.PENCIL, onClick = { openEditor(it.id) })
                },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 1f.gridUnitsAsDp()),
                contentAlignment = Alignment.Center,
            ) {
                if (current == null) {
                    LightText(
                        text = "No countdowns yet",
                        variant = LightTextVariant.Copy,
                        lighten = true,
                        align = TextAlign.Center,
                    )
                } else {
                    CountdownBody(current, now)
                }
            }

            if (current == null) {
                LightBottomBar(
                    items = listOf(LightBarButton.LightIcon(icon = LightIcons.ADD, onClick = { openEditor(null) })),
                )
            } else {
                val previous = viewModel.neighbour(items, current, -1)
                val next = viewModel.neighbour(items, current, +1)
                LightBottomBar(
                    items = listOf(
                        LightBarButton.LightIcon(
                            icon = LightIcons.BACK,
                            contentDescription = "Previous countdown",
                            enabled = previous != null,
                            onClick = { viewModel.select(previous?.id) },
                        ),
                        LightBarButton.LightIcon(
                            icon = LightIcons.ROTATE,
                            contentDescription = "Nightstand mode",
                            onClick = { navigateTo({ NightstandScreen(it, current.id) }) },
                        ),
                        LightBarButton.LightIcon(
                            icon = LightIcons.ARROW_RIGHT,
                            contentDescription = "Next countdown",
                            enabled = next != null,
                            onClick = { viewModel.select(next?.id) },
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun CountdownBody(countdown: Countdown, now: LocalDateTime) {
    val units = RemainingFormatter.twoUnits(countdown, now)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
    ) {
        LightText(text = countdown.title, variant = LightTextVariant.Heading, align = TextAlign.Center)
        if (units.isEmpty()) {
            LightText(text = if (countdown.allDay) "Today" else "Now", variant = LightTextVariant.Title, align = TextAlign.Center)
        } else {
            UnitPairs(units, 115f, LightTextVariant.Subheading, gap = 2f, alignment = Alignment.CenterHorizontally)
        }
        if (units.isNotEmpty() && CountdownOrdering.isPast(countdown, now)) {
            LightText(text = "ago", variant = LightTextVariant.Subheading, lighten = true, align = TextAlign.Center)
        }
        LightText(
            text = RemainingFormatter.when_(countdown),
            variant = LightTextVariant.Detail,
            lighten = true,
            align = TextAlign.Center,
            modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
        )
    }
}

/** Two value/unit columns, as in the iPhone list ("02 weeks 03 days"), each aligned to its end. */
@Composable
fun UnitPairs(
    units: List<Pair<String, String>>,
    valueSp: Float,
    unitVariant: LightTextVariant,
    gap: Float,
    alignment: Alignment.Horizontal = Alignment.End,
    lighten: Boolean = false,
) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(gap.gridUnitsAsDp())) {
        units.forEach { (value, unit) ->
            Column(horizontalAlignment = alignment) {
                BigNumber(value, valueSp, align = TextAlign.End, lighten = lighten)
                LightText(text = unit, variant = unitVariant, align = TextAlign.End, lighten = lighten)
            }
        }
    }
}

/**
 * Scroll view with the same margin left and right. The margin is a little wider than the top
 * bar's grid unit so the LightOS scrollbar fits in it without touching the content.
 */
@Composable
fun DrippinScrollView(
    modifier: Modifier = Modifier,
    scrollState: androidx.compose.foundation.ScrollState = androidx.compose.foundation.rememberScrollState(),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    com.thelightphone.sdk.ui.LightScrollView(
        modifier = modifier.fillMaxWidth().padding(start = SCROLL_MARGIN_UNITS.gridUnitsAsDp()),
        scrollBarPosition = com.thelightphone.sdk.ui.LightScrollBarPosition.Inside,
        scrollState = scrollState,
    ) {
        Column(Modifier.fillMaxWidth().padding(end = SCROLL_MARGIN_UNITS.gridUnitsAsDp()), content = content)
    }
}

private const val SCROLL_MARGIN_UNITS = 1.3f

/** Title-style figures (LightOS light weight) at any size, through a local typography override. */
@Composable
fun BigNumber(text: String, sizeSp: Float, align: TextAlign = TextAlign.Center, lighten: Boolean = false, lineHeight: Float = 1.1f) {
    val typography = LightThemeTokens.typography
    val scaled = typography.copy(
        title = typography.title.copy(fontSize = sizeSp.sp, lineHeight = (sizeSp * lineHeight).sp),
    )
    LightTheme(colors = LightThemeTokens.colors, typography = scaled) {
        LightText(text = text, variant = LightTextVariant.Title, monospace = true, align = align, maxLines = 1, lighten = lighten)
    }
}
