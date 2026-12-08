package com.gauthierhien.countdowns

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.designVerticalPxToSp
import kotlinx.coroutines.delay

class NightstandViewModel(val store: CountdownStore) : LightViewModel<Unit>()

/**
 * Nightstand mode for one countdown, opened from its detail screen. The Light Phone does not
 * rotate its screen, so the view itself is drawn on its side. No controls: a tap anywhere shows
 * a back button for a few seconds.
 */
class NightstandScreen(sealedActivity: SealedLightActivity, private val countdownId: String) :
    LightScreen<Unit, NightstandViewModel>(sealedActivity) {

    override val viewModelClass = NightstandViewModel::class.java
    override fun createViewModel() = NightstandViewModel(CountdownStore.get(lightContext.fileShare))

    @Composable
    override fun Content() {
        val items by viewModel.store.countdowns.collectAsState()
        val now = rememberMinuteClock()
        val countdown = items.firstOrNull { it.id == countdownId }?.asOf(now)
        var showBack by remember { mutableStateOf(false) }
        LaunchedEffect(showBack) {
            if (showBack) {
                delay(BACK_VISIBLE_MILLIS)
                showBack = false
            }
        }

        CountdownsScaffold {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        showBack = !showBack
                    }
                    .onItsSide(),
            ) {
                if (countdown != null) NightstandBody(countdown, now)
                if (showBack) {
                    LightTopBar(
                        leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(Unit) }),
                    )
                }
            }
        }
    }
}

/** Lays the content out in landscape (width and height swapped) and turns it a quarter clockwise. */
private fun Modifier.onItsSide() = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(height, width))
    layout(width, height) {
        placeable.placeWithLayer((width - height) / 2, (height - width) / 2) { rotationZ = 90f }
    }
}

@Composable
private fun NightstandBody(countdown: Countdown, now: java.time.LocalDateTime) {
    val units = RemainingFormatter.twoUnits(countdown, now)
    val values = if (units.isEmpty()) listOf(if (countdown.allDay) "Today" else "Now") else units.map { it.first }
    val past = units.isNotEmpty() && CountdownOrdering.isPast(countdown, now)
    val typography = LightThemeTokens.typography
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // LightText scales every size from design units to the screen; work in pixels, then back.
        val pxPerUnit = with(density) { MEASURE_SP.designVerticalPxToSp().toPx() } / MEASURE_SP
        // Figures are sized from their measured width, so they fill the screen without overflowing.
        val figureStyle = typography.title.copy(fontSize = with(density) { (MEASURE_SP * pxPerUnit).toSp() }, fontFeatureSettings = "tnum")
        val emWidths = values.map { measurer.measure(it, figureStyle).size.width / (MEASURE_SP * pxPerUnit) }
        val textHeight = pxPerUnit * (typography.heading.lineHeight.value + (if (units.isEmpty()) 0f else typography.subheading.lineHeight.value))
        val sizePx = NightstandSize.figures(
            widthPx = constraints.maxWidth.toFloat(),
            heightPx = constraints.maxHeight.toFloat() - textHeight,
            emWidths = emWidths,
        )
        val sizeSp = sizePx / pxPerUnit // BigNumber takes design units, like the theme

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LightText(text = countdown.title, variant = LightTextVariant.Heading, align = TextAlign.Center, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (sizePx * NightstandSize.GAP_EM).toDp() })) {
                values.forEachIndexed { index, value ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BigNumber(value, sizeSp, lineHeight = FIGURE_LINE_HEIGHT)
                        units.getOrNull(index)?.let { (_, unit) ->
                            val label = if (past && index == units.lastIndex) "$unit ago" else unit
                            LightText(text = label, variant = LightTextVariant.Subheading, align = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

/** Figure size, in pixels, that fills the landscape screen without overflowing. Pure for tests. */
object NightstandSize {
    const val GAP_EM = 0.25f
    private const val WIDTH_SHARE = 0.96f
    private const val HEIGHT_SHARE = 0.96f

    fun figures(widthPx: Float, heightPx: Float, emWidths: List<Float>): Float {
        val totalEm = emWidths.sum() + (emWidths.size - 1).coerceAtLeast(0) * GAP_EM
        val byWidth = widthPx * WIDTH_SHARE / totalEm
        val byHeight = heightPx * HEIGHT_SHARE / FIGURE_LINE_HEIGHT
        return minOf(byWidth, byHeight)
    }
}

private const val MEASURE_SP = 100f
private const val FIGURE_LINE_HEIGHT = 1.05f
private const val BACK_VISIBLE_MILLIS = 5_000L
