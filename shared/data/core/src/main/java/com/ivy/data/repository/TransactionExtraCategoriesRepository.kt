package com.ivy.data.repository

import android.content.Context
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.model.CategoryId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionExtraCategoriesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatchersProvider,
    private val json: Json,
) {
    private val mutex = Mutex()
    private var cachedRaw: MutableMap<String, List<String>>? = null

    private fun storageFileOrNull(): File? =
        context.filesDir
            ?.takeIf { it.javaClass == File::class.java }
            ?.let { File(it, FILE_NAME) }

    suspend fun findAllMap(): ImmutableMap<UUID, ImmutableList<CategoryId>> =
        withContext(dispatchers.io) {
            mutex.withLock {
                loadLocked()
                    .mapNotNull { (trnKey, catKeys) ->
                        val trnId = runCatching { UUID.fromString(trnKey) }.getOrNull()
                            ?: return@mapNotNull null
                        val catIds = catKeys.mapNotNull { catStr ->
                            runCatching { CategoryId(UUID.fromString(catStr)) }.getOrNull()
                        }.toImmutableList()
                        if (catIds.isEmpty()) null else trnId to catIds
                    }
                    .toMap()
                    .toImmutableMap()
            }
        }

    suspend fun extraCategoriesFor(transactionId: UUID): List<CategoryId> =
        withContext(dispatchers.io) {
            mutex.withLock {
                loadLocked()[transactionId.toString()]
                    .orEmpty()
                    .mapNotNull { catStr ->
                        runCatching { CategoryId(UUID.fromString(catStr)) }.getOrNull()
                    }
            }
        }

    suspend fun setExtraCategories(
        transactionId: UUID,
        extraCategoryIds: List<CategoryId>,
    ): Unit = withContext(dispatchers.io) {
        mutex.withLock {
            val map = loadLocked()
            val distinct = extraCategoryIds.map { it.value.toString() }.distinct()
            if (distinct.isEmpty()) {
                map.remove(transactionId.toString())
            } else {
                map[transactionId.toString()] = distinct
            }
            persistLocked(map)
        }
    }

    suspend fun deleteForTransaction(transactionId: UUID): Unit = withContext(dispatchers.io) {
        mutex.withLock {
            val map = loadLocked()
            if (map.remove(transactionId.toString()) != null) {
                persistLocked(map)
            }
        }
    }

    suspend fun exportAll(): Map<String, List<String>> = withContext(dispatchers.io) {
        mutex.withLock {
            loadLocked().mapValues { (_, list) -> list.toList() }
        }
    }

    suspend fun mergeImported(imported: Map<String, List<String>>): Unit =
        withContext(dispatchers.io) {
            if (imported.isEmpty()) return@withContext
            mutex.withLock {
                val map = loadLocked()
                imported.forEach { (trnId, catIds) ->
                    if (catIds.isNotEmpty()) {
                        map[trnId] = catIds.distinct()
                    }
                }
                persistLocked(map)
            }
        }

    @Suppress("TooGenericExceptionCaught")
    private fun loadLocked(): MutableMap<String, List<String>> {
        cachedRaw?.let { return it }
        val file = storageFileOrNull()
        val loaded = if (file != null && file.exists()) {
            try {
                json.decodeFromString<Map<String, List<String>>>(file.readText()).toMutableMap()
            } catch (e: Exception) {
                Timber.e(e, "Failed to read extra categories file")
                mutableMapOf()
            }
        } else {
            mutableMapOf()
        }
        cachedRaw = loaded
        return loaded
    }

    @Suppress("TooGenericExceptionCaught")
    private fun persistLocked(map: MutableMap<String, List<String>>) {
        val file = storageFileOrNull() ?: return
        try {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(json.encodeToString<Map<String, List<String>>>(map))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to persist extra categories")
        }
    }

    private companion object {
        const val FILE_NAME = "transaction_extra_categories.json"
    }
}
