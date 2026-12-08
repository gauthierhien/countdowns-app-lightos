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
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class EditViewModel(private val store: CountdownStore, id: String?) : LightViewModel<String?>() {
    private val existing = store.find(id)
    val isNew = existing == null

    data class Draft(val title: String, val date: LocalDate, val time: LocalTime, val allDay: Boolean)

    private val _draft = MutableStateFlow(
        existing?.let { Draft(it.title, it.localDateTime.toLocalDate(), it.localDateTime.toLocalTime(), it.allDay) }
            ?: LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.HOURS).let {
                Draft("", it.toLocalDate(), it.toLocalTime(), allDay = true)
            }
    )
    val draft = _draft.asStateFlow()

    private val _confirmingDelete = MutableStateFlow(false)
    val confirmingDelete = _confirmingDelete.asStateFlow()

    fun update(transform: (Draft) -> Draft) {
        _draft.value = transform(_draft.value)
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
            .copy(title = d.title.trim(), dateTime = at.truncatedTo(ChronoUnit.MINUTES).toString(), allDay = d.allDay)
        store.upsert(saved)
        return saved.id
    }

    fun delete() {
        existing?.let { store.delete(it.id) }
    }
}

/**
 * Create or edit a countdown. Returns the saved id, or null when cancelled or deleted.
 *
 * TODO(GAU-535): the date and time fields are typed for now; they get a picker modelled on the
 * LightOS Calendar tool once its screenshots are in.
 */
class EditScreen(sealedActivity: SealedLightActivity, private val countdownId: String?) :
    LightScreen<String?, EditViewModel>(sealedActivity) {

    override val viewModelClass = EditViewModel::class.java
    override fun createViewModel() = EditViewModel(CountdownStore.get(lightContext.fileShare), countdownId)

    @Composable
    override fun Content() {
        val draft by viewModel.draft.collectAsState()
        val confirmingDelete by viewModel.confirmingDelete.collectAsState()

        DrippinScaffold {
            if (confirmingDelete) {
                DeleteConfirmation()
                return@DrippinScaffold
            }

            LightTopBar(
                leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(null) }),
                center = LightTopBarCenter.Text(if (viewModel.isNew) "New countdown" else "Edit countdown"),
                rightButton = LightBarButton.Text(
                    text = "SAVE",
                    enabled = draft.title.isNotBlank(),
                    onClick = { viewModel.save()?.let { goBack(it) } },
                ),
                modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
            )

            LightScrollView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 1f.gridUnitsAsDp()),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.5f.gridUnitsAsDp())) {
                    LightTextField(
                        label = "Title",
                        value = draft.title,
                        placeholder = "What are you waiting for?",
                        onClick = {
                            editText(title = "Title", text = draft.title, singleLine = true) { result ->
                                if (result is LightTextEditResult.Submitted) viewModel.update { it.copy(title = result.text) }
                            }
                        },
                    )
                    LightTextField(
                        label = "Date",
                        value = RemainingFormatter.date(draft.date),
                        placeholder = "YYYY-MM-DD",
                        onClick = {
                            editText(title = "Date (YYYY-MM-DD)", text = draft.date.toString(), singleLine = true) { result ->
                                if (result is LightTextEditResult.Submitted) {
                                    runCatching { LocalDate.parse(result.text.trim()) }
                                        .onSuccess { date -> viewModel.update { it.copy(date = date) } }
                                }
                            }
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightClickable { viewModel.update { it.copy(allDay = !it.allDay) } },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        LightText(text = "All day", variant = LightTextVariant.Copy)
                        LightIcon(icon = if (draft.allDay) LightIcons.TOGGLE_STATE_ON else LightIcons.TOGGLE_STATE_OFF)
                    }
                    if (!draft.allDay) {
                        LightTextField(
                            label = "Time",
                            value = RemainingFormatter.time(draft.date.atTime(draft.time)),
                            placeholder = "HH:MM",
                            onClick = {
                                editText(title = "Time (HH:MM)", text = draft.time.toString(), singleLine = true) { result ->
                                    if (result is LightTextEditResult.Submitted) {
                                        runCatching { LocalTime.parse(result.text.trim()) }
                                            .onSuccess { time -> viewModel.update { it.copy(time = time) } }
                                    }
                                }
                            },
                        )
                    }
                    if (!viewModel.isNew) {
                        LightText(
                            text = "DELETE",
                            variant = LightTextVariant.Copy,
                            modifier = Modifier
                                .lightClickable { viewModel.askDelete(true) }
                                .padding(vertical = 0.75f.gridUnitsAsDp()),
                        )
                    }
                }
            }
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
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Keep", onClick = { viewModel.askDelete(false) }),
                    LightBarButton.LightIcon(
                        icon = LightIcons.TRASH,
                        contentDescription = "Delete",
                        onClick = {
                            viewModel.delete()
                            goBack(null)
                        },
                    ),
                ),
            )
        }
    }
}
