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
        val items by viewModel.store.countdowns.collectAsState()
        val now = rememberMinuteClock()
        val upcoming = CountdownOrdering.upcoming(items, now)
        val past = CountdownOrdering.past(items, now)

        DrippinScaffold {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(null) }),
                center = LightTopBarCenter.Text("Countdowns"),
                rightButton = LightBarButton.LightIcon(
                    icon = LightIcons.ADD,
                    onClick = { navigateTo({ EditScreen(it, null) }) },
                ),
                modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
            )

            LightScrollView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 1f.gridUnitsAsDp()),
            ) {
                if (items.isEmpty()) {
                    LightText(text = "No countdowns yet", variant = LightTextVariant.Copy, lighten = true)
                }
                upcoming.forEach { Row(it, now) }
                if (past.isNotEmpty()) {
                    LightText(
                        text = "PAST",
                        variant = LightTextVariant.Fine,
                        lighten = true,
                        modifier = Modifier.padding(top = 1.5f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
                    )
                    past.forEach { Row(it, now) }
                }
            }
        }
    }

    @Composable
    private fun Row(countdown: Countdown, now: LocalDateTime) {
        val units = RemainingFormatter.twoUnits(countdown, now)
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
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
            units.forEach { (value, unit) ->
                Column(
                    modifier = Modifier.width(4.5f.gridUnitsAsDp()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LightText(text = value, variant = LightTextVariant.Heading, monospace = true, align = TextAlign.Center)
                    LightText(text = unit, variant = LightTextVariant.Fine, align = TextAlign.Center)
                }
            }
        }
    }
}
