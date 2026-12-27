package com.ivy.planned.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeProvider
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.legacy.spendnotes.SpendNote
import com.ivy.legacy.spendnotes.SpendNoteRecurrence
import com.ivy.legacy.spendnotes.SpendNoteReminderScheduler
import com.ivy.legacy.spendnotes.SpendNotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@Immutable
@Suppress("DataClassDefaultValues")
data class SpendNotesUiState(
    val currency: String = "INR",
    val activeNotes: ImmutableList<SpendNote> = persistentListOf(),
    val completedNotes: ImmutableList<SpendNote> = persistentListOf(),
    val today: LocalDate = LocalDate.now(),
)

sealed interface SpendNotesEvent {
    @Suppress("DataClassTypedIDs")
    data class SaveNote(
        val existingId: String?,
        val title: String,
        val amount: Double,
        val note: String,
        val dueDate: LocalDate,
        val recurrence: SpendNoteRecurrence,
        val notifyOneDayBefore: Boolean,
    ) : SpendNotesEvent

    @Suppress("DataClassTypedIDs")
    data class MarkDoneOrNext(val id: String) : SpendNotesEvent

    @Suppress("DataClassTypedIDs")
    data class DeleteNote(val id: String) : SpendNotesEvent
}

@Stable
@HiltViewModel
class SpendNotesViewModel @Inject constructor(
    private val repository: SpendNotesRepository,
    private val scheduler: SpendNoteReminderScheduler,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val timeProvider: TimeProvider,
) : ComposeViewModel<SpendNotesUiState, SpendNotesEvent>() {

    private var currency by mutableStateOf("INR")

    @Composable
    override fun uiState(): SpendNotesUiState {
        LaunchedEffect(Unit) {
            currency = baseCurrencyAct(Unit)
            repository.loadAll()
        }

        val allNotes by repository.notes.collectAsState()
        val active = allNotes.filter { !it.isDone }.toImmutableList()
        val completed = allNotes.filter { it.isDone }.toImmutableList()

        return SpendNotesUiState(
            currency = currency,
            activeNotes = active,
            completedNotes = completed,
            today = timeProvider.localDateNow(),
        )
    }

    override fun onEvent(event: SpendNotesEvent) {
        viewModelScope.launch {
            when (event) {
                is SpendNotesEvent.SaveNote -> saveNote(event)
                is SpendNotesEvent.MarkDoneOrNext -> {
                    repository.markDoneOrAdvance(event.id)
                    repository.loadAll().find { it.id == event.id }?.let { updated ->
                        if (updated.isDone) {
                            scheduler.cancelForNote(updated.id)
                        } else {
                            scheduler.scheduleForNote(updated)
                        }
                    }
                }
                is SpendNotesEvent.DeleteNote -> {
                    repository.delete(event.id)
                    scheduler.cancelForNote(event.id)
                }
            }
        }
    }

    private suspend fun saveNote(event: SpendNotesEvent.SaveNote) {
        val cleanTitle = event.title.trim()
        if (cleanTitle.isEmpty()) return

        val existing = event.existingId?.let { id ->
            repository.notes.value.find { it.id == id }
        }
        val newDueIso = event.dueDate.toString()
        val resetNotified = if (existing?.dueDateIso == newDueIso) {
            existing.lastNotifiedForDueDate
        } else {
            null
        }
        val note = if (existing != null) {
            existing.copy(
                title = cleanTitle,
                amount = event.amount,
                note = event.note.trim(),
                dueDateIso = newDueIso,
                recurrence = event.recurrence,
                notifyOneDayBefore = event.notifyOneDayBefore,
                lastNotifiedForDueDate = resetNotified,
                isDone = false,
            )
        } else {
            SpendNote(
                title = cleanTitle,
                amount = event.amount,
                note = event.note.trim(),
                dueDateIso = newDueIso,
                recurrence = event.recurrence,
                notifyOneDayBefore = event.notifyOneDayBefore,
            )
        }

        repository.upsert(note)
        scheduler.scheduleForNote(note)
    }
}
