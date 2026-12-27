package com.ivy.wallet.domain.deprecated.logic.spendnotes

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID

@Serializable
enum class SpendNoteRecurrence(val label: String) {
    NONE("One-time"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
}

@Serializable
@Suppress("DataClassDefaultValues")
data class SpendNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amount: Double,
    val note: String = "",
    val dueDateIso: String,
    val recurrence: SpendNoteRecurrence = SpendNoteRecurrence.NONE,
    val notifyOneDayBefore: Boolean = true,
    val lastNotifiedForDueDate: String? = null,
    val isDone: Boolean = false,
)

fun SpendNote.dueDate(): LocalDate = LocalDate.parse(dueDateIso)

fun SpendNote.nextCycleDate(): LocalDate {
    val current = dueDate()
    return when (recurrence) {
        SpendNoteRecurrence.NONE -> current
        SpendNoteRecurrence.WEEKLY -> current.plusWeeks(1)
        SpendNoteRecurrence.MONTHLY -> current.plusMonths(1)
        SpendNoteRecurrence.YEARLY -> current.plusYears(1)
    }
}
