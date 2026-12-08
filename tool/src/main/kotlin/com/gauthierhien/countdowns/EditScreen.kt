package com.gauthierhien.countdowns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private val FULL_UNDERLINE = com.thelightphone.sdk.ui.LightTextFieldUnderlineStyle(widthFraction = 1f)
private val TIME = DateTimeFormatter.ofPattern("H:mm")

class EditViewModel(private val store: CountdownStore, id: String?) : LightViewModel<String?>() {
    private val existing = store.find(id)
    val isNew = existing == null

    data class Draft(
        val title: String,
        val date: LocalDate,
        val time: LocalTime,
        val allDay: Boolean,
        val repeat: Repeat,
        val deleteWhenPast: Boolean,
    )

    private val _draft = MutableStateFlow(
        existing?.let {
            Draft(it.title, it.localDateTime.toLocalDate(), it.localDateTime.toLocalTime(), it.allDay, it.repeat, it.deleteWhenPast)
        } ?: LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.HOURS).let {
            Draft("", it.toLocalDate(), it.toLocalTime(), allDay = true, repeat = Repeat.NEVER, deleteWhenPast = true)
        }
    )
    val draft = _draft.asStateFlow()

    private val _confirmingDelete = MutableStateFlow(false)
    val confirmingDelete = _confirmingDelete.asStateFlow()

    fun update(transform: (Draft) -> Draft) {
        _draft.value = transform(_draft.value)
    }

    /** Like Calendar, a timed countdown starts at 9:00 unless it already had a time. */
    fun toggleAllDay() = update {
        if (it.allDay && it.time == LocalTime.MIDNIGHT) it.copy(allDay = false, time = LocalTime.of(9, 0)) else it.copy(allDay = !it.allDay)
    }

    fun askDelete(ask: Boolean) {
        _confirmingDelete.value = ask
    }

    /** Saves and returns the countdown's id, or null if the title is empty. */
    fun save(): String? {
        val d = _draft.value
        if (d.title.isBlank()) return null
        val at = if (d.allDay) d.date.atStartOfDay() else d.date.atTime(d.time)
        val saved = (existing ?: Countdown.of(d.title.trim(), at, d.allDay))
            .copy(
                title = d.title.trim(),
                dateTime = at.truncatedTo(ChronoUnit.MINUTES).toString(),
                allDay = d.allDay,
                repeat = d.repeat,
                // A repeating countdown never passes; like the iPhone app, the flag is cleared.
                deleteWhenPast = d.deleteWhenPast && d.repeat == Repeat.NEVER,
            )
        store.upsert(saved)
        return saved.id
    }

    fun delete() {
        existing?.let { store.delete(it.id) }
    }
}

/**
 * Create or edit a countdown. Returns the saved id, or null when cancelled or deleted.
 * Laid out like the LightOS Calendar "Add Event" form; date and time open Calendar-style pickers.
 */
class EditScreen(sealedActivity: SealedLightActivity, private val countdownId: String?) :
    LightScreen<String?, EditViewModel>(sealedActivity) {

    override val viewModelClass = EditViewModel::class.java
    override fun createViewModel() = EditViewModel(CountdownStore.get(lightContext.fileShare), countdownId)

    @Composable
    override fun Content() {
        val draft by viewModel.draft.collectAsState()
        val confirmingDelete by viewModel.confirmingDelete.collectAsState()

        CountdownsScaffold {
            if (confirmingDelete) {
                DeleteConfirmation()
                return@CountdownsScaffold
            }

            LightTopBar(center = LightTopBarCenter.Text(if (viewModel.isNew) "Add Countdown" else "Edit Countdown"))

            CountdownsScrollView(Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                    LightTextField(
                        label = "",
                        value = draft.title,
                        placeholder = "Untitled Countdown",
                        underlineStyleOverrides = FULL_UNDERLINE,
                        onClick = {
                            editText(title = "Title", text = draft.title, singleLine = true) { result ->
                                if (result is LightTextEditResult.Submitted) viewModel.update { it.copy(title = result.text) }
                            }
                        },
                    )
                    LightTextField(
                        label = "Date:",
                        value = draft.date.toString(),
                        placeholder = "",
                        underlineStyleOverrides = FULL_UNDERLINE,
                        onClick = {
                            navigateTo({ DatePickerScreen(it, draft.date) }) { date ->
                                if (date != null) viewModel.update { it.copy(date = date) }
                            }
                        },
                    )
                    if (!draft.allDay) {
                        LightTextField(
                            label = "Time:",
                            value = draft.time.format(TIME),
                            placeholder = "",
                            modifier = Modifier.fillMaxWidth(0.4f),
                            underlineStyleOverrides = FULL_UNDERLINE,
                            onClick = {
                                navigateTo({ TimePickerScreen(it, "Time") }) { time ->
                                    if (time != null) viewModel.update { it.copy(time = time) }
                                }
                            },
                        )
                    }
                    ToggleRow("All Day", draft.allDay) { viewModel.toggleAllDay() }
                    LightTextField(
                        label = "Repeat:",
                        value = draft.repeat.label,
                        placeholder = "",
                        underlineStyleOverrides = FULL_UNDERLINE,
                        onClick = {
                            navigateTo({ RepeatPickerScreen(it, draft.repeat) }) { repeat ->
                                if (repeat != null) viewModel.update { it.copy(repeat = repeat) }
                            }
                        },
                    )
                    if (draft.repeat == Repeat.NEVER) {
                        ToggleRow("Delete When Past", draft.deleteWhenPast) {
                            viewModel.update { it.copy(deleteWhenPast = !it.deleteWhenPast) }
                        }
                    }
                    if (!viewModel.isNew) {
                        LightText(
                            text = "Delete",
                            variant = LightTextVariant.Heading,
                            modifier = Modifier
                                .lightClickable { viewModel.askDelete(true) }
                                .padding(vertical = 0.5f.gridUnitsAsDp()),
                        )
                    }
                }
            }

            LightBottomBar(
                items = listOf(
                    null,
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack(null) }),
                    LightBarButton.Text(
                        text = "SAVE",
                        enabled = draft.title.isNotBlank(),
                        onClick = { viewModel.save()?.let { goBack(it) } },
                    ),
                ),
            )
        }
    }

    @Composable
    private fun ToggleRow(label: String, on: Boolean, onToggle: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable { onToggle() }
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
        ) {
            LightIcon(icon = if (on) LightIcons.TOGGLE_STATE_ON else LightIcons.TOGGLE_STATE_OFF)
            LightText(text = label, variant = LightTextVariant.Heading)
        }
    }

    @Composable
    private fun DeleteConfirmation() {
        val title = viewModel.draft.collectAsState().value.title
        Column {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 1f.gridUnitsAsDp()),
                contentAlignment = Alignment.Center,
            ) {
                LightText(text = "Delete “$title”?", variant = LightTextVariant.Copy, align = TextAlign.Center)
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { viewModel.askDelete(false) }),
                    LightBarButton.Text(
                        text = "CONFIRM",
                        onClick = {
                            viewModel.delete()
                            goBack(null)
                        },
                    ),
                    null,
                ),
            )
        }
    }
}
