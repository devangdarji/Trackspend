package com.ivy.planned.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.format
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.legacy.spendnotes.SpendNote
import com.ivy.legacy.spendnotes.SpendNoteRecurrence
import com.ivy.legacy.spendnotes.dueDate
import com.ivy.wallet.ui.theme.Gray
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.Orange
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.White
import com.ivy.wallet.ui.theme.components.IvyButton
import com.ivy.wallet.ui.theme.components.IvyToolbar
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Suppress("MagicNumber")
private val UnselectedRecurrenceColor = Color(0xFF2B2E36)

@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongMethod")
fun BoxWithConstraintsScope.SpendNotesScreen(
    modifier: Modifier = Modifier,
) {
    val viewModel: SpendNotesViewModel = viewModel()
    val state = viewModel.uiState()
    val nav = navigation()

    var editorVisible by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<SpendNote?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(UI.colors.pure)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        stickyHeader {
            IvyToolbar(onBack = { nav.onBackPressed() }) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Future Spend Notes",
                    style = UI.typo.b1.style(
                        fontWeight = FontWeight.ExtraBold,
                        color = UI.colors.pureInverse
                    )
                )
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            Text(
                modifier = Modifier.padding(horizontal = 24.dp),
                text = "Add upcoming spends or bills. Trackspend reminds you 1 day before the due date.",
                style = UI.typo.c.style(color = Gray)
            )
            Spacer(Modifier.height(16.dp))

            IvyButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                text = "Add Spend Note",
                iconStart = R.drawable.ic_plus,
                wrapContentMode = false,
            ) {
                editingNote = null
                editorVisible = true
            }
            Spacer(Modifier.height(20.dp))
        }

        if (state.activeNotes.isEmpty()) {
            item {
                Text(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    text = "No upcoming spend notes yet.",
                    style = UI.typo.b2.style(color = Gray)
                )
            }
        } else {
            items(state.activeNotes, key = { it.id }) { note ->
                SpendNoteCard(
                    note = note,
                    currency = state.currency,
                    today = state.today,
                    onEdit = {
                        editingNote = note
                        editorVisible = true
                    },
                    onMarkDoneClick = {
                        viewModel.onEvent(SpendNotesEvent.MarkDoneOrNext(note.id))
                    },
                    onDelete = {
                        viewModel.onEvent(SpendNotesEvent.DeleteNote(note.id))
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        if (state.completedNotes.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    text = "Completed",
                    style = UI.typo.b2.style(
                        color = Gray,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(Modifier.height(8.dp))
            }

            items(state.completedNotes, key = { it.id }) { note ->
                SpendNoteCard(
                    note = note,
                    currency = state.currency,
                    today = state.today,
                    onEdit = {
                        editingNote = note
                        editorVisible = true
                    },
                    onMarkDoneClick = null,
                    onDelete = {
                        viewModel.onEvent(SpendNotesEvent.DeleteNote(note.id))
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        item {
            Spacer(Modifier.height(40.dp))
        }
    }

    if (editorVisible) {
        SpendNoteEditorDialog(
            initial = editingNote,
            defaultDate = state.today.plusDays(1),
            onDismiss = { editorVisible = false },
            onSave = { title, amount, memo, dueDate, recurrence, notify ->
                viewModel.onEvent(
                    SpendNotesEvent.SaveNote(
                        existingId = editingNote?.id,
                        title = title,
                        amount = amount,
                        note = memo,
                        dueDate = dueDate,
                        recurrence = recurrence,
                        notifyOneDayBefore = notify,
                    )
                )
                editorVisible = false
            }
        )
    }
}

@Composable
@Suppress("MagicNumber")
private fun SpendNoteCard(
    note: SpendNote,
    currency: String,
    today: LocalDate,
    onEdit: () -> Unit,
    onMarkDoneClick: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val due = note.dueDate()
    val daysDiff = ChronoUnit.DAYS.between(today, due)
    val statusText = when {
        note.isDone -> "Completed"
        daysDiff < 0 -> "Overdue (${-daysDiff}d)"
        daysDiff == 0L -> "Due Today"
        daysDiff == 1L -> "Tomorrow!"
        else -> "In $daysDiff days"
    }
    val statusColor = when {
        note.isDone -> Gray
        daysDiff <= 0 -> Red
        daysDiff == 1L -> Orange
        else -> Green
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .clickable(onClick = onEdit)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = note.title,
                style = UI.typo.b1.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            if (note.amount > 0.0) {
                Text(
                    text = "${note.amount.format(currency)} $currency",
                    style = UI.typo.nB1.style(
                        color = UI.colors.pureInverse,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$statusText • ${note.dueDateIso}",
                style = UI.typo.c.style(color = statusColor, fontWeight = FontWeight.Bold)
            )
            if (note.recurrence != SpendNoteRecurrence.NONE) {
                Text(
                    modifier = Modifier
                        .clip(UI.shapes.rFull)
                        .background(UI.colors.pure)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    text = note.recurrence.label,
                    style = UI.typo.c.style(
                        color = UI.colors.pureInverse,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (note.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = note.note,
                style = UI.typo.c.style(color = Gray)
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDelete) {
                Text("Delete", color = Red)
            }
            if (onMarkDoneClick != null) {
                TextButton(onClick = onMarkDoneClick) {
                    Text(
                        text = if (note.recurrence == SpendNoteRecurrence.NONE) {
                            "Mark Paid"
                        } else {
                            "Paid • Next Cycle"
                        },
                        color = Green
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("LongMethod")
private fun SpendNoteEditorDialog(
    initial: SpendNote?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amount: Double,
        memo: String,
        dueDate: LocalDate,
        recurrence: SpendNoteRecurrence,
        notifyOneDayBefore: Boolean,
    ) -> Unit,
) {
    val ivyContext = ivyWalletCtx()
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            initial?.amount?.takeIf { it > 0.0 }?.toString() ?: ""
        )
    }
    var memo by remember { mutableStateOf(initial?.note ?: "") }
    var dueDate by remember { mutableStateOf(initial?.dueDate() ?: defaultDate) }
    var recurrence by remember {
        mutableStateOf(initial?.recurrence ?: SpendNoteRecurrence.NONE)
    }
    var notifyOneDayBefore by remember {
        mutableStateOf(initial?.notifyOneDayBefore ?: true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Spend Note" else "Edit Spend Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Electricity Bill)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(
                    onClick = {
                        ivyContext.datePicker(initialDate = dueDate) { picked ->
                            dueDate = picked
                        }
                    }
                ) {
                    Text("Due date: $dueDate (tap to change)")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpendNoteRecurrence.entries.forEach { option ->
                        val selected = option == recurrence
                        Text(
                            modifier = Modifier
                                .clip(UI.shapes.rFull)
                                .background(
                                    if (selected) Green else UnselectedRecurrenceColor,
                                    UI.shapes.rFull
                                )
                                .clickable { recurrence = option }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            text = option.label,
                            style = UI.typo.c.style(
                                color = White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { notifyOneDayBefore = !notifyOneDayBefore }
                ) {
                    Checkbox(
                        checked = notifyOneDayBefore,
                        onCheckedChange = { notifyOneDayBefore = it }
                    )
                    Text("Notify 1 day before due date")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull() ?: 0.0
                    onSave(title, amount, memo, dueDate, recurrence, notifyOneDayBefore)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
