package com.ivy.wallet.domain.deprecated.logic.spendnotes

import android.content.Context
import com.ivy.base.threading.DispatchersProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpendNotesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val dispatchers: DispatchersProvider,
) {
    private val mutex = Mutex()
    private val storageFile by lazy { File(context.filesDir, "trackspend_spend_notes.json") }
    private val _notes = MutableStateFlow<List<SpendNote>>(emptyList())
    val notes: StateFlow<List<SpendNote>> = _notes.asStateFlow()

    @Suppress("TooGenericExceptionCaught")
    suspend fun loadAll(): List<SpendNote> = withContext(dispatchers.io) {
        mutex.withLock {
            if (!storageFile.exists()) {
                _notes.value = emptyList()
                return@withLock emptyList()
            }
            val loaded = try {
                val raw = storageFile.readText(Charsets.UTF_8)
                if (raw.isBlank()) emptyList() else json.decodeFromString<List<SpendNote>>(raw)
            } catch (e: Exception) {
                Timber.e(e, "Failed to read spend notes")
                emptyList()
            }
            _notes.value = loaded
            loaded
        }
    }

    suspend fun upsert(note: SpendNote) {
        withContext(dispatchers.io) {
            mutex.withLock {
                val current = readUnlocked().toMutableList()
                val idx = current.indexOfFirst { it.id == note.id }
                if (idx >= 0) {
                    current[idx] = note
                } else {
                    current.add(note)
                }
                writeUnlocked(current)
            }
        }
    }

    suspend fun delete(id: String) {
        withContext(dispatchers.io) {
            mutex.withLock {
                val updated = readUnlocked().filterNot { it.id == id }
                writeUnlocked(updated)
            }
        }
    }

    suspend fun markDoneOrAdvance(id: String) {
        withContext(dispatchers.io) {
            mutex.withLock {
                val current = readUnlocked().toMutableList()
                val idx = current.indexOfFirst { it.id == id }
                if (idx < 0) return@withLock
                val existing = current[idx]
                val updated = if (existing.recurrence == SpendNoteRecurrence.NONE) {
                    existing.copy(isDone = true)
                } else {
                    existing.copy(
                        dueDateIso = existing.nextCycleDate().toString(),
                        lastNotifiedForDueDate = null,
                        isDone = false
                    )
                }
                current[idx] = updated
                writeUnlocked(current)
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun readUnlocked(): List<SpendNote> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val raw = storageFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<SpendNote>>(raw)
        } catch (e: Exception) {
            Timber.e(e, "Failed to read spend notes")
            emptyList()
        }
    }

    private fun writeUnlocked(list: List<SpendNote>) {
        val sorted = list.sortedWith(compareBy<SpendNote> { it.isDone }.thenBy { it.dueDateIso })
        storageFile.writeText(json.encodeToString(sorted), Charsets.UTF_8)
        _notes.value = sorted
    }
}
