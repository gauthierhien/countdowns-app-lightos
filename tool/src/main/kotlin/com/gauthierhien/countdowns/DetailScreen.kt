package com.gauthierhien.countdowns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.width
import com.thelightphone.sdk.ui.designVerticalPxToSp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DetailViewModel(val store: CountdownStore) : LightViewModel<Unit>() {
    private val _selectedId = MutableStateFlow(LocalDateTime.now().let { CountdownOrdering.next(store.countdowns.value.asOf(it), it)?.id })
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
fun CountdownsScaffold(content: @Composable ColumnScope.() -> Unit) {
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
        val stored by viewModel.store.countdowns.collectAsState()
        viewModel.selectedId.collectAsState().value
        val now = rememberMinuteClock()
        androidx.compose.runtime.LaunchedEffect(now) { viewModel.store.sweep(now) }
        val items = stored.asOf(now)
        val current = viewModel.current(items, now)

        CountdownsScaffold {
            LightTopBar(
                leftButton = if (items.isEmpty()) null else LightBarButton.LightIcon(icon = LightIcons.LIST, onClick = ::openList),
                center = null,
                rightButton = current?.let {
                    LightBarButton.LightIcon(icon = LightIcons.PENCIL, onClick = { openEditor(it.id) })
                },
            )

            val swipeThreshold = SWIPE_THRESHOLD_UNITS.gridUnitsAsDp()
            val previous = current?.let { viewModel.neighbour(items, it, -1) }
            val next = current?.let { viewModel.neighbour(items, it, +1) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Swipe left for the next countdown, right for the previous one.
                    .pointerInput(previous?.id, next?.id) {
                        var dragged = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onHorizontalDrag = { _, amount -> dragged += amount },
                            onDragEnd = {
                                val threshold = swipeThreshold.toPx()
                                when {
                                    dragged < -threshold && next != null -> viewModel.select(next.id)
                                    dragged > threshold && previous != null -> viewModel.select(previous.id)
                                }
                            },
                        )
                    }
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
    BoxWithConstraints(contentAlignment = Alignment.Center) {
    // Figures as large as the width allows, measured, but never more than a share of the height.
    val figureSize = fittedFigureSize(
        values = units.map { it.first },
        widthPx = constraints.maxWidth.toFloat(),
        heightPx = constraints.maxHeight * DETAIL_FIGURE_HEIGHT_SHARE,
    )
    val density = LocalDensity.current
    // The gap between the two columns grows with the figures (a quarter of their size).
    val gapUnits = with(density) { figureSize.designVerticalPxToSp().toPx() / 1f.gridUnitsAsDp().toPx() } * FIGURE_GAP_EM
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
    ) {
        LightText(text = countdown.title, variant = LightTextVariant.Heading, align = TextAlign.Center)
        if (units.isEmpty()) {
            LightText(text = if (countdown.allDay) "Today" else "Now", variant = LightTextVariant.Title, align = TextAlign.Center)
        } else {
            UnitPairs(units, figureSize, LightTextVariant.Subheading, gap = gapUnits, alignment = Alignment.CenterHorizontally)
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
}

/**
 * Figure size, in design units like the theme, so [values] side by side fill [widthPx]
 * (with a gap of [FIGURE_GAP_EM] between them) without going over [heightPx].
 */
@Composable
fun fittedFigureSize(values: List<String>, widthPx: Float, heightPx: Float): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val pxPerUnit = with(density) { 100f.designVerticalPxToSp().toPx() } / 100f
    val style = LightThemeTokens.typography.title.copy(fontSize = 100f.designVerticalPxToSp(), fontFeatureSettings = "tnum")
    if (values.isEmpty()) return 115f
    val em = values.sumOf { measurer.measure(it, style).size.width.toDouble() }.toFloat() / (100f * pxPerUnit) +
        (values.size - 1) * FIGURE_GAP_EM
    return minOf(widthPx * 0.72f / em, heightPx / 1.1f) / pxPerUnit
}

private const val SWIPE_THRESHOLD_UNITS = 2f
private const val FIGURE_GAP_EM = 0.3f
private const val DETAIL_FIGURE_HEIGHT_SHARE = 0.45f

/**
 * Two value/unit columns, as in the iPhone list ("02 weeks 03 days"), each aligned to its end.
 * With [uniformColumns], every column is as wide as two figures, so values line up from row to
 * row; a unit name wider than that falls back to its short form ("hrs", "min").
 */
@Composable
fun UnitPairs(
    units: List<Pair<String, String>>,
    valueSp: Float,
    unitVariant: LightTextVariant,
    gap: Float,
    alignment: Alignment.Horizontal = Alignment.End,
    lighten: Boolean = false,
    uniformColumns: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val figureStyle = LightThemeTokens.typography.title.copy(
        fontSize = valueSp.designVerticalPxToSp(),
        fontFeatureSettings = "tnum",
    )
    val labelStyle = screenStyle(unitVariant)
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(gap.gridUnitsAsDp())) {
        units.forEach { (value, unit) ->
            var columnModifier: Modifier = Modifier
            var label = unit
            if (uniformColumns) {
                val widthPx = maxOf(
                    measurer.measure("00", figureStyle).size.width,
                    measurer.measure(value, figureStyle).size.width,
                )
                if (measurer.measure(unit, labelStyle).size.width > widthPx) label = RemainingFormatter.shortUnit(unit)
                columnModifier = Modifier.width(with(density) { widthPx.toDp() })
            }
            Column(columnModifier, horizontalAlignment = alignment) {
                BigNumber(value, valueSp, align = TextAlign.End, lighten = lighten)
                LightText(text = label, variant = unitVariant, align = TextAlign.End, lighten = lighten, maxLines = 1)
            }
        }
    }
}

/** A text variant's style at the size LightText draws it (sizes are scaled to the screen). */
@Composable
private fun screenStyle(variant: LightTextVariant): TextStyle {
    val t = LightThemeTokens.typography
    val base = when (variant) {
        LightTextVariant.Subheading -> t.subheading
        LightTextVariant.Copy -> t.copy
        LightTextVariant.Detail -> t.detail
        else -> t.fine
    }
    return base.copy(
        fontSize = base.fontSize.value.designVerticalPxToSp(),
        letterSpacing = if (base.letterSpacing == TextUnit.Unspecified) base.letterSpacing else base.letterSpacing.value.designVerticalPxToSp(),
        lineHeight = if (base.lineHeight == TextUnit.Unspecified) base.lineHeight else base.lineHeight.value.designVerticalPxToSp(),
    )
}

/**
 * Scroll view with the same margin left and right. The margin is a little wider than the top
 * bar's grid unit so the LightOS scrollbar fits in it without touching the content.
 */
@Composable
fun CountdownsScrollView(
    modifier: Modifier = Modifier,
    scrollState: androidx.compose.foundation.ScrollState = androidx.compose.foundation.rememberScrollState(),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    com.thelightphone.sdk.ui.LightScrollView(
        modifier = modifier.fillMaxWidth().padding(start = SCROLL_MARGIN_UNITS.gridUnitsAsDp()),
        scrollBarPosition = com.thelightphone.sdk.ui.LightScrollBarPosition.Inside,
        scrollState = scrollState,
    ) {
        // When the scrollbar shows, keep the same margin between it and the content.
        val end = if (scrollState.maxValue > 0) (SCROLLBAR_CENTER_UNITS + SCROLL_MARGIN_UNITS).gridUnitsAsDp() + SCROLLBAR_THUMB_HALF
        else SCROLL_MARGIN_UNITS.gridUnitsAsDp()
        Column(Modifier.fillMaxWidth().padding(end = end), content = content)
    }
}

private const val SCROLL_MARGIN_UNITS = 1.3f
private const val SCROLLBAR_CENTER_UNITS = 1f // LightOS draws the thumb centred in a 2-unit track
private val SCROLLBAR_THUMB_HALF = 2.5.dp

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
